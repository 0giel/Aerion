// The game features of the Aerion mod that the launcher can switch, by the groups of the game's own
// menu (mod/…/hud/Modules.java; modules.test.ts checks they match). Their names and what they do are
// in the texts: `hudEditor.features.<id>` and `<id>Hint`.
import type { HudConfig } from "../api";

export const FEATURE_GROUPS = {
  view: [
    "zoom",
    "freelook",
    "perspective",
    "fovKey",
    "fovLock",
    "crosshair",
    "hurtCam",
    "overlays",
    "heldItem",
    "oldAnimations",
    "motionBlur",
  ],
  control: ["toggleSprint", "toggleSneak", "wheel", "quickMove"],
  light: [
    "fullbright",
    "lightLevels",
    "worldLook",
    "worldColor",
    "fog",
    "chunkBorders",
    "blockOutline",
    "clearGlass",
  ],
  effects: ["effects", "itemPhysics", "hitColor", "particles"],
  players: ["hitboxes", "nameTags", "ownName", "skinLayers", "tntTimer"],
  inventory: ["inventory", "invSearch", "shulkerPreview", "tooltips", "food", "mountStats"],
  talk: ["chat", "tabList", "toasts", "badges"],
  tools: [
    "waypoints",
    "mapMemory",
    "streamer",
    "screens",
    "screenshots",
    "sounds",
    "backgroundFps",
    "reconnect",
    "mirrors",
  ],
} as const satisfies Record<string, (keyof HudConfig["features"])[]>;

export type FeatureGroup = keyof typeof FEATURE_GROUPS;
export type FeatureId = (typeof FEATURE_GROUPS)[FeatureGroup][number];

export const FEATURE_IDS: FeatureId[] = Object.values(FEATURE_GROUPS).flat();

/** Some servers forbid these. */
export const SERVER_RULED: readonly FeatureId[] = ["freelook", "fullbright", "hitboxes", "overlays"];
