<script lang="ts">
  // Screenshots of every instance in one gallery, by month: filtered by instance, opened big, and
  // several marked at once to save or delete them. The parts are in ./shots.
  import { SvelteSet } from "svelte/reactivity";
  import { commands } from "../api";
  import type { GalleryShot } from "../bindings";
  import Icon from "../components/Icon.svelte";
  import { formatBytes, i18n, t } from "../i18n/index.svelte";
  import { app } from "../stores/app.svelte";
  import { bytesOf, deleteShots, shotKey } from "./shots/actions";
  import PickBar from "./shots/PickBar.svelte";
  import ShotCard from "./shots/ShotCard.svelte";
  import ShotViewer from "./shots/ShotViewer.svelte";

  /** The newest first; `null` until they are read. */
  let all = $state.raw<GalleryShot[] | null>(null);
  let filter = $state("");
  let open = $state<number | null>(null);

  const shots = $derived((all ?? []).filter((s) => !filter || s.instanceId === filter));
  /** Instances that have screenshots, in the order of their newest one. */
  const owners = $derived.by(() => {
    const seen: Record<string, { id: string; name: string; n: number }> = {};
    for (const s of all ?? []) (seen[s.instanceId] ??= { id: s.instanceId, name: s.instanceName, n: 0 }).n++;
    return Object.values(seen);
  });
  /** By month; `at` is the picture's place in `shots`, which the viewer goes through. */
  const months = $derived.by(() => {
    const out: { label: string; shots: { s: GalleryShot; at: number }[] }[] = [];
    const names = new Intl.DateTimeFormat(i18n.locale, { month: "long", year: "numeric" });
    shots.forEach((s, at) => {
      const label = names.format(s.taken * 1000);
      if (out.at(-1)?.label !== label) out.push({ label, shots: [] });
      out.at(-1)!.shots.push({ s, at });
    });
    return out;
  });

  const marks = new SvelteSet<string>();
  const marked = $derived(shots.filter((s) => marks.has(shotKey(s))));
  /** The one marked last: with Shift all from it on are marked. */
  let last = -1;
  function mark(at: number, range: boolean) {
    const key = shotKey(shots[at]);
    if (range && last >= 0) {
      const [from, to] = [Math.min(last, at), Math.max(last, at)];
      for (const s of shots.slice(from, to + 1)) marks.add(shotKey(s));
    } else if (!marks.delete(key)) marks.add(key);
    last = at;
  }
  function unmark() {
    marks.clear();
    last = -1;
  }
  function show(instance: string) {
    filter = instance;
    unmark();
  }

  async function load() {
    all = await commands.allScreenshots().catch(() => []);
    if (filter && !all.some((s) => s.instanceId === filter)) filter = "";
  }
  $effect(() => {
    void app.instances;
    void load();
  });

  async function remove(list: GalleryShot[]) {
    if (!(await deleteShots(list))) return;
    unmark();
    await load();
    // The viewer goes on to the next picture, if any are left.
    if (open !== null) open = shots.length ? Math.min(open, shots.length - 1) : null;
  }
</script>

<svelte:window
  onkeydown={(e) => {
    if (e.key === "Escape" && open === null && !document.querySelector('[role="dialog"]')) unmark();
  }}
/>

<div class="page shots-page">
  <header>
    <h1>{t("shots.title")}</h1>
    {#if shots.length}
      <span class="muted"
        >{t("instance.screenshots.count", { n: shots.length })} · {formatBytes(bytesOf(shots))}</span
      >
    {/if}
  </header>

  {#if owners.length > 1}
    <div class="filters" role="group" aria-label={t("shots.filter")}>
      <button class="chip" aria-pressed={!filter} onclick={() => show("")}
        >{t("shots.all")} <span>{all?.length}</span></button
      >
      {#each owners as o (o.id)}
        <button class="chip" aria-pressed={filter === o.id} onclick={() => show(o.id)}
          >{o.name} <span>{o.n}</span></button
        >
      {/each}
    </div>
  {/if}

  {#if all === null}
    <div class="nothing"><span class="spinner"></span></div>
  {:else if !shots.length}
    <div class="nothing card"><Icon name="image" size={44} />{t("shots.empty")}</div>
  {:else}
    {#each months as month (month.label)}
      <section>
        <h2>{month.label} <span class="muted">{month.shots.length}</span></h2>
        <div class="gallery">
          {#each month.shots as { s, at } (shotKey(s))}
            <ShotCard
              shot={s}
              owner={!filter}
              marked={marks.has(shotKey(s))}
              marking={marked.length > 0}
              onopen={() => (open = at)}
              onmark={(range) => mark(at, range)}
              ondelete={() => remove([s])}
            />
          {/each}
        </div>
      </section>
    {/each}
    {#if marked.length}
      <PickBar shots={marked} onclear={unmark} ondelete={() => remove(marked)} />
    {/if}
  {/if}
</div>

<ShotViewer {shots} bind:open leads ondelete={(s) => remove([s])} />

<style>
  .shots-page {
    --page-w: 140rem;
  }
  header {
    display: flex;
    flex-wrap: wrap;
    align-items: baseline;
    gap: 0 var(--sp-4);
    margin-bottom: var(--sp-3);
  }
  h1 {
    margin: 0;
    font-size: 2.6rem;
    font-weight: 800;
    line-height: 1.1;
    letter-spacing: -0.04em;
  }
  .filters {
    display: flex;
    flex-wrap: wrap;
    gap: 0.4rem;
    margin-bottom: var(--sp-4);
  }
  .chip {
    padding: 0.5rem 1rem;
    font-size: 0.94rem;
    font-weight: 600;
  }
  .chip span {
    font-weight: 400;
    opacity: 0.75;
  }
  section + section {
    margin-top: var(--sp-5);
  }
  h2 {
    margin: 0 0 var(--sp-2);
    font-size: 1.2rem;
    font-weight: 700;
  }
  h2::first-letter {
    text-transform: uppercase;
  }
  h2 span {
    margin-left: 0.3rem;
    font-size: 0.94rem;
    font-weight: 400;
  }
  .gallery {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(23rem, 100%), 1fr));
    gap: var(--sp-3);
  }
  .nothing {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: var(--sp-3);
    min-height: 60%;
    color: var(--c-text-muted);
  }
</style>
