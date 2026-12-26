#!/bin/sh
set -e
DIR=/opt/hongqilink
DEST=$DIR/backups
TS=$(date +%Y%m%d-%H%M%S)
mkdir -p "$DEST"
chmod 750 "$DEST"
chown root:1001 "$DEST" 2>/dev/null || true
cd "$DIR"
FILES="update.json history.json feedback.json attest-devices.json attest-revocations.json attest-metrics.json rate-limits.json server.env"
TAR="$DEST/hqlink-data-$TS.tar.gz"
FOUND=""
for f in $FILES; do [ -f "$f" ] && FOUND="$FOUND $f"; done
tar czf "$TAR" $FOUND attest-ed25519.pub attest-ed25519-next.pub 2>/dev/null || true
chmod 640 "$TAR"
chown root:1001 "$TAR" 2>/dev/null || true
ls -1t "$DEST"/hqlink-data-*.tar.gz 2>/dev/null | tail -n +15 | xargs -r rm -f
echo "$TAR"