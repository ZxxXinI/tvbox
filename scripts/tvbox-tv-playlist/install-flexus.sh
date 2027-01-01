#!/usr/bin/env bash
# Run from this directory on Flexus as root. The Azure service is not touched.
set -euo pipefail
cd -- "$(dirname -- "$0")"
conf=/etc/caddy/Caddyfile
if [ "$(id -u)" -ne 0 ]; then echo 'Requires root' >&2; exit 1; fi
if grep -Fq 'handle /tvbox/result.txt' "$conf"; then
  echo 'TV playlist route already exists; inspect it before changing Caddy' >&2
  exit 1
fi
if ! id tvbox-tv-list >/dev/null 2>&1; then
  useradd --system --user-group --no-create-home --shell /usr/sbin/nologin tvbox-tv-list
fi
install -d -m 0755 /opt/tvbox-tv-playlist
install -d -o tvbox-tv-list -g tvbox-tv-list -m 0755 /srv/tvbox-tv-playlist
install -m 0644 sync.py sync_hls.py hls_health.py /opt/tvbox-tv-playlist/
install -m 0644 tvbox-tv-playlist.service tvbox-tv-playlist.timer /etc/systemd/system/
systemd-analyze verify /etc/systemd/system/tvbox-tv-playlist.service /etc/systemd/system/tvbox-tv-playlist.timer
systemctl daemon-reload
systemctl start tvbox-tv-playlist.service
runuser -u caddy -- test -r /srv/tvbox-tv-playlist/result.txt

backup="$conf.before-tvbox-tv-$(date -u +%Y%m%dT%H%M%SZ)"
cp -p -- "$conf" "$backup"
candidate=$(mktemp /etc/caddy/.tvbox-tv-playlist.XXXXXX)
trap 'rm -- "$candidate"' EXIT
python3 - "$conf" "$candidate" <<'PY'
from pathlib import Path
import sys
src, candidate = map(Path, sys.argv[1:])
text = src.read_text()
anchor = '  handle /tvbox/sources.json {'
if text.count(anchor) != 1:
    sys.exit('Expected exactly one existing TVBox catalog route; no Caddy change made')
route = '''  handle /tvbox/result.txt {
    root * /srv/tvbox-tv-playlist
    rewrite * /result.txt
    header Cache-Control "no-cache"
    header Content-Type "text/plain; charset=utf-8"
    header X-Content-Type-Options "nosniff"
    file_server
  }
'''
candidate.write_text(text.replace(anchor, route + anchor, 1))
PY
caddy validate --adapter caddyfile --config "$candidate"
chmod --reference="$conf" "$candidate"
chown --reference="$conf" "$candidate"
mv -T -- "$candidate" "$conf"
trap - EXIT
if ! systemctl reload caddy || ! curl -fsS --max-time 8 -o /dev/null http://127.0.0.1/tvbox/result.txt; then
  cp -p -- "$backup" "$conf"
  systemctl reload caddy
  echo "Caddy rolled back: $backup" >&2
  exit 1
fi
systemctl enable --now tvbox-tv-playlist.timer
printf 'Caddy backup: %s\n' "$backup"
systemctl list-timers tvbox-tv-playlist.timer --no-pager
