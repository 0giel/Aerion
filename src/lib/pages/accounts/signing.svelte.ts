// Signing in with Microsoft, in the browser or with a code. One for the whole launcher: whoever
// looks at another page meanwhile finds it still waiting here.
import { commands, errorMessage, type Account } from "../../api";
import { t } from "../../i18n/index.svelte";
import { app } from "../../stores/app.svelte";
import { toasts } from "../../stores/toasts.svelte";

class Signing {
  /** Waiting for the player to finish in the browser. */
  waiting = $state(false);
  /** The code to type in, while signing in with one. */
  code = $state.raw<{ userCode: string; verificationUri: string } | null>(null);

  inBrowser = () => this.#finish(commands.loginMicrosoft());

  withCode = async () => {
    try {
      this.code = await commands.deviceCodeBegin();
    } catch (e) {
      toasts.error(errorMessage(e));
      return;
    }
    await this.#finish(commands.deviceCodeComplete());
  };

  cancel = async () => {
    await commands.cancelLogin().catch((e) => toasts.error(errorMessage(e)));
    this.#reset();
  };

  async #finish(account: Promise<Account>) {
    this.waiting = true;
    try {
      const { username } = await account;
      await app.refreshAccounts();
      toasts.success(t("accounts.added", { name: username }));
    } catch (e) {
      if ((e as { code?: string })?.code !== "cancelled") toasts.error(errorMessage(e));
    } finally {
      this.#reset();
    }
  }

  #reset() {
    this.waiting = false;
    this.code = null;
  }
}

export const signing = new Signing();
