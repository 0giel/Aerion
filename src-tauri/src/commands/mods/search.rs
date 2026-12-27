//! Finding mods: search, a project's page and versions, the categories.

use launcher_core::loaders::LoaderKind;
use launcher_core::mods::merge_pages;
use launcher_core::mods::model::*;
use launcher_core::mods::select::loaders_for;
use launcher_core::settings::ModSource;
use tauri::State;

use crate::commands::CmdResult;
use crate::state::AppState;

#[tauri::command]
#[specta::specta]
pub async fn search_projects(
    state: State<'_, AppState>,
    query: SearchQuery,
    source: ModSource,
) -> CmdResult<SearchPage> {
    let mr = state.modrinth().await;
    let cf = state.curseforge().await;
    Ok(match source {
        ModSource::Modrinth => mr.search(&query).await?,
        ModSource::Curseforge => cf.search(&query).await?,
        ModSource::Both if !cf.has_key() => mr.search(&query).await?,
        ModSource::Both => {
            let half = SearchQuery {
                limit: query.limit.div_ceil(2),
                offset: query.offset / 2,
                ..query.clone()
            };
            let (a, b) = tokio::join!(mr.search(&half), cf.search(&half));
            match (a, b) {
                (Ok(a), Ok(b)) => merge_pages(a, b),
                (Ok(a), Err(_)) => a,
                (Err(_), Ok(b)) => b,
                (Err(e), Err(_)) => return Err(e.into()),
            }
        }
    })
}

#[tauri::command]
#[specta::specta]
pub async fn get_project(
    state: State<'_, AppState>,
    provider: Provider,
    id: String,
) -> CmdResult<ProjectDetails> {
    Ok(match provider {
        Provider::Modrinth => state.modrinth().await.project(&id).await?,
        Provider::Curseforge => state.curseforge().await.project(&id).await?,
    })
}

/// Several projects of one platform at once, in short (what each one is). Unknown ones are left out.
#[tauri::command]
#[specta::specta]
pub async fn get_projects(
    state: State<'_, AppState>,
    provider: Provider,
    ids: Vec<String>,
) -> CmdResult<Vec<ProjectSummary>> {
    Ok(match provider {
        Provider::Modrinth => state.modrinth().await.projects(&ids).await?,
        Provider::Curseforge => state.curseforge().await.projects(&ids).await?,
    })
}

#[tauri::command]
#[specta::specta]
pub async fn get_project_versions(
    state: State<'_, AppState>,
    provider: Provider,
    id: String,
    game_version: Option<String>,
    loader: Option<LoaderKind>,
    kind: ContentKind,
) -> CmdResult<Vec<ProjectVersion>> {
    let gv = game_version.unwrap_or_default();
    let loaders = loader
        .map(|l| loaders_for(kind, l, &gv))
        .unwrap_or_default();
    let gvo = Some(gv.as_str()).filter(|g| !g.is_empty());
    Ok(match provider {
        Provider::Modrinth => state.modrinth().await.versions(&id, gvo, &loaders).await?,
        Provider::Curseforge => {
            state
                .curseforge()
                .await
                .versions(&id, gvo, &loaders)
                .await?
        }
    })
}

#[tauri::command]
#[specta::specta]
pub async fn get_categories(
    state: State<'_, AppState>,
    provider: Provider,
    kind: ContentKind,
) -> CmdResult<Vec<Category>> {
    Ok(match provider {
        Provider::Modrinth => state.modrinth().await.categories(kind).await?,
        Provider::Curseforge => state.curseforge().await.categories(kind).await?,
    })
}
