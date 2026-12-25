// The base of the page, loaded first: language, tabs and the product tour, pictures in the page's
// language, sections that appear on scroll. The other files take what they need from window.Aerion.
(function () {
  const $ = (id) => document.getElementById(id);
  const root = document.documentElement;
  const lang = () => (root.lang === "en" ? "en" : "pl");
  const store = {
    get: (s, k) => { try { return s.getItem(k); } catch { return null; } },
    set: (s, k, v) => { try { s.setItem(k, v); } catch { /* storage unavailable */ } },
  };

  // --- language: Polish is the page's own text -----------------------------------------------
  const nodes = [...document.querySelectorAll("[data-i18n], [data-i18n-html]")];
  const PL = {};
  for (const n of nodes) {
    const key = n.dataset.i18n || n.dataset.i18nHtml;
    PL[key] = n.dataset.i18nHtml ? n.innerHTML : n.textContent;
  }
  /** Run after every change of language, by the parts that write their own texts. */
  const listeners = [];
  const onLang = (fn) => { listeners.push(fn); fn(); };
  const shotUrl = (name) => "assets/shots/" + name + "-" + lang() + ".webp";

  function applyLang(l) {
    root.lang = l;
    const dict = l === "en" ? window.AERION_EN : PL;
    for (const n of nodes) {
      const key = n.dataset.i18n || n.dataset.i18nHtml;
      if (dict[key] === undefined) continue;
      if (n.dataset.i18nHtml) n.innerHTML = dict[key];
      else n.textContent = dict[key];
    }
    document.title = l === "en" ? "Aerion — a Minecraft launcher with its own HUD" : "Aerion — launcher Minecrafta z własnym HUD-em";
    $("lang").textContent = l === "en" ? "PL" : "EN";
    document.querySelectorAll("img[data-localized]").forEach((img) => { img.src = shotUrl(img.dataset.localized); });
    listeners.forEach((fn) => fn());
  }

  /** Changes a picture once the new one is ready. */
  function swap(img, name, alt) {
    img.dataset.localized = name;
    img.classList.add("swap");
    const next = shotUrl(name);
    const done = () => {
      if (img.dataset.localized !== name) return;
      img.src = next;
      img.classList.remove("swap");
      if (alt) img.alt = alt;
    };
    const pre = new Image();
    pre.onload = done;
    pre.onerror = done;
    pre.src = next;
  }

  /** Buttons of which one is pressed; `pick` gets the button. */
  function choice(buttons, pick) {
    buttons.forEach((b) => b.addEventListener("click", () => {
      buttons.forEach((o) => o.setAttribute("aria-pressed", String(o === b)));
      pick(b);
    }));
  }

  function tablist(tabs, activate) {
    tabs.forEach((t, i) => {
      t.addEventListener("click", () => activate(t));
      t.addEventListener("keydown", (e) => {
        if (e.key !== "ArrowLeft" && e.key !== "ArrowRight") return;
        e.preventDefault();
        const next = tabs[(i + (e.key === "ArrowRight" ? 1 : tabs.length - 1)) % tabs.length];
        activate(next);
        next.focus();
      });
    });
  }

  // --- product tour ---------------------------------------------------------------------------
  const tourTabs = [...$("tour-tabs").querySelectorAll('[role="tab"]')];
  function showTour(tab) {
    for (const t of tourTabs) {
      const on = t === tab;
      t.setAttribute("aria-selected", String(on));
      t.tabIndex = on ? 0 : -1;
    }
    swap($("tour-img"), tab.dataset.shot, tab.textContent);
  }
  tablist(tourTabs, showTour);

  // Moving pictures stay still for those who asked their system for less motion.
  if (window.matchMedia && matchMedia("(prefers-reduced-motion: reduce)").matches) {
    document.querySelectorAll("video[autoplay]").forEach((v) => { v.removeAttribute("autoplay"); v.pause(); v.controls = true; });
  }

  // --- sections appear once -------------------------------------------------------------------
  const targets = [...document.querySelectorAll(".reveal")];
  if ("IntersectionObserver" in window) {
    const io = new IntersectionObserver((entries) => {
      for (const e of entries) if (e.isIntersecting) { e.target.classList.add("in"); io.unobserve(e.target); }
    }, { threshold: 0.05 });
    targets.forEach((t) => io.observe(t));
  } else {
    targets.forEach((t) => t.classList.add("in"));
  }

  // --- start ----------------------------------------------------------------------------------
  $("lang").addEventListener("click", () => {
    applyLang(lang() === "en" ? "pl" : "en");
    store.set(localStorage, "lang", lang());
  });
  applyLang(store.get(localStorage, "lang") || ((navigator.language || "pl").toLowerCase().startsWith("pl") ? "pl" : "en"));

  window.Aerion = { $, root, lang, onLang, store, swap, choice, tablist };
})();
