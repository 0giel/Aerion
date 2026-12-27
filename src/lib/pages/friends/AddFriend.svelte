<script lang="ts">
  // One field to add someone by nickname. With the chat off it saves them here; with it on it sends
  // an invitation.
  import Icon from "../../components/Icon.svelte";
  import { people } from "../../stores/people.svelte";
  import { toasts } from "../../stores/toasts.svelte";
  import { t } from "../../i18n/index.svelte";
  import * as local from "./local";
  import * as ties from "./ties";

  let name = $state("");
  let adding = $state(false);
  const label = $derived(t(people.chatOn ? "chat.invite" : "friends.add"));

  async function add(e: Event) {
    e.preventDefault();
    const n = name.trim();
    if (!n || adding) return;
    if (!local.validName(n)) {
      toasts.error(t("friends.badName"));
      return;
    }
    const known = people.all.find((p) => p.name.toLowerCase() === n.toLowerCase());
    // They asked first: adding them is the yes.
    if (known?.chat === "incoming") {
      name = "";
      await ties.accept(known);
      return;
    }
    if (known && (!people.chatOn || known.chat)) {
      toasts.info(t("friends.already", { name: n }));
      return;
    }
    adding = true;
    try {
      if (people.chatOn ? await local.inviteByName(n) : await local.addByName(n)) name = "";
    } finally {
      adding = false;
    }
  }
</script>

<form onsubmit={add}>
  <input
    class="input"
    bind:value={name}
    maxlength="16"
    placeholder={t("friends.namePlaceholder")}
    aria-label={t("friends.namePlaceholder")}
    autocomplete="off"
    spellcheck="false"
  />
  <button class="btn" title={label} aria-label={label} disabled={!name.trim() || adding}>
    {#if adding}<span class="spinner sm"></span>{:else}<Icon name="plus" size={16} />{/if}
  </button>
</form>

<style>
  form {
    display: flex;
    gap: var(--sp-2);
    margin-bottom: var(--sp-3);
  }
  .input {
    flex: 1;
    min-width: 0;
  }
  .btn {
    flex: none;
    padding: 0 0.8rem;
  }
</style>
