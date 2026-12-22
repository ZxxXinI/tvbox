import concurrent.futures
import socket
import time
import unittest
from unittest.mock import Mock, patch

from platform_common import LiveStreamCandidate, _probe_tcp_rtt_ms, rank_live_candidates_by_speed


class CandidateRankingTest(unittest.TestCase):
    def test_reachable_then_unknown_then_failed_without_removing_candidates(self):
        failed = LiveStreamCandidate("failed", "https://failed.example.net/a.flv", "flv")
        edge = LiveStreamCandidate("edge", "https://mcdn.example.net/a.flv", "flv")
        official = LiveStreamCandidate("official", "https://fast.example.net/a.flv", "flv")
        untested = LiveStreamCandidate("unknown", "https://other.test/a.flv", "flv")
        scores = {"failed.example.net": float("inf"), "mcdn.example.net": 5.0, "fast.example.net": 10.0}
        with patch("platform_common._cached_probe", side_effect=lambda endpoint, _: scores[endpoint[0]]):
            ranked = rank_live_candidates_by_speed([failed, edge, official, untested])
        self.assertEqual(ranked, (official, edge, untested, failed))

    def test_wait_is_bounded_and_urls_on_same_endpoint_are_grouped(self):
        candidates = [
            LiveStreamCandidate("a", "https://a.example.net/1.flv", "flv"),
            LiveStreamCandidate("a", "https://a.example.net/2.flv", "flv"),
        ]
        pending = concurrent.futures.Future()
        with patch("platform_common._cached_probe", return_value=pending) as probe:
            self.assertEqual(rank_live_candidates_by_speed(candidates, timeout=0.01), tuple(candidates))
        self.assertEqual(probe.call_count, 1)
        self.assertFalse(pending.done())

    def test_failed_first_address_tries_another_and_skips_private_addresses(self):
        addresses = [
            (socket.AF_INET, socket.SOCK_STREAM, 6, "", ("127.0.0.1", 443)),
            (socket.AF_INET, socket.SOCK_STREAM, 6, "", ("1.1.1.1", 443)),
            (socket.AF_INET, socket.SOCK_STREAM, 6, "", ("8.8.8.8", 443)),
        ]
        sock = Mock()
        context = Mock()
        context.__enter__ = Mock(return_value=sock)
        context.__exit__ = Mock(return_value=False)
        sock.connect.side_effect = [OSError("first failed"), None]
        with patch("platform_common.socket.getaddrinfo", return_value=addresses), \
                patch("platform_common.socket.socket", return_value=context):
            result = _probe_tcp_rtt_ms(("cdn.example.net", 443), time.monotonic() + 1)
        self.assertLess(result, float("inf"))
        self.assertEqual([call.args[0] for call in sock.connect.call_args_list], [("1.1.1.1", 443), ("8.8.8.8", 443)])
