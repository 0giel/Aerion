// What the Mods page looks for and what it found: the kind, words, order, categories and platform,
// and the results, loaded further as they are needed. Made while the page is being created: its
// effects live as long as the page.
import { app } from "../../stores/app.svelte";
import { router } from "../../stores/router.svelte";
import {
  commands,
  errorMessage,
  type Category,
  type ContentKind,
  type ModSource,
  type ProjectSummary,
  type Provider,
  type SortOrder,
} from "../../api";

/** One project, on whichever platform it is. */
export const keyOf = (p: Pick<ProjectSummary, "provider" | "id">) => `${p.provider}:${p.id}`;

const PAGE = 50;
const TYPING_MS = 300;

export class Catalog {
  /** The instance things are looked for (and installed to); other pages can preset it. */
  targetId = $state<string>(router.params.instance ?? app.lastInstance?.id ?? "");
  kind = $state<ContentKind>((router.params.kind as ContentKind) ?? "mod");
  /** A search can be preset by other pages (e.g. a missing dependency's id). */
  query = $state(router.params.q ?? "");
  sort = $state<SortOrder>("relevance");
  categories = $state.raw<string[]>([]);
  allCategories = $state.raw<Category[]>([]);

  hits = $state.raw<ProjectSummary[]>([]);
  total = $state(0);
  loading = $state(false);
  error = $state<string | null>(null);

  private wantedSource = $state<ModSource>(app.settings?.modSource ?? "modrinth");
  private hasCurseforge = $state(false);
  /** CurseForge was picked without its API key: the page says what to do. */
  needsKey = $state(false);

  readonly target = $derived(app.instances.find((i) => i.id === this.targetId) ?? null);
  // Modpacks create their own instance, so they are not filtered by the target instance.
  readonly gameVersion = $derived(this.kind === "modpack" ? null : (this.target?.gameVersion ?? null));
  private readonly loader = $derived(
    this.kind === "modpack" || !this.target || this.target.loader === "vanilla" ? null : this.target.loader,
  );
  readonly source = $derived<ModSource>(this.hasCurseforge ? this.wantedSource : "modrinth");
  private readonly categoryProvider = $derived<Provider>(
    this.source === "curseforge" ? "curseforge" : "modrinth",
  );
  private words = $state(router.params.q ?? "");
  private generation = 0;

  constructor() {
    commands
      .curseforgeStatus()
      .then((s) => (this.hasCurseforge = s.configured))
      .catch(() => {});
    $effect(() => {
      const typed = this.query;
      const timer = setTimeout(() => (this.words = typed), TYPING_MS);
      return () => clearTimeout(timer);
    });
    $effect(() => {
      const [provider, kind] = [this.categoryProvider, this.kind];
      let stale = false;
      this.categories = [];
      commands
        .getCategories(provider, kind)
        .catch(() => [])
        .then((c) => {
          if (!stale) this.allCategories = c;
        });
      return () => (stale = true);
    });
    $effect(() => {
      void [this.words, this.kind, this.source, this.sort, this.categories, this.gameVersion, this.loader];
      void this.search(true);
    });
  }

  pickSource(next: ModSource) {
    this.needsKey = next !== "modrinth" && !this.hasCurseforge;
    if (!this.needsKey) this.wantedSource = next;
  }

  /** CurseForge takes one category at a time. */
  toggleCategory(id: string) {
    if (this.categories.includes(id)) this.categories = this.categories.filter((c) => c !== id);
    else this.categories = this.categoryProvider === "curseforge" ? [id] : [...this.categories, id];
  }

  /** Looks anew, or for the next ones (`reset` false). */
  async search(reset: boolean) {
    const mine = reset ? ++this.generation : this.generation;
    this.loading = true;
    this.error = null;
    try {
      const page = await commands.searchProjects(
        {
          query: this.words,
          kind: this.kind,
          gameVersion: this.gameVersion,
          loader: this.loader,
          categories: this.categories,
          sort: this.sort,
          offset: reset ? 0 : this.hits.length,
          limit: PAGE,
        },
        this.source,
      );
      if (mine !== this.generation) return;
      this.hits = reset ? page.hits : [...this.hits, ...page.hits];
      // A page with nothing on it is the last one, whatever the total says.
      this.total = page.hits.length ? page.total : this.hits.length;
    } catch (e) {
      if (mine === this.generation) this.error = errorMessage(e);
    } finally {
      if (mine === this.generation) this.loading = false;
    }
  }

  more() {
    if (!this.loading && !this.error && this.hits.length < this.total) void this.search(false);
  }
}
