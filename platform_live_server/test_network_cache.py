import socket
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

from network import prefer_ipv4_connection
from platform_common import LiveCategory, LiveParentCategory
from server import LiveService


class NetworkCacheTest(unittest.TestCase):
    def test_ipv4_preferred_with_ipv6_fallback(self):
        v4 = ("192.0.2.5", 443)
        v6 = ("2001:db8::5", 443, 0, 0)
        addresses = [(socket.AF_INET6, socket.SOCK_STREAM, 0, "", v6),
                     (socket.AF_INET, socket.SOCK_STREAM, 0, "", v4)]
        first, second = Mock(), Mock()
        first.connect.side_effect = ConnectionRefusedError()
        with patch("network.socket.getaddrinfo", return_value=addresses), \
                patch("network.socket.socket", side_effect=[first, second]):
            self.assertIs(prefer_ipv4_connection(("fixture.example", 443), 2), second)
        first.connect.assert_called_once_with(v4)
        first.close.assert_called_once()
        second.connect.assert_called_once_with(v6)

    def test_empty_categories_not_cached_and_valid_entries_expire(self):
        service = LiveService(Path("catalog.json"), cache_seconds=30, request_timeout_seconds=2)
        adapter = service.adapters["huya"]
        parent = LiveParentCategory("p", "Parent")
        group = LiveCategory("g", "Category", "p", "Parent")
        adapter.get_category_tree = Mock(side_effect=[([parent], []), ([parent], [group]), ([], [])])
        with patch("server.time.monotonic", return_value=10) as clock:
            self.assertEqual(service.categories("huya")["categories"], [])
            self.assertEqual(service.categories("huya")["categories"][0]["id"], "g")
            self.assertEqual(service.categories("huya")["categories"][0]["id"], "g")
            self.assertEqual(adapter.get_category_tree.call_count, 2)
            clock.return_value = 611
            self.assertEqual(service.categories("huya")["categories"], [])
            self.assertEqual(adapter.get_category_tree.call_count, 3)
