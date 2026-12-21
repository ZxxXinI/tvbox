"""通用平台直播数据模型和解析辅助函数。"""

from __future__ import annotations

import concurrent.futures
import re
import socket
import threading
import time
from dataclasses import dataclass
from typing import Iterable, Sequence, TypeVar
from urllib.parse import urlparse

_CandidateT = TypeVar("_CandidateT")

_PCDN_HOST_MARKERS = (
    "mcdn",
    "mountaintoys.cn",
    "szbdyd.com",
    "pcdn",
    "bcache",
)
_SKIP_PROBE_HOSTS = ("example.com", "localhost", "127.0.0.1", "0.0.0.0")
_SPEED_CACHE_TTL_SECONDS = 300.0
_CACHE_LOCK = threading.Lock()
_TCP_RTT_CACHE: dict[tuple[str, int], tuple[float, float]] = {}


def is_pcdn_url(url: str) -> bool:
    """识别常见限速 PCDN / 边缘节点域名，优先使用官方 CDN 镜像。"""
    host = (urlparse(url).hostname or "").lower()
    if not host:
        return False
    return any(marker in host for marker in _PCDN_HOST_MARKERS)


def _should_skip_probe(host: str) -> bool:
    lower = host.lower()
    return not lower or lower in _SKIP_PROBE_HOSTS or lower.endswith((".example", ".invalid", ".test", ".local"))


def _probe_tcp_rtt_ms(url: str, timeout: float) -> float:
    parsed = urlparse(url)
    host = (parsed.hostname or "").lower()
    if _should_skip_probe(host):
        return float("inf")
    port = parsed.port or (443 if parsed.scheme == "https" else 80)
    key = (host, port)
    now = time.monotonic()
    with _CACHE_LOCK:
        cached = _TCP_RTT_CACHE.get(key)
        if cached and cached[0] > now:
            return cached[1]
    rtt_ms = float("inf")
    start = time.monotonic()
    sock: socket.socket | None = None
    try:
        infos = socket.getaddrinfo(host, port, socket.AF_INET, socket.SOCK_STREAM)
        if infos:
            sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
            sock.settimeout(timeout)
            sock.connect(infos[0][4])
            rtt_ms = (time.monotonic() - start) * 1000.0
    except Exception:
        rtt_ms = float("inf")
    finally:
        if sock is not None:
            try:
                sock.close()
            except Exception:
                pass
    with _CACHE_LOCK:
        _TCP_RTT_CACHE[key] = (time.monotonic() + _SPEED_CACHE_TTL_SECONDS, rtt_ms)
    return rtt_ms


def rank_live_candidates_by_speed(
    candidates: Sequence[_CandidateT],
    timeout: float = 0.8,
) -> tuple[_CandidateT, ...]:
    """对直播流候选节点按速度优先排序：官方 CDN 优先于 PCDN，同级按 IPv4 TCP 建连延迟升序（不消耗一次性流 token）。"""
    items = tuple(candidates)
    if len(items) <= 1:
        return items

    unique_urls = list(dict.fromkeys(getattr(c, "url", "") for c in items if getattr(c, "url", "")))
    rtts: dict[str, float] = {}
    if unique_urls:
        with concurrent.futures.ThreadPoolExecutor(max_workers=min(6, len(unique_urls))) as pool:
            future_map = {pool.submit(_probe_tcp_rtt_ms, u, timeout): u for u in unique_urls}
            for future, u in future_map.items():
                try:
                    rtts[u] = future.result()
                except Exception:
                    rtts[u] = float("inf")

    return tuple(
        c
        for _, c in sorted(
            enumerate(items),
            key=lambda pair: (
                1 if is_pcdn_url(getattr(pair[1], "url", "")) else 0,
                rtts.get(getattr(pair[1], "url", ""), float("inf")),
                pair[0],
            ),
        )
    )


class PlatformResolverError(RuntimeError):
    """平台接口、风控或直播状态异常。"""


@dataclass(frozen=True)
class LiveParentCategory:
    id: str
    name: str
    cover: str = ""


@dataclass(frozen=True)
class LiveCategory:
    id: str
    name: str
    parent_id: str
    parent_name: str
    cover: str = ""


@dataclass(frozen=True)
class LiveRoom:
    room_id: str
    title: str
    anchor: str
    cover: str
    online: int
    category_id: str
    category_name: str


@dataclass(frozen=True)
class LiveRoomsPage:
    rooms: tuple[LiveRoom, ...]
    page_count: int


@dataclass(frozen=True)
class LiveStreamCandidate:
    cdn: str
    url: str
    protocol: str


@dataclass(frozen=True)
class ResolvedLiveStream:
    room_id: str
    title: str
    anchor: str
    quality: str
    candidates: tuple[LiveStreamCandidate, ...]
    headers: dict[str, str]
    is_loop: bool = False

    @property
    def url(self) -> str:
        return self.candidates[0].url

    @property
    def protocol(self) -> str:
        return self.candidates[0].protocol


def text(value: object, fallback: str = "") -> str:
    if value is None:
        return fallback
    result = str(value).strip()
    return result or fallback


def positive_int(value: object, fallback: int = 0) -> int:
    try:
        result = int(value or 0)
    except (TypeError, ValueError):
        return fallback
    return result if result > 0 else fallback


def infer_protocol(url: str) -> str:
    lower = url.lower()
    if ".m3u8" in lower or "hls" in lower:
        return "hls"
    if ".flv" in lower:
        return "flv"
    if lower.startswith("rtmp://"):
        return "rtmp"
    return "http"


def unique_candidates(items: Iterable[LiveStreamCandidate]) -> tuple[LiveStreamCandidate, ...]:
    result: list[LiveStreamCandidate] = []
    seen: set[str] = set()
    for item in items:
        url = text(item.url)
        if not url or url in seen:
            continue
        seen.add(url)
        result.append(
            LiveStreamCandidate(
                cdn=text(item.cdn, "默认"),
                url=url,
                protocol=text(item.protocol, infer_protocol(url)),
            ),
        )
    return tuple(result)


def parse_room_input(value: str, hosts: tuple[str, ...], pattern: str = r"[A-Za-z0-9_-]+") -> str:
    raw = text(value)
    if not raw:
        raise PlatformResolverError("直播间号不能为空")
    parsed = urlparse(raw)
    if parsed.scheme and parsed.netloc:
        if parsed.netloc.lower().split(":", 1)[0] not in hosts:
            raise PlatformResolverError("直播间链接不属于当前平台")
        path_parts = [part for part in parsed.path.split("/") if part]
        if path_parts:
            raw = path_parts[-1]
    if not re.fullmatch(pattern, raw):
        raise PlatformResolverError("直播间号格式无效")
    return raw
