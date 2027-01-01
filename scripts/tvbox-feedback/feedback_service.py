"""TVBox feedback: separate public and loopback-only admin WSGI apps."""

import argparse
import base64
from contextlib import contextmanager
import hashlib
import hmac
from html import escape
from http import HTTPStatus
import ipaddress
import json
import math
import os
import re
import secrets
import sqlite3
import struct
import time
from urllib.parse import parse_qs, urlencode
from wsgiref.simple_server import WSGIRequestHandler, make_server
import zlib

TYPES = {
    "vod": "影视播放", "tv": "电视直播", "live": "平台直播",
    "app": "应用与操作", "idea": "功能建议", "other": "其他",
}
STATUSES = {
    "new": "待处理", "working": "处理中", "fixed": "已修复",
    "closed": "已关闭", "spam": "无效／垃圾",
}
MODES = {"tv": "电视模式", "mobile": "手机模式"}
ERRORS = {
    "invalid": "请检查填写内容。", "captcha": "验证码错误或已过期，请使用新的验证码。",
    "rate": "操作太频繁，请稍后再试。", "unavailable": "服务暂不可用，请稍后重试。",
}
VERSION = re.compile(r"[0-9A-Za-z][0-9A-Za-z.+_-]{0,31}")
TICKET = re.compile(r"FB-[0-9A-F]{16}")
TOKEN = re.compile(r"[A-Za-z0-9_-]{24}")
MAX_BODY = 16_384
CAPTCHA_TTL = 300
RATE_WINDOW = 600
SUCCESS_COOLDOWN = 60
SUCCESS_WINDOW = 600
SUCCESS_LIMIT = 3


class Problem(Exception):
    def __init__(self, status, code, retry_after=None):
        self.status, self.code = status, code
        self.retry_after = retry_after

    @property
    def headers(self):
        return (("Retry-After", str(self.retry_after)),) if self.retry_after is not None else ()


def clean(data, key, limit, required=False):
    value = data.get(key, "")
    if not isinstance(value, str):
        raise Problem(400, "invalid")
    value = value.strip()
    if len(value) > limit or (required and not value) or any(
        (ord(c) < 32 and c not in "\n\r\t") or 0xD800 <= ord(c) <= 0xDFFF for c in value
    ):
        raise Problem(400, "invalid")
    return value


def metadata(values):
    version, mode = values.get("version", ""), values.get("mode", "")
    return (
        version if isinstance(version, str) and VERSION.fullmatch(version) else "",
        mode if isinstance(mode, str) and mode in MODES else "",
    )


