//! Aerion desktop app: Tauri shell around `launcher_core`.

mod badge_sync;
mod chat;
mod commands;
mod content_watch;
mod game_chat;
mod game_mods;
mod game_skins;
mod games;
mod media_server;
mod panorama;
mod pictures;
pub mod platform;
mod presence;
mod protocols;
mod quit;
mod settings;
mod state;
mod tasks;
mod themes;
mod tray;
mod watchdog;

use tauri::{AppHandle, Manager, WindowEvent};
use tauri_plugin_window_state::StateFlags;
use tauri_specta::{Builder, ErrorHandlingMode, collect_commands, collect_events};

use crate::state::AppState;

pub fn specta_builder() -> Builder<tauri::Wry> {
    use commands::{accounts, app, badges, chat as chat_cmd, instances, launch, mods, versions};
    Builder::<tauri::Wry>::new()
        .commands(collect_commands![
            app::app_info,
            app::computer_info,
            app::linux_tools,
            app::get_settings,
            app::default_settings,
            app::auto_java_plan,
            app::theme_media_base,
            app::change_settings,
            app::export_settings,
            app::import_settings,
            app::lookup_player,
            app::parse_friend_address,
            app::perf_sessions,
            app::clear_perf_sessions,
            app::open_folder,
            app::frontend_log,
            app::startup_issues,
            app::resolve_startup_issues,
            app::play_stats,
            app::play_history,
            app::recent_places,
            app::perf_snapshot,
            versions::list_game_versions,
            versions::list_loader_versions,
            versions::list_java,
            versions::test_jvm_args,
            accounts::get_accounts,
            badges::my_badges,
            badges::set_my_badge,
            chat_cmd::chat_state,
            chat_cmd::chat_invite,
            chat_cmd::chat_accept,
            chat_cmd::chat_remove,
            chat_cmd::chat_block,
            chat_cmd::chat_history,
            chat_cmd::chat_send,
            chat_cmd::chat_read,
            chat_cmd::chat_report,
            chat_cmd::server_data_known,
            chat_cmd::delete_server_data,
            accounts::service_status,
            accounts::login_microsoft,
            accounts::cancel_login,
            accounts::device_code_begin,
            accounts::device_code_complete,
            accounts::add_offline_account,
            accounts::remove_account,
            accounts::select_account,
            instances::list_instances,
            instances::get_instance,
            instances::create_instance,
            instances::update_instance,
            instances::delete_instance,
            instances::storage_report,
            instances::clean_instance,
            instances::clean_launcher,
            instances::set_instance_favorite,
            instances::set_instance_icon,
            instances::import_instance_icon,
            instances::set_instance_banner,
            instances::import_instance_banner,
            instances::move_instance_game_dir,
            instances::detect_external_instances,
            instances::inspect_external_folder,
            instances::import_external,
            instances::clone_instance,
            instances::instance_groups,
            instances::create_shortcut,
            instances::verify_instance,
            instances::update_horizon,
            instances::horizon_available,
            instances::import_pack,
            instances::pack_unverified_files,
            instances::export_instance,
            instances::list_game_dir,
            launch::launch_instance,
            launch::join_server,
            launch::join_world,
            launch::restart_instance,
            launch::mods_changed_while_running,
            launch::stop_instance,
            launch::running_games,
            launch::game_logs,
            launch::clear_game_logs,
            mods::search_projects,
            mods::get_project,
            mods::get_projects,
            mods::get_project_versions,
            mods::get_categories,
            mods::plan_content_install,
            mods::install_content,
            mods::boost_pack,
            mods::boost_status,
            mods::install_boost_pack,
            mods::install_shared_content,
            commands::worlds::set_video,
            mods::list_content,
            mods::set_content_enabled,
            mods::remove_content,
            mods::identify_content,
            mods::check_content_updates,
            mods::check_mod_health,
            mods::set_content_pinned,
            mods::find_replacements,
            mods::content_update_counts,
            mods::pending_content_updates,
            mods::apply_content_updates,
            mods::undo_content_update,
            mods::instance_upgrade_plan,
            mods::upgrade_instance,
            mods::apply_all_content_updates,
            mods::list_content_backups,
            mods::bisect_status,
            mods::bisect_start,
            mods::bisect_answer,
            mods::bisect_finish,
            mods::add_content_files,
            mods::install_modpack,
            mods::curseforge_status,
            mods::set_curseforge_key,
            commands::worlds::list_worlds,
            commands::worlds::world_datapacks,
            commands::worlds::set_datapack_worlds,
            commands::worlds::share_game_log,
            commands::worlds::list_world_backups,
            commands::worlds::backup_world,
            commands::worlds::restore_world_backup,
            commands::worlds::delete_world_backup,
            commands::cloud::cloud_status,
            commands::cloud::cloud_connect,
            commands::cloud::cloud_cancel_connect,
            commands::cloud::cloud_disconnect,
            commands::cloud::cloud_set_options,
            commands::cloud::cloud_worlds,
            commands::cloud::cloud_overview,
            commands::cloud::cloud_set_instance,
            commands::cloud::cloud_space,
            commands::cloud::cloud_set_world,
            commands::cloud::cloud_upload,
            commands::cloud::cloud_backups,
            commands::cloud::cloud_restore,
            commands::cloud::cloud_delete,
            commands::worlds::list_screenshots,
            commands::worlds::delete_screenshot,
            commands::worlds::open_screenshot,
            commands::worlds::list_servers,
            commands::worlds::add_server,
            commands::worlds::remove_server,
            commands::worlds::server_status,
            commands::worlds::list_settings_files,
            commands::worlds::copy_settings_files,
            commands::worlds::save_options_template,
            commands::worlds::all_screenshots,
            commands::worlds::reveal_screenshot,
            commands::worlds::save_screenshot_copy,
            commands::worlds::list_schematics,
            commands::worlds::add_schematics,
            commands::worlds::delete_schematic,
            commands::worlds::reveal_schematic,
            commands::worlds::key_bindings,
            commands::worlds::set_key_bindings,
            commands::worlds::shared_options_differ,
            commands::worlds::set_instance_shared_options,
            commands::worlds::share_instance_options,
            commands::worlds::options_template,
            commands::worlds::clear_options_template,
            commands::skins::list_skins,
            commands::skins::add_skin,
            commands::skins::skin_png,
            commands::skins::add_skin_png,
            commands::skins::save_account_skin,
            commands::skins::update_skin,
            commands::skins::delete_skin,
            commands::skins::apply_skin,
            commands::skins::reset_skin,
            commands::skins::account_capes,
            commands::skins::set_cape,
            commands::skins::list_outfits,
            commands::skins::save_outfit,
            commands::skins::delete_outfit,
            commands::themes::list_user_themes,
            commands::themes::set_game_theme,
            commands::themes::video_frames_ready,
            commands::themes::begin_video_frames,
            commands::themes::save_video_frame,
            commands::themes::finish_video_frames,
            commands::themes::get_hud_config,
            commands::themes::save_hud_config,
            commands::themes::switch_hud_profile,
            commands::themes::save_user_theme,
            commands::themes::delete_user_theme,
            commands::themes::add_theme_asset,
            commands::themes::export_theme,
            commands::themes::import_theme,
            commands::updates::check_app_update,
            commands::updates::install_app_update,
            commands::updates::download_app_update,
            commands::themes::gallery_themes,
            commands::themes::install_gallery_theme,
            commands::tasks::list_tasks,
            commands::tasks::cancel_task,
            commands::tasks::dismiss_task,
            crate::tray::set_tray_labels,
            crate::watchdog::ui_heartbeat,
            crate::watchdog::ui_recovered,
            crate::quit::answer_quit,
        ])
        .events(collect_events![
            crate::tasks::TaskEvent,
            crate::games::GameStateEvent,
            crate::games::GameLogEvent,
            crate::themes::ThemesChangedEvent,
            crate::themes::GameThemeRequestEvent,
            crate::themes::GameThemeCodeEvent,
            crate::commands::updates::AppUpdateProgressEvent,
            crate::content_watch::ContentUpdatesEvent,
            crate::tray::TrayOpenEvent,
            crate::chat::ChatEvent,
            crate::settings::SettingsEvent,
            crate::quit::QuitAskedEvent,
        ])
        .error_handling(ErrorHandlingMode::Throw)
        .dangerously_cast_bigints_to_number()
}

