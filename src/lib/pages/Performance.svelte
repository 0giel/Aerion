<script lang="ts">
  import Skeleton from "../components/Skeleton.svelte";
  // Live resource use: the computer, Aerion itself and running games (FPS from the Aerion mod).
  // Only measured numbers are shown; nothing is compared with other launchers.
  import Icon from "../components/Icon.svelte";
  import Meter from "../components/Meter.svelte";
  import Sparkline from "../components/Sparkline.svelte";
  import { modRunsOn, modVersionsText } from "../aerionMod";
  import { app } from "../stores/app.svelte";
  import { router } from "../stores/router.svelte";
  import { toasts } from "../stores/toasts.svelte";
  import { commands, errorMessage, events, type PerfSnapshot } from "../api";
  import type { Hint, SessionSummary_Serialize as SessionSummary } from "../bindings";
  import { formatPlayTime, formatRelative, has, i18n, t } from "../i18n/index.svelte";

  const SLOTS = 60;
  let snap = $state.raw<PerfSnapshot | null>(null);
  let error = $state<string | null>(null);
  let cpu = $state.raw<number[]>([]);
  let mem = $state.raw<number[]>([]);
  let gpu = $state.raw<(number | null)[]>([]);
  let aerion = $state.raw<number[]>([]);
  /** Per running instance: FPS (null without the mod) and memory history. */
  let games = $state.raw<Record<string, { fps: (number | null)[]; mem: number[] }>>({});

  const push = <T,>(list: T[], v: T) => [...list, v].slice(-SLOTS);
  /** Floats arrive as null when the system reports nothing usable (NaN). */
  const num = (v: number | null) => v ?? 0;

  async function sample() {
    if (document.hidden) return;
    try {
      const s = await commands.perfSnapshot();
      snap = s;
      error = null;
      cpu = push<number>(cpu, num(s.cpu.usage));
      mem = push<number>(mem, s.memoryUsedMb);
      gpu = push<number | null>(gpu, s.gpu?.usage ?? null);
      aerion = push<number>(aerion, s.launcher.memoryMb);
      const next: typeof games = {};
      for (const g of s.games) {
        const prev = games[g.instanceId] ?? { fps: [], mem: [] };
        next[g.instanceId] = {
          fps: push<number | null>(prev.fps, g.fps),
          mem: push<number>(prev.mem, g.usage.memoryMb),
        };
      }
      games = next;
    } catch (e) {
      error = errorMessage(e);
    }
  }

  $effect(() => {
    void sample();
    const timer = setInterval(sample, 1000);
    return () => clearInterval(timer);
  });

  // Summaries of the last games, written by the launcher when a game exits.
  let sessions = $state.raw<SessionSummary[]>([]);
  let picked = $state(0);
  const session = $derived(sessions[picked] ?? null);
  async function loadSessions() {
    sessions = await commands.perfSessions().catch(() => []);
    picked = 0;
  }
  $effect(() => {
    void loadSessions();
    const off = events.gameStateEvent.listen(({ payload }) => {
      // The summary is saved right after the exit event's work; give it a moment.
      if (payload.state === "exited") setTimeout(loadSessions, 1500);
    });
    return () => void off.then((f) => f());
  });
  async function clearSessions() {
    await commands.clearPerfSessions().catch(() => {});
    sessions = [];
  }

  /** A part of the mod by its HUD module or feature name. */
  const partName = (id: string) =>
    has(`hudEditor.modules.${id}`)
      ? t(`hudEditor.modules.${id}` as never)
      : has(`hudEditor.features.${id}`)
        ? t(`hudEditor.features.${id}` as never)
        : id;
  const ms = (v: number) => `${n2.format(v)} ms`;
  const hintText = (h: Hint) => {
    const p: Record<string, string | number> = { ...h.params };
    if ("part" in p) p.part = partName(String(p.part));
    for (const k of ["peak", "max", "suggest", "free"]) if (k in p) p[k] = size(Number(p[k]));
    return t(`perf.hints.${h.kind}` as never, p);
  };
  async function setMemory(id: string, mb: number) {
    const inst = app.instances.find((i) => i.id === id);
    if (!inst) return;
    try {
      await commands.updateInstance({ ...inst, maxMemoryMb: mb });
      await app.refreshInstances();
      toasts.success(t("perf.hints.memorySet", { name: inst.name, size: size(mb) }));
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  /** Instances whose frame limit was lifted here, so the button isn't offered twice. */
  let uncapped = $state<string[]>([]);
  async function uncap(id: string, name: string) {
    try {
      await commands.setVideo(id, { uncap: true });
      uncapped = [...uncapped, id];
      toasts.success(t("perf.hints.uncapped", { name }));
    } catch (e) {
      toasts.error(errorMessage(e));
    }
  }

  /** Hints the launcher can act on by itself, for "Tune automatically". */
  const fabricLike = (id: string) => {
    const l = app.instances.find((i) => i.id === id)?.loader;
    return l === "fabric" || l === "quilt";
  };
  const tunable = (s: SessionSummary) =>
    app.instances.some((i) => i.id === s.instanceId) &&
    s.hints.some(
      (h) =>
        h.kind === "lowMemory" ||
        h.kind === "tooMuchMemory" ||
        h.kind === "renderDistance" ||
        (h.kind === "noSodium" && fabricLike(s.instanceId)),
    );
  let tuned = $state<string[]>([]);
  let tuning = $state(false);
  const sessionKey = (s: SessionSummary) => `${s.instanceId}/${s.ended}`;

  /** Every fix the last game's hints suggest, at once: memory, render distance, speed-up mods. */
  async function tune(s: SessionSummary) {
    const inst = app.instances.find((i) => i.id === s.instanceId);
    if (!inst) return;
    tuning = true;
    const done: string[] = [];
    try {
      for (const h of s.hints) {
        if (h.kind === "lowMemory" || h.kind === "tooMuchMemory") {
          const mb = Number(h.params.suggest);
          await commands.updateInstance({ ...inst, maxMemoryMb: mb });
          done.push(t("perf.tune.memory", { size: size(mb) }));
        } else if (h.kind === "renderDistance") {
          await commands.setVideo(s.instanceId, { renderDistance: 12 });
          done.push(t("perf.tune.render", { n: 12 }));
        } else if (h.kind === "noSodium" && fabricLike(s.instanceId)) {
          await app.installBoost(s.instanceId);
          done.push(t("perf.tune.boost"));
        }
      }
      await app.refreshInstances();
      tuned = [...tuned, sessionKey(s)];
      toasts.success(t("perf.tune.done", { name: inst.name, list: done.join(", ") }));
    } catch (e) {
      toasts.error(errorMessage(e));
    } finally {
      tuning = false;
    }
  }

  const n1 = $derived(new Intl.NumberFormat(i18n.locale, { maximumFractionDigits: 1 }));
  const n2 = $derived(new Intl.NumberFormat(i18n.locale, { maximumFractionDigits: 2 }));
  const n0 = $derived(new Intl.NumberFormat(i18n.locale, { maximumFractionDigits: 0 }));
  const pct = (v: number) => `${n0.format(v)}%`;
  /** A share of the frame; small ones keep a decimal so they do not read as nothing. */
  const share = (v: number) => (v < 1 ? `${n2.format(Math.max(v, 0.01))}%` : pct(v));
  const size = (mb: number) => (mb >= 1024 ? `${n1.format(mb / 1024)} GB` : `${n0.format(mb)} MB`);
  const ago = (s: number) => (s === 0 ? t("perf.now") : t("perf.secondsAgo", { n: s }));

  const instanceName = (id: string) => app.instances.find((i) => i.id === id)?.name ?? id;
  /** Why a game shows no FPS: the mod is off, or the instance can't use it. */
  function fpsHint(id: string) {
    const inst = app.instances.find((i) => i.id === id);
    if (!inst) return t("perf.fpsUnknown");
    const supported = modRunsOn(inst.loader, inst.gameVersion);
    if (supported && !inst.aerionMod) return t("perf.fpsEnableMod");
    return supported ? t("perf.fpsWaiting") : t("perf.fpsUnsupported", { versions: modVersionsText() });
  }

  // Short, measured advice; nothing is shown when everything is fine.
  const tips = $derived.by(() => {
    const s = snap;
    if (!s) return [];
    const out: string[] = [];
    if (s.memoryUsedMb / s.memoryTotalMb > 0.9) out.push(t("perf.tips.lowMemory"));
    if (num(s.cpu.usage) > 90) out.push(t(s.games.length ? "perf.tips.cpuBusy" : "perf.tips.cpuBusyIdle"));
    if ((s.gpu?.usage ?? 0) > 95 && s.games.length) out.push(t("perf.tips.gpuBusy"));
    for (const g of s.games) {
      if (g.fps !== null && g.fps < 30)
        out.push(t("perf.tips.lowFps", { name: instanceName(g.instanceId), fps: g.fps }));
    }
    if (s.games.length && app.settings?.afterLaunch === "keep")
      out.push(t("perf.tips.hideLauncher", { size: size(s.launcher.memoryMb) }));
    return out;
  });
</script>

<div class="page perf">
  <header class="page-header">
    <h1>{t("perf.title")}</h1>
    <span class="small muted">{t("perf.subtitle")}</span>
  </header>

  {#if error}
    <div class="alert danger"><Icon name="alert" size={16} /><span>{error}</span></div>
  {/if}

  {#if snap}
    <section class="tiles sheet">
      <article class="tile card">
        <span class="label">{t("perf.cpu")}</span>
        <strong class="value">{pct(num(snap.cpu.usage))}</strong>
        <span class="tiny muted truncate" title={snap.cpu.name}
          >{snap.cpu.name || t("perf.cpu")} · {t("perf.threads", { n: snap.cpu.cores })}</span
        >
        <Sparkline values={cpu} max={100} format={pct} label={t("perf.cpuHistory")} {ago} />
      </article>

      <article class="tile card">
        <span class="label">{t("perf.memory")}</span>
        <strong class="value"
          >{size(snap.memoryUsedMb)} <span class="of">/ {size(snap.memoryTotalMb)}</span></strong
        >
        <Meter value={snap.memoryUsedMb} max={snap.memoryTotalMb} label={t("perf.memory")} />
        <Sparkline
          values={mem}
          max={snap.memoryTotalMb}
          format={size}
          label={t("perf.memoryHistory")}
          {ago}
        />
      </article>

      <article class="tile card">
        <span class="label">{t("perf.gpu")}</span>
        {#if snap.gpu}
          <strong class="value"
            >{snap.gpu.usage !== null ? pct(snap.gpu.usage) : "—"}{#if snap.gpu.temperatureC !== null}<span
                class="of"
              >
                · {n0.format(snap.gpu.temperatureC)} °C</span
              >{/if}</strong
          >
          <span class="tiny muted truncate" title={snap.gpu.name}>{snap.gpu.name}</span>
          {#if snap.gpu.vramUsedMb !== null && snap.gpu.vramTotalMb}
            <Meter value={snap.gpu.vramUsedMb} max={snap.gpu.vramTotalMb} label={t("perf.vram")} />
            <span class="tiny muted"
              >{t("perf.vramOf", {
                used: size(snap.gpu.vramUsedMb),
                total: size(snap.gpu.vramTotalMb),
              })}</span
            >
          {/if}
          <Sparkline values={gpu} max={100} format={pct} label={t("perf.gpuHistory")} {ago} />
        {:else}
          <strong class="value muted">—</strong>
          <span class="tiny muted">{t("perf.gpuUnavailable")}</span>
        {/if}
      </article>

      <article class="tile card">
        <span class="label">{t("perf.aerion")}</span>
        <strong class="value">{size(snap.launcher.memoryMb)}</strong>
        <span class="tiny muted"
          >{t("perf.aerionDetail", {
            cpu: n1.format(num(snap.launcher.cpu)),
            n: snap.launcher.processes,
          })}</span
        >
        <Sparkline values={aerion} format={size} label={t("perf.aerionHistory")} {ago} />
      </article>
    </section>

    <section class="col gap-3">
      <h2 class="section-title">{t("perf.games")}</h2>
      {#if !snap.games.length}
        <!-- One row, not a big empty panel; the last game's FPS when there is one. -->
        <div class="idle card">
          <span class="idle-icon"><Icon name="play" size={18} /></span>
          <div class="col grow" style="min-width:0">
            <span class="small">{t("perf.noGame")}</span>
            {#if sessions[0]?.fpsAvg}
              <span class="tiny muted"
                >{t("perf.lastQuick", {
                  name: sessions[0].instanceName,
                  fps: n0.format(sessions[0].fpsAvg),
                })}</span
              >
            {/if}
          </div>
          <button class="btn sm" onclick={() => router.go("instances")}>{t("nav.instances")}</button>
        </div>
      {:else}
        {#each snap.games as g (g.instanceId)}
          {@const h = games[g.instanceId]}
          <article class="game card">
            <div class="row between wrap">
              <strong>{instanceName(g.instanceId)}</strong>
              <span class="tiny muted"
                >{t("perf.gameDetail", { cpu: n1.format(num(g.usage.cpu)), n: g.usage.processes })}</span
              >
            </div>
            <div class="grid">
              <div class="col gap-1">
                <span class="label">{t("perf.fps")}</span>
                {#if g.fps !== null}
                  <strong class="hero">{g.fps}</strong>
                  <Sparkline
                    values={h?.fps ?? []}
                    format={(v) => `${n0.format(v)} FPS`}
                    label={t("perf.fpsHistory")}
                    {ago}
                    height={56}
                  />
                {:else}
                  <strong class="hero muted">—</strong>
                  <span class="tiny muted">{fpsHint(g.instanceId)}</span>
                {/if}
              </div>
              <div class="col gap-1">
                <span class="label">{t("perf.gameMemory")}</span>
                <strong class="value"
                  >{size(g.usage.memoryMb)} <span class="of">/ {size(g.maxMemoryMb)}</span></strong
                >
                <Meter value={g.usage.memoryMb} max={g.maxMemoryMb} label={t("perf.gameMemory")} />
                <span class="tiny muted">{t("perf.gameMemoryHint")}</span>
                <Sparkline values={h?.mem ?? []} format={size} label={t("perf.gameMemory")} {ago} />
              </div>
            </div>
          </article>
        {/each}
      {/if}
    </section>

    {#if session}
      <section class="col gap-3">
        <div class="row between wrap">
          <h2 class="section-title">{t("perf.lastGames")}</h2>
          <div class="row gap-1">
            {#if sessions.length > 1}
              <select class="input sm pick" bind:value={picked} aria-label={t("perf.lastGames")}>
                {#each sessions as s, i (s.ended + s.instanceId)}
                  <option value={i}>{s.instanceName} · {formatRelative(s.ended)}</option>
                {/each}
              </select>
            {/if}
            <button class="btn sm ghost" onclick={clearSessions} title={t("perf.clearSessions")}
              ><Icon name="trash" size={14} /></button
            >
          </div>
        </div>
        <article class="summary card">
          <div class="row between wrap">
            <strong>{session.instanceName}</strong>
            <span class="tiny muted"
              >{formatRelative(session.ended)} · {formatPlayTime(session.playSecs)}</span
            >
          </div>
          {#if tunable(session)}
            {@const done = tuned.includes(sessionKey(session))}
            <div class="row between wrap tune">
              <span class="small muted">{t(done ? "perf.tune.applied" : "perf.tune.hint")}</span>
              <button class="btn sm primary" disabled={done || tuning} onclick={() => tune(session)}
                ><Icon name="sparkles" size={14} />{t("perf.tune.button")}</button
              >
            </div>
          {/if}
          <div class="stats">
            <div class="stat">
              <span class="label">{t("perf.fpsAvg")}</span>
              <strong class="value">{session.fpsAvg ?? "—"}</strong>
            </div>
            <div class="stat">
              <span class="label">{t("perf.fpsLow")}</span>
              <strong class="value">{session.fpsLow ?? "—"}</strong>
            </div>
            <div class="stat">
              <span class="label">{t("perf.heapPeak")}</span>
              {#if session.heapPeakMb !== null && session.maxMemoryMb}
                <strong class="value"
                  >{size(session.heapPeakMb)} <span class="of">/ {size(session.maxMemoryMb)}</span></strong
                >
                <!-- Never red: Java fills its memory before cleaning up, so a high peak is normal. -->
                <Meter
                  value={session.heapPeakMb}
                  max={session.maxMemoryMb}
                  label={t("perf.heapPeak")}
                  warn={2}
                  danger={2}
                />
              {:else}
                <strong class="value">—</strong>
              {/if}
            </div>
            <div class="stat">
              <span class="label">{t("perf.processPeak")}</span>
              <strong class="value">{size(session.processPeakMb)}</strong>
              <span class="tiny muted">{t("perf.systemFree", { size: size(session.systemFreeMinMb) })}</span>
            </div>
          </div>
          {#if session.fpsAvg === null}
            <span class="tiny muted">{t("perf.noFpsData")}</span>
          {/if}
          {#if session.modCostMs !== null && session.modCostMs !== undefined}
            {@const frame = session.fpsAvg ? 1000 / session.fpsAvg : null}
            <div class="cost col gap-1">
              <div class="row between wrap">
                <span class="label">{t("perf.modCost")}</span>
                <span class="small"
                  ><strong>{ms(session.modCostMs)}</strong>
                  {#if frame}<span class="muted">
                      · {t("perf.modShare", { share: share((session.modCostMs / frame) * 100) })}</span
                    >{/if}</span
                >
              </div>
              {#each session.modCostParts as p (p.id)}
                <div class="prog">
                  <span class="truncate" title={p.id}>{partName(p.id)}</span>
                  <Meter value={num(p.ms)} max={Math.max(session.modCostMs, 0.01)} label={partName(p.id)} />
                  <span class="num">{ms(num(p.ms))}</span>
                </div>
              {/each}
              <span class="tiny muted"
                >{t("perf.modCostHint")}{#if session.modBackgroundMs && session.modBackgroundMs >= 1}
                  {" " + t("perf.modBackground", { ms: n0.format(session.modBackgroundMs) })}{/if}</span
              >
            </div>
          {/if}
          {#if session.hints.length}
            <ul class="hints">
              {#each session.hints as h (h.kind)}
                <li class="hint-row {h.level}">
                  <Icon name={h.level === "ok" ? "check" : h.level === "warn" ? "alert" : "info"} size={15} />
                  <span class="small grow">{hintText(h)}</span>
                  {#if (h.kind === "lowMemory" || h.kind === "tooMuchMemory") && app.instances.some((i) => i.id === session.instanceId)}
                    <button
                      class="btn sm"
                      onclick={() => setMemory(session.instanceId, Number(h.params.suggest))}
                      >{t("perf.hints.setMemory", { size: size(Number(h.params.suggest)) })}</button
                    >
                  {:else if h.kind === "fpsCapped" && app.instances.some((i) => i.id === session.instanceId)}
                    <button
                      class="btn sm"
                      disabled={uncapped.includes(session.instanceId)}
                      onclick={() => uncap(session.instanceId, session.instanceName)}
                      >{t("perf.hints.uncap")}</button
                    >
                  {:else if h.kind === "noSodium" && app.instances.some((i) => i.id === session.instanceId)}
                    {@const loader = app.instances.find((i) => i.id === session.instanceId)?.loader}
                    {#if loader === "fabric" || loader === "quilt"}
                      <button class="btn sm" onclick={() => app.installBoost(session.instanceId)}
                        >{t("perf.hints.addBoost")}</button
                      >
                    {:else}
                      <button
                        class="btn sm"
                        onclick={() => router.go("instance", { id: session.instanceId, tab: "content" })}
                        >{t("perf.hints.openMods")}</button
                      >
                    {/if}
                  {/if}
                </li>
              {/each}
            </ul>
          {/if}
        </article>
      </section>
    {/if}

    {#if snap.top.length}
      <section class="col gap-2">
        <h2 class="section-title">{t("perf.topTitle")}</h2>
        <div class="top card">
          {#each snap.top as p (p.name)}
            <div class="prog">
              <span class="truncate" title={p.name}
                >{p.name}{#if p.usage.processes > 1}<span class="faint">
                    ×{p.usage.processes}</span
                  >{/if}</span
              >
              <Meter value={num(p.usage.cpu)} max={100} label={t("perf.cpu")} warn={0.5} danger={0.85} />
              <span class="num">{pct(num(p.usage.cpu))}</span>
              <span class="num muted">{size(p.usage.memoryMb)}</span>
            </div>
          {/each}
          <span class="tiny muted">{t("perf.topHint")}</span>
        </div>
      </section>
    {/if}

    {#if tips.length}
      <section class="tips card col gap-2">
        <h2 class="section-title">{t("perf.tipsTitle")}</h2>
        <ul>
          {#each tips as tip, i (i)}<li class="small"><Icon name="info" size={14} />{tip}</li>{/each}
        </ul>
      </section>
    {/if}
  {:else if !error}
    <Skeleton rows={4} height="3rem" />
  {/if}
</div>

<style>
  .tune {
    gap: var(--sp-2);
    padding: var(--sp-2) var(--sp-3);
    border-radius: var(--r-sm);
    background: var(--c-hover);
  }
  .cost {
    padding-top: var(--sp-2);
    border-top: 1px solid var(--border);
  }
  .cost .prog {
    grid-template-columns: minmax(0, 1fr) minmax(4rem, 2fr) auto;
  }
  .perf {
    display: flex;
    flex-direction: column;
    gap: var(--sp-4);
    padding-bottom: var(--sp-5);
  }
  .page-header {
    flex-wrap: wrap;
    align-items: baseline;
  }
  .tiles {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr));
    gap: var(--sp-3);
  }
  .tile {
    display: flex;
    flex-direction: column;
    gap: 0.35rem;
    min-width: 0;
  }
  .value {
    font-size: 1.5rem;
    font-weight: 650;
    line-height: 1.15;
  }
  .hero {
    font-size: 3rem;
    font-weight: 700;
    line-height: 1;
  }
  .of {
    font-size: 0.85rem;
    font-weight: 500;
    color: var(--c-text-muted);
  }
  .game .grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(16rem, 1fr));
    gap: var(--sp-4);
    margin-top: var(--sp-2);
  }
  .idle {
    display: flex;
    align-items: center;
    gap: var(--sp-3);
    padding: var(--sp-3) var(--sp-4);
    color: var(--c-text-muted);
  }
  .pick {
    width: auto;
    max-width: 20rem;
  }
  .idle-icon {
    display: grid;
    place-items: center;
    width: 2.25rem;
    height: 2.25rem;
    flex: none;
    border-radius: var(--r-sm);
    background: var(--c-accent-soft);
    color: var(--c-accent);
  }
  .top {
    display: flex;
    flex-direction: column;
    gap: 0.5rem;
  }
  .prog {
    display: grid;
    grid-template-columns: minmax(8rem, 14rem) 1fr 3.5rem 4.5rem;
    align-items: center;
    gap: var(--sp-3);
    font-size: 0.875rem;
  }
  .prog .faint {
    margin-left: 0.3em;
  }
  .num {
    text-align: right;
    font-variant-numeric: tabular-nums;
  }
  .summary {
    display: flex;
    flex-direction: column;
    gap: var(--sp-3);
  }
  .stats {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(10rem, 1fr));
    gap: var(--sp-3);
  }
  .stat {
    display: flex;
    flex-direction: column;
    gap: 0.3rem;
    min-width: 0;
  }
  .hints {
    list-style: none;
    margin: 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: var(--sp-2);
  }
  .hint-row {
    display: flex;
    align-items: center;
    gap: var(--sp-2);
    padding: var(--sp-2) var(--sp-3);
    border-radius: var(--r-sm);
    background: var(--c-surface-2);
    flex-wrap: wrap;
  }
  .hint-row :global(.icon) {
    flex: none;
    color: var(--c-info);
  }
  .hint-row.warn :global(.icon) {
    color: var(--c-warning);
  }
  .hint-row.ok :global(.icon) {
    color: var(--c-success);
  }
  .tips ul {
    list-style: none;
    margin: 0;
    padding: 0;
    display: flex;
    flex-direction: column;
    gap: 0.4rem;
  }
  .tips li {
    display: flex;
    gap: 0.5rem;
    align-items: flex-start;
  }
  .tips li :global(.icon) {
    flex: none;
    margin-top: 0.15rem;
    color: var(--c-info);
  }

  /* "Sky" pages: the four readings on one strip that fills the page, their graphs in line. */
  :global(:root[data-pages="sky"]) .perf {
    container-type: inline-size;
  }
  :global(:root[data-pages="sky"]) .tiles {
    flex: none;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0;
  }
  :global(:root[data-pages="sky"]) .tile {
    padding: var(--sp-4);
  }
  :global(:root[data-pages="sky"]) .tile > :global(:last-child) {
    margin-top: auto;
  }
  :global(:root[data-pages="sky"]) .perf > .page-header {
    margin-bottom: 0;
  }
  :global(:root[data-pages="sky"]) .perf .section-title {
    font-size: 0.95rem;
    color: var(--c-text);
  }
  @container (min-width: 56rem) {
    :global(:root[data-pages="sky"]) .tiles {
      grid-template-columns: repeat(4, minmax(0, 1fr));
    }
    :global(:root[data-pages="sky"]) .tile + .tile {
      border-left: 1px solid var(--c-border) !important;
    }
  }
</style>