class Store:
    def __init__(self, path, rate_key=None, now=time.time):
        self.path, self.now = path, now
        with self.connection() as db:
            db.execute("PRAGMA journal_mode=WAL")
            db.executescript("""
                CREATE TABLE IF NOT EXISTS feedback (
                    id TEXT PRIMARY KEY, created INTEGER NOT NULL, updated INTEGER NOT NULL,
                    type TEXT NOT NULL, body TEXT NOT NULL, contact TEXT NOT NULL,
                    version TEXT NOT NULL, mode TEXT NOT NULL, status TEXT NOT NULL,
                    fixed_version TEXT NOT NULL DEFAULT '', note TEXT NOT NULL DEFAULT ''
                );
                CREATE INDEX IF NOT EXISTS feedback_queue ON feedback(status, created DESC);
                CREATE TABLE IF NOT EXISTS feedback_events (
                    sequence INTEGER PRIMARY KEY, ticket TEXT NOT NULL, recorded INTEGER NOT NULL,
                    status TEXT NOT NULL, fixed_version TEXT NOT NULL
                );
                CREATE INDEX IF NOT EXISTS feedback_events_ticket ON feedback_events(ticket, sequence DESC);
                CREATE TABLE IF NOT EXISTS captcha (
                    id TEXT PRIMARY KEY, answer TEXT NOT NULL, expires INTEGER NOT NULL
                );
                CREATE TABLE IF NOT EXISTS rate (
                    key TEXT NOT NULL, bucket INTEGER NOT NULL, count INTEGER NOT NULL,
                    PRIMARY KEY(key, bucket)
                );
                CREATE TABLE IF NOT EXISTS rate_identity (
                    id INTEGER PRIMARY KEY CHECK (id = 1), secret BLOB NOT NULL
                );
                CREATE TABLE IF NOT EXISTS successful_submission (
                    ip_key TEXT NOT NULL, recorded REAL NOT NULL,
                    PRIMARY KEY(ip_key, recorded)
                );
                CREATE INDEX IF NOT EXISTS successful_submission_expiry ON successful_submission(recorded);
            """)
            if rate_key is None:
                db.execute("INSERT OR IGNORE INTO rate_identity VALUES (1, ?)", (secrets.token_bytes(32),))
                rate_key = db.execute("SELECT secret FROM rate_identity WHERE id=1").fetchone()["secret"]
            self.rate_key = rate_key

    @contextmanager
    def connection(self):
        db = sqlite3.connect(self.path, timeout=5)
        db.row_factory = sqlite3.Row
        try:
            with db:
                yield db
        finally:
            db.close()

    def throttle(self, ip, action, limit, global_limit):
        now = int(self.now())
        bucket = now // RATE_WINDOW
        key = hmac.digest(self.rate_key, f"{action}:{ip}".encode(), "sha256").hex()
        total = f"total:{action}"
        with self.connection() as db:
            db.execute("BEGIN IMMEDIATE")
            db.execute("DELETE FROM rate WHERE bucket < ?", (bucket,))
            db.execute("DELETE FROM successful_submission WHERE recorded <= ?", (now - SUCCESS_WINDOW,))
            for identity, maximum in ((key, limit), (total, global_limit)):
                row = db.execute("SELECT count FROM rate WHERE key = ? AND bucket = ?", (identity, bucket)).fetchone()
                if row and row["count"] >= maximum:
                    raise Problem(429, "rate", (bucket + 1) * RATE_WINDOW - now)
                db.execute("""INSERT INTO rate VALUES (?, ?, 1)
                    ON CONFLICT(key, bucket) DO UPDATE SET count=count+1""", (identity, bucket))

    def issue(self, ip):
        self.throttle(ip, "challenge", 40, 400)
        token, answer = secrets.token_urlsafe(18), "".join(secrets.choice("23456789") for _ in range(5))
        now = int(self.now())
        with self.connection() as db:
            db.execute("DELETE FROM captcha WHERE expires <= ?", (now,))
            db.execute("INSERT INTO captcha VALUES (?, ?, ?)", (token, answer, now + CAPTCHA_TTL))
        return token, base64.b64encode(captcha_png(answer)).decode("ascii")

    def submit(self, data, ip):
        self.throttle(ip, "submit", 12, 120)
        kind = clean(data, "type", 12, True)
        if kind not in TYPES:
            raise Problem(400, "invalid")
        body = clean(data, "body", 1500, True)
        contact = clean(data, "contact", 100)
        version, mode = metadata(data)
        token = clean(data, "token", 24)
        answer = clean(data, "answer", 12)
        if not TOKEN.fullmatch(token):
            raise Problem(400, "captcha")
        ip_key = hmac.digest(self.rate_key, f"success:{ip}".encode(), "sha256").hex()
        ticket = "FB-" + secrets.token_hex(8).upper()
        with self.connection() as db:
            db.execute("BEGIN IMMEDIATE")
            stamp = self.now()
            now = int(stamp)
            row = db.execute("SELECT answer, expires FROM captcha WHERE id = ?", (token,)).fetchone()
            valid = row and row["expires"] > now and re.fullmatch(r"[2-9]{5}", answer) and \
                secrets.compare_digest(answer, row["answer"])
            if valid:
                self.check_success_limit(db, ip_key, stamp)
            db.execute("DELETE FROM captcha WHERE id = ?", (token,))
            if valid:
                db.execute("""INSERT INTO feedback(id, created, updated, type, body, contact, version, mode, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'new')""", (ticket, now, now, kind, body, contact, version, mode))
                db.execute("INSERT INTO successful_submission VALUES (?, ?)", (ip_key, stamp))
        if not valid:
            raise Problem(400, "captcha")
        return ticket

    def check_success_limit(self, db, ip_key, now):
        recent = db.execute("""SELECT recorded FROM successful_submission
            WHERE ip_key=? AND recorded>? ORDER BY recorded DESC LIMIT ?""",
            (ip_key, now - SUCCESS_WINDOW, SUCCESS_LIMIT)).fetchall()
        if not recent:
            return
        next_at = recent[0]["recorded"] + SUCCESS_COOLDOWN
        if len(recent) == SUCCESS_LIMIT:
            next_at = max(next_at, recent[-1]["recorded"] + SUCCESS_WINDOW)
        if now < next_at:
            raise Problem(429, "rate", math.ceil(next_at - now))

    def queue(self, status, kind, version, page):
        where, args = [], []
        for clause, value in (("status = ?", status), ("type = ?", kind), ("version = ?", version)):
            if value and value != "*":
                where.append(clause)
                args.append(value)
        if status == "*":
            where.append("status != 'spam'")
        sql = "SELECT * FROM feedback" + (" WHERE " + " AND ".join(where) if where else "")
        with self.connection() as db:
            return db.execute(sql + " ORDER BY created DESC, id DESC LIMIT 41 OFFSET ?", (*args, page * 40)).fetchall()

    def get(self, ticket):
        with self.connection() as db:
            return db.execute("SELECT * FROM feedback WHERE id = ?", (ticket,)).fetchone()

    def update(self, ticket, status, fixed_version, note):
        if not TICKET.fullmatch(ticket) or status not in STATUSES or (
            fixed_version and (status != "fixed" or not VERSION.fullmatch(fixed_version))
        ):
            raise Problem(400, "invalid")
        with self.connection() as db:
            db.execute("BEGIN IMMEDIATE")
            current = db.execute("SELECT status, fixed_version FROM feedback WHERE id=?", (ticket,)).fetchone()
            if current is None:
                raise Problem(404, "invalid")
            now = int(self.now())
            db.execute("""UPDATE feedback SET status=?, fixed_version=?, note=?, updated=? WHERE id=?""",
                       (status, fixed_version, note, now, ticket))
            if (status, fixed_version) != (current["status"], current["fixed_version"]):
                db.execute("""INSERT INTO feedback_events(ticket, recorded, status, fixed_version)
                    VALUES (?, ?, ?, ?)""", (ticket, now, status, fixed_version))

    def events(self, ticket):
        with self.connection() as db:
            return db.execute("""SELECT * FROM feedback_events WHERE ticket=?
                ORDER BY sequence DESC LIMIT 20""", (ticket,)).fetchall()