/// Write `src/lib/bindings.ts` (debug builds do this on start; CI checks it is up to date).
pub fn export_bindings(path: &std::path::Path) {
    specta_builder()
        .export(
            specta_typescript::Typescript::default().header(
                "// Generated by tauri-specta from src-tauri. Do not edit.\n// @ts-nocheck",
            ),
            path,
        )
        .expect("export TypeScript bindings");
}

fn init_tracing() {
    use tracing_subscriber::prelude::*;
    let default = if cfg!(debug_assertions) {
        "info,aerion_lib=debug,launcher_core=debug"
    } else {
        "info"
    };
    let filter =
        tracing_subscriber::EnvFilter::try_from_default_env().unwrap_or_else(|_| default.into());
    let file_layer = launcher_core::paths::Paths::detect().ok().and_then(|p| {
        std::fs::create_dir_all(p.logs_dir()).ok()?;
        let appender = tracing_appender::rolling::RollingFileAppender::builder()
            .rotation(tracing_appender::rolling::Rotation::DAILY)
            .filename_prefix("aerion")
            .filename_suffix("log")
            .max_log_files(7)
            .build(p.logs_dir())
            .ok()?;
        let (writer, guard) = tracing_appender::non_blocking(appender);
        // Keep the writer alive for the whole process.
        std::mem::forget(guard);
        Some(
            tracing_subscriber::fmt::layer()
                .with_ansi(false)
                .with_writer(writer),
        )
    });
    let _ = tracing_subscriber::registry()
        .with(filter)
        .with(tracing_subscriber::fmt::layer().with_writer(std::io::stderr))
        .with(file_layer)
        .try_init();
}

