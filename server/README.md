# Aerion server

A small HTTP service the launcher talks to: sign-in with the Minecraft account, the badge each
player shows, and friends' chat. One Rust program with one SQLite file. It is not in the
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

## Friends and chat

All with a session; UUIDs without dashes.

- `GET /v1/friends` → `{friends, incoming, outgoing, blocked}`. Each of `friends` has `online`. `PUT /v1/friends/{uuid}` invites,
  or accepts an invite (both sides added = friends); `DELETE` ends it, takes an invite back or
  turns one down. Invites may name players who were never here; the answer is always the same.
  Unanswered invites go after 30 days. At most 50 waiting invites and 200 friends.
- `PUT`/`DELETE /v1/blocks/{uuid}`: a block removes the friendship, invites and waiting messages
  both ways; the blocked player's invites then reach nobody. A block outlives the blocked player
  deleting their account.
- `POST /v1/messages {id, to, text}`: only to a friend (checked in the same transaction), up to
  2000 characters, 30 a minute, 500 waiting per sender. `id` comes from the launcher, so a resend
  is the same message. `GET /v1/messages` hands out what waits (oldest first, 200 at a time);
  `POST /v1/messages/ack {ids}` after the launcher has saved them, and only then are they
  deleted. Undelivered messages go after 30 days. Backups never contain messages. Message text is
  never logged. Messages are not end-to-end encrypted.
- `GET /v1/live`: a one-way stream (server-sent events) of hints, `message` and `friends`,
  with a comment every 25 s. The launcher opens it first and then fetches, so nothing slips in
  between. At most 3 per account and 500 in all; they end on sign-out, "delete my data" and
  when the server stops.
- While that stream is open the player is **online** for their friends (both sides added, nobody
  else); `GET /v1/live?hidden=true` keeps it to themselves. Coming online and leaving send the
  friends a `friends` hint; who comes back within 30 s never left. It is only in memory.
- `POST /v1/reports {uuid, reason, messages}`: the reporter attaches the messages (the server
  doesn't keep delivered ones). At most 20 a day; kept 180 days.

The owner reads reports and bans on the server:

```sh
sudo -u aerion /srv/aerion/bin/aerion-server reports --data /srv/aerion/data
sudo -u aerion /srv/aerion/bin/aerion-server ban <uuid> "<reason>" --data /srv/aerion/data
sudo -u aerion /srv/aerion/bin/aerion-server unban <uuid> --data /srv/aerion/data
```

A banned UUID can't sign in or use a session. An hourly clean-up removes expired sessions,
invites, messages and old reports.

## Code

| File | What it holds |
|---|---|
| `src/main.rs` | `serve` and `backup` commands |
| `src/app.rs` | Routes, limits, `Config` |
| `src/auth.rs` | Sign-in, sessions, the `Player` extractor, UUID forms |
| `src/badges.rs` | The badge list and players' choices |
| `src/friends.rs` | Invites, friendships, blocks |
| `src/messages.rs` | Waiting messages |
| `src/live.rs` | The hint stream |
| `src/moderation.rs` | Reports and bans |
| `src/mojang.rs` | The `hasJoined` call |
| `src/db.rs` | Opening the database, migrations (add a new entry to `MIGRATIONS`, never edit an old one), backup |
| `src/limits.rs` | Rate limits, the client's address |
| `src/error.rs` | Error answers |
| `tests/login.rs`, `tests/badges.rs`, `tests/chat.rs` | The whole sign-in against a stand-in Mojang, badge choices, friends and chat (`tests/common` sets them up) |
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
(the owner's computer runs it from an hourly systemd user timer: a copy already there is not
fetched again, and a try that fails, with either machine off, is made again an hour later).

To move to another machine, run `deploy.sh` against it and copy `/srv/aerion/data` over.
Restore = stop the service, put a copy from `data/backups/` in place of `data/aerion.db`
(owned by `aerion`, delete `aerion.db-wal`/`-shm`), and start the service again.