DIGITS = (
    (), (), (14, 17, 1, 2, 4, 8, 31), (30, 1, 1, 14, 1, 1, 30),
    (2, 6, 10, 18, 31, 2, 2), (31, 16, 16, 30, 1, 1, 30),
    (14, 16, 16, 30, 17, 17, 14), (31, 1, 2, 4, 8, 8, 8),
    (14, 17, 17, 14, 17, 17, 14), (14, 17, 17, 15, 1, 1, 14),
)


def captcha_png(answer):
    width, height = 160, 44
    pixels = [bytearray([240] * width) for _ in range(height)]
    for _ in range(270):
        pixels[secrets.randbelow(height)][secrets.randbelow(width)] = 165 + secrets.randbelow(55)
    for i, digit in enumerate(answer):
        y0 = 4 + secrets.randbelow(8)
        x0 = 7 + i * 31 + secrets.randbelow(5)
        for y, mask in enumerate(DIGITS[int(digit)]):
            for x in range(5):
                if mask & (16 >> x):
                    for dy in range(4):
                        yy, xx = y0 + y * 4 + dy, x0 + x * 4
                        pixels[yy][xx:xx + 4] = b"\x23" * 4

    def chunk(kind, payload):
        return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload))

    raw = b"".join(b"\x00" + row for row in pixels)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 0, 0, 0, 0)) + \
        chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b"")


