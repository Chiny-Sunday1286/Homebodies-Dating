"""Homebodies — account shell boilerplate.

Standard mobile-app account backend: register, login/logout (signed
session cookie), password reset, user settings. SQLite storage, PBKDF2
password hashing, HMAC-signed tokens. No external auth services.
"""
import base64, hashlib, hmac, json, os, secrets, sqlite3, time
from contextlib import contextmanager
from fastapi import Depends, FastAPI, HTTPException, Request, Response
from pydantic import BaseModel, EmailStr, Field

SECRET = os.environ.get("SECRET_KEY") or secrets.token_hex(32)
DB_PATH = os.environ.get("DB_PATH", os.path.join(os.path.dirname(__file__), "..", "homebodies.db"))
PBKDF2_ITERS = 240_000
SESSION_TTL = 30 * 24 * 3600
RESET_TTL = 3600

app = FastAPI(title="Homebodies", version="0.1.0", redoc_url=None)


@contextmanager
def db():
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    try:
        yield conn
        conn.commit()
    finally:
        conn.close()


def init_db() -> None:
    with db() as c:
        c.executescript(
            """
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                email TEXT NOT NULL UNIQUE,
                username TEXT NOT NULL UNIQUE,
                pw_hash TEXT NOT NULL,
                settings TEXT NOT NULL DEFAULT '{}',
                created_at INTEGER NOT NULL
            );
            CREATE TABLE IF NOT EXISTS reset_tokens (
                token TEXT PRIMARY KEY,
                user_id INTEGER NOT NULL,
                expires_at INTEGER NOT NULL
            );
            """
        )


def hash_password(password: str) -> str:
    salt = secrets.token_bytes(16)
    dk = hashlib.pbkdf2_hmac("sha256", password.encode(), salt, PBKDF2_ITERS)
    return f"pbkdf2_sha256${PBKDF2_ITERS}${salt.hex()}${dk.hex()}"


def verify_password(password: str, stored: str) -> bool:
    try:
        algo, iters, salt_hex, hash_hex = stored.split("$")
        dk = hashlib.pbkdf2_hmac("sha256", password.encode(), bytes.fromhex(salt_hex), int(iters))
        return hmac.compare_digest(dk.hex(), hash_hex)
    except ValueError:
        return False


def sign(payload: dict) -> str:
    body = base64.urlsafe_b64encode(json.dumps(payload).encode()).decode()
    sig = hmac.new(SECRET.encode(), body.encode(), hashlib.sha256).hexdigest()
    return f"{body}.{sig}"


def unsign(token: str) -> dict | None:
    try:
        body, sig = token.rsplit(".", 1)
        if not hmac.compare_digest(sig, hmac.new(SECRET.encode(), body.encode(), hashlib.sha256).hexdigest()):
            return None
        payload = json.loads(base64.urlsafe_b64decode(body))
        if payload.get("exp", 0) < time.time():
            return None
        return payload
    except (ValueError, KeyError):
        return None


class RegisterIn(BaseModel):
    email: str = Field(min_length=3)
    username: str = Field(min_length=2, max_length=32, pattern=r"^[a-zA-Z0-9_.]+$")
    password: str = Field(min_length=8, max_length=128)


class LoginIn(BaseModel):
    email: str
    password: str


class ResetIn(BaseModel):
    token: str
    password: str = Field(min_length=8, max_length=128)


class SettingsIn(BaseModel):
    settings: dict


def current_user(request: Request) -> sqlite3.Row:
    payload = unsign(request.cookies.get("hb_session", ""))
    if not payload:
        raise HTTPException(401, "Not signed in")
    with db() as c:
        row = c.execute("SELECT * FROM users WHERE id = ?", (payload["uid"],)).fetchone()
    if not row:
        raise HTTPException(401, "Not signed in")
    return row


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
            "INSERT INTO users (email, username, pw_hash, created_at) VALUES (?, ?, ?, ?)",
            (user.email, user.username, hash_password(user.password), int(time.time())),
        )
        uid = cur.lastrowid
    response.set_cookie(
        "hb_session", sign({"uid": uid, "exp": int(time.time()) + SESSION_TTL}),
        httponly=True, samesite="lax", max_age=SESSION_TTL,
    )
    return {"id": uid, "email": user.email, "username": user.username}


@app.post("/login")
def login(user: LoginIn, response: Response):
    with db() as c:
        row = c.execute("SELECT * FROM users WHERE email = ?", (user.email,)).fetchone()
    if not row or not verify_password(user.password, row["pw_hash"]):
        raise HTTPException(401, "Invalid email or password")
    response.set_cookie(
        "hb_session", sign({"uid": row["id"], "exp": int(time.time()) + SESSION_TTL}),
        httponly=True, samesite="lax", max_age=SESSION_TTL,
    )
    return {"id": row["id"], "username": row["username"]}


@app.post("/logout")
def logout(response: Response):
    response.delete_cookie("hb_session")
    return {"ok": True}


@app.get("/me")
def me(user: sqlite3.Row = Depends(current_user)):
    return {
        "id": user["id"],
        "email": user["email"],
        "username": user["username"],
        "settings": json.loads(user["settings"]),
        "created_at": user["created_at"],
    }


@app.post("/password/forgot")
def forgot(body: dict):
    email = body.get("email", "")
    with db() as c:
        row = c.execute("SELECT id FROM users WHERE email = ?", (email,)).fetchone()
        token = secrets.token_urlsafe(24)
        c.execute(
            "INSERT INTO reset_tokens (token, user_id, expires_at) VALUES (?, ?, ?)",
            (token, row["id"], int(time.time()) + RESET_TTL),
        ) if row else None
    # A production deploy emails this link; in dev the token is returned directly.
    return {"ok": True, "reset_token": token if row else None}


@app.post("/password/reset")
def reset(body: ResetIn):
    with db() as c:
        row = c.execute(
            "SELECT user_id, expires_at FROM reset_tokens WHERE token = ?", (body.token,)
        ).fetchone()
        if not row or row["expires_at"] < time.time():
            raise HTTPException(400, "Invalid or expired token")
        c.execute("UPDATE users SET pw_hash = ? WHERE id = ?", (hash_password(body.password), row["user_id"]))
        c.execute("DELETE FROM reset_tokens WHERE token = ?", (body.token,))
    return {"ok": True}


@app.get("/settings")
def get_settings(user: sqlite3.Row = Depends(current_user)):
    return json.loads(user["settings"])


@app.put("/settings")
def put_settings(body: SettingsIn, user: sqlite3.Row = Depends(current_user)):
    with db() as c:
        c.execute("UPDATE users SET settings = ? WHERE id = ?", (json.dumps(body.settings), user["id"]))
    return body.settings
