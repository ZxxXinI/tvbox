#!/usr/bin/env python3
"""Fetch a public channel list and atomically publish the last valid snapshot."""

import argparse
import os
import re
import tempfile
import urllib.request
from pathlib import Path

UPSTREAM = "https://raw.githubusercontent.com/yanghanhanyingshi/iptv/main/result.txt"
MAX_BYTES = 2 * 1024 * 1024
CHANNEL = re.compile(r"^[^,\r\n]+,\s*https?://\S+", re.IGNORECASE | re.MULTILINE)
GROUP = re.compile(r"^[^,\r\n]+,\s*#genre#\s*$", re.IGNORECASE | re.MULTILINE)


def validate(payload):
    if not payload or len(payload) > MAX_BYTES:
        raise ValueError("unexpected playlist size")
    text = payload.decode("utf-8-sig").replace("\r\n", "\n").strip()
    if text.startswith("<") or "\x00" in text or not GROUP.search(text):
        raise ValueError("expected a grouped TXT playlist")
    count = len(CHANNEL.findall(text))
    if count < 3:
        raise ValueError("too few HTTP(S) channel entries")
    return (text + "\n").encode("utf-8-sig"), count


def publish(target, payload):
    fd, tmp = tempfile.mkstemp(prefix=".result-", dir=target.parent)
    try:
        with os.fdopen(fd, "wb") as stream:
            stream.write(payload)
            stream.flush()
            os.fsync(stream.fileno())
        os.chmod(tmp, 0o644)
        os.replace(tmp, target)
    finally:
        Path(tmp).unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--target", type=Path, default=Path("/srv/tvbox-tv-playlist/result.txt"))
    args = parser.parse_args()
    request = urllib.request.Request(UPSTREAM, headers={"User-Agent": "TVBox-TV-Playlist/1.0"})
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            payload, count = validate(response.read(MAX_BYTES + 1))
        publish(args.target, payload)
    except (OSError, ValueError) as exc:
        raise SystemExit(f"sync failed; keeping previous playlist ({type(exc).__name__})") from None
    print(f"published channel entries={count} bytes={len(payload)}")


if __name__ == "__main__":
    main()