def parse_form(raw):
    return {k: v[0] for k, v in parse_qs(raw, max_num_fields=20, keep_blank_values=True, errors="strict").items()}


def request_data(env, expected):
    if env.get("CONTENT_TYPE", "").split(";", 1)[0] != expected:
        raise Problem(415, "invalid")
    try:
        size = int(env.get("CONTENT_LENGTH") or 0)
        if not 0 < size <= MAX_BODY:
            raise Problem(413, "invalid")
        raw = env["wsgi.input"].read(size).decode("utf-8", errors="strict")
        data = json.loads(raw) if expected == "application/json" else parse_form(raw)
        if not isinstance(data, dict):
            raise ValueError()
        return data
    except (ValueError, RecursionError):
        raise Problem(400, "invalid") from None


def respond(start, status, payload, media="text/html; charset=utf-8", extra=()):
    body = payload.encode("utf-8")
    start(f"{status} {HTTPStatus(status).phrase}", [
        ("Content-Type", media), ("Content-Length", str(len(body))), ("Cache-Control", "no-store"),
        ("X-Content-Type-Options", "nosniff"), ("Referrer-Policy", "no-referrer"),
        ("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; img-src data:; "
         "form-action 'self'; base-uri 'none'; frame-ancestors 'none'"),
        *extra,
    ])
    return [body]


def json_response(start, status, *, extra=(), **payload):
    return respond(start, status, json.dumps(payload, ensure_ascii=False), "application/json; charset=utf-8", extra=extra)


STYLE = """
*{box-sizing:border-box}body{margin:0;background:#121212;color:#f2f2f2;font:16px system-ui,sans-serif}
main{max-width:580px;margin:auto;padding:22px}h1{margin:12px 0 24px}label{display:block;margin:14px 0 7px}
input,textarea,select,button{font:inherit;min-width:0;padding:11px;border-radius:8px;border:1px solid #666;
background:#1e1e1e;color:inherit}input,textarea,select{width:100%}textarea{min-height:100px;resize:vertical}
button{cursor:pointer}a{color:#57e68b}strong{color:#57e68b}.primary{background:#1ed760;color:#101410;border:0;font-weight:700}
.row{display:flex;align-items:center;gap:8px;flex-wrap:wrap}.row input{flex:1;min-width:110px}.row img{width:124px;border-radius:5px}
.muted{color:#bfbfbf}.notice{color:#ffd492}pre{white-space:pre-wrap;overflow-wrap:anywhere;font:inherit}
.playback-notice{background:#28251b;border:1px solid #78643b;border-radius:12px;padding:14px;color:#f3e7d5}
.playback-notice h2{margin:0 0 8px;font-size:1.12rem;color:#ffda98}.playback-notice p{margin:8px 0 0}
.shortcuts{margin-top:18px;padding:12px;border:1px solid #404440;border-radius:8px}.shortcuts summary{cursor:pointer}
.admin{max-width:1120px}.split{display:grid;grid-template-columns:minmax(220px,1fr) minmax(270px,1.5fr);gap:18px}
aside,article{background:#1b1b1b;border-radius:10px;padding:16px;min-width:0}ul{padding-left:18px}li{margin:8px 0;overflow-wrap:anywhere}
.filters{display:grid;grid-template-columns:repeat(3,1fr) auto;gap:8px;margin-bottom:16px;align-items:end}
@media(max-width:680px){.split{grid-template-columns:1fr}.filters{grid-template-columns:1fr 1fr}}
"""


