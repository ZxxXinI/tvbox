import collections
import sys
import tempfile
import threading
import time
import unittest
from pathlib import Path
from unittest.mock import patch

from hls_health import Budget, Denied, canonical, fetch, probe, public_ip, scan
from sync_hls import VERIFIED, has_capacity, parse, update


def playlist(*rows):
    return ("\n".join(rows) + "\n").encode("utf-8-sig")


class HealthCheckTest(unittest.TestCase):
    def test_non_public_address_detection_and_url_validation(self):
        for addr in ("127.0.0.1", "192.168.0.1", "100.64.0.1", "169.254.169.254",
                     "::1", "::ffff:10.0.0.1", "64:ff9b::a00:1", "224.0.0.1"):
            self.assertFalse(public_ip(addr), addr)
        self.assertTrue(public_ip("1.1.1.1"))
        self.assertEqual(canonical("http://example.com:9901/live.m3u8")[1], 9901)
        for value in ("file:///etc/passwd", "http://user@example.com/", "http://example.com:0/"):
            with self.assertRaises(Denied):
                canonical(value)
        with self.assertRaises(Denied):
            fetch("HEAD", "http://example.com:1234/live", sys.float_info.max, set())

    def test_only_actual_hls_text_is_counted(self):
        for status, mime, body, expected in [
            (200, "text/plain", b"#EXTM3U\n#EXTINF:4,\npart.ts", VERIFIED),
            (200, "text/plain", b"#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1000\nchild.m3u8", VERIFIED),
            (200, "text/html", b"<html>Error</html>", "hls_not_verified"),
            (200, "text/plain", b"#EXTM3U\n#EXT-X-VERSION:3\n", "hls_not_verified"),
            (404, "text/html", b"", "hls_not_found_404"),
        ]:
            with patch("hls_health.fetch", return_value=(status, mime, body, "https://example.com/live.m3u8")):
                self.assertEqual(probe("https://example.com/live.m3u8", set()), expected)
        with patch("hls_health.fetch", side_effect=Budget):
            self.assertEqual(probe("https://example.com/live.m3u8", set()), "timeout")

    def test_probe_extensionless_playlist_and_exclude_head_only_media(self):
        url = "https://example.com/live"
        with patch("hls_health.fetch", side_effect=[
            (200, "application/vnd.apple.mpegurl", b"", url),
            (200, "application/vnd.apple.mpegurl", b"#EXTM3U\n#EXTINF:4,\np.ts", url),
        ]) as fake:
            self.assertEqual(probe(url, set()), VERIFIED)
            self.assertEqual([call.args[0] for call in fake.call_args_list], ["HEAD", "GET"])
        with patch("hls_health.fetch", return_value=(200, "video/mp2t", b"", url)) as fake:
            self.assertEqual(probe(url, set()), "media_headers_only")
            self.assertEqual(fake.call_count, 1)

    def test_scan_checks_one_copy_of_each_url_and_bounds_host_concurrency(self):
        urls = [f"http://example.com:9901/{n}.m3u8" for n in range(7)]
        seen = collections.Counter()
        gate = threading.Lock()
        running = peak = 0

        def stub(url, allowed):
            nonlocal running, peak
            self.assertEqual(allowed, {("example.com", 9901)})
            with gate:
                seen[url] += 1
                running += 1
                peak = max(peak, running)
            time.sleep(0.01)
            with gate:
                running -= 1
            return VERIFIED

        with patch("hls_health.PER_HOST", 2):
            self.assertEqual(scan(urls + urls, 120, probe_url=stub), dict.fromkeys(urls, VERIFIED))
        self.assertTrue(all(value == 1 for value in seen.values()))
        self.assertLessEqual(peak, 2)


class PublicationTest(unittest.TestCase):
    def test_resource_guard_defers_on_low_memory_or_pressure(self):
        self.assertFalse(has_capacity(22_668, 1.0))
        self.assertFalse(has_capacity(262_144, 58.5))
        self.assertTrue(has_capacity(98_304, 3.2))

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.target = Path(self.temp.name) / "result.txt"
        self.payload = playlist(
            "Main,#genre#",
            "01CCTV-1,http://example.com/a.m3u8$label#http://example.com/bad.m3u8",
            "CCTV-1,http://example.com/a.m3u8",
            "B,http://example.com/b.m3u8",
            "C,video://http://example.com/c.m3u8",
            "Other,#genre#",
            "D,http://example.com/a.m3u8",
            "Drop,http://example.com/dead.m3u8",
        )

    @staticmethod
    def good(urls, deadline, report_progress):
        return {u: "timeout" if ("bad." in u or "dead." in u) else VERIFIED for u in urls}

    def test_publishes_verified_only_and_keeps_route_metadata_and_shared_channels(self):
        stats = update(self.target, self.payload, scanner=self.good)
        output = self.target.read_bytes()
        self.assertEqual(stats["verified_urls"], 3)
        self.assertEqual(stats["covered_channels"], 4)
        self.assertEqual(len(parse(output)), 4)
        text = output.decode("utf-8-sig")
        self.assertIn("01CCTV-1,http://example.com/a.m3u8$label\n", text)
        self.assertIn("D,http://example.com/a.m3u8\n", text)
        self.assertNotIn("bad.m3u8", text)
        self.assertNotIn("dead.m3u8", text)

    def test_preserves_old_snapshot_on_incomplete_or_low_coverage_scan(self):
        self.target.write_bytes(self.payload)
        for scanner in (
            lambda *args, **kwargs: {},
            lambda urls, *args, **kwargs: dict.fromkeys(urls, "timeout"),
        ):
            with self.assertRaises(ValueError):
                update(self.target, self.payload, scanner=scanner)
            self.assertEqual(self.target.read_bytes(), self.payload)

    def test_dry_run_does_not_touch_old_snapshot(self):
        self.target.write_bytes(self.payload)
        update(self.target, self.payload, scanner=self.good, dry_run=True)
        self.assertEqual(self.target.read_bytes(), self.payload)


if __name__ == "__main__":
    unittest.main()
