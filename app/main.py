"""Homebodies — account shell API.

Standard mobile-app account backend (register, login, password reset,
settings) plus the Homebodies matching surface: deck, likes, matches,
conversations. SQLite storage, PBKDF2 password hashing, HMAC-signed
session cookies. The web client lives in static/.
"""
import json
import os
import secrets
import time
from fastapi import Depends, FastAPI, HTTPException, Request, Response
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel

from pydantic import field_validator
from .core import (
    DB_PATH, RESET_TTL, SESSION_TTL, LoginIn, RegisterIn, current_user, db,
    hash_password, init_db, sign, unsign, verify_password,
)
from .social import router as social_router


def pw_length(value: str) -> str:
    if len(value) < 8:
        raise ValueError("Password must be at least eight characters")
    return value

app = FastAPI(title="Homebodies", version="0.2.1", redoc_url=None, docs_url=None)
# The Android app bundles this UI and calls the API cross-origin with a
# Bearer token; Capacitor's WebView reports itself as https://localhost.
app.add_middleware(
    CORSMiddleware,
    allow_origins=["https://localhost", "http://localhost"],
    allow_methods=["*"],
    allow_headers=["content-type", "authorization"],
)
app.include_router(social_router)


def start_session(response: Response, uid: int) -> str:
    token = sign({"uid": uid, "exp": int(time.time()) + SESSION_TTL})
    response.set_cookie(
        "hb_session", token,
        httponly=True, samesite="lax", max_age=SESSION_TTL,
    )
    return token


class ResetIn(BaseModel):
    token: str
    password: str

    @field_validator("password")
    @classmethod
    def _pw(cls, value: str) -> str:
        return pw_length(value)


class ProfileIn(BaseModel):
    display_name: str | None = None
    bio: str | None = None


class SettingsIn(BaseModel):
    settings: dict


@app.on_event("startup")
def _startup() -> None:
    init_db()


@app.get("/healthz")
def health():
    return {"ok": True}


@app.post("/register", status_code=201)
def register(user: RegisterIn, response: Response):
    with db() as c:
        if c.execute("SELECT 1 FROM users WHERE email = ?", (user.email,)).fetchone():
            raise HTTPException(409, "Email already registered")
        if c.execute("SELECT 1 FROM users WHERE username = ?", (user.username,)).fetchone():
            raise HTTPException(409, "Username already taken")
        cur = c.execute(
            "INSERT INTO users (email, username, display_name, gender, age, pw_hash, created_at)"
            " VALUES (?, ?, ?, ?, ?, ?, ?)",
            (user.email, user.username, user.display_name, user.gender, user.age,
             hash_password(user.password), _now()),
        )
        uid = int(cur.lastrowid)
    session = start_session(response, uid)
    return {"id": uid, "email": user.email, "username": user.username, "session": session}


@app.post("/login")
def login(user: LoginIn, response: Response):
    with db() as c:
        row = c.execute("SELECT * FROM users WHERE email = ?", (user.email,)).fetchone()
    if not row or not verify_password(user.password, row["pw_hash"]):
        raise HTTPException(401, "Invalid email or password")
    session = start_session(response, row["id"])
    return {"id": row["id"], "username": row["username"], "session": session}


@app.post("/logout")
def logout(response: Response):
    response.delete_cookie("hb_session")
    return {"ok": True}


@app.get("/me")
def me(user=Depends(current_user)):
    return {
        "id": user["id"],
        "email": user["email"],
        "username": user["username"],
        "display_name": user["display_name"],
        "gender": user["gender"],
        "age": user["age"],
        "bio": user["bio"],
        "settings": json.loads(user["settings"]),
        "created_at": user["created_at"],
    }


@app.post("/password/forgot")
def forgot(body: dict):
    email = body.get("email", "")
    with db() as c:
        row = c.execute("SELECT id FROM users WHERE email = ?", (email,)).fetchone()
        token = secrets.token_urlsafe(24)
        if row:
            c.execute(
                "INSERT INTO reset_tokens (token, user_id, expires_at) VALUES (?, ?, ?)",
                (token, row["id"], _now() + RESET_TTL),
            )
    # A production deploy emails this link; in dev the token is returned directly.
    return {"ok": True, "reset_token": token if row else None}


@app.post("/password/reset")
def reset(body: ResetIn):
    with db() as c:
        row = c.execute(
            "SELECT user_id, expires_at FROM reset_tokens WHERE token = ?", (body.token,)
        ).fetchone()
        if not row or row["expires_at"] < _now():
            raise HTTPException(400, "Invalid or expired token")
        c.execute("UPDATE users SET pw_hash = ? WHERE id = ?", (hash_password(body.password), row["user_id"]))
        c.execute("DELETE FROM reset_tokens WHERE token = ?", (body.token,))
    return {"ok": True}


@app.get("/settings")
def get_settings(user=Depends(current_user)):
    return json.loads(user["settings"])


@app.put("/settings")
def put_settings(body: SettingsIn, user=Depends(current_user)):
    with db() as c:
        c.execute("UPDATE users SET settings = ? WHERE id = ?", (json.dumps(body.settings), user["id"]))
    return body.settings


@app.put("/profile")
def put_profile(body: ProfileIn, user=Depends(current_user)):
    name = body.display_name if body.display_name is not None else user["display_name"]
    bio = body.bio if body.bio is not None else user["bio"]
    with db() as c:
        c.execute("UPDATE users SET display_name = ?, bio = ? WHERE id = ?", (name, bio, user["id"]))
    return {"display_name": name, "bio": bio}


@app.delete("/account")
def delete_account(response: Response, user=Depends(current_user)):
    """Remove the user and everything attached to them (Play policy: in-app
    account deletion must erase the data behind the account)."""
    uid = user["id"]
    with db() as c:
        convs = [r["id"] for r in c.execute(
            "SELECT id FROM conversations WHERE user_a = ? OR user_b = ?", (uid, uid))]
        c.execute("DELETE FROM messages WHERE sender_id = ?", (uid,))
        for cid in convs:
            c.execute("DELETE FROM messages WHERE conversation_id = ?", (cid,))
        c.execute("DELETE FROM conversations WHERE user_a = ? OR user_b = ?", (uid, uid))
        c.execute("DELETE FROM likes WHERE user_id = ? OR target_id = ?", (uid, uid))
        c.execute("DELETE FROM reset_tokens WHERE user_id = ?", (uid,))
        c.execute("DELETE FROM users WHERE id = ?", (uid,))
    response.delete_cookie("hb_session")
    return {"ok": True}


app.mount("/", StaticFiles(directory=os.path.join(os.path.dirname(__file__), "..", "static"), html=True), name="static")


def _now() -> int:
    return int(time.time())
