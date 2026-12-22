//! Commands for mods and other content, in parts:
//! - `search`: Finding mods: search, a project's page and versions, the categories.
//! - `content`: An instance's content: plan and install (also several instances at once), list, switch on/off, remove, identify, add files.
//! - `boost`: The performance pack: what is in it, what an instance has, installing it.
//! - `updates`: Content updates: checking, pinning, replacements, applying (one or every instance), undo and the backups behind it.
//! - `bisect`: Finding the broken mod by switching halves off.
//! - `modpack`: Modpacks, the CurseForge key, and moving an instance to a newer game version.

mod bisect;
mod boost;
mod content;
mod modpack;
mod search;
mod updates;

pub use bisect::*;
pub use boost::*;
pub use content::*;
pub use modpack::*;
pub use search::*;
pub use updates::*;
