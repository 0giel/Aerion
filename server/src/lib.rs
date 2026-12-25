//! The Aerion server. Players sign in with their Minecraft account the way game servers check
//! them (Mojang's `join` / `hasJoined`), so this server never sees a Microsoft token or password:
//! it learns only the player's UUID and name, and gives back its own session token.
//!
//! - [`app`]: the routes and the shared state;
//! - [`auth`]: signing in, sessions, "delete my data";
//! - [`db`]: the SQLite file and its migrations;
//! - [`limits`]: how many requests one address or account may make;
//! - [`mojang`]: the one question asked of Mojang's session server;
//! - [`error`]: the error answers.
pub mod app;
pub mod auth;
pub mod badges;
pub mod db;
pub mod error;
pub mod friends;
pub mod limits;
pub mod live;
pub mod messages;
pub mod moderation;
pub mod mojang;