def page(title, body, admin=False):
    css = " class='admin'" if admin else ""
    return ("<!doctype html><html lang='zh-CN'><meta charset='utf-8'>"
            "<meta name='viewport' content='width=device-width, initial-scale=1'>"
            f"<title>{escape(title)}</title><style>{STYLE}</style><main{css}>"
            f"<strong>TVBox</strong><h1>{escape(title)}</h1>{body}</main></html>")


def formatted_time(seconds):
    return time.strftime("%Y-%m-%d %H:%M UTC", time.gmtime(seconds))


def options(values, selected):
    return "".join(
        f"<option value='{escape(key)}'{' selected' if key == selected else ''}>{escape(text)}</option>"
        for key, text in values.items()
    )


def field(data, key, maxlen):
    value = data.get(key, "")
    return escape(value[:maxlen] if isinstance(value, str) else "", quote=True)


def form(data, token, png, message=""):
    version, mode = metadata(data)
    server_meta = "、".join(filter(None, (version, MODES.get(mode, ""))))
    notice = f"<p class='notice' role='alert'>{escape(message)}</p>" if message else ""
    challenge = f"<img src='data:image/png;base64,{png}' alt='图形验证码'>" if png else ""
    return page("问题反馈", f"""
        <section class='playback-notice' aria-labelledby='playback-heading'>
        <h2 id='playback-heading'>播放异常？请先换条线路</h2>
        <p>影视播放：应用内的默认影视线路由项目从网络收集整理，线路的可用性可能会变化。遇到卡顿、一直转圈或无法播放时，请先换一条线路试试。如果多条线路都无法播放，建议检查设备的网络连接、DNS 和网关设置。</p>
        <p>电视直播：默认频道使用从网络收集的公开免费线路。单条线路失效或播放不稳定时，请先换线。</p>
        </section>
        {notice}<form action='/feedback/' method='post'>
        <input type='hidden' name='version' value='{escape(version)}'>
        <input type='hidden' name='mode' value='{escape(mode)}'>
        <input type='hidden' name='token' value='{token}'>
        <label for='type'>反馈类型</label>
        <select id='type' name='type' required>
        <option value='' disabled{'' if data.get("type") in TYPES else ' selected'}></option>
        {options(TYPES, data.get("type", ""))}</select>
        <label for='body'>问题描述</label><textarea id='body' name='body' rows='5' maxlength='1500'
        placeholder='请描述遇到的问题' required>{field(data, 'body', 1500)}</textarea>
        <label for='contact'>联系方式（选填）</label><input id='contact' name='contact' maxlength='100'
        placeholder='QQ 或邮箱' value='{field(data, 'contact', 100)}'>
        <label for='answer'>验证码</label><div class='row'>
        <input id='answer' name='answer' inputmode='numeric' autocomplete='off' maxlength='5' required>
        {challenge}
        <button name='action' value='refresh' formnovalidate>换一张</button></div>
        <p class='muted'>{'随反馈发送：' + escape(server_meta) if server_meta else '不自动上传设备信息。'}</p>
        <button class='primary' style='width:100%' name='action' value='send'
        {'' if png else 'disabled'}>发送反馈</button></form>
        <details class='shortcuts'><summary>遥控器快捷键</summary><ul>
        <li>首页：1 历史、2 搜索、3 AI 推荐、4 电视、5 直播、6 设置。</li>
        <li>搜索：菜单键打开扫码输入。</li>
        <li>影视播放：确认键展开操作栏；画面或进度条上的左右键每次快退／快进 10 秒，长按连续移动；1／3 切集，菜单键切换倍速。</li>
        <li>电视直播：确认键打开频道栏；收起时左右键换台、上下键切线路；数字键输入频道号。</li>
        <li>平台直播：支持弹幕时，菜单键打开弹幕设置。</li>
        </ul></details>""")


