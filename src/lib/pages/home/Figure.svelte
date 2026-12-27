<script lang="ts">
  // The player's own figure without an island, standing on the bottom edge of the box it is put
  // in and as tall as the box allows.
  import SkinViewer from "../../components/SkinViewer.svelte";
  import { DEFAULT_SKIN } from "../../api";
  import { app } from "../../stores/app.svelte";

  const account = $derived(app.selectedAccount);
  const PITCH = -8;
  /** The model's drawing is 22 × 36 units; its feet are this much above the lower edge. */
  const [WIDE, TALL, UNDER_FEET] = [22, 36, 1.9];
  let room = $state({ w: 0, h: 0 });
  const scale = $derived(
    Math.floor(Math.max(4, Math.min(16, room.h / (TALL - UNDER_FEET), room.w / WIDE)) * 4) / 4,
  );
</script>

<div class="stand" bind:clientWidth={room.w} bind:clientHeight={room.h}>
  {#if room.h}
    <div class="figure" style:bottom="{-UNDER_FEET * scale}px">
      <SkinViewer
        skinUrl={account?.skinUrl ?? DEFAULT_SKIN}
        capeUrl={account?.capeUrl}
        follow={app.settings?.followCursor ?? true}
        slim={account?.skinVariant === "slim"}
        {scale}
        pitch={PITCH}
        ground={false}
      />
    </div>
  {/if}
</div>

<style>
  .stand {
    position: relative;
    height: 100%;
  }
  .figure {
    position: absolute;
    left: 50%;
    transform: translateX(-50%);
  }
</style>
