#!/bin/sh
# Installs (or updates) the Aerion server on this machine. Run as root:
#   sudo ./install.sh <built aerion-server binary> <public host>
# Everything lives in /srv/aerion: bin/ (root's), data/ (the database and its backups, the only
# place the server may write). Moving to another machine = this script there + data/ copied over.
set -eu

BIN=${1:?usage: install.sh <binary> <public host>}
HOST=${2:?usage: install.sh <binary> <public host>}
ROOT=/srv/aerion

id aerion >/dev/null 2>&1 || useradd --system --home-dir "$ROOT" --no-create-home --shell /usr/sbin/nologin aerion
install -d -o root -g root -m 755 "$ROOT" "$ROOT/bin"
install -d -o aerion -g aerion -m 700 "$ROOT/data"
install -o root -g root -m 755 "$BIN" "$ROOT/bin/aerion-server.new"
mv "$ROOT/bin/aerion-server.new" "$ROOT/bin/aerion-server"

# Shared sandbox for both services: the server sees almost nothing of the system.
HARDEN="User=aerion
Group=aerion
NoNewPrivileges=yes
ProtectSystem=strict
ReadWritePaths=$ROOT/data
ProtectHome=yes
PrivateTmp=yes
PrivateDevices=yes
ProtectKernelTunables=yes
ProtectKernelModules=yes
ProtectControlGroups=yes
RestrictSUIDSGID=yes
LockPersonality=yes
RestrictAddressFamilies=AF_INET AF_INET6 AF_UNIX
CapabilityBoundingSet=
UMask=0077"

cat > /etc/systemd/system/aerion-server.service <<UNIT
[Unit]
Description=Aerion server (sign-in, badges, friends' chat)
After=network-online.target
Wants=network-online.target

[Service]
ExecStart=$ROOT/bin/aerion-server serve --public-host $HOST --listen 127.0.0.1:8080 --data $ROOT/data
Restart=on-failure
RestartSec=3
$HARDEN

[Install]
WantedBy=multi-user.target
UNIT

cat > /etc/systemd/system/aerion-backup.service <<UNIT
[Unit]
Description=Aerion server: copy of the database

[Service]
Type=oneshot
ExecStart=$ROOT/bin/aerion-server backup --data $ROOT/data --keep 14
$HARDEN
UNIT

cat > /etc/systemd/system/aerion-backup.timer <<UNIT
[Unit]
Description=Aerion server: daily copy of the database

[Timer]
OnCalendar=*-*-* 04:30
Persistent=true

[Install]
WantedBy=timers.target
UNIT

# The placeholder page from the first setup used the same port.
if systemctl list-unit-files aerion-web.service >/dev/null 2>&1; then
    systemctl disable --now aerion-web.service >/dev/null 2>&1 || true
fi
systemctl daemon-reload
systemctl enable aerion-backup.timer >/dev/null
systemctl start aerion-backup.timer
systemctl enable aerion-server.service >/dev/null
systemctl restart aerion-server.service
echo "Aerion server installed for https://$HOST/"
