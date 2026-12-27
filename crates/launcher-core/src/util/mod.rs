pub mod archive;
pub mod fs;
pub mod hash;
pub mod image;
pub mod jwt;
pub mod mutf8;
pub mod names;
pub mod nbt;
pub mod process;
pub mod sys;

/// Run blocking work (disk, archives) off the async threads.
pub async fn blocking<T: Send + 'static>(
    f: impl FnOnce() -> crate::Result<T> + Send + 'static,
) -> crate::Result<T> {
    tokio::task::spawn_blocking(f)
        .await
        .map_err(|e| crate::Error::Invalid(e.to_string()))?
}

pub fn now_secs() -> i64 {
    chrono::Utc::now().timestamp()
}

pub fn now_millis() -> i64 {
    chrono::Utc::now().timestamp_millis()
}

/// Java's `UUID.nameUUIDFromBytes`: the same bytes always give the same id.
pub fn java_uuid(name: &[u8]) -> uuid::Uuid {
    use md5::Digest;
    let mut bytes = [0u8; 16];
    bytes.copy_from_slice(&md5::Md5::digest(name));
    uuid::Builder::from_md5_bytes(bytes).into_uuid()
}

/// UNIX seconds of a file time (0 before 1970).
pub fn unix_secs(t: std::time::SystemTime) -> i64 {
    t.duration_since(std::time::UNIX_EPOCH)
        .map_or(0, |d| d.as_secs() as i64)
}
