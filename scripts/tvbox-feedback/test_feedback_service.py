import io
import json
from pathlib import Path
import re
import tempfile
import unittest
from urllib.parse import urlencode, urlsplit

from feedback_service import Store, admin_app, client_ip, public_app


class FeedbackTest(unittest.TestCase):
    def setUp(self):
        folder = Path(__file__).resolve().parents[2] / "app/build/outputs/feedback-qa"
        folder.mkdir(parents=True, exist_ok=True)
        with tempfile.NamedTemporaryFile(dir=folder, suffix=".sqlite", delete=False) as handle:
            self.path = Path(handle.name)
        self.now = 60_000
        self.store = Store(self.path, b"test-key", now=lambda: self.now)
        self.public = public_app(self.store)
        self.admin = admin_app(self.store)

    def tearDown(self):
        for suffix in ("", "-wal", "-shm"):
            Path(str(self.path) + suffix).unlink(missing_ok=True)

    def request(self, app, url, method="GET", data=None, content_type="application/json",
                host="localhost", ip="192.0.2.3"):
        url = urlsplit(url)
        raw = (json.dumps(data) if content_type == "application/json" else urlencode(data)).encode() if data else b""
        result = {}

        def start(status, headers):
            result.update(status=int(status.split()[0]), headers=dict(headers))

        body = b"".join(app({
            "PATH_INFO": url.path, "QUERY_STRING": url.query, "REQUEST_METHOD": method,
            "REMOTE_ADDR": ip, "HTTP_HOST": host, "CONTENT_TYPE": content_type,
            "CONTENT_LENGTH": str(len(raw)), "wsgi.input": io.BytesIO(raw),
        }, start)).decode("utf-8")
        return result["status"], result["headers"], body

    def challenge(self):
        status, headers, result = self.request(self.public, "/feedback/api/captcha")
        self.assertEqual(status, 200)
        self.assertEqual(headers["Cache-Control"], "no-store")
        data = json.loads(result)
        self.assertEqual(set(data), {"image", "token"})
        self.assertTrue(data["image"].startswith("iVBORw0KGgo"))
        return data["token"], self.answer_for(data["token"])

    def answer_for(self, token):
        with self.store.connection() as db:
            return db.execute("SELECT answer FROM captcha WHERE id=?", (token,)).fetchone()[0]

    def submit(self, token, answer, *, ip="192.0.2.3", **overrides):
        return self.request(self.public, "/feedback/api/submit", "POST", {
            "type": "tv", "body": "换台后没有声音", "contact": "", "version": "1.5.3", "mode": "tv",
            "token": token, "answer": answer,
        } | overrides, ip=ip)

    def new_feedback(self, **kwargs):
        status, _, body = self.submit(*self.challenge(), **kwargs)
        self.assertEqual(status, 201)
        return json.loads(body)["ticket"]

    def test_api_success_metadata_no_raw_ip_and_replay_rejected(self):
        token, answer = self.challenge()
        status, _, body = self.submit(token, answer)
        self.assertEqual(status, 201)
        ticket = json.loads(body)["ticket"]
        row = dict(self.store.get(ticket))
        self.assertEqual((row["type"], row["status"], row["version"], row["mode"]), ("tv", "new", "1.5.3", "tv"))
        self.assertNotIn("192.0.2.3", repr(row))
        self.assertEqual(self.submit(token, answer)[0], 400)
        self.assertEqual(len(self.store.queue("new", "", "", 0)), 1)

    def test_captcha_expired_and_wrong_answer_consume_challenge(self):
        token, answer = self.challenge()
        self.assertEqual(self.submit(token, "11111")[0], 400)
        self.assertEqual(self.submit(token, answer)[0], 400)
        token, answer = self.challenge()
        self.now += 300
        self.assertEqual(self.submit(token, answer)[0], 400)
        self.assertEqual(self.store.queue("new", "", "", 0), [])

    def test_limits_reject_unknown_types_and_repeated_attempts(self):
        token, answer = self.challenge()
        self.assertEqual(self.submit(token, answer, type="unknown")[0], 400)
        self.assertEqual(self.submit(token, answer, body=" " * 120)[0], 400)
        self.assertEqual(self.submit(token, answer, body="x" * 1501)[0], 400)
        for _ in range(9):
            self.assertEqual(self.submit(token, "11111")[0], 400)
        self.assertEqual(self.submit(token, answer)[0], 429)
        self.now += 600
        self.new_feedback()

    def test_public_web_refresh_incorrect_code_and_valid_submit(self):
        status, _, html = self.request(self.public, "/feedback/?version=1.5.3&mode=tv")
        self.assertEqual(status, 200)
        self.assertIn("随反馈发送：1.5.3、电视模式", html)
        self.assertIn("<option value='' disabled selected></option>", html)
        token = re.search(r"name='token' value='([^']+)'", html)[1]
        form = {"type": "idea", "body": "添加筛选", "contact": "示例", "token": token,
                "action": "refresh", "version": "1.5.3", "mode": "tv"}
        status, _, html = self.request(self.public, "/feedback/", "POST", form, "application/x-www-form-urlencoded")
        self.assertEqual(status, 200)
        self.assertIn("添加筛选", html)
        self.assertIn("<option value='idea' selected>", html)
        form.update(token=re.search(r"name='token' value='([^']+)'", html)[1], action="send", answer="11111")
        status, _, html = self.request(self.public, "/feedback/", "POST", form, "application/x-www-form-urlencoded")
        self.assertEqual(status, 400)
        self.assertIn("添加筛选", html)
        token = re.search(r"name='token' value='([^']+)'", html)[1]
        form.update(token=token, answer=self.answer_for(token))
        status, _, html = self.request(self.public, "/feedback/", "POST", form, "application/x-www-form-urlencoded")
        self.assertEqual(status, 201)
        self.assertRegex(html, r"FB-[0-9A-F]{16}")

    def test_public_web_shows_playback_notice_without_opening_shortcuts(self):
        status, _, html = self.request(self.public, "/feedback/")
        self.assertEqual(status, 200)
        self.assertLess(html.index("播放异常？请先换条线路"), html.index("<form"))
        self.assertIn("默认影视线路由项目从网络收集整理", html)
        self.assertIn("DNS 和网关设置", html)
        self.assertIn("默认频道使用从网络收集的公开免费线路", html)
        self.assertIn("<details class='shortcuts'><summary>遥控器快捷键</summary>", html)
        self.assertNotIn("<details", html[:html.index("<form")])

    def test_private_admin_filters_escaped_content_and_fix_version(self):
        ticket = self.new_feedback(body="<script>alert(1)</script>")
        self.assertEqual(self.request(self.public, f"/?id={ticket}")[0], 404)
        self.assertEqual(self.request(self.admin, f"/?id={ticket}", host="public.example")[0], 404)
        status, _, html = self.request(self.admin, f"/?id={ticket}")
        self.assertEqual(status, 200)
        self.assertIn("&lt;script&gt;", html)
        self.assertNotIn("<script>", html)
        csrf = re.search(r"name='csrf' value='([^']+)'", html)[1]
        form = {"csrf": "bad", "id": ticket, "status": "fixed", "note": "已复测", "fixed_version": "v1.5.4"}
        self.assertEqual(self.request(self.admin, "/", "POST", form, "application/x-www-form-urlencoded")[0], 403)
        form["csrf"] = csrf
        self.assertEqual(self.request(self.admin, "/", "POST", form, "application/x-www-form-urlencoded")[0], 303)
        self.assertNotIn(ticket, self.request(self.admin, "/")[2])
        self.assertIn("v1.5.4", self.request(self.admin, "/?status=fixed&type=tv&version=1.5.3")[2])
        self.assertNotIn(ticket, self.request(self.admin, "/?status=fixed&type=idea")[2])
        form["status"] = "spam"
        self.assertEqual(self.request(self.admin, "/", "POST", form, "application/x-www-form-urlencoded")[0], 303)
        self.assertNotIn(ticket, self.request(self.admin, "/?status=*")[2])
        self.assertIn(ticket, self.request(self.admin, "/?status=spam")[2])
        self.assertEqual([event["status"] for event in self.store.events(ticket)], ["spam", "fixed"])

    def test_proxy_ip_only_from_trusted_loopback(self):
        env = {"REMOTE_ADDR": "192.0.2.1", "HTTP_X_TVBOX_CLIENT_IP": "192.0.2.9"}
        self.assertEqual(client_ip(env, True), "192.0.2.1")
        env["REMOTE_ADDR"] = "127.0.0.1"
        self.assertEqual(client_ip(env, False), "127.0.0.1")
        self.assertEqual(client_ip(env, True), "192.0.2.9")

    def test_type_must_be_explicitly_selected(self):
        token, answer = self.challenge()
        self.assertEqual(self.submit(token, answer, type="")[0], 400)
        self.assertEqual(self.store.queue("new", "", "", 0), [])
        self.assertEqual(self.submit(token, answer, type="other")[0], 201)

    def test_success_cooldown_shared_between_api_and_form_without_consuming_challenge(self):
        self.new_feedback()
        first = self.now
        self.now = first + 59.2
        challenge = self.challenge()
        status, headers, _ = self.request(
            self.public, "/feedback/", "POST",
            dict(type="app", body="Still here", action="send", token=challenge[0], answer=challenge[1]),
            "application/x-www-form-urlencoded",
        )
        self.assertEqual(status, 429)
        self.assertEqual(headers["Retry-After"], "1")
        self.assertEqual(len(self.store.queue("new", "", "", 0)), 1)
        self.now = first + 60
        self.assertEqual(self.submit(*challenge)[0], 201)

    def test_success_quota_rolls_across_attempt_buckets_and_is_per_ip(self):
        first = 60_500
        for offset in (0, 60, 120):
            self.now = first + offset
            self.new_feedback()
        self.now = first + 599
        token, answer = self.challenge()
        status, headers, _ = self.submit(token, answer)
        self.assertEqual((status, headers["Retry-After"]), (429, "1"))
        self.assertEqual(self.submit(*self.challenge(), ip="192.0.2.4")[0], 201)
        self.now = first + 600
        self.assertEqual(self.submit(token, answer)[0], 201)

    def test_success_cooldown_persists_across_restart_with_default_key(self):
        self.store = Store(self.path, now=lambda: self.now)
        self.public = public_app(self.store)
        self.new_feedback()
        self.store = Store(self.path, now=lambda: self.now)
        self.public = public_app(self.store)
        status, headers, _ = self.submit(*self.challenge())
        self.assertEqual((status, headers["Retry-After"]), (429, "60"))


if __name__ == "__main__":
    unittest.main()
