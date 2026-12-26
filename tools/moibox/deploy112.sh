#!/bin/sh
# Run as root (or via sudo) on the moibox host after uploading the patched server:
#   /tmp/hq-server-112.mjs
set -e
STAMP=$(date +%H%M%S)
BACKUP=/opt/hongqilink/server.mjs.bak-112-$STAMP
cp -a /opt/hongqilink/server.mjs "$BACKUP"
cp /tmp/hq-server-112.mjs /opt/hongqilink/server.mjs
chmod 644 /opt/hongqilink/server.mjs
chmod 600 /opt/hongqilink/attest.key 2>/dev/null || true
if ! /opt/hongqilink/node --check /opt/hongqilink/server.mjs; then
  cp -a "$BACKUP" /opt/hongqilink/server.mjs
  echo "syntax check failed, rolled back" >&2
  exit 1
fi
systemctl restart hongqilink
sleep 2
if ! systemctl is-active --quiet hongqilink; then
  cp -a "$BACKUP" /opt/hongqilink/server.mjs
  systemctl restart hongqilink
  echo "service failed, rolled back" >&2
  exit 1
fi
echo "deployed 1.0.12-web attest v2; backup=$BACKUP"
curl -fsS --max-time 15 'https://moibox.fnos.net/hqapi/api/hq/ping'
echo