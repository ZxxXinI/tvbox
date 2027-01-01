#!/bin/sh
set -eu
umask 077
lineage=/var/lib/tvbox-feedback-certbot/config/live/120.46.147.127
target=/etc/caddy/tvbox-feedback-tls
[ "${RENEWED_LINEAGE:-}" = "$lineage" ] || {
    printf '%s\n' 'Unexpected feedback certificate lineage; refusing to deploy' >&2
    exit 1
}
install -d -o root -g caddy -m 0750 "$target"
openssl x509 -in "$lineage/fullchain.pem" -noout -checkend 86400 -checkip 120.46.147.127
cert_public=$(openssl x509 -in "$lineage/fullchain.pem" -pubkey -noout)
key_public=$(openssl pkey -in "$lineage/privkey.pem" -pubout)
[ "$cert_public" = "$key_public" ]
install -o root -g caddy -m 0640 "$lineage/fullchain.pem" "$target/fullchain.pem.next"
install -o root -g caddy -m 0640 "$lineage/privkey.pem" "$target/privkey.pem.next"
mv -f "$target/fullchain.pem.next" "$target/fullchain.pem"
mv -f "$target/privkey.pem.next" "$target/privkey.pem"
if [ "${1:-}" != "--initial" ]; then
    caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile
    systemctl reload caddy
fi
