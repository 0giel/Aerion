// The sky in the header: day or night by the visitor's clock (index.html sets it before the first
// paint). The sun and the moon are the button that changes it.
(function () {
  const { $, root, lang, onLang } = window.Aerion;
  const TEXT = { pl: { day: "Zrób noc", night: "Zrób dzień" }, en: { day: "Make it night", night: "Make it day" } };
  const label = () => {
    $("daytime").title = TEXT[lang()][root.dataset.time];
    $("daytime").setAttribute("aria-label", $("daytime").title);
  };

  $("daytime").addEventListener("click", () => {
    root.dataset.time = root.dataset.time === "day" ? "night" : "day";
    label();
  });
  onLang(label);
})();
