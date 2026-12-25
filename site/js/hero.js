// The island in the header: day or night by the visitor's clock (index.html sets it before the
// first paint), and a button that changes it.
(function () {
  const { $, root, lang, onLang } = window.Aerion;
  const TEXT = { pl: { day: "Zrób noc", night: "Zrób dzień" }, en: { day: "Make it night", night: "Make it day" } };
  const label = () => { $("daytime-text").textContent = TEXT[lang()][root.dataset.time]; };

  $("daytime").addEventListener("click", async () => {
    const next = root.dataset.time === "day" ? "night" : "day";
    const img = document.querySelector('.island img[data-time="' + next + '"]');
    if (!img.src) {
      img.src = img.dataset.src;
      await img.decode().catch(() => {});
    }
    root.dataset.time = next;
    label();
  });
  onLang(label);
})();
