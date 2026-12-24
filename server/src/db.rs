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
];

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
    let current: usize = conn.pragma_query_value(None, "user_version", |r| r.get(0))?;
    for (i, sql) in MIGRATIONS.iter().enumerate().skip(current) {
        let tx = conn.transaction()?;
        tx.execute_batch(sql)?;
        tx.pragma_update(None, "user_version", i + 1)?;
        tx.commit()?;
    }
    Ok(())
}

/// A consistent copy of the database into `to` while the server keeps running (`VACUUM INTO`,
/// never a plain file copy, which could catch a half-written page).
pub fn backup(conn: &Connection, to: &Path) -> rusqlite::Result<()> {
    conn.execute("VACUUM INTO ?1", [to.to_string_lossy()])?;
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
        let version: usize = conn
            .pragma_query_value(None, "user_version", |r| r.get(0))
            .unwrap();
        assert_eq!(version, MIGRATIONS.len());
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
}