def client_ip(env, trust_proxy):
    remote = env.get("REMOTE_ADDR", "")
    try:
        if trust_proxy and ipaddress.ip_address(remote).is_loopback:
            return str(ipaddress.ip_address(env.get("HTTP_X_TVBOX_CLIENT_IP") or remote))
        return str(ipaddress.ip_address(remote))
    except ValueError:
        return "unknown"


def public_app(store, trust_proxy=False):
    def app(env, start):
        path, method = env["PATH_INFO"], env["REQUEST_METHOD"]
        ip = client_ip(env, trust_proxy)
        html_form = path == "/feedback/"
        data = {}
        try:
            if method == "GET" and path == "/feedback/api/captcha":
                token, image = store.issue(ip)
                return json_response(start, 200, token=token, image=image)
            if method == "POST" and path == "/feedback/api/submit":
                data = request_data(env, "application/json")
                return json_response(start, 201, ticket=store.submit(data, ip))
            if method in ("GET", "POST") and html_form:
                if method == "GET":
                    data = parse_form(env.get("QUERY_STRING", "")[:1024])
                else:
                    data = request_data(env, "application/x-www-form-urlencoded")
                    if data.get("action") != "refresh":
                        ticket = store.submit(data, ip)
                        return respond(start, 201, page("反馈已发送", f"<p>反馈编号：<strong>{ticket}</strong></p>"))
                return respond(start, 200, form(data, *store.issue(ip)))
            return respond(start, 404, "Not found", "text/plain")
        except ValueError:
            return respond(start, 400, page("问题反馈", "<p>请求无效。</p>"))
        except Problem as exc:
            if not html_form:
                return json_response(start, exc.status, extra=exc.headers, error=exc.code)
            if exc.status == 400:
                try:
                    return respond(start, 400, form(data, *store.issue(ip), message=ERRORS[exc.code]))
                except Problem as rate_error:
                    exc = rate_error
            message = (f"操作太频繁，请至少等待 {exc.retry_after} 秒再试。"
                       if exc.retry_after is not None else ERRORS[exc.code])
            return respond(start, exc.status, form(data, "", "", message), extra=exc.headers)
    return app


