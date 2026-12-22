import base64
import hashlib
import json
import unittest
from unittest.mock import patch
from urllib.parse import parse_qs, urlencode

from huya_resolver import HuyaResolver
from platform_common import PlatformResolverError


def make_anti_code(fm_text: str = "prefix_$0_$1_$2_$3") -> str:
    return urlencode(
        {
            "fm": base64.b64encode(fm_text.encode("utf-8")).decode("ascii"),
            "ctype": "tars_mp",
            "fs": "bgct",
            "t": "102",
        },
    )


class HuyaMpResolverTest(unittest.TestCase):
    def test_mp_anti_code_matches_huya_signature(self):
        with patch("huya_resolver.time.time", return_value=1700000000.25):
            signed = HuyaResolver._build_mp_anti_code(
                "123-456",
                make_anti_code(),
                789,
            )

        query = parse_qs(signed)
        ws_time = hex(1700000000 + 21600)[2:]
        seq_id = str(789 + 1700000000250)
        first_hash = hashlib.md5(f"{seq_id}|tars_mp|102".encode("utf-8")).hexdigest()
        raw = f"prefix_789_123-456_{first_hash}_{ws_time}"

        self.assertEqual(query["wsTime"], [ws_time])
        self.assertEqual(query["seqid"], [seq_id])
        self.assertEqual(query["wsSecret"], [hashlib.md5(raw.encode("utf-8")).hexdigest()])
        self.assertEqual(query["u"], ["789"])
        self.assertEqual(query["ctype"], ["tars_mp"])
        self.assertEqual(query["fs"], ["bgct"])
        self.assertEqual(query["t"], ["102"])
        self.assertEqual(query["ver"], ["1"])
        self.assertEqual(query["codec"], ["264"])
        self.assertEqual(query["sdk_sid"], ["1700000000250"])

    def test_mp_anti_code_rejects_missing_fm(self):
        with self.assertRaises(PlatformResolverError):
            HuyaResolver._build_mp_anti_code("stream", "ctype=tars_mp&t=102", 789)

    def test_mp_room_builds_candidates(self):
        resolver = HuyaResolver(timeout_seconds=2)
        anti_code = make_anti_code()
        data = {
            "liveStatus": "ON",
            "liveData": {
                "uid": 1001,
                "bitRate": 20000,
                "introduction": "测试直播",
                "nick": "测试主播",
                "profileRoom": "998",
            },
            "stream": {
                "baseSteamInfoList": [
                    {
                        "sFlvUrl": "https://al.example/src/",
                        "sStreamName": "stream-998",
                        "sFlvAntiCode": anti_code,
                        "sCdnType": "AL",
                    },
                    {
                        "sFlvUrl": "https://tx.example/src",
                        "sStreamName": "stream-998",
                        "sFlvAntiCode": anti_code,
                        "sCdnType": "TX",
                    },
                    {
                        "sFlvUrl": "https://broken.example/src",
                        "sStreamName": "stream-998",
                        "sFlvAntiCode": "no-fm",
                        "sCdnType": "BAD",
                    },
                ],
            },
        }
        fixed_time = 1700000000.25
        with patch.object(resolver, "_get_mp_room_info", return_value=data), \
                patch("huya_resolver.time.time", return_value=fixed_time):
            result = resolver._resolve_via_mp("998")
            expected_url = (
                "https://al.example/src/stream-998.flv?"
                + HuyaResolver._build_mp_anti_code("stream-998", anti_code, 1001)
            )

        self.assertEqual(result.room_id, "998")
        self.assertEqual(result.title, "测试直播")
        self.assertEqual(result.anchor, "测试主播")
        self.assertEqual(result.quality, "蓝光20M")
        self.assertEqual([candidate.cdn for candidate in result.candidates], ["AL", "TX"])
        self.assertTrue(all(candidate.protocol == "flv" for candidate in result.candidates))
        self.assertEqual(result.candidates[0].url, expected_url)
        self.assertEqual(result.headers["Referer"], "https://www.huya.com/998")
        self.assertIn("Android", result.headers["User-Agent"])

    def test_mp_room_rejects_offline_status(self):
        resolver = HuyaResolver(timeout_seconds=2)
        data = {
            "liveStatus": "OFF",
            "liveData": {"introduction": "休息中"},
            "stream": {"baseSteamInfoList": []},
        }
        with patch.object(resolver, "_get_mp_room_info", return_value=data):
            with self.assertRaisesRegex(PlatformResolverError, "未开播"):
                resolver._resolve_via_mp("998")

    def test_mp_quality_uses_platform_declared_name(self):
        live_data = {
            "bitRate": 3000,
            "bitRateInfo": json.dumps(
                [
                    {"sDisplayName": "蓝光", "iBitRate": 0},
                    {"sDisplayName": "超清", "iBitRate": 2000},
                ],
            ),
        }
        self.assertEqual(HuyaResolver._mp_quality(live_data), "蓝光")
        self.assertEqual(
            HuyaResolver._mp_quality({"bitRate": 50000, "bitRateInfo": "bad-json"}),
            "蓝光50M",
        )

    def test_resolve_prefers_mp(self):
        resolver = HuyaResolver(timeout_seconds=2)
        sentinel = object()
        with patch.object(resolver, "_resolve_via_mp", return_value=sentinel) as mp, \
                patch.object(resolver, "_resolve_via_html") as html:
            self.assertIs(resolver.resolve("998"), sentinel)
        mp.assert_called_once_with("998")
        html.assert_not_called()

    def test_resolve_falls_back_to_html_when_mp_fails(self):
        resolver = HuyaResolver(timeout_seconds=2)
        sentinel = object()
        with patch.object(
                resolver,
                "_resolve_via_mp",
                side_effect=PlatformResolverError("虎牙 mp 接口未返回有效房间信息"),
        ), patch.object(resolver, "_resolve_via_html", return_value=sentinel) as html:
            self.assertIs(resolver.resolve("998"), sentinel)
        html.assert_called_once_with("998")

    def test_resolve_does_not_hide_explicit_not_live(self):
        resolver = HuyaResolver(timeout_seconds=2)
        with patch.object(
                resolver,
                "_resolve_via_mp",
                side_effect=PlatformResolverError("房间未开播：休息中"),
        ), patch.object(resolver, "_resolve_via_html") as html:
            with self.assertRaisesRegex(PlatformResolverError, "未开播"):
                resolver.resolve("998")
        html.assert_not_called()


if __name__ == "__main__":
    unittest.main()
