// Downloads: the newest release from GitHub, the button for the visitor's system, install commands.
(function () {
  const { $, root, lang, onLang, store, tablist } = window.Aerion;
  const DL = {
    pl: { win: "Pobierz dla Windows", linux: "Pobierz dla Linuksa", any: "Pobierz", version: "Wersja {v}", date: "wydana {d}", notes: "Co nowego", copied: "Skopiowano", failed: "Nie udało się odczytać listy plików. Przyciski prowadzą do strony wydania na GitHubie.", loading: "Sprawdzam najnowszą wersję…" },
    en: { win: "Download for Windows", linux: "Download for Linux", any: "Download", version: "Version {v}", date: "released {d}", notes: "What's new", copied: "Copied", failed: "Couldn't read the list of files. The buttons open the release page on GitHub.", loading: "Checking the newest version…" },
  };

  const tr = (k, v) => DL[lang()][k].replace(/\{(\w)\}/, () => v ?? "");

  // --- downloads ------------------------------------------------------------------------------
  const PAGE = "https://github.com/0giel/Aerion/releases/latest";
  const API = "https://api.github.com/repos/0giel/Aerion/releases/latest";
  const ua = navigator.userAgent;
  const os = /Android|iPhone|iPad|iPod/i.test(ua) ? "mobile" : /Windows/i.test(ua) ? "windows" : /Mac/i.test(ua) ? "mac" : /Linux|X11/i.test(ua) ? "linux" : "other";
  const mainFile = () => (os === "linux" ? "appimage" : os !== "windows" ? null : release && release.files.setup ? "setup" : "exe");
  let release = null;
  let failed = false;

  const mb = (b) => { const n = b / 1048576; return n.toLocaleString(lang(), { maximumFractionDigits: n >= 10 ? 0 : 1 }) + " MB"; };
  const command = (kind, name) => {
    if (kind === "appimage") { const f = name || "Aerion_*.AppImage"; return "chmod +x " + f + " && ./" + f; }
    return "sudo apt install ./" + (name || "Aerion_*.deb");
  };

  function renderDownloads() {
    const v = $("version"), vl = $("version-line");
    if (v) v.textContent = release ? release.version : "";
    if (vl) vl.hidden = !release;
    const line = $("rel-line");
    line.textContent = "";
    if (release) {
      const when = new Date(release.date).toLocaleDateString(lang(), { day: "numeric", month: "long", year: "numeric" });
      line.append(tr("version", release.version) + " · " + tr("date", when) + " · ");
      const a = document.createElement("a");
      a.href = release.page;
      a.textContent = tr("notes");
      line.append(a);
    } else {
      line.textContent = failed ? tr("failed") : tr("loading");
    }
    document.querySelectorAll(".file[data-file]").forEach((card) => {
      const kind = card.dataset.file;
      const f = release && release.files[kind];
      // Aerion Setup is offered once a release has it; the regular installer steps back then.
      if (kind === "setup") { card.hidden = !f; $("more-exe").open = !f; }
      if (kind === "exe") card.querySelector("[data-dl]").classList.toggle("primary", !(release && release.files.setup));
      card.querySelector("[data-dl]").href = f ? f.url : PAGE;
      card.querySelector("[data-size]").textContent = f ? f.name + " · " + mb(f.size) : "";
      const sum = card.querySelector(".sum");
      sum.hidden = !(f && f.sha);
      if (f && f.sha) card.querySelector("[data-sha]").textContent = f.sha;
      const cmd = card.querySelector("[data-cmd]");
      if (cmd) cmd.textContent = command(kind, f && f.name);
    });
    const main = mainFile();
    const f = release && main && release.files[main];
    // On Linux the button leads to the one-line install, which also sets up self-updating.
    $("hero-dl").href = f && os !== "linux" ? f.url : "#download";
    $("hero-dl-text").textContent = f ? tr(os === "windows" ? "win" : "linux") : tr("any");
    $("hero-dl-sub").textContent = f ? release.version + " · " + mb(f.size) : "";
    $("hero-dl-sub").hidden = !f;
  }

  function adopt(j) {
    const pick = (test) => {
      const a = (j.assets || []).find((x) => test(x.name));
      return a ? { name: a.name, size: a.size, url: a.browser_download_url, sha: (a.digest || "").replace(/^sha256:/, "") } : null;
    };
    const files = { setup: pick((n) => n === "AerionSetup.exe"), exe: pick((n) => n.endsWith("-setup.exe")), appimage: pick((n) => n.endsWith(".AppImage")), deb: pick((n) => n.endsWith(".deb")) };
    return files.setup || files.exe || files.appimage || files.deb ? { version: String(j.tag_name).replace(/^v/, ""), date: j.published_at, page: j.html_url, files } : null;
  }

  function loadRelease() {
    try {
      const c = JSON.parse(store.get(sessionStorage, "aerion-release") || "null");
      if (c && Date.now() - c.at < 600000) { release = c.release; renderDownloads(); return; }
    } catch { /* bad cache */ }
    fetch(API, { headers: { Accept: "application/vnd.github+json" } })
      .then((r) => (r.ok ? r.json() : Promise.reject(new Error(String(r.status)))))
      .then((j) => {
        release = adopt(j);
        failed = !release;
        if (release) store.set(sessionStorage, "aerion-release", JSON.stringify({ at: Date.now(), release }));
        renderDownloads();
      })
      .catch(() => { failed = true; renderDownloads(); });
  }

  const osTabs = [...document.querySelectorAll('.os-tabs [role="tab"]')];
  function showOs(tab) {
    for (const t of osTabs) {
      const on = t === tab;
      t.setAttribute("aria-selected", String(on));
      t.tabIndex = on ? 0 : -1;
      $(t.getAttribute("aria-controls")).hidden = !on;
    }
  }
  tablist(osTabs, showOs);
  if (os === "linux") showOs($("tab-linux"));
  root.dataset.os = os;
  if (os === "mobile" || os === "mac") $("no-desktop").hidden = false;
  $("share").addEventListener("click", async () => {
    const url = location.origin + location.pathname;
    try {
      if (navigator.share) return await navigator.share({ title: "Aerion", url });
      await navigator.clipboard.writeText(url);
      $("share").textContent = tr("copied");
    } catch { /* the visitor closed the window for sharing */ }
  });

  // One loud button at a time: the header's Download stays soft while the hero's is in view.
  if ("IntersectionObserver" in window) {
    new IntersectionObserver(([e]) => $("top-dl").classList.toggle("quiet", e.isIntersecting)).observe($("hero-dl"));
  }

  $("hero-dl").addEventListener("click", () => {
    if (!$("hero-dl").getAttribute("href").startsWith("#")) setTimeout(() => $("download").scrollIntoView(), 400);
  });

  document.querySelectorAll(".copy-btn").forEach((b) => b.addEventListener("click", async () => {
    const code = b.parentElement.querySelector("code");
    try {
      await navigator.clipboard.writeText(code.textContent);
      const old = b.textContent;
      b.textContent = tr("copied");
      setTimeout(() => { b.textContent = old; }, 1500);
    } catch {
      const r = document.createRange();
      r.selectNodeContents(code);
      getSelection().removeAllRanges();
      getSelection().addRange(r);
    }
  }));

  onLang(renderDownloads);
  loadRelease();
})();
