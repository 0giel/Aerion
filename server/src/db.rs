//! The database: one SQLite file. Every table that belongs to a player points at `accounts` with
//! `ON DELETE CASCADE`, so "delete my data" is one delete of the account row.

use std::path::Path;

use rusqlite::Connection;

/// Each entry moves the schema one version up; `PRAGMA user_version` says how far a file is.
/// Never edit an entry that has shipped: add a new one.
const MIGRATIONS: &[&str] = &[
    // 1: accounts and their sessions (only a hash of each session token is kept).
    "CREATE TABLE accounts (
        uuid TEXT PRIMARY KEY,
        name TEXT NOT NULL,
        created INTEGER NOT NULL,
        last_seen INTEGER NOT NULL
    );
    CREATE TABLE sessions (
        token_hash BLOB PRIMARY KEY,
        uuid TEXT NOT NULL REFERENCES accounts(uuid) ON DELETE CASCADE,
        created INTEGER NOT NULL,
        expires INTEGER NOT NULL
    );
    CREATE INDEX sessions_by_account ON sessions(uuid);",
    // 2: which of their badges a player shows (`none` = hidden); no row = the list's first.
    "CREATE TABLE badge_choices (
        uuid TEXT PRIMARY KEY REFERENCES accounts(uuid) ON DELETE CASCADE,
        badge TEXT NOT NULL,
        updated INTEGER NOT NULL
    );",
    // 3: friends, blocks, waiting messages, reports, bans. The other side of a friend row, a
    // block and a message has no foreign key: it may be someone who isn't here (yet), and a
    // block must outlive the blocked player deleting their account.
    "CREATE TABLE friends (
        owner TEXT NOT NULL REFERENCES accounts(uuid) ON DELETE CASCADE,
        other TEXT NOT NULL,
        created INTEGER NOT NULL,
        PRIMARY KEY (owner, other)
    );
    CREATE INDEX friends_by_other ON friends(other);
    CREATE TABLE blocks (
        owner TEXT NOT NULL REFERENCES accounts(uuid) ON DELETE CASCADE,
        other TEXT NOT NULL,
        created INTEGER NOT NULL,
        PRIMARY KEY (owner, other)
    );
    CREATE TABLE messages (
        id TEXT PRIMARY KEY,
        sender TEXT NOT NULL REFERENCES accounts(uuid) ON DELETE CASCADE,
        recipient TEXT NOT NULL,
        body TEXT NOT NULL,
        created INTEGER NOT NULL
    );
    CREATE INDEX messages_by_recipient ON messages(recipient, created);
    CREATE TABLE reports (
        id INTEGER PRIMARY KEY,
        reporter TEXT NOT NULL,
        reported TEXT NOT NULL,
        reason TEXT NOT NULL,
        messages TEXT NOT NULL,
        created INTEGER NOT NULL
    );
    CREATE TABLE bans (
        uuid TEXT PRIMARY KEY,
        reason TEXT NOT NULL,
        created INTEGER NOT NULL
    );",
    // 4: a running number for messages, so both friends list a talk in the same order (the
    // time alone is in seconds). Kept apart: a delivered message's row is deleted, and its
    // number must not be given out again.
    "ALTER TABLE messages ADD COLUMN seq INTEGER NOT NULL DEFAULT 0;
    UPDATE messages SET seq = rowid;
    CREATE TABLE message_seq (last INTEGER NOT NULL);
    INSERT INTO message_seq SELECT COALESCE(MAX(seq), 0) FROM messages;",
];

/// Forgets what has outlived its time: expired sessions, unanswered invites, undelivered
/// messages and old reports. Run every hour.
pub fn clean_up(conn: &Connection, now: i64) -> rusqlite::Result<()> {
    let days = |d: i64| now - d * 86_400;
    conn.execute("DELETE FROM sessions WHERE expires <= ?1", [now])?;
    conn.execute(
        "DELETE FROM friends AS f WHERE f.created < ?1
         AND NOT EXISTS (SELECT 1 FROM friends b WHERE b.owner = f.other AND b.other = f.owner)",
        [days(crate::friends::INVITE_DAYS)],
    )?;
    conn.execute(
        "DELETE FROM messages WHERE created < ?1",
        [days(crate::messages::KEEP_DAYS)],
    )?;
    conn.execute(
        "DELETE FROM reports WHERE created < ?1",
        [days(crate::moderation::KEEP_DAYS)],
    )?;
    Ok(())
}

