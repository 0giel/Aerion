// Everything about a project, kept while the launcher runs: going back to one shows it at once.
import { commands, type ProjectDetails, type ProjectSummary } from "../../api";
import { keyOf } from "./catalog.svelte";

const KEPT = 60;
// Not state: whoever asks waits for the answer.
const known = new Map<string, Promise<ProjectDetails>>();

export function detailsOf(p: ProjectSummary): Promise<ProjectDetails> {
  const key = keyOf(p);
  const old = known.get(key);
  if (old) return old;
  const asked = commands.getProject(p.provider, p.id);
  known.set(key, asked);
  // The next look asks again after a failure.
  asked.catch(() => known.delete(key));
  if (known.size > KEPT) known.delete(known.keys().next().value!);
  return asked;
}
