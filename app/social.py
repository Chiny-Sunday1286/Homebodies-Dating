"""Homebodies matching: deck, likes, matches, conversations.

Bumble-style rule: in a match that includes a woman, only she can send
the first message (either woman may start when both are women). Once
the first message is in, both can talk. First moves expire after 24
hours, Homebodies keeps the match visible with an expired flag.
"""
import json
import time
from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel

from .core import db
from .core import current_user

FIRST_MOVE_TTL = 24 * 3600
DECK_LIMIT = 20
BODY_MAX = len("x" * 2000)

router = APIRouter()


def _now() -> int:
    return int(time.time())


def _settings(row) -> dict:
    s = json.loads(row["settings"] or "{}")
    s.setdefault("age_min", 18)
    s.setdefault("age_max", 99)
    s.setdefault("radius_km", 50)
    s.setdefault("show_gender", "everyone")
    return s


def _fake_distance(me_id: int, other_id: int) -> int:
    return (me_id * 7919 + other_id * 104729) % 48 + 1


class LikeIn(BaseModel):
    target_id: int
    value: int = 1


class MessageIn(BaseModel):
    body: str


def _card(row, me_id):
    return {
        "id": row["id"], "username": row["username"],
        "display_name": row["display_name"], "age": row["age"],
        "gender": row["gender"], "bio": row["bio"],
        "distance_km": _fake_distance(me_id, row["id"]),
    }


def _genders(c, ids):
    q = ",".join("?" * len(ids))
    rows = c.execute(f"SELECT id, gender FROM users WHERE id IN ({q})", ids).fetchall()
    return {r["id"]: r["gender"] for r in rows}


def _can_message(c, conv, me_id) -> bool:
    if conv["first_message_sent"]:
        return True
    g = _genders(c, [conv["user_a"], conv["user_b"]])
    women = [uid for uid in (conv["user_a"], conv["user_b"]) if g.get(uid) == "woman"]
    return (not women) or (me_id in women)


def _get_conv(c, cid, me_id):
    conv = c.execute("SELECT * FROM conversations WHERE id = ?", (cid,)).fetchone()
    if not conv or me_id not in (conv["user_a"], conv["user_b"]):
        raise HTTPException(404, "No such match")
    return conv


def _peer_id(conv, me_id) -> int:
    return conv["user_b"] if conv["user_a"] == me_id else conv["user_a"]


@router.get("/deck")
def deck(user=Depends(current_user)):
    me = _settings(user)
    with db() as c:
        rows = c.execute(
            "SELECT * FROM users WHERE id != ?"
            " AND id NOT IN (SELECT target_id FROM likes WHERE user_id = ?)"
            " ORDER BY created_at DESC LIMIT 60",
            (user["id"], user["id"]),
        ).fetchall()
    cards = []
    for r in rows:
        if not (me["age_min"] <= r["age"] <= me["age_max"]):
            continue
        if me["show_gender"] == "women" and r["gender"] != "woman":
            continue
        if me["show_gender"] == "men" and r["gender"] != "man":
            continue
        if _fake_distance(user["id"], r["id"]) > me["radius_km"]:
            continue
        cards.append(_card(r, user["id"]))
        if len(cards) >= DECK_LIMIT:
            break
    return {"cards": cards}


