# Aerion server

A small HTTP service the launcher talks to: sign-in with the Minecraft account and the badge each
player shows; friends and chat are the next stages. One Rust program with one SQLite file. It is not in the
launcher's Cargo workspace, so it builds and is checked on its own (CI job "Aerion server").

## Sign-in (API v1)

The player proves they own a Minecraft account the same way joining a server does, so the
server never sees a Microsoft or Minecraft token:

1. `POST /v1/login/start` → `{nonce}`: single use, valid 2 minutes.
2. The launcher works out the server id itself: the first 40 hex digits of
   SHA-256(`aerion-login-v1|<host>|<nonce>`) (`auth::server_id`), and tells Mojang
   "joined" with it, as the game does when joining a server.
3. `POST /v1/login/finish {name, nonce}`: the server asks Mojang's `hasJoined`. Only a yes from
   Mojang gives the player's UUID. The answer is `{token, uuid, name, expires}`. Only the
   token's SHA-256 is stored, and a session lasts 30 days.
4. Then `Authorization: Bearer <token>`: `GET /v1/me`, `POST /v1/logout` (ends this session),
   `DELETE /v1/me` ("delete my data": the account and all its sessions).

`GET /v1/status` → `{service, version, api}`. Errors are `{error: <code>}`: `unauthorized`,
`too_many`, `mojang_down`, `unavailable`, `internal`, or a reason for a bad request (such as
`bad_name`, `not_your_badge`).

## Badges

Who has which badges stays in `data/badges.json` in the repository (fetched every 10 minutes,
the last good copy kept). The server only keeps which one a player shows:

- `PUT /v1/me/badge {badge}`: one of the player's own badges, `none` (hidden for everyone) or
  `auto` (the list's first, the saved choice removed).
- `GET /v1/badges` (public, cached a minute): `{choices: {uuid without dashes: badge or "none"}}`,
  only choices that still match the list.

The launcher puts the chosen badge first in the files it writes for the mod, so every version
of the mod shows it without knowing about this server.

Limits: requests up to 16 KB and 20 s, at most 64 at once. Sign-in is limited to 30 a minute
per address. The address is loose on purpose, as many players share one behind mobile networks.
Signed-in requests are limited to 120 a minute per account. The address comes from
`X-Forwarded-For` only when the request arrives from this machine (the HTTPS proxy in front).

## Code

| File | What it holds |
|---|---|
| `src/main.rs` | `serve` and `backup` commands |
| `src/app.rs` | Routes, limits, `Config` |
| `src/auth.rs` | Sign-in, sessions, the `Player` extractor, UUID forms |
| `src/badges.rs` | The badge list and players' choices |
| `src/mojang.rs` | The `hasJoined` call |
| `src/db.rs` | Opening the database, migrations (add a new entry to `MIGRATIONS`, never edit an old one), backup |
| `src/limits.rs` | Rate limits, the client's address |
| `src/error.rs` | Error answers |
| `tests/login.rs`, `tests/badges.rs` | The whole sign-in against a stand-in Mojang, badge choices (`tests/common` sets them up) |
| `deploy/` | `deploy.sh` (from a developer's computer) and `install.sh` (on the server) |

```sh
cd server && cargo fmt --check && cargo clippy --all-targets -- -D warnings && cargo test
```

## Running it

The server listens on `127.0.0.1:8080`. An HTTPS proxy in front makes it public (now Tailscale
Funnel, `tailscale funnel --bg 8080`). From the repository root:

```sh
server/deploy/deploy.sh <ssh host> <public host>
```

This copies `server/` over SSH, builds it there (needs rustup and build-essential) and runs
`install.sh`. That script:

- makes the system user `aerion`;
- puts the program in `/srv/aerion/bin` (owned by root) and the data in `/srv/aerion/data`,
  the only place the service may write;
- sets up the systemd services `aerion-server` and `aerion-backup` (a timer, daily at 04:30,
  keeps 14 copies in `data/backups`).

A second copy away from the server's disk: `deploy/pull-backup.sh <ssh host> <folder> [keep]`
on another computer fetches the newest daily copy, checks that it opens and keeps the newest 30
(the owner's computer runs it from a daily systemd user timer).

To move to another machine, run `deploy.sh` against it and copy `/srv/aerion/data` over.
Restore = stop the service, put a copy from `data/backups/` in place of `data/aerion.db`
(owned by `aerion`, delete `aerion.db-wal`/`-shm`), and start the service again.
