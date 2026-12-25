// The worlds in the cloud section: an example of the cloud next to a world. A click turns the copy
// on (it "sends" for a moment) or off; nothing is sent anywhere.
(function () {
  const { $, lang, onLang } = window.Aerion;
  const TEXT = {
    pl: { off: "Bez kopii", sending: "Wysyłam kopię…", saved: "Kopia na Twoim Dysku", on: "Włącz kopię", stop: "Wyłącz kopię" },
    en: { off: "No copy", sending: "Sending a copy…", saved: "A copy on your Drive", on: "Turn the copy on", stop: "Turn the copy off" },
  };
  const worlds = [...$("worlds").querySelectorAll(".world")];

  function set(world, state) {
    const t = TEXT[lang()], button = world.querySelector(".cloud-btn");
    world.dataset.state = state;
    world.querySelector("[data-world-text]").textContent = t[state];
    button.setAttribute("aria-pressed", String(state !== "off"));
    button.setAttribute("aria-label", (state === "off" ? t.on : t.stop) + ": " + world.querySelector("strong").textContent);
  }
  for (const w of worlds) {
    let timer;
    w.querySelector(".cloud-btn").addEventListener("click", () => {
      clearTimeout(timer);
      if (w.dataset.state !== "off") return set(w, "off");
      set(w, "sending");
      timer = setTimeout(() => set(w, "saved"), 1400);
    });
  }
  onLang(() => worlds.forEach((w) => set(w, w.dataset.state)));
})();
