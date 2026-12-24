#!/bin/sh
# Keeps a second copy of the server's database away from the server's own disk: fetches the
# newest daily copy over SSH, checks it opens, and keeps the newest ones. Run on another
# computer (e.g. from a systemd user timer):
#   pull-backup.sh <ssh host> <folder> [how many to keep, default 30]
# The SSH user needs sudo without a password on the server (the copies belong to `aerion`).
set -eu
umask 077   # the copies will hold players' data

SSH=${1:?usage: pull-backup.sh <ssh host> <folder> [keep]}
DIR=${2:?usage: pull-backup.sh <ssh host> <folder> [keep]}
KEEP=${3:-30}
mkdir -p "$DIR"

NAME=$(ssh -o BatchMode=yes "$SSH" 'sudo -n ls -1 /srv/aerion/data/backups' | grep -E '^aerion-[0-9]+\.db$' | sort | tail -1)
[ -n "$NAME" ] || { echo "no copy on the server yet" >&2; exit 1; }
[ -f "$DIR/$NAME" ] && { echo "already have $NAME"; exit 0; }

ssh -o BatchMode=yes "$SSH" "sudo -n cat /srv/aerion/data/backups/$NAME" > "$DIR/$NAME.part"
# A copy that doesn't open is no copy.
python3 -c 'import sqlite3,sys; c=sqlite3.connect(sys.argv[1]); assert c.execute("pragma integrity_check").fetchone()[0]=="ok"' "$DIR/$NAME.part" \
    || { rm -f "$DIR/$NAME.part"; echo "$NAME is damaged" >&2; exit 1; }
mv "$DIR/$NAME.part" "$DIR/$NAME"

ls -1 "$DIR" | grep -E '^aerion-[0-9]+\.db$' | sort -r | tail -n +"$((KEEP + 1))" | while read -r old; do rm -f "$DIR/$old"; done
# Also by age: what a player deleted must be gone from the copies within 30 days.
find "$DIR" -maxdepth 1 -name 'aerion-*.db' -mtime +30 -delete
echo "saved $NAME"
