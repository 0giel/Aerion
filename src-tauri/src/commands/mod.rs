//! IPC commands. Each is a thin wrapper over `launcher_core`; types are exported to
//! TypeScript by tauri-specta (`src/lib/bindings.ts`).

pub mod accounts;
pub mod app;
pub mod badges;
pub mod chat;
pub mod cloud;
pub mod instances;
pub mod launch;
pub mod mods;
pub mod skins;
pub mod tasks;
pub mod themes;
pub mod updates;
pub mod versions;
pub mod worlds;

pub type CmdResult<T> = Result<T, launcher_core::ErrorInfo>;
