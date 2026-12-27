<script lang="ts">
  // A burst of sparks over a Play button the moment its game starts (with the effects on). The
  // button's box has to be positioned.
  let { running }: { running: boolean } = $props();

  let burst = $state(0);
  let before = false;
  $effect(() => {
    const started = running && !before;
    before = running;
    if (!started || document.documentElement.dataset.spring !== "on") return;
    burst++;
    const id = setTimeout(() => (burst = 0), 1200);
    return () => clearTimeout(id);
  });
</script>

{#if burst}
  {#key burst}
    <span class="burst" aria-hidden="true">
      {#each Array.from({ length: 18 }, (_, i) => i) as n (n)}
        <i style:--a="{n * 20}deg" style:--d="{70 + (n % 3) * 26}px" style:--s="{4 + (n % 4)}px"></i>
      {/each}
    </span>
  {/key}
{/if}

<style>
  .burst {
    position: absolute;
    left: 50%;
    top: 50%;
    width: 0;
    height: 0;
    pointer-events: none;
  }
  i {
    position: absolute;
    left: calc(var(--s) / -2);
    top: calc(var(--s) / -2);
    width: var(--s);
    height: var(--s);
    border-radius: 50%;
    background: var(--c-accent);
    box-shadow: 0 0 8px var(--c-accent);
    animation: spark 900ms var(--ease) forwards;
  }
  @keyframes spark {
    to {
      transform: rotate(var(--a)) translateX(var(--d)) scale(0.2);
      opacity: 0;
    }
  }
</style>
