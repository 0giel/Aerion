<script lang="ts">
  // The home screen's scene: the sky, the floating island and the player standing on it. It fills
  // its parent (which must be positioned) and sizes itself to the room it gets.
  import SkinViewer from "../../components/SkinViewer.svelte";
  import SkyIsland, { ISLAND, biomeFor, type Biome } from "../../components/SkyIsland.svelte";
  import { ambient } from "../../stores/ambient.svelte";
  import { themes } from "../../theme/engine.svelte";
  import { app } from "../../stores/app.svelte";
  import { layout } from "../../stores/layout.svelte";
  import { DEFAULT_SKIN } from "../../api";

  /** Where across the box the island stands, as a CSS length. */
  let { focus = "50%" }: { focus?: string } = $props();

  const account = $derived(app.selectedAccount);
  const current = $derived(app.lastInstance);

  // The scene: the player on a floating island, clouds drifting behind. It only moves while the
  // launcher is in use, and not at all in lite mode or with motion off.
  const TILT = -20;
  /** The chosen instance's island: its own choice, or one matching its name. */
  const biome = $derived<Biome>(
    current ? ((current.island as Biome | null) ?? biomeFor(current.name)) : "meadow",
  );
  // The scene fills the space it gets: bigger on a big window, smaller on a small one.
  let room = $state({ w: 0, h: 0 });
  const SCENE = $derived(
    room.w
      ? Math.max(
          4,
          Math.min(
            9.5,
            Math.floor(Math.min(room.w / (ISLAND.width - 2), room.h / (ISLAND.height - 2)) * 4) / 4,
          ),
        )
      : 7,
  );
  /** Where the player model's box goes so its feet land on the island's top (the model is
   *  22 units wide; its feet are 18 units below its centre line, seen at the view's tilt). */
  const scene = $derived(layout.homeScene);
  /** The player alone is drawn bigger, in the middle of the scene where the island would be. */
  const FIGURE = $derived(scene === "player" ? SCENE * 1.35 : SCENE);
  const figure = $derived(
    scene === "player"
      ? { left: (ISLAND.width / 2) * SCENE - 11 * FIGURE, top: (ISLAND.height / 2) * SCENE - 19 * FIGURE }
      : {
          left: (ISLAND.feet[0] - 11) * SCENE,
          top: (ISLAND.feet[1] - 18 - 16 * Math.cos((TILT * Math.PI) / 180)) * SCENE,
        },
  );
  const CLOUDS = [
    { x: 2, y: 24, k: 1, t: 95 },
    { x: 62, y: 8, k: 0.7, t: 130 },
    { x: 70, y: 58, k: 0.85, t: 110 },
    { x: -4, y: 70, k: 0.6, t: 150 },
  ];
  // By the computer's clock: a square sun by day, a moon and stars from evening to morning.
  const night = (() => {
    // `aerion.hour` in localStorage sets the hour by hand, to look at both without waiting.
    let h = new Date().getHours();
    try {
      const forced = localStorage.getItem("aerion.hour");
      if (forced !== null && forced !== "") h = Number(forced);
    } catch {
      /* storage unavailable */
    }
    return h >= 20 || h < 6;
  })();
  const STARS = Array.from({ length: 14 }, (_, n) => ({
    x: (n * 37 + 11) % 97,
    y: (n * 53 + 7) % 62,
    s: 2 + (n % 3),
  }));
  const drift = $derived(
    themes.active.motion.enabled && !themes.reducedMotion && !themes.lite && ambient.active,
  );
</script>