pub(crate) fn show_main(app: &AppHandle) {
    let Some(w) = app.get_webview_window("main") else {
        return;
    };
    // Some X11 window managers (Mutter) ignore de-iconify requests; re-mapping a hidden
    // window always brings it back un-minimized.
    if w.is_minimized().unwrap_or(false) {
        let _ = w.hide();
    }
    let _ = w.show();
    let _ = w.unminimize();
    let _ = w.set_focus();
}

/// `--launch <instance id>` (desktop shortcuts).
fn launch_arg(args: &[String]) -> Option<String> {
    args.iter()
        .position(|a| a == "--launch")
        .and_then(|i| args.get(i + 1))
        .cloned()
}

fn handle_launch_arg(app: &AppHandle, args: &[String]) {
    if let Some(id) = launch_arg(args) {
        let app = app.clone();
        tauri::async_runtime::spawn(async move {
            let state = app.state::<AppState>();
            if let Err(e) = commands::launch::start_launch(&app, &state, id, None, None).await {
                tracing::warn!(error = %e.message, "launch from shortcut failed");
                show_main(&app);
            }
        });
    }
}

/// Debug builds only: evaluates the file's contents in the main webview whenever it changes, so
/// UI flows can be scripted without driving the mouse. Results come back via the console mirror.
#[cfg(debug_assertions)]
fn dev_eval(app: AppHandle, file: std::path::PathBuf) {
    tauri::async_runtime::spawn(async move {
        let mtime = || std::fs::metadata(&file).and_then(|m| m.modified()).ok();
        // Only changes made after start-up are evaluated.
        let mut last = mtime();
        loop {
            tokio::time::sleep(std::time::Duration::from_millis(300)).await;
            let now = mtime();
            if now.is_none() || now == last {
                continue;
            }
            last = now;
            if let (Ok(code), Some(w)) = (
                std::fs::read_to_string(&file),
                app.get_webview_window("main"),
            ) {
                tracing::debug!(bytes = code.len(), "dev eval");
                let _ = w.eval(format!("(async () => {{ try {{ {code}\n }} catch (e) {{ console.error('dev eval', e); }} }})()"));
            }
        }
    });
}