@router.post("/like")
def like(body: LikeIn, user=Depends(current_user)):
    if body.target_id == user["id"]:
        raise HTTPException(400, "That is you")
    value = 1 if body.value == 1 else 0
    with db() as c:
        if not c.execute("SELECT 1 FROM users WHERE id = ?", (body.target_id,)).fetchone():
            raise HTTPException(404, "No such user")
        c.execute(
            "INSERT INTO likes (user_id, target_id, value, created_at) VALUES (?, ?, ?, ?)"
            " ON CONFLICT(user_id, target_id) DO UPDATE SET value = excluded.value",
            (user["id"], body.target_id, value, _now()),
        )
        matched = False
        conv_id = None
        if value == 1:
            mutual = c.execute(
                "SELECT 1 FROM likes WHERE user_id = ? AND target_id = ? AND value = 1",
                (body.target_id, user["id"]),
            ).fetchone()
            if mutual:
                a, b = sorted([user["id"], body.target_id])
                before = c.execute("SELECT COUNT(*) n FROM conversations").fetchone()["n"]
                c.execute(
                    "INSERT OR IGNORE INTO conversations (user_a, user_b, created_at) VALUES (?, ?, ?)",
                    (a, b, _now()),
                )
                conv = c.execute(
                    "SELECT * FROM conversations WHERE user_a = ? AND user_b = ?", (a, b)
                ).fetchone()
                conv_id = conv["id"]
                matched = True
    msg = "It is a match. She has 24 hours to make the first move." if matched else None
    return {"liked": bool(value), "passed": not value, "matched": matched,
            "conversation_id": conv_id, "message": msg}


@router.post("/rematch")
def rematch(body: LikeIn, user=Depends(current_user)):
    with db() as c:
        c.execute("DELETE FROM likes WHERE user_id = ? AND target_id = ?",
                  (user["id"], body.target_id))
    return {"ok": True}


@router.get("/matches")
def matches(user=Depends(current_user)):
    out = []
    with db() as c:
        convs = c.execute(
            "SELECT * FROM conversations WHERE user_a = ? OR user_b = ?"
            " ORDER BY created_at DESC",
            (user["id"], user["id"]),
        ).fetchall()
        for conv in convs:
            peer = c.execute("SELECT * FROM users WHERE id = ?",
                             (_peer_id(conv, user["id"]),)).fetchone()
            if not peer:
                continue
            last = c.execute(
                "SELECT * FROM messages WHERE conversation_id = ? ORDER BY id DESC LIMIT 1",
                (conv["id"],),
            ).fetchone()
            deadline = conv["created_at"] + FIRST_MOVE_TTL
            expired = (not conv["first_message_sent"]) and _now() > deadline
            out.append({
                "conversation_id": conv["id"],
                "user": _card(peer, user["id"]),
                "last_message": {"body": last["body"], "mine": last["sender_id"] == user["id"],
                                 "created_at": last["created_at"]} if last else None,
                "can_message": _can_message(c, conv, user["id"]),
                "expired": expired,
                "hours_left": None if conv["first_message_sent"] or expired
                              else max(0, int((deadline - _now() + 3599) // 3600)),
            })
    return {"matches": out}


@router.get("/matches/{cid}/messages")
def get_messages(cid: int, user=Depends(current_user)):
    with db() as c:
        conv = _get_conv(c, cid, user["id"])
        rows = c.execute(
            "SELECT * FROM messages WHERE conversation_id = ? ORDER BY id", (cid,)
        ).fetchall()
        peer = c.execute("SELECT * FROM users WHERE id = ?",
                         (_peer_id(conv, user["id"]),)).fetchone()
        return {
            "peer": _card(peer, user["id"]),
            "can_message": _can_message(c, conv, user["id"]),
            "messages": [
                {"id": m["id"], "mine": m["sender_id"] == user["id"],
                 "body": m["body"], "created_at": m["created_at"]}
                for m in rows
            ],
        }


@router.post("/matches/{cid}/messages", status_code=201)
def post_message(cid: int, body: MessageIn, user=Depends(current_user)):
    text = body.body.strip()
    if not text:
        raise HTTPException(400, "Say something first")
    if len(text) > BODY_MAX:
        raise HTTPException(400, "Message too long")
    with db() as c:
        conv = _get_conv(c, cid, user["id"])
        if not _can_message(c, conv, user["id"]):
            raise HTTPException(403, "In Homebodies, she makes the first move")
        cur = c.execute(
            "INSERT INTO messages (conversation_id, sender_id, body, created_at) VALUES (?, ?, ?, ?)",
            (cid, user["id"], text, _now()),
        )
        if not conv["first_message_sent"]:
            c.execute("UPDATE conversations SET first_message_sent = 1 WHERE id = ?", (cid,))
        return {"id": cur.lastrowid, "ok": True}