/// Opens (or creates) the database and brings it to the newest schema.
pub fn open(path: &Path) -> rusqlite::Result<Connection> {
    let mut conn = Connection::open(path)?;
    // WAL: reads don't wait for writes; busy_timeout: a short wait instead of an error.
    conn.pragma_update(None, "journal_mode", "WAL")?;
    conn.pragma_update(None, "busy_timeout", 5000)?;
    conn.pragma_update(None, "foreign_keys", "ON")?;
    migrate(&mut conn)?;
    Ok(conn)
}

fn migrate(conn: &mut Connection) -> rusqlite::Result<()> {
    // The database's version is how many of the migrations it has had.
    let current: u32 = conn.pragma_query_value(None, "user_version", |r| r.get(0))?;
    for (version, sql) in (1u32..).zip(MIGRATIONS).skip(current as usize) {
        let tx = conn.transaction()?;
        tx.execute_batch(sql)?;
        tx.pragma_update(None, "user_version", version)?;
        tx.commit()?;
    }
    Ok(())
}

/// A consistent copy of the database into `to` while the server keeps running (`VACUUM INTO`,
/// never a plain file copy, which could catch a half-written page). Waiting messages are left
/// out: they are meant to live only until delivered, not for as long as the copies.
pub fn backup(conn: &Connection, to: &Path) -> rusqlite::Result<()> {
    conn.execute("VACUUM INTO ?1", [to.to_string_lossy()])?;
    let copy = Connection::open(to)?;
    let has_messages: bool = copy.query_row(
        "SELECT EXISTS(SELECT 1 FROM sqlite_master WHERE name = 'messages')",
        [],
        |r| r.get(0),
    )?;
    if has_messages {
        copy.execute("DELETE FROM messages", [])?;
        copy.execute("VACUUM", [])?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn migrates_once_and_keeps_foreign_keys_on() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("aerion.db");
        open(&path).unwrap();
        // Opening again doesn't run the migrations twice.
        let conn = open(&path).unwrap();
        let version: u32 = conn
            .pragma_query_value(None, "user_version", |r| r.get(0))
            .unwrap();
        assert_eq!(version as usize, MIGRATIONS.len());
        let fk: i64 = conn
            .pragma_query_value(None, "foreign_keys", |r| r.get(0))
            .unwrap();
        assert_eq!(fk, 1);
    }

    #[test]
    fn a_backup_opens_with_the_same_rows() {
        let dir = tempfile::tempdir().unwrap();
        let conn = open(&dir.path().join("aerion.db")).unwrap();
        conn.execute(
            "INSERT INTO accounts (uuid, name, created, last_seen) VALUES ('u', 'Steve', 1, 1)",
            [],
        )
        .unwrap();
        let copy = dir.path().join("copy.db");
        backup(&conn, &copy).unwrap();
        let restored = open(&copy).unwrap();
        let name: String = restored
            .query_row("SELECT name FROM accounts WHERE uuid = 'u'", [], |r| {
                r.get(0)
            })
            .unwrap();
        assert_eq!(name, "Steve");
    }

    #[test]
    fn waiting_messages_get_numbers_in_their_order() {
        let mut conn = Connection::open_in_memory().unwrap();
        for sql in &MIGRATIONS[..3] {
            conn.execute_batch(sql).unwrap();
        }
        conn.pragma_update(None, "user_version", 3).unwrap();
        conn.execute_batch(
            "INSERT INTO accounts (uuid, name, created, last_seen) VALUES ('a', 'A', 0, 0);
             INSERT INTO messages VALUES ('first', 'a', 'b', 'x', 1);
             INSERT INTO messages VALUES ('second', 'a', 'b', 'y', 1);",
        )
        .unwrap();
        migrate(&mut conn).unwrap();
        let get = |sql: &str| conn.query_row(sql, [], |r| r.get::<_, i64>(0)).unwrap();
        assert_eq!(get("SELECT seq FROM messages WHERE id = 'first'"), 1);
        assert_eq!(get("SELECT seq FROM messages WHERE id = 'second'"), 2);
        assert_eq!(get("SELECT last FROM message_seq"), 2);
    }
}
