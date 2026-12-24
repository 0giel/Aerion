//! `aerion-server serve --public-host <host> [--listen 127.0.0.1:8080] [--data <dir>]`
//! `aerion-server backup [--data <dir>] [--keep 14]`: a dated copy of the database in
//! `<dir>/backups`, keeping the newest ones.

use std::net::SocketAddr;
use std::path::{Path, PathBuf};

use aerion_server::{app, badges, db};

const USAGE: &str = "usage:
  aerion-server serve --public-host <host> [--listen 127.0.0.1:8080] [--data ./data]
                     [--badges-url <url>] [--mojang <url>]   (both for test setups)
  aerion-server backup [--data ./data] [--keep 14]";

/// The value after `--name`, if given.
fn arg(args: &[String], name: &str) -> Option<String> {
    args.iter()
        .position(|a| a == name)
        .and_then(|i| args.get(i + 1).cloned())
}

fn main() {
    tracing_subscriber::fmt()
        .with_env_filter(
            tracing_subscriber::EnvFilter::try_from_default_env()
                .unwrap_or_else(|_| "info,tower_http=warn".into()),
        )
        .init();
    let args: Vec<String> = std::env::args().skip(1).collect();
    let data = PathBuf::from(arg(&args, "--data").unwrap_or_else(|| "./data".into()));
    let result = match args.first().map(String::as_str) {
        Some("serve") => serve(&args, &data),
        Some("backup") => backup(&args, &data),
        _ => Err(USAGE.to_owned()),
    };
    if let Err(e) = result {
        eprintln!("{e}");
        std::process::exit(2);
    }
}

fn serve(args: &[String], data: &Path) -> Result<(), String> {
    let host = arg(args, "--public-host").ok_or(USAGE)?;
    let listen: SocketAddr = arg(args, "--listen")
        .unwrap_or_else(|| "127.0.0.1:8080".into())
        .parse()
        .map_err(|e| format!("--listen: {e}"))?;
    std::fs::create_dir_all(data).map_err(|e| format!("{}: {e}", data.display()))?;
    let conn = db::open(&data.join("aerion.db")).map_err(|e| format!("database: {e}"))?;
    let mut config = app::Config::new(&host);
    if let Some(url) = arg(args, "--badges-url") {
        config.badges_url = url;
    }
    if let Some(url) = arg(args, "--mojang") {
        config.mojang = url;
    }
    let state = app::AppState::new(conn, config);

    let rt = tokio::runtime::Runtime::new().map_err(|e| e.to_string())?;
    rt.block_on(async move {
        let listener = tokio::net::TcpListener::bind(listen)
            .await
            .map_err(|e| format!("{listen}: {e}"))?;
        tracing::info!(%listen, %host, "Aerion server started");
        tokio::spawn(badges::keep_fresh(state.clone(), state.badges_url.clone()));
        axum::serve(
            listener,
            app::router(state).into_make_service_with_connect_info::<SocketAddr>(),
        )
        .with_graceful_shutdown(stopped())
        .await
        .map_err(|e| e.to_string())
    })
}

/// Ctrl+C, or systemd stopping the service.
async fn stopped() {
    let ctrl_c = tokio::signal::ctrl_c();
    #[cfg(unix)]
    {
        let mut term = tokio::signal::unix::signal(tokio::signal::unix::SignalKind::terminate())
            .expect("SIGTERM handler");
        tokio::select! { _ = ctrl_c => {}, _ = term.recv() => {} }
    }
    #[cfg(not(unix))]
    let _ = ctrl_c.await;
}

fn backup(args: &[String], data: &Path) -> Result<(), String> {
    let keep: usize = arg(args, "--keep")
        .unwrap_or_else(|| "14".into())
        .parse()
        .map_err(|e| format!("--keep: {e}"))?;
    let dir = data.join("backups");
    std::fs::create_dir_all(&dir).map_err(|e| format!("{}: {e}", dir.display()))?;
    let conn = db::open(&data.join("aerion.db")).map_err(|e| format!("database: {e}"))?;
    let name = format!("aerion-{}.db", aerion_server::auth::now());
    let to = dir.join(&name);
    db::backup(&conn, &to).map_err(|e| format!("backup: {e}"))?;
    // Names sort by time: drop all but the newest `keep`.
    let mut old: Vec<PathBuf> = std::fs::read_dir(&dir)
        .map_err(|e| e.to_string())?
        .filter_map(|e| e.ok().map(|e| e.path()))
        .filter(|p| p.extension().is_some_and(|x| x == "db"))
        .collect();
    old.sort();
    for p in old.iter().rev().skip(keep) {
        let _ = std::fs::remove_file(p);
    }
    println!("{}", to.display());
    Ok(())
}
