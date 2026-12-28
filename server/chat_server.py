#!/usr/bin/env python3
"""Сервер чата WibeX HUD. Запуск: python3 chat_server.py  (порт 8765, данные в chat_data.json)"""
import json, os, secrets, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

FILE = "chat_data.json"
lock = threading.Lock()
db = {"users": {}, "chats": {}, "messages": [], "n": 0}
if os.path.exists(FILE):
    with open(FILE, encoding="utf-8") as f:
        db = json.load(f)
last_send, registrations = {}, {}

def save():
    with open(FILE + ".tmp", "w", encoding="utf-8") as f:
        json.dump(db, f, ensure_ascii=False)
    os.replace(FILE + ".tmp", FILE)

def handle(path, q, ip):
    if path == "/register":
        recent = [t for t in registrations.get(ip, []) if time.time() - t < 3600]
        if len(recent) >= 5:
            return {"error": "Слишком много регистраций"}
        registrations[ip] = recent + [time.time()]
        uid = str(secrets.randbelow(90000000) + 10000000)
        while uid in db["users"]:
            uid = str(secrets.randbelow(90000000) + 10000000)
        token = secrets.token_hex(16)
        db["users"][uid] = {"nick": str(q.get("nick", "?"))[:16], "token": token}
        save()
        return {"id": uid, "token": token}

    me = str(q.get("id"))
    user = db["users"].get(me)
    if not user or not secrets.compare_digest(user["token"].encode(), str(q.get("token")).encode()):
        return {"error": "Неверный аккаунт"}
    chat = db["chats"].get(str(q.get("chat")))
    mine = chat is not None and me in chat["members"]
    target = str(q.get("target"))

    if path == "/sync":
        chats = {k: c for k, c in db["chats"].items() if me in c["members"]}
        since = int(q.get("since", 0))
        return {
            "chats": [{"chat": k, "members": [db["users"][m]["nick"] for m in c["members"]]} for k, c in chats.items()],
            "messages": [m for m in db["messages"] if m["n"] > since and m["chat"] in chats][-200:],
        }
    if path == "/open":  # личный чат по ID
        if target == me or target not in db["users"]:
            return {"error": "Игрок с таким ID не найден"}
        for k, c in db["chats"].items():
            if sorted(c["members"]) == sorted([me, target]):
                return {"chat": k}
        key = secrets.token_hex(6)
        db["chats"][key] = {"members": [me, target]}
        save()
        return {"chat": key}
    if not mine:
        return {"error": "Сначала выбери чат"}
    if path == "/invite":
        if target not in db["users"]:
            return {"error": "Игрок с таким ID не найден"}
        if target in chat["members"] or len(chat["members"]) >= 10:
            return {"error": "Уже в чате или чат полон"}
        # новый групповой чат, чтобы новичок не увидел личную переписку
        key = secrets.token_hex(6)
        db["chats"][key] = {"members": chat["members"] + [target]}
        save()
        return {"chat": key}
    if path == "/leave":
        chat["members"].remove(me)
        save()
        return {}
    if path == "/send":
        text = str(q.get("text", "")).strip()[:200]
        if not text or time.time() - last_send.get(me, 0) < 0.7:
            return {"error": "Не так быстро"}
        last_send[me] = time.time()
        db["n"] += 1
        db["messages"] = (db["messages"] + [{"n": db["n"], "chat": str(q["chat"]), "from": user["nick"], "text": text}])[-3000:]
        save()
        return {}
    return {"error": "Неизвестный запрос"}

class Handler(BaseHTTPRequestHandler):
    timeout = 10
    def do_POST(self):
        try:
            size = int(self.headers.get("Content-Length", 0))
            if not 0 <= size <= 4096:
                raise ValueError
            q = json.loads(self.rfile.read(size))
            with lock:
                answer = handle(self.path, q, self.client_address[0])
        except Exception:
            answer = {"error": "Плохой запрос"}
        body = json.dumps(answer, ensure_ascii=False).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass

if __name__ == "__main__":
    print("Чат-сервер слушает порт 8765")
    ThreadingHTTPServer(("0.0.0.0", 8765), Handler).serve_forever()
