import asyncio
import json
import os
import socket
import sqlite3
import time
from typing import Dict, List, Optional
from fastapi import FastAPI, WebSocket, WebSocketDisconnect, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel

PORT = int(os.environ.get("SCHIZO_PORT", "8765"))
DB_PATH = os.environ.get("SCHIZO_DB", "schizogram_server.db")
SERVER_NAME = os.environ.get("SCHIZO_NAME", "SchizoGram Iran Relay")

app = FastAPI(title="SchizoGram Relay v2.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

def get_db():
    conn = sqlite3.connect(DB_PATH, check_same_thread=False)
    conn.row_factory = sqlite3.Row
    return conn

DB = get_db()
DB.executescript('''
CREATE TABLE IF NOT EXISTS users (
    user_id TEXT PRIMARY KEY,
    display_name TEXT NOT NULL,
    username TEXT NOT NULL,
    bio TEXT DEFAULT '',
    avatar_b64 TEXT DEFAULT '',
    status_emoji_id TEXT DEFAULT '',
    last_seen INTEGER DEFAULT 0
);
CREATE TABLE IF NOT EXISTS messages (
    id TEXT PRIMARY KEY,
    chat_id TEXT NOT NULL,
    chat_title TEXT DEFAULT '',
    chat_kind TEXT DEFAULT 'PRIVATE',
    sender_id TEXT NOT NULL,
    sender_name TEXT NOT NULL,
    sender_emoji_id TEXT DEFAULT '',
    target_user_id TEXT DEFAULT '',
    msg_type TEXT DEFAULT 'TEXT',
    text TEXT DEFAULT '',
    media_b64 TEXT DEFAULT '',
    voice_sec INTEGER DEFAULT 0,
    reply_to_id TEXT DEFAULT '',
    reply_to_sender TEXT DEFAULT '',
    reply_to_snippet TEXT DEFAULT '',
    timestamp INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS stories (
    id TEXT PRIMARY KEY,
    author_id TEXT NOT NULL,
    author_name TEXT NOT NULL,
    author_emoji_id TEXT DEFAULT '',
    author_color INTEGER DEFAULT 0,
    image_b64 TEXT DEFAULT '',
    bg_gradient INTEGER DEFAULT 0,
    caption TEXT DEFAULT '',
    sticker_emoji_id TEXT DEFAULT '',
    timestamp INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS groups_tbl (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    kind TEXT NOT NULL,
    creator_id TEXT NOT NULL,
    members_json TEXT NOT NULL,
    created_at INTEGER NOT NULL
);
''')
DB.commit()

active_ws: Dict[str, WebSocket] = {}

class AuthPayload(BaseModel):
    user_id: str
    display_name: str
    username: str
    bio: str = ""
    avatar_b64: str = ""
    status_emoji_id: str = ""

class GroupPayload(BaseModel):
    id: str
    title: str
    kind: str = "GROUP"
    creator_id: str
    members: List[str] = []

@app.get("/health")
async def health():
    cur = DB.execute("SELECT COUNT(*) as c FROM users")
    total_users = cur.fetchone()["c"]
    return {
        "ok": True,
        "app": "SchizoGram",
        "version": "2.0.0",
        "name": SERVER_NAME,
        "online_users": len(active_ws),
        "total_users": total_users,
        "timestamp": int(time.time() * 1000),
    }

@app.post("/api/auth")
async def auth(p: AuthPayload):
    now = int(time.time() * 1000)
    DB.execute('''
        INSERT INTO users (user_id, display_name, username, bio, avatar_b64, status_emoji_id, last_seen)
        VALUES (?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(user_id) DO UPDATE SET
            display_name=excluded.display_name,
            username=excluded.username,
            bio=excluded.bio,
            avatar_b64=excluded.avatar_b64,
            status_emoji_id=excluded.status_emoji_id,
            last_seen=excluded.last_seen
    ''', (p.user_id, p.display_name, p.username, p.bio, p.avatar_b64, p.status_emoji_id, now))
    DB.commit()
    await broadcast_presence()
    return {"ok": True, "user_id": p.user_id}

@app.get("/api/users")
async def list_users():
    rows = DB.execute("SELECT * FROM users ORDER BY last_seen DESC LIMIT 200").fetchall()
    return {
        "users": [
            {
                "user_id": r["user_id"],
                "display_name": r["display_name"],
                "username": r["username"],
                "bio": r["bio"],
                "avatar_b64": r["avatar_b64"],
                "status_emoji_id": r["status_emoji_id"],
                "online": r["user_id"] in active_ws,
                "last_seen": r["last_seen"],
            }
            for r in rows
        ]
    }

@app.get("/api/stories")
async def list_stories():
    cutoff = int(time.time() * 1000) - 24 * 3600 * 1000
    rows = DB.execute("SELECT * FROM stories WHERE timestamp > ? ORDER BY timestamp DESC LIMIT 100", (cutoff,)).fetchall()
    return {"stories": [dict(r) for r in rows]}

@app.get("/api/messages")
async def list_messages(since: int = 0):
    rows = DB.execute("SELECT * FROM messages WHERE timestamp > ? ORDER BY timestamp ASC LIMIT 500", (since,)).fetchall()
    return {"messages": [dict(r) for r in rows]}

@app.post("/api/groups")
async def create_group(g: GroupPayload):
    now = int(time.time() * 1000)
    DB.execute(
        "INSERT OR REPLACE INTO groups_tbl (id, title, kind, creator_id, members_json, created_at) VALUES (?, ?, ?, ?, ?, ?)",
        (g.id, g.title, g.kind, g.creator_id, json.dumps(g.members), now),
    )
    DB.commit()
    await broadcast_all({"event": "group_created", "group": g.model_dump()})
    return {"ok": True}

async def broadcast_all(payload: dict, exclude: Optional[str] = None):
    raw = json.dumps(payload, ensure_ascii=False)
    dead = []
    for uid, ws in list(active_ws.items()):
        if exclude and uid == exclude:
            continue
        try:
            await ws.send_text(raw)
        except Exception:
            dead.append(uid)
    for uid in dead:
        active_ws.pop(uid, None)

async def broadcast_presence():
    await broadcast_all({"event": "presence", "online_ids": list(active_ws.keys())})

@app.websocket("/ws/{user_id}")
async def ws_endpoint(ws: WebSocket, user_id: str):
    await ws.accept()
    active_ws[user_id] = ws
    DB.execute("UPDATE users SET last_seen = ? WHERE user_id = ?", (int(time.time() * 1000), user_id))
    DB.commit()
    await broadcast_presence()
    try:
        while True:
            txt = await ws.receive_text()
            data = json.loads(txt)
            ev = data.get("event", "")

            if ev == "ping":
                await ws.send_text(json.dumps({"event": "pong", "ts": int(time.time() * 1000)}))
            elif ev == "message":
                m = data.get("message", {})
                DB.execute('''
                    INSERT OR REPLACE INTO messages
                    (id, chat_id, chat_title, chat_kind, sender_id, sender_name, sender_emoji_id,
                     target_user_id, msg_type, text, media_b64, voice_sec, reply_to_id,
                     reply_to_sender, reply_to_snippet, timestamp)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ''', (
                    m.get("id", str(time.time_ns())),
                    m.get("chat_id", "global"),
                    m.get("chat_title", ""),
                    m.get("chat_kind", "PRIVATE"),
                    m.get("sender_id", user_id),
                    m.get("sender_name", "User"),
                    m.get("sender_emoji_id", ""),
                    m.get("target_user_id", ""),
                    m.get("msg_type", "TEXT"),
                    m.get("text", ""),
                    m.get("media_b64", ""),
                    int(m.get("voice_sec", 0)),
                    m.get("reply_to_id", ""),
                    m.get("reply_to_sender", ""),
                    m.get("reply_to_snippet", ""),
                    int(m.get("timestamp", int(time.time() * 1000))),
                ))
                DB.commit()
                await broadcast_all({"event": "message", "message": m}, exclude=user_id)
            elif ev == "story":
                s = data.get("story", {})
                DB.execute('''
                    INSERT OR REPLACE INTO stories
                    (id, author_id, author_name, author_emoji_id, author_color,
                     image_b64, bg_gradient, caption, sticker_emoji_id, timestamp)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ''', (
                    s.get("id", str(time.time_ns())),
                    s.get("author_id", user_id),
                    s.get("author_name", "User"),
                    s.get("author_emoji_id", ""),
                    int(s.get("author_color", 0)),
                    s.get("image_b64", ""),
                    int(s.get("bg_gradient", 0)),
                    s.get("caption", ""),
                    s.get("sticker_emoji_id", ""),
                    int(s.get("timestamp", int(time.time() * 1000))),
                ))
                DB.commit()
                await broadcast_all({"event": "story", "story": s}, exclude=user_id)
            elif ev in ("typing", "reaction", "delete_msg"):
                await broadcast_all(data, exclude=user_id)
    except WebSocketDisconnect:
        pass
    except Exception:
        pass
    finally:
        active_ws.pop(user_id, None)
        DB.execute("UPDATE users SET last_seen = ? WHERE user_id = ?", (int(time.time() * 1000), user_id))
        DB.commit()
        await broadcast_presence()

async def lan_beacon_task():
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
    while True:
        try:
            payload = json.dumps({"app": "SchizoGram", "name": SERVER_NAME, "port": PORT}).encode("utf-8")
            sock.sendto(payload, ("255.255.255.255", 8766))
        except Exception:
            pass
        await asyncio.sleep(3)

@app.on_event("startup")
async def on_startup():
    asyncio.create_task(lan_beacon_task())

if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=PORT)
