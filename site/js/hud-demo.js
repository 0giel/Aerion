// The HUD to try: modules dragged with the mouse, a look, and situations in which modules show up
// or hide (data-in in index.html, like the rules in the game).
(function () {
  const { $, choice } = window.Aerion;
  const scene = $("scene");
  const mods = [...scene.querySelectorAll(".hud-mod")];

  choice([...$("looks").children], (b) => { scene.dataset.look = b.dataset.look; });

  function show(situation) {
    scene.dataset.situation = situation;
    for (const m of mods) m.classList.toggle("off", !!m.dataset.in && !m.dataset.in.split(" ").includes(situation));
    document.querySelectorAll("[data-note]").forEach((n) => { n.hidden = n.dataset.note !== situation; });
  }
  choice([...$("situations").children], (b) => show(b.dataset.situation));
  show("normal");

  for (const m of mods) {
    m.addEventListener("pointerdown", (e) => {
      if (e.button !== 0) return;
      e.preventDefault();
      m.setPointerCapture(e.pointerId);
      m.classList.add("drag");
      const sr = scene.getBoundingClientRect(), mr = m.getBoundingClientRect();
      const dx = e.clientX - mr.left, dy = e.clientY - mr.top;
      const move = (ev) => {
        const x = Math.min(Math.max(0, ev.clientX - sr.left - dx), sr.width - mr.width);
        const y = Math.min(Math.max(0, ev.clientY - sr.top - dy), sr.height - mr.height);
        m.style.left = (x / sr.width) * 100 + "%";
        m.style.top = (y / sr.height) * 100 + "%";
        m.style.right = "auto";
        m.style.bottom = "auto";
      };
      const up = () => {
        m.classList.remove("drag");
        m.removeEventListener("pointermove", move);
        m.removeEventListener("pointerup", up);
        m.removeEventListener("pointercancel", up);
      };
      m.addEventListener("pointermove", move);
      m.addEventListener("pointerup", up);
      m.addEventListener("pointercancel", up);
    });
  }
})();