<div class="scenery" style:--focus={focus} bind:clientWidth={room.w} bind:clientHeight={room.h}>
  <div class="sky" class:still={!drift} aria-hidden="true">
    <span class="glow"></span>
    <span class="orb" class:night></span>
    {#if night}
      {#each STARS as st, n (n)}
        <span class="star" style:left="{st.x}%" style:top="{st.y}%" style:--s="{st.s}px"></span>
      {/each}
    {/if}
    {#each CLOUDS as c, n (n)}
      <span class="cloud" style:--x="{c.x}%" style:--y="{c.y}%" style:--k={c.k} style:--t="{c.t}s">
        <i></i><i></i><i></i>
      </span>
    {/each}
  </div>
  <div
    class="stage"
    class:still={!drift || scene === "player"}
    style:width="{ISLAND.width * SCENE}px"
    style:height="{ISLAND.height * SCENE}px"
    style:margin-left="{(-ISLAND.width * SCENE) / 2}px"
    style:margin-top="{(-ISLAND.height * SCENE) / 2}px"
  >
    {#if scene !== "player"}
      <div class="island"><SkyIsland scale={SCENE} pitch={TILT} {night} {biome} /></div>
    {/if}
    {#if scene !== "island"}
      <div class="figure" style:left="{figure.left}px" style:top="{figure.top}px">
        <SkinViewer
          skinUrl={account?.skinUrl ?? DEFAULT_SKIN}
          capeUrl={account?.capeUrl}
          follow={app.settings?.followCursor ?? true}
          slim={account?.skinVariant === "slim"}
          scale={FIGURE}
          pitch={TILT}
          ground={scene === "player"}
        />
      </div>
    {/if}
  </div>
</div>

<style>
  .scenery {
    position: absolute;
    inset: 0;
    overflow: hidden;
  }
  .sky {
    position: absolute;
    inset: 0;
    overflow: hidden;
    pointer-events: none;
  }
  .glow {
    position: absolute;
    left: var(--focus);
    top: 46%;
    /* Never wider than the scene, so its edge is not cut into a visible line. */
    width: min(34rem, 96%);
    aspect-ratio: 1;
    transform: translate(-50%, -50%);
    border-radius: 50%;
    background: radial-gradient(
      closest-side,
      color-mix(in srgb, var(--c-accent) 26%, transparent),
      color-mix(in srgb, var(--c-accent) 8%, transparent) 55%,
      transparent
    );
  }
  /* The sun is a square, as it should be in a world of blocks; at night it is a paler moon. */
  .orb {
    position: absolute;
    left: 20%;
    top: 6%;
    width: 3.4rem;
    height: 3.4rem;
    background: color-mix(in srgb, var(--c-accent) 70%, #fff);
    box-shadow: 0 0 3.5rem 0.6rem color-mix(in srgb, var(--c-accent) 38%, transparent);
    opacity: 0.85;
  }
  .orb.night {
    width: 2.6rem;
    height: 2.6rem;
    background: color-mix(in srgb, var(--c-text) 82%, var(--c-accent));
    box-shadow: 0 0 2.5rem 0.3rem color-mix(in srgb, var(--c-text) 22%, transparent);
    opacity: 0.75;
  }
  .star {
    position: absolute;
    width: var(--s);
    height: var(--s);
    background: var(--c-text);
    opacity: 0.45;
  }
  /* A cloud is three stacked slabs with square corners, like the ones in the game's sky. */
  .cloud {
    position: absolute;
    left: var(--x);
    top: var(--y);
    width: calc(11rem * var(--k));
    height: calc(3.3rem * var(--k));
    opacity: calc(0.5 + 0.4 * var(--k));
    animation: drift var(--t) steps(600) infinite alternate;
  }
  .cloud i {
    position: absolute;
    height: 34%;
    background: color-mix(in srgb, var(--c-text) 13%, transparent);
  }
  .cloud i:nth-child(1) {
    left: 22%;
    right: 30%;
    top: 0;
  }
  .cloud i:nth-child(2) {
    left: 0;
    right: 10%;
    top: 33%;
    background: color-mix(in srgb, var(--c-text) 10%, transparent);
  }
  .cloud i:nth-child(3) {
    left: 12%;
    right: 0;
    top: 66%;
    background: color-mix(in srgb, var(--c-text) 7%, transparent);
  }
  @keyframes drift {
    to {
      transform: translateX(4.5rem);
    }
  }
  /* Centred by its margins and out of the page's flow: its size never pushes the layout. */
  .stage {
    position: absolute;
    left: var(--focus);
    top: 50%;
    animation: hover 7s steps(70) infinite alternate;
  }
  @keyframes hover {
    to {
      transform: translateY(-7px);
    }
  }
  .still .cloud,
  .stage.still {
    animation-play-state: paused;
  }
  /* The island's top centre sits exactly under the player's feet. */
  .island {
    position: absolute;
    inset: 0;
    pointer-events: none;
  }
  .figure {
    position: absolute;
  }
</style>