pub fn run(platform_notes: Vec<String>) {
    init_tracing();
    // The launcher mostly waits on network and disk; a few workers are plenty (the default is
    // one per core, each with its own stack and allocator state).
    let workers = std::thread::available_parallelism().map_or(2, |n| n.get().clamp(2, 4));
    let runtime = tokio::runtime::Builder::new_multi_thread()
        .worker_threads(workers)
        .enable_all()
        .thread_name("aerion-worker")
        .build()
        .expect("tokio runtime");
    tauri::async_runtime::set(runtime.handle().clone());
    // Lives for the whole process.
    std::mem::forget(runtime);
    tracing::info!(version = env!("CARGO_PKG_VERSION"), "Aerion starting");
    for note in platform_notes {
        tracing::warn!("{note}");
    }
    let builder = specta_builder();
    #[cfg(debug_assertions)]
    export_bindings(std::path::Path::new(concat!(
        env!("CARGO_MANIFEST_DIR"),
        "/../src/lib/bindings.ts"
    )));

    tauri::Builder::default()
        .plugin(tauri_plugin_single_instance::init(|app, args, _cwd| {
            show_main(app);
            handle_launch_arg(app, &args);
        }))
        .plugin(tauri_plugin_opener::init())
        .plugin(tauri_plugin_dialog::init())
        .plugin(tauri_plugin_updater::Builder::new().build())
        .plugin(tauri_plugin_window_state::Builder::default().with_state_flags(StateFlags::all() & !StateFlags::VISIBLE).build())
        .register_asynchronous_uri_scheme_protocol("img", protocols::img)
        .register_asynchronous_uri_scheme_protocol("themeasset", protocols::theme_asset)
        .register_asynchronous_uri_scheme_protocol("localimg", protocols::local_img)
        .invoke_handler(builder.invoke_handler())
        .setup(move |app| {
            builder.mount_events(app);
            let state = tauri::async_runtime::block_on(AppState::init()).map_err(|e| e.to_string())?;
            let themes_dir = state.paths.themes_dir();
            let cache = state.paths.image_cache_dir();
            let mod_paths = state.paths.clone();
            // Aerion draws its own title bar unless the player wants the system's. The window is
            // made with the system's and the UI takes it off just before showing the window: a
            // window made without decorations while hidden keeps the system bar on GNOME (X11),
            // and GTK ignores setting the same value again.
            let system_bar = state
                .settings
                .try_read()
                .map(|s| s.layout.system_title_bar)
                .unwrap_or(false);
            app.manage(state);
            themes::install_schema(&themes_dir);
            themes::watch(app.handle().clone(), themes_dir);
            themes::watch_game_requests(app.handle().clone(), mod_paths);
            presence::start(app.handle().clone());
            {
                let handle = app.handle().clone();
                tauri::async_runtime::spawn(async move { chat::follow(&handle).await });
            }
            tauri::async_runtime::spawn(protocols::trim_image_cache(cache));
            {
                let handle = app.handle().clone();
                tauri::async_runtime::spawn(async move {
                    handle.state::<AppState>().instances.remove_leftovers().await;
                });
            }
            tauri::async_runtime::spawn(content_watch::run(app.handle().clone()));
            watchdog::start(app.handle().clone());
            if let Err(e) = tray::setup(app) {
                tracing::warn!(error = %e, "system tray unavailable");
            }
            // The UI shows the window once the theme is applied; this is a safety net.
            let handle = app.handle().clone();
            tauri::async_runtime::spawn(async move {
                tokio::time::sleep(std::time::Duration::from_secs(4)).await;
                if let Some(w) = handle.get_webview_window("main")
                    && !w.is_visible().unwrap_or(true)
                {
                    let _ = w.set_decorations(system_bar);
                    let _ = w.show();
                }
            });
            // Development aid: keep the window above others (used for automated screenshots).
            if cfg!(debug_assertions)
                && std::env::var_os("AERION_DEV_ON_TOP").is_some()
                && let Some(w) = app.get_webview_window("main")
            {
                let _ = w.set_always_on_top(true);
            }
            #[cfg(all(debug_assertions, target_os = "linux"))]
            if let Some(w) = app.get_webview_window("main") {
                // Mirror the page's console (including uncaught errors) to stdout.
                let _ = w.with_webview(|wv| {
                    use webkit2gtk::{SettingsExt, WebViewExt};
                    if let Some(s) = wv.inner().settings() {
                        s.set_enable_write_console_messages_to_stdout(true);
                    }
                });
            }
            #[cfg(debug_assertions)]
            if let Some(file) = std::env::var_os("AERION_DEV_EVAL") {
                dev_eval(app.handle().clone(), file.into());
            }
            let args: Vec<String> = std::env::args().collect();
            handle_launch_arg(app.handle(), &args);
            Ok(())
        })
        .on_page_load(|webview, payload| {
            tracing::debug!(label = webview.label(), url = %payload.url(), event = ?payload.event(), "page load");
        })
        .on_window_event(|window, event| {
            if let WindowEvent::CloseRequested { api, .. } = event {
                let state = window.app_handle().state::<AppState>();
                let to_tray = state.settings.try_read().map(|s| s.close_to_tray).unwrap_or(false);
                if to_tray {
                    api.prevent_close();
                    let _ = window.hide();
                } else if quit::may_close(window.app_handle()) {
                    crate::commands::updates::install_on_exit(window.app_handle());
                } else {
                    api.prevent_close();
                }
            }
        })
        .run(tauri::generate_context!())
        .expect("error while running Aerion");
}

#[cfg(test)]
mod tests {
    #[test]
    fn launch_argument() {
        let args: Vec<String> = ["aerion", "--launch", "Mój świat"]
            .iter()
            .map(|s| s.to_string())
            .collect();
        assert_eq!(super::launch_arg(&args).as_deref(), Some("Mój świat"));
        assert_eq!(super::launch_arg(&["aerion".into()]), None);
    }

    /// `cargo test -p aerion export_bindings -- --ignored` regenerates the TypeScript bindings.
    #[test]
    #[ignore]
    fn export_bindings() {
        super::export_bindings(std::path::Path::new(concat!(
            env!("CARGO_MANIFEST_DIR"),
            "/../src/lib/bindings.ts"
        )));
    }
}
