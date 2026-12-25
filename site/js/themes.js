// Themes: a click repaints this whole page, the way the launcher and the game menus do it. Below,
// the gallery of players' themes with codes to copy.
(function () {
  const { $, root, lang, onLang, swap } = window.Aerion;
  const TEXT = {
    pl: { copy: "Kopiuj kod", copied: "Skopiowano", again: "Spróbuj jeszcze raz", tryOn: "Przymierz motyw" },
    en: { copy: "Copy code", copied: "Copied", again: "Try again", tryOn: "Try the theme on" },
  };

  /** How light a #rrggbb colour is, 0 to 1. */
  const light = (hex) => {
    const n = parseInt(String(hex).slice(1, 7), 16);
    return ((n >> 16) * 0.299 + ((n >> 8) & 255) * 0.587 + (n & 255) * 0.114) / 255;
  };
  /** The page's colours; everything else in style.css is mixed from these five. */
  function paint({ bg, surface, text, accent, ink }) {
    const set = (k, v) => root.style.setProperty(k, v);
    set("--bg", bg);
    set("--surface", surface);
    set("--text", text);
    set("--accent", accent);
    set("--accent-ink", ink || (light(accent) > 0.55 ? "#17130a" : "#ffffff"));
    root.style.colorScheme = light(bg) > 0.5 ? "light" : "dark";
    document.querySelector('meta[name="theme-color"]').content = bg;
  }

  const chips = [...document.querySelectorAll("#theme-chips button")];
  const press = (chip) => chips.forEach((o) => o.setAttribute("aria-pressed", String(o === chip)));
  chips.forEach((b) => b.addEventListener("click", () => {
    const [bg, surface, text, accent, ink] = b.dataset.colors.split(" ");
    paint({ bg, surface, text, accent, ink });
    press(b);
    const shot = "home-" + b.dataset.themeShot;
    swap($("theme-img"), shot);
    // The first picture of the tour is the launcher's home too: it follows.
    const tab = $("tour-tabs").firstElementChild;
    tab.dataset.shot = shot;
    if (tab.getAttribute("aria-selected") === "true") swap($("tour-img"), shot);
  }));

  // --- gallery: the same themes the launcher offers, each as a code to paste ---------------------
  const GALLERY = "https://raw.githubusercontent.com/0giel/Aerion/main/themes/";
  const b64url = (bytes) => {
    let bin = "";
    for (const b of bytes) bin += String.fromCharCode(b);
    return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
  };
  /** The launcher's theme code ("aerion1:", deflate, base64url) without CSS or background files. */
  async function themeCode(theme) {
    const { $schema: _schema, css: _css, ...t } = theme;
    if (t.background && typeof t.background === "object") {
      const b = { ...t.background };
      if (b.type === "image" || b.type === "video") b.type = typeof b.gradient === "string" ? "gradient" : "color";
      b.asset = null;
      t.background = b;
    }
    const data = new Blob([JSON.stringify(t)]).stream().pipeThrough(new CompressionStream("deflate-raw"));
    return "aerion1:" + b64url(new Uint8Array(await new Response(data).arrayBuffer()));
  }
  const text = (tag, cls, s) => { const n = document.createElement(tag); if (cls) n.className = cls; n.textContent = s; return n; };
  async function loadGallery() {
    const box = $("gallery");
    if (!box || !("CompressionStream" in window)) return;
    const copies = [], tryOn = [];
    try {
      const index = await (await fetch(GALLERY + "index.json")).json();
      for (const th of index.themes || []) {
        if (!/^[\w-]+\.json$/.test(th.file || "")) continue;
        const p = th.preview || {};
        const card = document.createElement("article");
        card.className = "gal-card";
        const sw = document.createElement("button");
        sw.type = "button";
        sw.className = "gal-swatch";
        sw.addEventListener("click", () => { paint(p); press(null); });
        tryOn.push([sw, th.name || th.id]);
        sw.style.background = p.bg || "#222";
        const panel = document.createElement("span");
        panel.style.background = p.surface || "#333";
        const dot = document.createElement("i");
        dot.style.background = p.accent || "#888";
        panel.append(dot);
        sw.append(panel);
        const btn = text("button", "btn sm", TEXT[lang()].copy);
        btn.type = "button";
        copies.push(btn);
        btn.addEventListener("click", async () => {
          try {
            const theme = await (await fetch(GALLERY + th.file)).json();
            await navigator.clipboard.writeText(await themeCode(theme));
            btn.textContent = TEXT[lang()].copied;
          } catch {
            btn.textContent = TEXT[lang()].again;
          }
        });
        card.append(sw, text("strong", "", th.name || th.id), text("span", "gal-by", th.author || ""), text("p", "", th.description || ""), btn);
        box.append(card);
      }
      onLang(() => {
        copies.forEach((b) => { b.textContent = TEXT[lang()].copy; });
        tryOn.forEach(([b, name]) => b.setAttribute("aria-label", TEXT[lang()].tryOn + ": " + name));
      });
    } catch {
      box.remove();
    }
  }

  loadGallery();
})();
