#!/bin/sh
# From a developer's computer: copies server/ to the server over SSH, builds it there and
# installs it. Usage (from the repository root):
#   server/deploy/deploy.sh <ssh host> <public host>
# The server needs Rust (rustup) and a C compiler (build-essential) for the bundled SQLite.
set -eu

SSH=${1:?usage: deploy.sh <ssh host> <public host>}
HOST=${2:?usage: deploy.sh <ssh host> <public host>}
DIR=$(cd "$(dirname "$0")/.." && pwd)

tar -C "$DIR" --exclude=./target -czf - . | ssh "$SSH" 'rm -rf ~/aerion-server-src && mkdir -p ~/aerion-server-src && tar -C ~/aerion-server-src -xzf -'
ssh "$SSH" ". ~/.cargo/env && cd ~/aerion-server-src && cargo build --release --locked -q && sudo sh deploy/install.sh target/release/aerion-server '$HOST'"
