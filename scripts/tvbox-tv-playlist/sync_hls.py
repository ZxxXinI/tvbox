#!/usr/bin/env python3
"""Publish only verified HLS routes from a fresh upstream TXT snapshot."""

import argparse
import collections
import hashlib
import html
import json
import math
import re
import time
import urllib.request
from pathlib import Path

from hls_health import scan
from sync import MAX_BYTES, UPSTREAM, publish, validate

SEPARATOR = re.compile(r"#\s*(?=[a-z][a-z0-9+.-]*://)", re.IGNORECASE)
CCTV_PREFIX = re.compile(r"^\d+(?=CCTV-)")
TAGS = re.compile(r"<[^>]+>")
VERIFIED = "hls_manifest_valid"
MIN_COVERAGE = 0.75
SCAN_SECONDS = 1_380
MIN_AVAILABLE_KIB = 48 * 1024
MAX_MEMORY_PRESSURE = 10.0


def resource_snapshot(meminfo=Path("/proc/meminfo"), pressure=Path("/proc/pressure/memory")):
    available = None
    pressure_time = None
    if meminfo.is_file():
        for line in meminfo.read_text(encoding="ascii").splitlines():
            if line.startswith("MemAvailable:"):
                available = int(line.split()[1])
                break
    if pressure.is_file():
        for line in pressure.read_text(encoding="ascii").splitlines():
            if line.startswith("full "):
                pressure_time = float(line.split()[1].split("=", 1)[1])
                break
    return available, pressure_time


def has_capacity(available, pressure_time):
    return (available is None or available >= MIN_AVAILABLE_KIB) and (
        pressure_time is None or pressure_time < MAX_MEMORY_PRESSURE)


def parse(payload):
    """Map (group, normalized name) to its ordered routes and original TXT fields."""
    channels = {}
    group = "\u5176\u4ed6"
    for raw in payload.decode("utf-8-sig").splitlines():
        name, comma, values = raw.strip().partition(",")
        name, values = name.strip(), values.strip()
        if not comma or not name or name.startswith("#") or not values:
            continue
        if values.casefold() == "#genre#":
            group = name
            continue
        key = group, CCTV_PREFIX.sub("", html.unescape(TAGS.sub("", name)).strip())
        if not key[1]:
            continue
        for entry in SEPARATOR.split(values):
            entry = entry.strip()
            url = entry.split("$", 1)[0].strip()
            if url.lower().startswith("video://"):
                url = url[len("video://"):]
            if url.lower().startswith(("http://", "https://")):
                channels.setdefault(key, {}).setdefault(url, (name, entry))
    return channels


def render(channels, verified):
    """Dedup within each channel, without removing URLs shared by distinct channels."""
    groups = {}
    coverage = collections.defaultdict(lambda: {"channels": 0, "covered": 0})
    for (group, _), candidates in channels.items():
        coverage[group]["channels"] += 1
        selected = [(name, entry) for url, (name, entry) in candidates.items() if url in verified]
        if selected:
            coverage[group]["covered"] += 1
            groups.setdefault(group, []).extend(f"{name},{entry}" for name, entry in selected)
    lines = []
    for group, rows in groups.items():
        lines.extend((f"{group},#genre#", *rows, ""))
    return "\n".join(lines).encode("utf-8-sig"), dict(coverage)


def update(target, upstream_payload, scanner=scan, dry_run=False):
    started = time.monotonic()
    normalized, _ = validate(upstream_payload)
    channels = parse(normalized)
    previous = parse(target.read_bytes()) if target.is_file() else {}
    previous_count = len(previous)
    urls = {url for routes in channels.values() for url in routes}
    print(json.dumps({"event": "scan_start", "channels": len(channels), "urls": len(urls)}), flush=True)
    outcomes = scanner(
        urls,
        SCAN_SECONDS,
        report_progress=lambda count, elapsed: print(
            json.dumps({"event": "scan_progress", "urls_done": count, "seconds": elapsed}), flush=True),
    )
    if outcomes.keys() != urls:
        raise ValueError("incomplete scan")
    verified = {url for url, status in outcomes.items() if status == VERIFIED}
    filtered, groups = render(channels, verified)
    covered = sum(value["covered"] for value in groups.values())
    minimum = max(3, math.ceil(max(len(channels), previous_count) * MIN_COVERAGE))
    # Protect the core TV group independently; a working secondary group cannot
    # mask a bad scan of the main channel lineup.
    core_name = "\u592e\u89c6\u536b\u89c6"
    core = groups.get(core_name, {"covered": 0, "channels": 0})
    previous_core = sum(group == core_name for group, _ in previous)
    enough_core = core["covered"] >= math.ceil(max(core["channels"], previous_core) * MIN_COVERAGE)
    stats = {"event": "scan_result", "upstream_urls": len(urls), "verified_urls": len(verified),
             "source_channels": len(channels), "previous_channels": previous_count,
             "covered_channels": covered, "minimum_channels": minimum, "groups": groups,
             "outcomes": dict(collections.Counter(outcomes.values())),
             "scan_seconds": round(time.monotonic() - started, 2)}
    print(json.dumps(stats), flush=True)
    if covered < minimum or not enough_core:
        raise ValueError("channel coverage safeguard rejected snapshot")
    validate(filtered)
    if dry_run:
        return stats
    publish(target, filtered)
    print(json.dumps({"event": "published", "bytes": len(filtered),
                      "sha256": hashlib.sha256(filtered).hexdigest()}), flush=True)
    return stats


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--target", type=Path, default=Path("/srv/tvbox-tv-playlist/result.txt"))
    parser.add_argument("--dry-run", action="store_true", help="verify the upstream but do not write the target")
    args = parser.parse_args()
    started = time.monotonic()
    available, pressure = resource_snapshot()
    if not has_capacity(available, pressure):
        print(json.dumps({"event": "deferred", "reason": "server_memory_pressure",
                          "available_kib": available, "memory_full_avg10": pressure,
                          "playlist": "keep_existing"}), flush=True)
        return 0
    request = urllib.request.Request(UPSTREAM, headers={"User-Agent": "TVBox-TV-Playlist/1.0"})
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            payload = response.read(MAX_BYTES + 1)
        update(args.target, payload, dry_run=args.dry_run)
    except (OSError, ValueError) as exc:
        # Avoid logging third-party URLs and query parameters from exceptions.
        print(f"sync failed ({type(exc).__name__}); keeping the last published playlist", flush=True)
        return 1
    print(json.dumps({"event": "finished", "dry_run": args.dry_run,
                      "total_seconds": round(time.monotonic() - started, 2)}), flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