def admin_app(store):
    csrf = secrets.token_urlsafe(32)

    def app(env, start):
        host = env.get("HTTP_HOST", "").partition(":")[0].lower()
        if host not in ("localhost", "127.0.0.1") or env["PATH_INFO"] != "/":
            return respond(start, 404, "Not found", "text/plain")
        try:
            args = parse_form(env.get("QUERY_STRING", "")[:2048])
            status = args.get("status", "new")
            kind, version = args.get("type", ""), args.get("version", "")
            if status not in (*STATUSES, "", "*"):
                status = "new"
            if kind not in TYPES:
                kind = ""
            if not VERSION.fullmatch(version):
                version = ""
            raw_page = args.get("page", "")
            current = min(int(raw_page), 10000) if re.fullmatch(r"[0-9]{1,5}", raw_page) else 0
            filters = dict(status=status, type=kind, version=version, page=current)

            def href(**kwargs):
                return escape("/?" + urlencode(filters | kwargs), quote=True)

            method = env["REQUEST_METHOD"]
            if method == "POST":
                data = request_data(env, "application/x-www-form-urlencoded")
                token = clean(data, "csrf", 64)
                if not token.isascii() or not secrets.compare_digest(csrf, token):
                    return respond(start, 403, "Forbidden", "text/plain")
                ticket = clean(data, "id", 19, True)
                new_status = clean(data, "status", 12, True)
                fixed_version = clean(data, "fixed_version", 32) if new_status == "fixed" else ""
                store.update(ticket, new_status, fixed_version, clean(data, "note", 1500))
                location = "/?" + urlencode(filters | {"id": ticket})
                return respond(start, 303, "", extra=(("Location", location),))
            if method != "GET":
                return respond(start, 405, "Method not allowed", "text/plain")
            ticket = args.get("id", "")
            rows = store.queue(status, kind, version, current)
            selected = store.get(ticket) if TICKET.fullmatch(ticket) else None
            if selected is None and rows:
                selected = rows[0]
            links = "".join(
                f'<li><a href="{href(id=row["id"])}">{escape(row["body"][:32])}</a> '
                f'<span class="muted">{TYPES[row["type"]]} · {STATUSES[row["status"]]}</span></li>'
                for row in rows[:40]
            ) or "<li>没有符合条件的反馈</li>"
            prev = f'<a href="{href(page=current - 1)}">上一页</a>' if current else ""
            nxt = f'<a href="{href(page=current + 1)}">下一页</a>' if len(rows) > 40 else ""
            detail = "<p>暂无详情</p>"
            if selected:
                row = selected
                created = formatted_time(row["created"])
                changes = "".join(
                    f"<li>{formatted_time(event['recorded'])} · {STATUSES[event['status']]} "
                    f"{escape(event['fixed_version'])}</li>" for event in store.events(row["id"])
                ) or "<li>尚无状态变更</li>"
                detail = f"""
                    <h2>{row['id']}</h2><p class='muted'>{created} · {TYPES[row['type']]}</p>
                    <pre>{escape(row['body'])}</pre>
                    <p>联系方式：{escape(row['contact']) or '未填写'}</p>
                    <p>应用版本：{escape(row['version']) or '未提供'} · {MODES.get(row['mode'], '模式未提供')}</p>
                    <form method='post' action='{href(id=row["id"])}'>
                    <input type='hidden' name='csrf' value='{csrf}'>
                    <input type='hidden' name='id' value='{row['id']}'>
                    <label for='state'>处理状态</label><select id='state' name='status'>
                    {options(STATUSES, row["status"])}</select>
                    <label for='fixed'>修复版本（仅在已修复时保存）</label>
                    <input id='fixed' name='fixed_version' maxlength='32' value='{escape(row["fixed_version"], quote=True)}'>
                    <label for='note'>内部备注</label><textarea id='note' name='note' maxlength='1500'>{escape(row["note"])}</textarea>
                    <button class='primary'>保存</button></form><h3>最近处理记录</h3><ul>{changes}</ul>"""
            return respond(start, 200, page("反馈管理", f"""
                <form class='filters' method='get' action='/'>
                <div><label for='status'>状态</label><select id='status' name='status'>
                {options({"*": "全部有效", "": "包含无效／垃圾", **STATUSES}, status)}</select></div>
                <div><label for='kind'>类型</label><select id='kind' name='type'>
                {options({"": "全部类型", **TYPES}, kind)}</select></div>
                <div><label for='ver'>应用版本</label><input id='ver' name='version'
                maxlength='32' value='{escape(version)}'></div><button>筛选</button></form>
                <div class='split'><aside><h2>反馈列表</h2><ul>{links}</ul>
                <div class='row'>{prev}{nxt}</div></aside><article>{detail}</article></div>""", admin=True))
        except (Problem, ValueError):
            return respond(start, 400, page("反馈管理", "<p>内容不合法，或记录不存在。</p>", admin=True))
    return app


class LocalRequestHandler(WSGIRequestHandler):
    def setup(self):
        self.request.settimeout(5)
        super().setup()

    def log_request(self, code="-", size="-"):
        # Do not write client headers, query strings, form data or admin IDs to logs.
        self.log_message("status=%s bytes=%s", code, size)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("side", choices=("public", "admin"))
    parser.add_argument("--db", required=True)
    parser.add_argument("--port", type=int)
    parser.add_argument("--trust-local-proxy", action="store_true")
    args = parser.parse_args()
    os.umask(0o077)
    store = Store(args.db)
    app = public_app(store, args.trust_local_proxy) if args.side == "public" else admin_app(store)
    with make_server("127.0.0.1", args.port or (8870 if args.side == "public" else 8871), app,
                     handler_class=LocalRequestHandler) as server:
        server.serve_forever()
