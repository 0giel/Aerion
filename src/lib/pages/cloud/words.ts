// How the state of a world's copy looks and what it is called.
import { t } from "../../i18n/index.svelte";
import type { CloudRow } from "../../stores/cloud.svelte";

export const cloudCopies = (n: number) => t("cloud.copies", { n });

export interface Look {
  icon: string;
  tone: "ok" | "warn" | "busy" | "";
  label: string;
}

export function lookOf(r: CloudRow, upload: number | null = null): Look {
  switch (r.state) {
    case "synced":
      return { icon: "cloudCheck", tone: "ok", label: t("cloud.state.synced") };
    case "pending":
    case "never":
      return { icon: "cloudUp", tone: "warn", label: t(`cloud.state.${r.state}`) };
    case "uploading": {
      const part = upload === null ? "" : ` ${Math.round(upload * 100)}%`;
      return { icon: "cloudUp", tone: "busy", label: t("cloud.state.uploading") + part };
    }
    case "missing":
      return { icon: "cloudSlash", tone: "", label: t("cloud.state.missing") };
    default:
      return r.hasInstance
        ? { icon: "cloudSlash", tone: "", label: t("cloud.state.off") }
        : { icon: "cloud", tone: "", label: t("cloud.state.driveOnly") };
  }
}
