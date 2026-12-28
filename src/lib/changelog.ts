// Release notes shown once after an update ("What's new"). Newest first; short, player-facing
// sentences. Versions without an entry show nothing.
import type { Locale } from "./i18n/index.svelte";

export interface ChangelogEntry {
  version: string;
  /** Polish and English always; other languages show English when they have no notes. */
  notes: Record<"pl" | "en", string[]> & Partial<Record<Locale, string[]>>;
}

export const CHANGELOG: ChangelogEntry[] = [
  {
    version: "1.23.0",
    notes: {
      pl: [
        "Nowa strona Start: podgląd Twojego ostatniego świata w podświetlonej ramce, a obok ulubione i ostatnie instancje jako karty. Gwiazdka na karcie dodaje ją do ulubionych.",
        "Twoja postać stoi duża przed podglądem świata, jakby z niego wychodziła. Ukryjesz ją albo przestawisz na lewo suwakami w prawym górnym rogu.",
        "W rogu strony Start widać znajomych, którzy są teraz online (z włączonym czatem). Gdy ktoś hostuje świat, dołączysz do niego jednym kliknięciem. Możesz też się ukryć: „Widać cię” na stronie Znajomi.",
        "Start ma trzy wyglądy: „Widok ze świata”, „Duże nazwy” (obsłużysz go strzałkami i Enterem) i „Wyspa”. Zmienisz je suwakami w prawym górnym rogu.",
        "Zdjęcia świata robi mod Aerion, gdy otwierasz menu pauzy. Są teraz ostre nawet na dużym monitorze.",
        "Launcher rośnie płynnie razem z oknem: nazwa świata, karty, guziki i postać na stronie Start są duże także na wielkim monitorze.",
        "Nowa strona Instancje: okładki jak w bibliotece gier, ze zdjęciem ostatniego świata i wersją gry. Masz dużo instancji? „Siatka” pokaże wszystkie naraz.",
        "Pod okładkami jest wielka nazwa wybranej instancji z „Graj” i „Otwórz”, a obok zdjęcia jej ostatnich światów i serwerów: klikasz i grasz. Te o tej samej nazwie da się odróżnić.",
        "Cały launcher porusza się płynnie: strony i zakładki wchodzą tak samo, okna, menu i powiadomienia łagodnie znikają, a wybrana okładka wysuwa się do przodu. Nie lubisz animacji? „Animacje i efekty: Wył.” w Ustawieniach zatrzymuje teraz wszystkie.",
        "Twoja postać na stronie Start patrzy za kursorem także w trybie lekkim, a za głową obracają się ramiona.",
        "Nowa strona Znajomi: znajomi stoją razem na scenie, wybrana osoba rośnie i dostaje duży „Dołącz”, a rozmowa jest obok. Reszta jest na kafelkach pod sceną, a przy większej liczbie znajomych pojawia się wyszukiwarka.",
        "Nowa strona Mody: filtry po lewej, czytelna lista z opisami na środku, a po prawej zdjęcia i cały opis wybranego moda z dużym „Zainstaluj”. Po modach przejdziesz też strzałkami.",
        "Nowa strona Skiny: wybrany skin na wielkim plakacie w swoim kolorze, a pod nim cała biblioteka. Układ zmienisz w Ustawienia → Wygląd → Strony.",
        "Nowa strona instancji: wielki obrazek z ostatniego świata, nazwa i „Graj”, a pod nim zakładki i czytelna lista modów z opisami. Kliknij moda, żeby zmienić wersję albo go usunąć. Obrazek przestawisz na bok w Ustawienia → Wygląd → Strony.",
        "Światy i serwery instancji mają własne zdjęcia i guzik „Graj” albo „Dołącz”, a kopie świata rozwijasz jednym kliknięciem. Zrzut ekranu ustawisz jako obrazek instancji, a w jej logach są filtry i kopiowanie.",
        "Nowe Ustawienia: po lewej działy od razu z tym, co masz ustawione, obok czytelne wiersze z opisami, a w dziale Wygląd podgląd na żywo, który pokazuje każdą zmianę motywu i menu.",
        "Nowy edytor motywów: kolory są jak paleta farb, klikasz pas i wybierasz odcień myszą, a mały launcher obok i cały Aerion od razu się przebarwiają. Przy każdym kolorze jest napisane, do czego służy.",
        "Nowe Statystyki: trzy najczęściej grane instancje stoją na podium ze zdjęciami Twoich światów, a reszta jest na liście pod nimi. Tak samo zobaczysz wersje, loadery, serwery i mody. Wykres pokaże miesiące, dni tygodnia albo godziny, o których grasz.",
        "Nowa strona Chmura: wybrany świat na wielkim zdjęciu, a pod nim oś z dniami, z których masz kopie. Klikasz dzień i „Przywróć ten dzień”. Po lewej widać, które światy są zapisane, a światy bez chmury włączysz tam jednym kliknięciem.",
        "Zrzuty ekranu: większe zdjęcia, a po najechaniu od razu kopiujesz, zapisujesz albo usuwasz. Zaznacz kilka naraz (z Shiftem cały ciąg), żeby zapisać je do folderu albo usunąć. Podgląd jest prawie na całe okno, także w zakładce instancji.",
        "Nowa strona Konta: Twoje konta stoją obok siebie jako postacie w swoich skinach. Klikasz postać i grasz na tym koncie, a miejsce na nowe konto jest na końcu rzędu.",
        "Nowa strona Wydajność: po grze launcher mówi zwykłymi słowami, jak chodziła, i jednym guzikiem poprawia to, co może. W trakcie gry w tym miejscu jest duży licznik FPS, a słupki porównują ostatnie gry.",
        "Konsola: po awarii na górze widać, co wysypało grę, i guzik, który wyłącza winny mod albo dodaje pamięć i od razu uruchamia grę. Same błędy albo uwagi pokażesz jednym kliknięciem, a logi przewijają się za grą, dopóki nie przewiniesz ich w górę.",
        "Nowa strona HUD: duży ekran gry, na którym przeciągasz moduły, a obok lista z opisami i wyszukiwarką. Miejsce, rozmiar i blokadę ustawisz paskiem pod ekranem, a „Cofnij” (Ctrl+Z) cofa zmiany.",
        "Funkcje gry w launcherze: czytelne wiersze z opisami, wyszukiwarka i grupy, a funkcje zakazane na części serwerów są osobno.",
        "Zestawy: zapisz skin razem z peleryną, np. „PvP” albo „Zima”, i zakładaj oba jednym kliknięciem.",
        "Podgląd świata lekko rusza się za myszą, jak widok za oknem. Wyłączysz to w Ustawienia → Wygląd.",
        "Nazwę instancji zmienisz ołówkiem obok niej na stronie Instancje albo w menu „⋯” → „Zmień nazwę”. Nowa instancja nie dostanie już zajętej nazwy.",
        "Minecraft 26.4.1: mod Aerion działa na nim od razu.",
        "Jeden wygląd stron: „Wyspy”. Układy „Klasyczny” i „Lista” zniknęły.",
        "Ikonę instancji zmienisz teraz w jej menu „⋯” → „Zmień ikonę”.",
        "Gotowy zestaw HUD wybrany w launcherze zapisuje się jako osobny profil, Twój układ zostaje bez zmian.",
        "Przed zmianą wersji instancji launcher uprzedza, gdy mod Aerion na nowej nie zadziała, i proponuje kopię.",
        "Podsumowanie po grze nie ocenia już sesji krótszych niż 5 minut.",
        "Poprawka: dwie szybkie zmiany w Ustawieniach nie cofają się już nawzajem.",
        "Poprawka: gdy strona się nie wczyta, launcher mówi o tym i daje przycisk „Spróbuj ponownie”.",
        "Poprawka: rozwijane menu nie prześwituje już przy wyglądzie „Szkło”.",
        "Zamykanie launchera, gdy coś jeszcze trwa (instalacja, wysyłanie świata), najpierw pyta.",
        "Punkty, mapa i okna w grze trzymają się teraz folderu świata: dwa światy o tej samej nazwie już ich nie mieszają.",
        "Poprawka: cofnięcie aktualizacji modów nie usuwa modów dodanych później.",
        "Poprawka: nieudana kopia instancji znika sama i nie zagraża światom oryginału.",
        "Poprawka: emoji w nazwie serwera dodanego w launcherze nie psuje listy serwerów w grze.",
        "Poprawka: tryb streamera zasłania też koordynaty i serwer we własnym tekście na HUD.",
        "Poprawka: nieudaną aktualizację launchera można spróbować zainstalować jeszcze raz.",
        "Poprawka: w jasnych motywach wygląd „Szkło” ma widoczne krawędzie i przyciski, a napisy na zdjęciach są czytelne w każdym motywie.",
        "Szczegóły moda otwierają się jak plakat: duże zdjęcie, nazwa i „Zainstaluj”, a pod nimi opis, galeria i wszystkie wersje. Zdjęcia przewiniesz strzałkami.",
        "Instalacja moda pokazuje jeden komunikat zamiast dwóch, dopiero gdy mod jest naprawdę wgrany.",
      ],
      en: [
        "A new Start page: a preview of your last world in a lit frame, and beside it your favourite and latest instances as cards. The star on a card makes it a favourite.",
        "Your player stands big in front of the preview, as if stepping out of it. Hide it or move it to the left with the sliders in the top right corner.",
        "The corner of Start shows the friends who are online now (with the chat on). When one hosts a world, you join it with one click. Rather not be seen? Hide it on the Friends page.",
        "Start has three looks: World view, Big names (made for the arrow keys and Enter) and Island. Switch them with the sliders in the top right corner.",
        "The Aerion mod takes the world's picture when you open the pause menu. It is sharp now even on a big screen.",
        "The launcher grows smoothly with its window: the world's name, the cards, the buttons and your player on Start are big on a huge screen too.",
        "A new Instances page: covers like in a library of games, with a picture of the last world and the game's version. Many instances? Grid shows them all at once.",
        "Under the covers is the chosen instance’s big name with Play and Open, and beside it pictures of its last worlds and servers: click one and play. Those with the same name can be told apart.",
        "The whole launcher moves smoothly: pages and tabs come in alike, windows, menus and notes fade away gently, and the chosen cover steps forward. No fan of animations? ‘Animations and effects: Off’ in Settings now stops all of them.",
        "Your player on Start looks at the cursor in the lite mode too, and the shoulders turn after the head.",
        "A new Friends page: friends stand together on a stage, the chosen one grows and gets a big Join, and the talk is beside. The rest are tiles under the stage, with a search once there are many.",
        "A new Mods page: filters on the left, a readable list with descriptions in the middle, and on the right the pictures and whole description of the chosen mod with a big Install. Arrow keys go through the mods too.",
        "A new Skins page: the chosen skin on a big poster in its own colour, and the whole library under it. Change the arrangement in Settings → Appearance → Pages.",
        "A new instance page: a big picture of the last world with the name and Play, and under it the tabs and a clear list of mods with what each one does. Click a mod to change its version or remove it. Settings → Appearance → Pages moves the picture to the side.",
        "The worlds and servers of an instance have their own pictures with Play or Join, and a world's copies open with one click. A screenshot can be the instance's picture, and its logs have filters and copying.",
        "New Settings: the sections on the left say what is set in each, the settings are readable rows with descriptions, and Appearance has a live preview that shows every change of the theme and the menu.",
        "New theme editor: the colours are a paint box, click a bar and pick the shade with the mouse, while a small launcher beside it and all of Aerion change at once. Every colour says what it is for.",
        "New Statistics: your three most played instances stand on a podium with pictures of your worlds, and the rest are listed under them. Versions, loaders, servers and mods have a podium too. The chart shows months, days of the week or the hours you play.",
        "A new Cloud page: the chosen world on a big picture, and under it a line of the days you have copies from. Click a day and “Go back to this day”. On the left you see which worlds are saved, and turn the cloud on for the others with one click.",
        "Screenshots: bigger pictures, and under the mouse you copy, save or delete them right away. Mark several at once (with Shift a whole row) to save them into a folder or delete them. The big view takes nearly the whole window, in an instance's tab too.",
        "A new Accounts page: your accounts stand side by side as players in their own skins. Click one to play on it; the place for a new account is at the end of the row.",
        "A new Performance page: after a game the launcher says in plain words how it ran and fixes what it can with one button. While you play, a big FPS gauge stands there, and bars compare your last games.",
        "Console: after a crash the top says what broke the game, with a button that turns the broken mod off or adds memory and starts the game again. One click shows only the errors or warnings, and the log follows the game until you scroll up.",
        "New HUD page: a big game screen to drag modules on, with a searchable list and descriptions beside it. A bar under the screen sets the place, size and lock, and Undo (Ctrl+Z) takes changes back.",
        "Game features in the launcher: readable rows with descriptions, a search and groups, and the ones some servers forbid stand apart.",
        "Outfits: save a skin together with a cape, like PvP or Winter, and put both on with one click.",
        "The world's preview moves slightly with the mouse, like the view behind a window. Turn it off in Settings → Appearance.",
        "Rename an instance with the pencil beside its name on the Instances page, or in its “⋯” menu → Rename. A new instance no longer gets a name that is taken.",
        "Minecraft 26.4.1: the Aerion mod runs on it right away.",
        "One look for the pages: Islands. The Classic and List layouts are gone.",
        "An instance's icon is now changed in its “⋯” menu → Change icon.",
        "A ready HUD layout picked in the launcher becomes its own profile, your layout stays as it is.",
        "Before an instance changes version, the launcher warns when the Aerion mod won't run there and suggests a copy.",
        "The after-game summary no longer judges sessions shorter than 5 minutes.",
        "Fixed: two quick changes in Settings no longer undo each other.",
        "Fixed: when a page fails to load, the launcher says so and offers a “Try again” button.",
        "Fixed: drop-down menus are no longer see-through in the Glass look.",
        "Closing the launcher while something still runs (an install, a world going up) asks first.",
        "Waypoints, the map and windows in the game now belong to the world's folder: two worlds of the same name no longer mix them.",
        "Fixed: undoing a mod update no longer removes mods added after it.",
        "Fixed: a failed copy of an instance cleans up after itself and can't endanger the original's worlds.",
        "Fixed: an emoji in the name of a server added in the launcher no longer breaks the game's server list.",
        "Fixed: streamer mode also hides coordinates and the server in your own HUD text.",
        "Fixed: a launcher update that failed to install can be tried again.",
        "Fixed: in light themes the Glass look has visible edges and buttons, and text on pictures is readable in every theme.",
        "A mod's details open like a poster: a big picture, the name and Install, and under them the description, the gallery and every version. The arrow keys go through the pictures.",
        "Installing a mod shows one message instead of two, once the mod is really there.",
      ],
    },
  },
  {
    version: "1.22.0",
    notes: {
      pl: [
        "Trzy nowe mody przyspieszające: szybsze skrzynie, cząsteczki i liście. Istniejącej instancji dodasz je w Zawartości: „Mody przyspieszające” → Dodaj.",
        "Podsumowanie po grze ocenia uczciwiej: nie liczy czasu, gdy gra sama zwalnia w tle, i nie straszy brakiem pamięci bez powodu.",
        "Gdy FPS trzyma VSync albo limit klatek, podsumowanie to powie, a „Zdejmij limit” wyłączy oba.",
        "Gotowe zestawy HUD: PvP, Przetrwanie, Budowanie, Nagrywanie i Minimalny (mod Aerion 1.29.0). Każdy to osobny profil, Twój układ zostaje bez zmian.",
        "Poprawka: przerwane pobieranie modów nie zostawia już moda bez wymaganych bibliotek.",
        "Poprawka: ikonki przy Minecraft Realms na ekranie tytułowym nie wchodzą już na napis.",
      ],
      en: [
        "Three new speed-up mods: faster chests, particles and leaves. Add them to an existing instance under Content: Performance mods → Add.",
        "The after-game summary is fairer: time when the game slows itself in the background doesn't count, and there are no needless memory warnings.",
        "When VSync or the frame limit holds your FPS back, the summary says so, and “Lift the limit” turns both off.",
        "Ready HUD layouts: PvP, Survival, Building, Recording and Minimal (Aerion mod 1.29.0). Each is its own profile, your layout stays as it is.",
        "Fixed: an interrupted mod download no longer leaves a mod without the libraries it needs.",
        "Fixed: the icons on the Minecraft Realms button of the title screen no longer cover its text.",
      ],
    },
  },
  {
    version: "1.21.0",
    notes: {
      pl: [
        "Nowe menu moda „Wyspy” (mod Aerion 1.28.0): osobne panele nad grą, osiem miejsc zamiast piętnastu. Samo odsuwa się od modułu, który ustawiasz.",
        "Wolisz poprzednie menu? W grze: Ustawienia → Układ → „Na żywo”. Jeśli układ był już przez Ciebie wybrany, zostaje bez zmian.",
        "Ustawienia modułów w częściach: opcje zależne pokazują się dopiero, gdy coś zmieniają, a „Przywróć domyślne” jest pod nimi.",
        "Nowy ekran tytułowy: karty ostatnich światów i serwerów, wejście jednym kliknięciem. Inne układy są pod pędzlem.",
        "Launcher: układ stron „Wyspy” na próbę, domyślnie wyłączony (Ustawienia → Wygląd → Eksperymentalne).",
      ],
      en: [
        "A new mod menu, Islands (Aerion mod 1.28.0): separate panels over the game, eight places instead of fifteen. It moves out of the way of the module you are setting up.",
        "Prefer the previous menu? In the game: Settings → Layout → Live. A layout you had already picked stays as it is.",
        "Module settings in parts: options that depend on another show only when they matter, with Restore defaults under them.",
        "A new title screen: cards of your last worlds and servers, one click to get in. Other layouts are under the brush.",
        "Launcher: the Islands page layout to try out, off by default (Settings → Appearance → Experimental).",
      ],
    },
  },
  {
    version: "1.20.1",
    notes: {
      pl: [
        "Nowa strona Znajomi: jedna lista, a rozmowa otwiera się obok niej.",
        "Przy włączonym czacie ktoś trafia do znajomych dopiero, gdy przyjmie zaproszenie.",
        "W grze Shift+Tab otwiera i zamyka Znajomych (mod Aerion 1.27.0).",
        "Menu Znajomych w grze: twarze, czytelniejsze rozmowy, otwierają się na najnowszych wiadomościach.",
        "Poprawka: obie osoby widzą wiadomości w tej samej kolejności, nawet gdy któryś zegar źle chodzi.",
      ],
      en: [
        "A new Friends page: one list, with the talk opening beside it.",
        "With the chat on, someone is your friend only once they accept your invitation.",
        "In the game, Shift+Tab opens and closes your friends (Aerion mod 1.27.0).",
        "The friends menu in the game: faces, clearer talks that open at the newest message.",
        "Fix: both friends see messages in the same order, even when a clock is wrong.",
      ],
    },
  },
  {
    version: "1.20.0",
    notes: {
      pl: [
        "Czat ze znajomymi (test, domyślnie wyłączony): włącz „Serwer Aeriona” w Ustawienia → Zaawansowane, a potem pisz na stronie Znajomi. Potrzebne konto Microsoft.",
        "Ten sam przełącznik pozwala wybrać, którą odznakę widzą inni.",
        "Nowe strony instancji (test, domyślnie wyłączone): Ustawienia → Wygląd → Eksperymentalne. Podgląd obok listy, przyciski w jednym panelu i własny baner każdej instancji.",
        "Mod Aerion 1.26.0: strona Znajomi w menu gry, gdy czat jest włączony.",
      ],
      en: [
        "Friends' chat (test, off by default): turn on the Aerion server in Settings → Advanced, then write on the Friends page. Needs a Microsoft account.",
        "The same switch lets you choose which of your badges others see.",
        "New instance pages (test, off by default): Settings → Appearance → Experimental. A preview beside the list, the buttons in one panel and a banner of your own for each instance.",
        "Aerion mod 1.26.0: a Friends page in the game menu while the chat is on.",
      ],
    },
  },
  {
    version: "1.19.0",
    notes: {
      pl: [
        "Zawartość instancji: jeden przycisk aktualizacji, a rzadsze narzędzia są w menu „⋯”.",
        "Statystyki mają kartę Rekordy, Wydajność pokazuje FPS z ostatniej gry zamiast pustego panelu, a strona Chmury najpierw wyjaśnia, co daje.",
        "Ustawienia → O programie: karta „Twój komputer” (system, procesor, pamięć, karta graficzna) z przyciskiem Kopiuj, przydatna przy zgłaszaniu błędów.",
        "Na Linuksie: GameMode, MangoHud i mocniejsza karta graficzna jako przełączniki w Ustawienia → Gra.",
        "Mod Aerion 1.25.0: krótki samouczek przy pierwszym otwarciu edytora HUD (można go włączyć ponownie z pomocy pod H), a przełącznik w nagłówku strony nie zasłania już przycisku pomniejszania.",
      ],
      en: [
        'Instance content: one update button, rarer tools in a "⋯" menu.',
        "Statistics have a Records card, Performance shows the last game's FPS instead of an empty panel, and the Cloud page first explains what it does.",
        'Settings → About: a "Your computer" card (system, processor, memory, graphics card) with a Copy button, handy for bug reports.',
        "On Linux: GameMode, MangoHud and the stronger graphics card as switches in Settings → Game.",
        "Aerion mod 1.25.0: a short tour the first time the HUD editor opens (start it again from the help under H), and the page header's switch no longer covers the shrink button.",
      ],
    },
  },
  {
    version: "1.18.1",
    notes: {
      pl: [
        "Wyszukiwarka w ustawieniach znowu pokazuje pojedyncze opcje w blokach i sama otwiera zwinięte sekcje.",
        "Przy wyborach w zakładce Wygląd jest przycisk powrotu do domyślnego.",
        "Mod Aerion 1.24.1: menu w grze jest przebudowane od środka, żeby nowe rzeczy dało się szybciej dodawać. Wygląda i działa tak samo.",
      ],
      en: [
        "Settings search again shows single options inside blocks and opens folded sections by itself.",
        "The choices on the Appearance page have a button back to the default.",
        "Aerion mod 1.24.1: the game menu is rebuilt inside so new things can be added faster. It looks and works the same.",
      ],
    },
  },
  {
    version: "1.18.0",
    notes: {
      pl: [
        "Ustawienia mają wyszukiwarkę, przy każdym zmienionym ustawieniu jest przycisk powrotu do domyślnego, a w menu konta są szybkie ustawienia.",
        "Wygląd: kształt przycisków i ułożenie menu wybierasz osobno od wyglądu, np. kwadratowe przyciski albo klasyczne sloty w neonie. Zakładka Wygląd jest ułożona na nowo i ma podgląd menu.",
        "Poprawki: kategorie modów po polsku, liczby z przecinkiem, czytelny komunikat o haśle w systemie, kliknięcie wersji moda otwiera listę wersji.",
        "Mod Aerion 1.24.0: podgląd ognia w ustawieniach niskiego ognia, a dźwięki są podzielone na rodzaje (wrogie, przyjazne, gracz i inne) w rozwijanych grupach.",
      ],
      en: [
        "Settings have a search box, each changed setting has a button back to the default, and the account menu has quick settings.",
        "Look: button shape and menu layout are chosen apart from the look, e.g. square buttons or classic slots in neon. The Appearance page is laid out anew with a menu preview.",
        "Fixes: mod categories in your language, local decimal numbers, a clear password-store message, clicking a mod's version opens its versions.",
        "Aerion mod 1.24.0: a fire preview in the low fire settings, and sounds are split by kind (hostile, friendly, player and more) in folding groups.",
      ],
    },
  },
  {
    version: "1.17.0",
    notes: {
      pl: [
        "Ustawienia launchera są podzielone na strony w trzech grupach: Launcher, Gra i Inne. Każda strona ma krótkie podtytuły, a nowe strony to Wydajność, Aktualizacje i W grze.",
        "Mod Aerion 1.23.0: na ekranie tytułowym jest zębatka z ustawieniami Aerion: okno menu, otwieranie, dźwięki i wydajność.",
        "Mod Aerion 1.23.0: menu gry jest podzielone na pięć grup, a listy modułów w HUD i Grze na mniejsze grupy według tego, do czego służą. Zakładka Wygląd też ma grupy.",
      ],
      en: [
        "The launcher's settings are split into pages in three groups: Launcher, Game and Other. Each page has short subheadings, and the new pages are Performance, Updates and In game.",
        "Aerion mod 1.23.0: a cog on the title screen opens Aerion's settings: menu window, opening, sounds and performance.",
        "Aerion mod 1.23.0: the game menu is in five groups, and the HUD and Game module lists are in smaller groups by what each module is for. The Look tab has groups too.",
      ],
    },
  },
  {
    version: "1.16.1",
    notes: {
      pl: [
        "Mod Aerion 1.22.1: przy pierwszym uruchomieniu gry krótka wstępna konfiguracja: motyw i styl menu, gotowy zestaw HUD (PvP, przetrwanie i budowanie, minimalny), głośność gry, muzyki i menu, a na końcu podsumowanie. Otworzysz ją znowu w zakładce Wygląd.",
        "Mod Aerion 1.22.1: moduły HUD z tłem „motyw” wyglądają jak menu w wybranym stylu: szkło, pełny, vanilla albo neon.",
        "Mod Aerion 1.22.1: zakładka Narzędzia jest podzielona na grupy: Ty i sterowanie, Świat, Dodatki.",
      ],
      en: [
        "Aerion mod 1.22.1: a short first setup when the game starts for the first time: theme and menu style, a ready HUD set (PvP, survival and building, minimal), game, music and menu volume, then a summary. The Look tab opens it again.",
        "Aerion mod 1.22.1: HUD modules with the “theme” background look like the menu in the chosen style: glass, solid, vanilla or neon.",
        "Aerion mod 1.22.1: the Tools tab is split into groups: You and controls, World, Extras.",
      ],
    },
  },
  {
    version: "1.16.0",
    notes: {
      pl: [
        "Mod Aerion 1.22.0: profile HUD można udostępniać: „Kopiuj kod” albo „Zapisz do pliku”, a znajomy dodaje je w karcie „Profil od znajomego”. Jest też „Klonuj” i osobny klawisz dla każdego profilu.",
        "Mod Aerion 1.22.0: gwiazdka przy module przenosi go do „Ulubionych” na górze listy, a oko chowa go na dół do „Ukrytych”. Listę można też ułożyć alfabetycznie albo włączonymi na górze.",
        "Mod Aerion 1.22.0: w Wyglądzie gry ustawisz rozmiar menu, animację otwarcia i jej szybkość.",
        "Mod Aerion 1.22.0: w układzie HUD przytrzymaj Alt nad modułem, żeby zobaczyć odstępy do innych modułów i krawędzi ekranu.",
      ],
      en: [
        "Aerion mod 1.22.0: HUD profiles can be shared: “Copy code” or “Save to file”, and a friend adds them in the “A friend's profile” card. There is also “Duplicate” and a key of its own for each profile.",
        "Aerion mod 1.22.0: the star beside a module moves it to “Favourites” at the top of the list, and the eye hides it at the bottom under “Hidden”. The list can also be ordered A–Z or with switched-on modules first.",
        "Aerion mod 1.22.0: Game look lets you set the menu's size, opening animation and its speed.",
        "Aerion mod 1.22.0: in the HUD layout, hold Alt over a module to see its distances to other modules and the screen's edges.",
      ],
    },
  },
  {
    version: "1.15.1",
    notes: {
      pl: [
        "Mod Aerion 1.21.0: w ekwipunku konia, osła, muła, lamy i wielbłąda widać prędkość, wysokość skoku, zdrowie i siłę, a koń ma ocenę w procentach. Zwierzę ze skrzynią pokazuje je na karcie obok okna.",
        "Mod Aerion 1.21.0: nowy moduł HUD „Statystyki konia” pokazuje to samo podczas jazdy albo dla zwierzęcia, na które patrzysz.",
        "Mod Aerion 1.21.0: przyciski na środku układu HUD (prawy Shift) mają styl i kolor wybrany w Wyglądzie, jak reszta menu.",
        "Mod Aerion 1.21.0: długie nazwy w nagłówkach menu Aerion nie nachodzą już na przełącznik.",
      ],
      en: [
        "Aerion mod 1.21.0: the inventory of a horse, donkey, mule, llama or camel shows its speed, jump height, health and strength, and a horse gets a score in percent. An animal with a chest shows them on a card beside the window.",
        "Aerion mod 1.21.0: a new HUD module “Horse stats” shows the same while you ride or for the animal you look at.",
        "Aerion mod 1.21.0: the buttons in the middle of the HUD layout (Right Shift) use the style and colour picked under Look, like the rest of the menu.",
        "Aerion mod 1.21.0: long names in the Aerion menu's headings no longer run into the switch.",
      ],
    },
  },
  {
    version: "1.15.0",
    notes: {
      pl: [
        "Mod Aerion 1.20.0: w menu w grze nowa zakładka Chmura: miejsce na Dysku Google, każdy świat tej instancji ze stanem i liczbą kopii, historia kopii, „Wszystkie światy” i pobieranie światów z Dysku.",
        "Mod Aerion 1.20.0: prawy Shift znów otwiera układ HUD z przyciskiem Moduły na środku, który prowadzi do całego menu. Przytrzymanie dalej pokazuje szybkie przełączniki.",
        "Ustawienia → Gra pokazują wszystkie instancje z przełącznikiem wspólnych ustawień gry, więc od razu widać, której klawisze nie przechodzą do innych.",
        "Nieudane pobranie świata z chmury nie zostawia już pustego folderu świata i nie rusza świata, który był na miejscu.",
      ],
      en: [
        "Aerion mod 1.20.0: a new Cloud tab in the in-game menu: Google Drive space, every world of this instance with its state and number of copies, copy history, “Every world” and downloading worlds from the Drive.",
        "Aerion mod 1.20.0: Right Shift opens the HUD layout again, with the Modules button in the middle leading to the whole menu. Holding it still shows the quick switches.",
        "Settings → Game lists every instance with its shared game settings switch, so you see at once whose keys don't pass to the others.",
        "A failed world download from the cloud no longer leaves an empty world folder, and leaves the world that was there untouched.",
      ],
    },
  },
  {
    version: "1.14.2",
    notes: {
      pl: [
        "Mod Aerion 1.19.0: Stan zbroi pokazuje, ile butelek expa trzeba, by naprawić do pełna zbroję z Naprawą (np. „x36”). Opcja „Butelki expa do naprawy” jest włączona od razu.",
      ],
      en: [
        "Aerion mod 1.19.0: Armor status shows how many XP bottles it takes to mend your Mending armor to full (e.g. “x36”). The “XP bottles to mend” option is on by default.",
      ],
    },
  },
  {
    version: "1.14.1",
    notes: {
      pl: [
        "Na Linuksie strony nie zacinają się już przy pierwszym otwarciu (Ustawienia: z ok. 0,35 s do 0,1 s).",
        "Lista sekcji w Ustawieniach przewija dokładnie do wybranej sekcji i podświetla właściwą.",
      ],
      en: [
        "On Linux, pages no longer stall the first time they open (Settings: from about 0.35 s to 0.1 s).",
        "The section list in Settings scrolls exactly to the chosen section and marks the right one.",
      ],
    },
  },
  {
    version: "1.14.0",
    notes: {
      pl: [
        "Nowa strona Chmura (menu pod głową skina, Ctrl+K): konto Google, ile miejsca zajmują kopie i ile zostało na Dysku, a pod spodem wszystkie światy w chmurze.",
        "„Wszystkie światy” przy instancji: każdy świat od razu trafia do chmury, a nowe dołączają same. Świat wyłączony ręcznie zostaje wyłączony.",
        "Sprzątanie miejsca: sortowanie po rozmiarze i dacie oraz „Zostaw tylko najnowsze”, które usuwa starsze kopie wszystkich światów albo jednego.",
      ],
      en: [
        "A new Cloud page (skin head menu, Ctrl+K): your Google account, how much space the copies take and how much is left on the Drive, and every world in the cloud below.",
        "“All worlds” on an instance: every world goes to the cloud right away and new ones join by themselves. A world switched off by hand stays off.",
        "Freeing space: sort by size or date, and “Keep only the newest” deletes the older copies of every world or of one.",
      ],
    },
  },
  {
    version: "1.13.2",
    notes: {
      pl: [
        "Naprawione losowe zawieszanie się okna launchera na kartach NVIDIA (Linux). Okno przestawało reagować po minucie lub dwóch klikania.",
      ],
      en: [
        "Fixed the launcher window freezing at random on NVIDIA cards (Linux). It stopped responding after a minute or two of use.",
      ],
    },
  },
  {
    version: "1.13.1",
    notes: {
      pl: [
        "Pierwsze uruchomienie proponuje od razu „Minecraft + Aerion”: Fabric, mod Aeriona i mody na więcej FPS pobierają się w tle. Czysty Minecraft dalej jest do wyboru.",
        "Mod do instancji bez Fabric? Launcher zapyta, czy zmienić ją na Fabric, zamiast instalować mod, którego gra nie wczyta. W zakładce Mody takiej instancji jest to samo ostrzeżenie z przyciskiem.",
        "Na stronie Start jest przycisk „HUD w grze”, a przewodnik ma nowy krok o modzie Aeriona w grze (prawy Shift).",
        "Menu na dole ma podpisy pod ikonami. Wyłączysz je w „Dostosuj menu”.",
        "Bez zalogowanego konta w menu jest ikona „Zaloguj się” zamiast pustego kwadratu.",
      ],
      en: [
        "The first start offers “Minecraft + Aerion” right away: Fabric, the Aerion mod and FPS mods download in the background. Plain Minecraft is still there to pick.",
        "A mod for an instance without Fabric? The launcher asks whether to switch it to Fabric instead of installing a mod the game won't load. The Mods tab of such an instance shows the same warning with a button.",
        "Home has an “HUD in game” button, and the tour has a new step about the Aerion mod in the game (right Shift).",
        "The bottom menu shows names under its icons. Turn them off in “Customize menu”.",
        "Without a signed-in account the menu shows a “Sign in” figure instead of an empty square.",
      ],
    },
  },
  {
    version: "1.13.0",
    notes: {
      pl: [
        "Kody motywów w grze: menu Aeriona → Wygląd gry → „Kopiuj kod” i „Wklej kod”. Przed dodaniem zobaczysz kolory i nazwę motywu, a po „Dodaj” motyw od razu włączy się w grze i w launcherze.",
        "W launcherze: „Kopiuj kod motywu” w Ustawieniach → Wygląd, a wklejony kod najpierw pyta „Dodać motyw X?”. Jeśli masz już taki sam motyw, launcher po prostu go włączy.",
        "Pauza w menu do wyboru: w grze jednoosobowej świat może żyć dalej, gdy masz otwarte menu Aeriona (Wygląd gry → Menu Aeriona).",
        "Menu otwiera się na ostatniej stronie: nigdy, przez 1 minutę, przez 5 minut albo zawsze.",
      ],
      en: [
        "Theme codes in the game: Aerion menu → Game look → “Copy code” and “Paste code”. Before adding you see the theme's colours and name, and after “Add” it is switched on in the game and the launcher at once.",
        "In the launcher: “Copy theme code” in Settings → Appearance, and a pasted code asks “Add the theme X?” first. If you already have the same theme, the launcher just switches to it.",
        "Pause in the menu is your choice: in singleplayer the world can keep going while the Aerion menu is open (Game look → Aerion menu).",
        "The menu opens on the last page: never, for 1 minute, for 5 minutes or always.",
      ],
    },
  },
  {
    version: "1.12.1",
    notes: {
      pl: [
        "Wspólne ustawienia gry: gdy włączasz je w instancji, która ma inne klawisze, launcher zapyta, czy zostawić Twoje, czy wziąć wspólne. Twoje klawisze nie zginą, a po „Zostaw moje” przejdą do pozostałych instancji.",
        "Nowe instancje z pierwszego uruchomienia i z wklejonego kodu od razu korzystają ze wspólnych ustawień.",
        "Gdy okno launchera przestanie odpowiadać, samo się odświeży i powie o tym.",
      ],
      en: [
        "Shared game settings: when you turn them on in an instance with other key bindings, the launcher asks whether to keep yours or take the shared ones. Your keys are never lost, and after “Keep mine” they go to your other instances.",
        "New instances from the first start and from a pasted code use the shared settings right away.",
        "If the launcher window stops responding, it reloads itself and tells you.",
      ],
    },
  },
  {
    version: "1.12.0",
    notes: {
      pl: [
        "Zakładka Schematy w instancji: wszystkie pliki Litematiki w jednym miejscu. Dodasz je z pliku albo przeciągając na okno, a jeśli brakuje Litematiki, launcher pomoże ją znaleźć.",
        "Schematy także w grze: menu Aeriona → Narzędzia → Schematy. Lista z wyszukiwaniem, usuwanie, a nowy plik wystarczy upuścić na okno gry.",
        "Paczki danych trafiają do wybranych światów: przycisk „Światy…” przy paczce danych. Po instalacji launcher od razu podpowie, żeby je wybrać.",
        "Ikonka Aeriona przy zegarze: zagrasz w ostatnią instancję, zatrzymasz grę albo pokażesz logi bez otwierania launchera.",
        "Skróty: Ctrl+F szuka na otwartej stronie, a Ctrl+, otwiera Ustawienia.",
        "Prostsze menu w grze: prawy Shift otwiera całe menu, także z ekranu głównego (przycisk Aerion). Przy pierwszym starcie krótki przewodnik pokaże klawisze.",
      ],
      en: [
        "A Schematics tab in each instance: all your Litematica files in one place. Add them from a file or drag them onto the window, and if Litematica is missing, the launcher helps you find it.",
        "Schematics in the game too: Aerion menu → Tools → Schematics. A list with search and delete, and a new file only needs to be dropped on the game window.",
        "Data packs go into the worlds you choose: the Worlds… button next to a data pack. Right after installing one, the launcher asks which worlds.",
        "The Aerion icon next to the clock: play your last instance, stop the game or show its logs without opening the launcher.",
        "Shortcuts: Ctrl+F searches the open page, and Ctrl+, opens Settings.",
        "A simpler in-game menu: Right Shift opens the whole menu, also from the title screen (the Aerion button). On first start a short guide shows the keys.",
      ],
    },
  },
  {
    version: "1.11.0",
    notes: {
      pl: [
        "Historia kopii na Dysku Google: w Ustawieniach → Dane kliknij „Historia” przy świecie i wybierz dowolną starszą kopię. „Przywróć” zastępuje świat (obecny stan zapisze się najpierw), a „Jako nowy świat” dodaje kopię obok, bez ruszania obecnego.",
        "W grze, na liście światów, zegar obok chmurki otwiera kopie świata z Dysku. Każda wróci obok jako nowy świat.",
        "Widać, które światy są zapisane: zielona chmurka to aktualna kopia, żółta to nowe zmiany albo świat jeszcze nie wysłany. W launcherze i w grze.",
        "Świat z innej instancji nigdy nie nadpisze świata o tej samej nazwie, tylko trafi obok.",
        "W oknie skina w grze stoi podgląd Twojej postaci. Obrócisz ją myszką, a przycisk Elytra pokaże, jak wygląda Twoja peleryna na elytrze.",
        "Grupy w liście modułów (Informacje, Walka, Świat…) zwiniesz jednym kliknięciem w nagłówek.",
        "Strona Wygląd gry jest podzielona na trzy przejrzyste części: menu Aeriona, ekran główny i części gry w motywie.",
      ],
      en: [
        "Drive copy history: in Settings → Data click History next to a world and pick any older copy. Restore replaces the world (its current state is saved first), and As a new world puts the copy beside it without touching the current one.",
        "In the game's world list, a clock next to the cloud opens the world's copies on Drive. Each one comes back beside it as a new world.",
        "You can see which worlds are saved: a green cloud is an up-to-date copy, a yellow one means new changes or a world not sent yet. In the launcher and in the game.",
        "A world from another instance never overwrites a world with the same name; it lands beside it.",
        "The in-game skin window shows a preview of your player. Turn it with the mouse, and the Elytra button shows how your cape looks on an elytra.",
        "Groups in the module list (Info, Combat, World…) fold away with one click on their heading.",
        "The Game look page is split into three clear parts: the Aerion menu, the title screen and the game parts in the theme.",
      ],
    },
  },
  {
    version: "1.10.0",
    notes: {
      pl: [
        "Kopie światów na Twoim Dysku Google, wbudowane w launcher. Połącz Dysk w Ustawieniach → Dane i kliknij chmurkę przy świecie w instancji albo w grze, na liście światów.",
        "Po wyjściu z gry wybrane światy same trafiają na Dysk. Odzyskasz je na każdym komputerze, a świat z innej instancji pobierzesz jednym kliknięciem, także w grze.",
        "Launcher widzi na Dysku tylko pliki, które sam utworzył. Na Dysku zostaje 5 ostatnich kopii każdego świata.",
        "Krótki przewodnik po launcherze po pierwszym uruchomieniu. Włączysz go też z menu pod główką skina albo przez Ctrl+K.",
        "Menu konta, dymki przewodnika i wyszukiwarka w kopiowaniu ustawień pasują do wybranego wyglądu.",
        "Biblioteka skinów: skiny z dziwną nazwą pliku pokazują się jako „Skin bez nazwy”, a przycisk „Załóż” nie wystaje już z karty.",
      ],
      en: [
        "World backups on your own Google Drive, built into the launcher. Connect Drive in Settings → Data and click the cloud next to a world, in the instance or in the game's world list.",
        "When you leave the game, the chosen worlds go to Drive by themselves. Get them back on any computer, and download a world from another instance in one click, in the game too.",
        "The launcher only sees files on your Drive that it made itself. Drive keeps the last 5 copies of each world.",
        "A short guided tour of the launcher after the first start. Start it again from the menu under your skin head or with Ctrl+K.",
        "The account menu, tour bubbles and the copy-settings search follow your chosen look.",
        'Skin library: skins with odd file names show as "Unnamed skin", and the wear button no longer sticks out of the card.',
      ],
    },
  },
  {
    version: "1.9.0",
    notes: {
      pl: [
        "Klik w główkę skina przełącza konta jednym kliknięciem. Tam są też Statystyki i Wydajność.",
        "Kolejność stron w menu zmienisz przeciągając, w każdym wyglądzie. Prawy klik na menu otwiera „Dostosuj menu”, a każdą stronę można przypiąć do listy albo do małych ikonek na dole.",
        "Szukanie winnego moda: launcher wyłącza po kolei połowę modów, a ty mówisz, czy problem dalej jest. Po kilku rundach wiadomo, który mod psuje grę.",
        "Ostrzeżenia przed modami, które sprawiają problemy (np. OptiFabric, Indium), z propozycją zamiennika.",
        "Kopiowanie ustawień między instancjami z wyborem plików: ustawienia gry, konfiguracje modów i serwery, z wyszukiwarką i „Zaznacz wszystko”.",
        "Ile miejsca zajmuje każda instancja i przycisk do sprzątania (Ustawienia → Dane).",
        "Pasek stanu mówi, gdy nie ma internetu, serwery Minecrafta nie odpowiadają albo trzeba się zalogować ponownie.",
        "Statystyki mają wykresy: dni tygodnia, miesiące i serwery.",
        "Przy pobieraniu widać prędkość i ile zostało.",
        "Launcher robi kopie swoich ustawień, kont i instancji. Gdy coś się zepsuje, przy starcie możesz przywrócić ostatnią kopię.",
        "Ostrzeżenie, gdy dane launchera są w OneDrive, Dropboxie albo Google Drive (gra może przez to zwalniać).",
      ],
      en: [
        "Click the skin head to switch accounts in one click. Statistics and Performance live there too.",
        'Reorder the menu\'s pages by dragging, in every look. Right-click the menu for "Customize menu", where each page can sit in the list or among the small icons at the bottom.',
        "Find the broken mod: the launcher turns off half of your mods at a time and you say whether the problem is still there. After a few rounds you know which mod breaks the game.",
        "Warnings for mods known to cause trouble (e.g. OptiFabric, Indium), with a suggested replacement.",
        'Copy settings between instances and pick the files: game options, mod configs and servers, with search and "Select all".',
        "How much space each instance takes, and a button to clean up (Settings → Data).",
        "A status strip tells you when there's no internet, Minecraft's servers don't answer, or you need to sign in again.",
        "Statistics have charts: days of the week, months and servers.",
        "Downloads show their speed and the time left.",
        "The launcher keeps copies of its settings, accounts and instances. If something gets damaged, you can restore the last copy at startup.",
        "A warning when the launcher's data is in OneDrive, Dropbox or Google Drive (it can slow the game down).",
      ],
    },
  },
  {
    version: "1.8.0",
    notes: {
      pl: [
        "Zmiana konta w grze: Więcej → Konto i skin → Konto. Gra uruchamia się ponownie na wybranym koncie i wraca do tego samego świata albo serwera.",
        "Nowy ekran tytułowy: wyjście jako X w rogu, obok pędzel do wyglądu menu i przycisk skina, a „Opcje” to teraz „Ustawienia”.",
        "Wygląd menu (Motyw, Szkło, Pełny, Vanilla, Neon) zmienia też przyciski w grze i można wybrać ich kolor. Vanilla zostawia zwykłe przyciski gry.",
        "Panel wyglądu jest podzielony na karty, motywy i wyglądy przechodzą w siebie płynnie, a menu ma dźwięki.",
        "Nowa zakładka Ekwipunek w Wyglądzie, z podglądem kolorów ekwipunku i skrzyń.",
        "HUD: styl Vanilla dla modułów, a zbroja może mieć ramkę jak pasek szybkiego dostępu.",
        "Szybkie wyszukiwanie ustawień klawiszem, a w edytorze HUD odstępy między modułami i przesuwanie z Shift i Alt.",
        "Zrzuty ekranu w launcherze otwierają się od razu.",
      ],
      en: [
        "Switch accounts in the game: More → Account and skin → Account. The game restarts with that account and comes back to the same world or server.",
        'New title screen: quit is an X in the corner, next to a brush for the menu look and a skin button, and "Options" is now "Settings".',
        "The menu look (Theme, Glass, Solid, Vanilla, Neon) also restyles the game's buttons, and you can pick their colour. Vanilla keeps the game's own buttons.",
        "The look panel is split into cards, themes and looks fade into each other, and the menu has sounds.",
        "A new Inventory tab under Look, with a preview of inventory and chest colours.",
        "HUD: a Vanilla style for modules, and the armour module can have a hotbar-like frame.",
        "Quick settings search on a key, and in the HUD editor gaps between modules and moving with Shift and Alt.",
        "Screenshots in the launcher open at once.",
      ],
    },
  },
  {
    version: "1.7.1",
    notes: {
      pl: [
        "Okno modów w grze: przycisk Mody na ekranie tytułowym otwiera okno tylko z modami, z opisem z Modrinth, zdjęciami, wersjami i szczegółami, tak jak w launcherze.",
        "Skin i peleryna z gry: przycisk z koszulką na ekranie tytułowym. Nowy skin widać od razu, a na serwerze jeden przycisk dołącza ponownie, żeby zobaczyli go inni.",
        "Nowe wyglądy menu: Czysty, Szkło, Neon i Pływający. Działają w każdym położeniu menu, zmieniają też karty i przyciski na stronach, a motyw może mieć swój wygląd.",
        "Ustawienia są wyśrodkowane, a na szerokim oknie lista sekcji stoi z boku i pokazuje, gdzie jesteś.",
        "Tło lekko porusza się za myszką (można wyłączyć w Ustawieniach).",
        "Zmiana motywu, wyglądu i położenia menu przechodzi płynnie zamiast przeskakiwać.",
        "Strony przewijają się pod dolnym paskiem, zamiast urywać się nad nim.",
        "Moduły HUD: liczby przy suwakach można wpisać, zbroja ma kolory zużycia jak w grze, wygląd slotów z ekwipunku i odstęp przy trzymanych przedmiotach, ostrzeżenia mają ikonę, a minimapa przesuwa się płynnie.",
        "Więcej ustawień: kolor obrysu tekstu, kilka formatów RAM naraz, format daty w zegarze, wybór przedmiotów w cooldownach (też ładowanie ciosu), czas wykopania bloku trzymanym narzędziem i klawisz przełączający stoper i odliczanie.",
        "Naprawione: kolor efektu w miksturach, bieg i skradanie w statusie przełączników, nazwy biomów z wielkiej litery.",
      ],
      en: [
        "Mods window in the game: the title screen's Mods button opens a window for mods only, with the Modrinth description, pictures, versions and details, like in the launcher.",
        "Skin and cape from the game: a shirt button on the title screen. The new skin shows at once, and on a server one button rejoins so others see it too.",
        "New menu looks: Clean, Glass, Neon and Floating. They work in every menu position, also restyle cards and buttons on the pages, and a theme can bring its own look.",
        "Settings are centred, and on a wide window the list of sections stays at the side and shows where you are.",
        "The background moves slightly with the mouse (can be turned off in Settings).",
        "Changing the theme, the look or the position of the menu fades smoothly instead of jumping.",
        "Pages scroll on under the bottom bar instead of stopping above it.",
        "HUD modules: numbers beside sliders can be typed, armour shows wear colours like the game, inventory-style slots and a gap before held items, warnings have an icon, and the minimap moves smoothly.",
        "More settings: text outline colour, several RAM formats at once, the clock's date format, which items the cooldowns show (and the attack charge), how long the held tool takes to break a block, and a key that switches stopwatch and countdown.",
        "Fixed: the effect colour in potions, sprinting and sneaking in the toggle status, biome names with capital letters.",
      ],
      de: [
        "Mod-Fenster im Spiel: Der Mods-Knopf auf dem Titelbildschirm öffnet ein Fenster nur für Mods, mit der Modrinth-Beschreibung, Bildern, Versionen und Details wie im Launcher.",
        "Skin und Umhang aus dem Spiel: ein Hemd-Knopf auf dem Titelbildschirm. Der neue Skin ist sofort zu sehen, und auf einem Server tritt ein Knopf neu bei, damit ihn auch andere sehen.",
        "Neue Menü-Looks: Schlicht, Glas, Neon und Schwebend. Sie funktionieren in jeder Menüposition, gestalten auch Karten und Knöpfe auf den Seiten, und ein Theme kann seinen eigenen Look mitbringen.",
        "Die Einstellungen sind zentriert, und in einem breiten Fenster bleibt die Liste der Abschnitte an der Seite und zeigt, wo du bist.",
        "Der Hintergrund bewegt sich leicht mit der Maus (in den Einstellungen abschaltbar).",
        "Theme, Look und Position des Menüs wechseln sanft statt zu springen.",
        "Seiten scrollen unter der unteren Leiste weiter, statt über ihr abzubrechen.",
        "HUD-Module: Zahlen neben Schiebereglern lassen sich eintippen, Rüstung zeigt Abnutzungsfarben wie im Spiel, Inventar-Slots und einen Abstand vor gehaltenen Gegenständen, Warnungen haben ein Symbol, und die Minikarte bewegt sich flüssig.",
        "Mehr Einstellungen: Umrissfarbe des Texts, mehrere RAM-Formate gleichzeitig, Datumsformat der Uhr, welche Gegenstände die Abklingzeiten zeigen (auch die Schlagaufladung), wie lange das gehaltene Werkzeug für einen Block braucht, und eine Taste, die zwischen Stoppuhr und Countdown wechselt.",
        "Behoben: die Effektfarbe bei Tränken, Sprinten und Schleichen im Schalterstatus, Biomnamen mit Großbuchstaben.",
      ],
    },
  },
  {
    version: "1.7.0",
    notes: {
      pl: [
        "Mody z gry: dodawaj, aktualizuj, wyłączaj i usuwaj mody, paczki zasobów i shadery bez wychodzenia do launchera. Na ekranie tytułowym jest do tego nowy przycisk.",
        "Na Linuksie gra zostaje otwarta, gdy wczytują się nowe mody, i wraca w to samo miejsce. Na Windowsie uruchamia się ponownie.",
        "Tło menu z Twojego świata: zrób zdjęcie albo panoramę 360° w grze i ustaw ją na ekranie tytułowym.",
        "Panel „Wygląd” na ekranie tytułowym: przyciski Aerion albo Vanilla i wybór dowolnego koloru tła.",
        "Hitboxy: osobny kolor i przełącznik dla każdego rodzaju moba, kolor po wycelowaniu i większy zasięg.",
        "Przezroczyste szkło łączy się między blokami w jedną szybę (wymaga Fabric API).",
        "Nowe ustawienia: kolory trafień zależne od celu, kolory nicków i licznika TNT, grubość granic chunków i przewracanie stron książek kółkiem myszy.",
        "Naprawione: psujące się suwaki, pełna jasność, poziomy światła w złych miejscach i wolno wczytująca się mapa.",
      ],
      en: [
        "Mods from the game: add, update, switch off and remove mods, resource packs and shaders without going back to the launcher. The title screen has a new button for it.",
        "On Linux the game stays open while new mods load and brings you back to the same place. On Windows it restarts.",
        "Your world as the menu background: take a picture or a 360° panorama in the game and put it on the title screen.",
        "The “Look” panel on the title screen: Aerion or Vanilla buttons, and any background colour you like.",
        "Hitboxes: a colour and a switch for each kind of mob, a colour when you aim at it, and a longer range.",
        "Clear glass joins between blocks into one pane (needs Fabric API).",
        "New settings: hit colours by target, name tag and TNT timer colours, chunk border width, and turning book pages with the mouse wheel.",
        "Fixed: glitching sliders, fullbright, light levels shown in the wrong places, and the map loading slowly.",
      ],
      de: [
        "Mods aus dem Spiel: Mods, Ressourcenpakete und Shader hinzufügen, aktualisieren, abschalten und entfernen, ohne zum Launcher zu wechseln. Auf dem Titelbildschirm gibt es dafür einen neuen Knopf.",
        "Unter Linux bleibt das Spiel offen, während neue Mods laden, und bringt dich an dieselbe Stelle zurück. Unter Windows startet es neu.",
        "Deine Welt als Menühintergrund: Nimm im Spiel ein Bild oder ein 360°-Panorama auf und setze es auf den Titelbildschirm.",
        "Das Aussehen-Panel auf dem Titelbildschirm: Knöpfe im Aerion- oder Vanilla-Stil und jede beliebige Hintergrundfarbe.",
        "Hitboxen: Farbe und Schalter für jede Mob-Art, eine Farbe beim Anvisieren und mehr Reichweite.",
        "Klares Glas verbindet sich zwischen Blöcken zu einer Scheibe (braucht Fabric API).",
        "Neue Einstellungen: Trefferfarben je nach Ziel, Farben für Namensschilder und TNT-Timer, Breite der Chunk-Grenzen und Buchseiten mit dem Mausrad umblättern.",
        "Behoben: fehlerhafte Regler, volle Helligkeit, Lichtstufen an falschen Stellen und eine langsam ladende Karte.",
      ],
    },
  },
  {
    version: "1.6.4",
    notes: {
      pl: [
        "Nowy wygląd menu w grze: ustawienia modułu w zakładkach u góry, podgląd modułu, który zostaje na miejscu i rośnie razem z modułem, oraz płynne animacje (także przy wychodzeniu z menu).",
        "Funkcje moda włączają się od razu, bez ponownego uruchamiania gry.",
        "Kolory świata: bardziej lub mniej kolorowy świat (0–200%), a HUD zostaje bez zmian.",
        "Rozmycie ruchu działa już na Minecraft 26.4.",
        "Stoper umie odliczać w dół od ustawionego czasu i dzwoni na koniec.",
        "Zestawy paczek zasobów: zapisz paczki pod nazwą i przełączaj je klawiszem albo z koła skrótów.",
        "FPS i wykres FPS mogą pokazywać 1% low, czyli przycięcia.",
        "Mikstury mogą błyszczeć jak zaklęte przedmioty.",
        "Launcher po niemiecku (wersja beta).",
      ],
      en: [
        "A new look for the in-game menu: a module's settings in tabs along the top, a module preview that stays in place and grows with the module, and smooth animations (leaving the menu too).",
        "Mod features switch on at once, without restarting the game.",
        "World colours: a more or less colourful world (0–200%), while the HUD keeps its colours.",
        "Motion blur now works on Minecraft 26.4.",
        "The stopwatch can count down from a set time and rings at the end.",
        "Resource pack sets: save packs under a name and switch them with a key or from the quick wheel.",
        "FPS and the FPS graph can show the 1% low, i.e. stutters.",
        "Potions can shine like enchanted items.",
        "The launcher in German (beta).",
      ],
      de: [
        "Ein neues Aussehen für das Menü im Spiel: die Einstellungen eines Moduls in Reitern oben, eine Modulvorschau, die stehen bleibt und mit dem Modul wächst, und flüssige Animationen (auch beim Verlassen des Menüs).",
        "Mod-Funktionen schalten sich sofort ein, ohne das Spiel neu zu starten.",
        "Weltfarben: eine mehr oder weniger bunte Welt (0–200 %), das HUD behält seine Farben.",
        "Bewegungsunschärfe funktioniert jetzt auch in Minecraft 26.4.",
        "Die Stoppuhr kann von einer eingestellten Zeit herunterzählen und klingelt am Ende.",
        "Ressourcenpaket-Sets: Speichere Pakete unter einem Namen und wechsle sie per Taste oder über das Schnellrad.",
        "FPS und der FPS-Graph können die 1%-Low-Werte zeigen, also Ruckler.",
        "Tränke können wie verzauberte Gegenstände glänzen.",
        "Der Launcher auf Deutsch (Beta).",
      ],
    },
  },
  {
    version: "1.6.3",
    notes: {
      pl: [
        "Pokazuj moduł HUD w kilku sytuacjach naraz (np. przy skradaniu albo z mieczem w ręce). Doszły nowe: spadanie, łuk, jedzenie, otwarty ekwipunek, przetrwanie i kreatywny.",
        "Moduł „Własny tekst”: wpisz dowolny napis z wartościami, np. {fps}, {ping} albo {biome}.",
        "W grze: zaznacz kilka modułów (Shift + klik albo ramka), wyrównaj je, rozłóż równo i przesuwaj razem. Doszły też: kopiowanie wyglądu, blokada modułu i „Ponów” (Ctrl+Y).",
        "Przy każdym module widać, ile czasu klatki zajmuje.",
        "Ostrzeżenie o totemie może mieć Twój własny tekst.",
        "Połysk zaklęć w dowolnym kolorze (także w kolorze akcentu) i z regulacją siły.",
        "Księga receptur i przekreślona strzałka (np. w kowadle) są w kolorach motywu.",
      ],
      en: [
        "Show a HUD module in several situations at once (e.g. while sneaking or holding a sword). New ones: falling, bow, food, open inventory, survival and creative.",
        "A “Custom text” module: type any text with values such as {fps}, {ping} or {biome}.",
        "In the game: pick several modules (Shift + click or a frame), align them, spread them evenly and move them together. Also new: copying a module's look, locking a module and “Redo” (Ctrl+Y).",
        "Each module shows how much frame time it takes.",
        "The totem warning can show your own text.",
        "The enchantment glint in any colour (the accent too) with an adjustable strength.",
        "The recipe book and the crossed-out arrow (e.g. in the anvil) follow the theme's colours.",
      ],
      de: [
        "Zeige ein HUD-Modul in mehreren Situationen zugleich (z. B. beim Schleichen oder mit einem Schwert in der Hand). Neu: Fallen, Bogen, Essen, offenes Inventar, Überleben und Kreativ.",
        "Ein Modul „Eigener Text“: Schreib beliebigen Text mit Werten wie {fps}, {ping} oder {biome}.",
        "Im Spiel: Wähle mehrere Module aus (Umschalt + Klick oder ein Rahmen), richte sie aus, verteile sie gleichmäßig und verschiebe sie gemeinsam. Außerdem neu: Aussehen kopieren, Module sperren und „Wiederholen“ (Strg+Y).",
        "Jedes Modul zeigt, wie viel Zeit es pro Bild braucht.",
        "Die Totemwarnung kann deinen eigenen Text zeigen.",
        "Der Verzauberungsglanz in jeder Farbe (auch in der Akzentfarbe) und mit einstellbarer Stärke.",
        "Das Rezeptbuch und der durchgestrichene Pfeil (z. B. im Amboss) folgen den Farben des Themas.",
      ],
    },
  },
  {
    version: "1.6.2",
    notes: {
      pl: [
        "Kolumny modułów HUD: upuść moduł pod innym, a się przypnie. Kolumna przesuwa się razem i sama się dosuwa, gdy któryś moduł znika.",
        "Własne progi i kolory dla FPS, pingu i pamięci. Można je też pokazywać tylko wtedy, gdy jest gorzej.",
        "Ostrzeżenie o totemie: moduł HUD, który przypomina, gdy w drugiej ręce długo nie ma totemu.",
        "Mapa i minimapa bez czarnych kropek pod pochodniami, szkłem i szynami.",
      ],
      en: [
        "HUD module columns: drop a module under another and it attaches. The column moves as one and closes up when a module hides.",
        "Your own thresholds and colours for FPS, ping and memory. They can also show only when things get worse.",
        "Totem warning: a HUD module that reminds you when your off hand has had no totem for a while.",
        "The map and minimap no longer show black dots under torches, glass and rails.",
      ],
      de: [
        "Spalten für HUD-Module: Lege ein Modul unter ein anderes, und es wird angeheftet. Die Spalte bewegt sich gemeinsam und rückt nach, wenn ein Modul verschwindet.",
        "Eigene Schwellen und Farben für FPS, Ping und Speicher. Sie lassen sich auch nur anzeigen, wenn es schlechter wird.",
        "Totemwarnung: ein HUD-Modul, das erinnert, wenn die Zweithand länger kein Totem hält.",
        "Karte und Minikarte zeigen keine schwarzen Punkte mehr unter Fackeln, Glas und Schienen.",
      ],
    },
  },
  {
    version: "1.6.1",
    notes: {
      pl: [
        "Mod Aeriona działa na Minecraft 26.4 (oraz dalej na 26.3 i 1.21.11).",
        "Kropka poziomu przy celowniku: pokazuje, gdzie jest poziom, żeby w PvP trzymać celownik prosto i mieć największy zasięg. Kształt, rozmiar i kolor są do wyboru.",
        "Skórki 3D także na Twojej postaci z każdej odległości i na rękach w pierwszej osobie. Grubość warstwy ustawiasz suwakiem, a krawędzie się domykają.",
        "Kolor trafienia: suwak siły działa we właściwą stronę, więc kolory nie wychodzą już blade. Domyślnie 30 %, jak czerwień z gry.",
        "Rozjaśnienie nie zmienia już jasności zapisanej w ustawieniach gry.",
      ],
      en: [
        "The Aerion mod runs on Minecraft 26.4 (and still on 26.3 and 1.21.11).",
        "A level dot on the crosshair: it shows where level is, so in PvP you keep the crosshair straight and get the longest reach. Shape, size and colour are yours to pick.",
        "3D skins on your own character at any distance and on your arms in first person. A slider sets the layer's thickness, and the edges close up.",
        "Hit colour: the strength slider works the right way round, so colours no longer come out pale. 30 % by default, like the game's red.",
        "Fullbright no longer changes the brightness saved in the game's settings.",
      ],
      de: [
        "Die Aerion-Mod läuft auf Minecraft 26.4 (und weiterhin auf 26.3 und 1.21.11).",
        "Ein Horizontpunkt am Fadenkreuz: Er zeigt, wo die Waagerechte ist, damit du im PvP gerade zielst und die größte Reichweite hast. Form, Größe und Farbe sind wählbar.",
        "3D-Skins auch an deiner eigenen Figur in jeder Entfernung und an den Armen in der Ego-Ansicht. Ein Schieberegler stellt die Dicke der Schicht ein, und die Kanten schließen sich.",
        "Trefferfarbe: Der Stärke-Regler wirkt jetzt richtig herum, Farben wirken nicht mehr blass. Standard 30 %, wie das Rot des Spiels.",
        "Die Volle Helligkeit ändert nicht mehr die in den Spieleinstellungen gespeicherte Helligkeit.",
      ],
    },
  },
  {
    version: "1.6.0",
    notes: {
      pl: [
        "Nowe w grze: skórki 3D, fizyka przedmiotów, edytor mgły, edytor cząsteczek, motion blur, czyste szkło, wielkość i tło nicków nad głowami, ping w liście Tab jako liczba, ukrywanie wyskakujących okienek, iskry przy każdym uderzeniu i przesuwane tytuły.",
        "Nowe funkcje działają od razu, bez ponownego uruchamiania gry.",
        "Długie opisy przedmiotów zaczynają się od góry, a kółkiem myszy przewijasz je w dół.",
        "Każdy suwak w menu moda ma strzałkę powrotu do wartości domyślnej.",
        "Jaśniejsze nazwy funkcji, takie jak w innych klientach (np. Keystrokes, Stan zbroi, Makra czatu).",
        "Menu w grze: ustawienia otwierają się obok listy, moduły HUD przeciągasz przy otwartym panelu, a w Wyglądzie gry jest nowy układ „Karty”.",
      ],
      en: [
        "New in game: 3D skins, item physics, a fog customizer, a particle editor, motion blur, clear glass, size and background of name tags, ping as a number in the Tab list, hidden pop-ups, sparks on every hit and movable titles.",
        "The new features work at once, without restarting the game.",
        "Long item tooltips start at the top, and the mouse wheel scrolls them down.",
        "Every slider in the mod's menu has an arrow back to its default.",
        "Clearer feature names, as in other clients (e.g. Keystrokes, Armor status, Chat macros).",
        "In-game menu: settings open beside the list, HUD modules can be dragged with the panel open, and Game look has a new “Cards” layout.",
      ],
      de: [
        "Neu im Spiel: 3D-Skins, Gegenstandsphysik, ein Nebel-Editor, ein Partikel-Editor, Bewegungsunschärfe, klares Glas, Größe und Hintergrund der Namensschilder, Ping als Zahl in der Tab-Liste, ausgeblendete Einblendungen, Funken bei jedem Treffer und verschiebbare Titel.",
        "Die neuen Funktionen wirken sofort, ohne Neustart des Spiels.",
        "Lange Gegenstandsinfos beginnen oben, und mit dem Mausrad scrollst du sie nach unten.",
        "Jeder Schieberegler im Mod-Menü hat einen Pfeil zurück zum Standardwert.",
        "Klarere Funktionsnamen, wie in anderen Clients (z. B. Keystrokes, Rüstungsstatus, Chat-Makros).",
        "Menü im Spiel: Einstellungen öffnen sich neben der Liste, HUD-Module lassen sich bei offenem Panel ziehen, und Spielaussehen hat das neue Layout „Karten“.",
      ],
    },
  },
  {
    version: "1.5.0",
    notes: {
      pl: [
        "Szukanie w ekwipunku i skrzyniach: kliknij pole nad oknem albo wciśnij Ctrl+F – pasujące przedmioty się podświetlają, reszta przygasa.",
        "Przyciski pod „Zapisano zrzut ekranu”: Kopiuj (obraz do schowka), Folder i Usuń. Można też kopiować każdy zrzut od razu.",
        "Lepsze opisy przedmiotów: wytrzymałość w liczbach, podgląd mapy i pierwsze linie książki.",
        "Wielkość i położenie przedmiotu w ręce, osobno dla każdej ręki.",
        "Animacje z 1.7: blokowanie mieczem, gdy unosisz tarczę, przedmiot nie opada po uderzeniu, kamera od razu w dół przy kucaniu. Tylko wygląd.",
        "Gdy funkcja potrzebuje restartu, przycisk w menu gry zamyka grę z zapisem i wraca do tego samego świata albo serwera.",
        "Strona HUD: podgląd ekranu gry zostaje na miejscu, gdy przewijasz ustawienia.",
        "Poprawki bezpieczeństwa i szybkości oraz przeciąganie plików .JAR pisanych wielkimi literami.",
      ],
      en: [
        "Search in the inventory and chests: click the box above the window or press Ctrl+F – matching items light up, the rest dims.",
        "Buttons under “Saved screenshot”: Copy (the picture to the clipboard), Folder and Delete. Every screenshot can also be copied at once.",
        "Better item tooltips: durability as numbers, a map’s picture and a book’s first lines.",
        "Size and place of the held item, for each hand.",
        "1.7 animations: the sword blocks while you raise a shield, no dip of the item after a hit, the camera goes down at once when sneaking. Looks only.",
        "When a feature needs a restart, a button in the game’s menu closes the game with a save and comes back to the same world or server.",
        "HUD page: the game screen preview stays in view while you scroll the settings.",
        "Security and speed fixes, and dropping .JAR files with capital letters works.",
      ],
      de: [
        "Suche im Inventar und in Truhen: Feld über dem Fenster anklicken oder Strg+F – passende Gegenstände leuchten auf, der Rest wird dunkler.",
        "Knöpfe unter „Screenshot gespeichert“: Kopieren (Bild in die Zwischenablage), Ordner und Löschen. Jeder Screenshot kann auch sofort kopiert werden.",
        "Bessere Gegenstandsbeschreibungen: Haltbarkeit als Zahlen, das Bild einer Karte und die ersten Zeilen eines Buchs.",
        "Größe und Lage des gehaltenen Gegenstands, für jede Hand.",
        "1.7-Animationen: das Schwert blockt, während du einen Schild hebst, kein Absinken nach einem Schlag, die Kamera geht beim Schleichen sofort runter. Nur Aussehen.",
        "Braucht eine Funktion einen Neustart, schließt ein Knopf im Spielmenü das Spiel mit Speichern und kehrt in dieselbe Welt oder auf denselben Server zurück.",
        "HUD-Seite: die Vorschau des Spielbildschirms bleibt beim Scrollen der Einstellungen im Blick.",
        "Sicherheits- und Geschwindigkeitsverbesserungen, und .JAR-Dateien mit Großbuchstaben lassen sich hineinziehen.",
      ],
    },
  },
  {
    version: "1.4.4",
    notes: {
      pl: [
        "Horizon zniknął z GitHuba, więc nie da się go teraz pobrać. Zamiast niejasnego błędu launcher mówi to wprost, a wybór Horizon przy nowej instancji jest wyszarzony. Wróci sam, gdy projekt wróci.",
      ],
      en: [
        "Horizon has disappeared from GitHub, so it can't be downloaded right now. Instead of an unclear error the launcher says so plainly, and Horizon is greyed out for new instances. It comes back by itself once the project does.",
      ],
      de: [
        "Horizon ist von GitHub verschwunden und lässt sich gerade nicht herunterladen. Statt eines unklaren Fehlers sagt der Launcher das jetzt direkt, und Horizon ist bei neuen Instanzen ausgegraut. Es kommt von selbst zurück, sobald das Projekt zurück ist.",
      ],
    },
  },
  {
    version: "1.4.3",
    notes: {
      pl: [
        "Nowe menu w grze „Na żywo”: panel przy krawędzi ekranu, a obok widzisz swój HUD. Najedź na moduł, a podświetli się w grze; kliknij, a otworzą się jego ustawienia. Zmiany widać od razu. Przycisk w rogu rozszerza panel do pełnego menu (poprzedni wygląd: Wygląd gry → Układ menu Aeriona → Kafelki).",
        "Wystarczy zacząć pisać, żeby szukać w całym menu, z przełącznikami prosto w wynikach.",
        "Centrum sterowania: przytrzymaj Prawy Shift – szybkie przełączniki, jasność, pole widzenia i głośność. Dowolny klawisz je zamyka.",
        "Koło skrótów przyjmuje teraz dowolną funkcję, moduł HUD albo komendę.",
        "Tryb streamera ukrywa też położenie w wyglądzie świata: obrót tekstur, ułożenie trawy i kwiatów oraz chmury nie zdradzają już współrzędnych ze zrzutu ekranu.",
        "Zmieniłeś mody w trakcie gry? „Uruchom ponownie i wróć” zamyka grę z zapisem i od razu wraca do tego samego świata albo serwera.",
        "Nowa opcja: każda funkcja Aeriona włącza się bez restartu gry.",
        "Ponowne łączenie z serwerem, czat zaznacza Twój nick i ukrywa wybrane słowa.",
        "Menu moda działa wyraźnie szybciej.",
      ],
      en: [
        "New in-game menu “Live”: a panel at the screen’s edge with your HUD beside it. Hover a module and it lights up in the game; click it and its settings open. Changes show at once. The corner button widens the panel to the full menu (the previous look: Game look → Aerion menu layout → Tiles).",
        "Just start typing to search the whole menu, with switches right in the results.",
        "Control panel: hold Right Shift – quick switches, brightness, field of view and volume. Any key closes it.",
        "The quick wheel now takes any feature, HUD module or command.",
        "Streamer mode also hides where you are in the look of the world: texture turns, the placement of grass and flowers and the clouds no longer give your coordinates away from a screenshot.",
        "Changed mods while playing? “Restart and come back” closes the game with a save and goes straight back to the same world or server.",
        "New option: every Aerion feature switches on without restarting the game.",
        "Reconnecting to a server; the chat marks your name and hides chosen words.",
        "The mod’s menu is noticeably faster.",
      ],
      de: [
        "Neues Spielmenü „Live“: ein Panel am Bildschirmrand, daneben dein HUD. Fahr über ein Modul und es leuchtet im Spiel auf; klick es an und seine Einstellungen öffnen sich. Änderungen sieht man sofort. Der Eckknopf vergrößert das Panel zum vollen Menü (das bisherige Aussehen: Spielaussehen → Aufbau des Aerion-Menüs → Kacheln).",
        "Einfach lostippen, um das ganze Menü zu durchsuchen, mit Schaltern direkt in den Treffern.",
        "Kontrollzentrum: Rechte Umschalttaste halten – Schnellschalter, Helligkeit, Sichtfeld und Lautstärke. Jede Taste schließt es.",
        "Das Schnellrad nimmt jetzt jede Funktion, jedes HUD-Modul oder einen Befehl.",
        "Der Streamer-Modus verbirgt auch die Position im Aussehen der Welt: Texturdrehung, Lage von Gras und Blumen und die Wolken verraten keine Koordinaten mehr aus einem Screenshot.",
        "Mods während des Spiels geändert? „Neu starten und zurück“ beendet das Spiel mit Speichern und kehrt direkt in dieselbe Welt oder auf denselben Server zurück.",
        "Neue Option: jede Aerion-Funktion lässt sich ohne Neustart des Spiels einschalten.",
        "Neu verbinden mit einem Server; der Chat markiert deinen Namen und blendet gewählte Wörter aus.",
        "Das Menü der Mod ist spürbar schneller.",
      ],
    },
  },
  {
    version: "1.4.2",
    notes: {
      pl: [
        "Mniej FPS w tle: gdy okno gry jest za innym oknem albo zminimalizowane, gra rysuje mniej klatek – komputer jest chłodniejszy i cichszy, a laptop dłużej działa na baterii (Funkcje gry → Mniej FPS w tle).",
        "Hotkeye ze zmiennymi: {x} {y} {z} to Twoje położenie, a {gracz} to gracz, na którego patrzysz – np. „/tpa {gracz}”.",
        "Hotkey może działać tylko na wybranym serwerze.",
        "Szybkie przenoszenie nie dubluje się z Item Scroller, Inventory Profiles Next i Mouse Wheelie.",
      ],
      en: [
        "Fewer FPS in the background: when the game window is behind another window or minimized, it draws fewer frames – cooler, quieter, longer on battery (Game features → Fewer FPS in the background).",
        "Hotkeys with variables: {x} {y} {z} are where you stand and {player} is the player you look at – e.g. “/tpa {player}”.",
        "A hotkey can work on one chosen server only.",
        "Quick moving no longer doubles up with Item Scroller, Inventory Profiles Next and Mouse Wheelie.",
      ],
      de: [
        "Weniger FPS im Hintergrund: Ist das Spielfenster hinter einem anderen Fenster oder minimiert, zeichnet es weniger Bilder – kühler, leiser, länger Akku (Spielfunktionen → Weniger FPS im Hintergrund).",
        "Hotkeys mit Variablen: {x} {y} {z} ist, wo du stehst, und {player} der Spieler, den du ansiehst – z. B. „/tpa {player}“.",
        "Ein Hotkey kann nur auf einem gewählten Server wirken.",
        "Schnelles Verschieben kommt Item Scroller, Inventory Profiles Next und Mouse Wheelie nicht mehr in die Quere.",
      ],
    },
  },
  {
    version: "1.4.1",
    notes: {
      pl: [
        "Bezpieczeństwo: zaimportowana paczka instancji albo plik ustawień nie przenosi już ustawień, które mogłyby uruchomić program (wrapper, zmienne, argumenty Javy) ani automatycznego wejścia na serwer.",
        "Modpack z plikami programów spoza sprawdzonych pobrań pokazuje je przed importem i pyta, czy mu ufasz.",
        "Okna w świecie: udostępnianie trzeba włączyć w każdej sesji, a zamknięcie okna je kończy – nigdy nie przeskoczy na inne okno.",
        "Udostępniany log ukrywa czat i adres serwera, a eksport instancji pomija Twoje punkty trasy i mapę.",
        "Hotkeye są teraz w Aerion → Funkcje gry → Hotkeye, licznik dni liczy wiek świata, a minimapa już nie przycina.",
      ],
      en: [
        "Security: an imported instance archive or settings file no longer brings settings that could run a program (wrapper, environment, Java arguments) or join a server on its own.",
        "A modpack with program files outside the checked downloads lists them before importing and asks whether you trust it.",
        "Windows in the world: sharing is switched on in every session and stops when the window closes – it never moves to another window.",
        "Shared logs hide chat and the server address, and instance exports leave out your waypoints and map.",
        "Hotkeys now live in Aerion → Game features → Hotkeys, the day counter counts the world's age, and the minimap no longer stutters.",
      ],
      de: [
        "Sicherheit: Ein importiertes Instanz-Archiv oder eine Einstellungsdatei bringt keine Einstellungen mehr mit, die ein Programm starten könnten (Wrapper, Umgebung, Java-Argumente), und tritt keinem Server mehr von selbst bei.",
        "Ein Modpack mit Programmdateien außerhalb der geprüften Downloads zeigt sie vor dem Import und fragt, ob du ihm vertraust.",
        "Fenster in der Welt: Teilen wird in jeder Sitzung eingeschaltet und endet, wenn das Fenster schließt – es springt nie auf ein anderes Fenster.",
        "Geteilte Logs verbergen Chat und Serveradresse, und Instanz-Exporte lassen deine Wegpunkte und Karte weg.",
        "Hotkeys sind jetzt unter Aerion → Spielfunktionen → Hotkeys, der Tageszähler zählt das Alter der Welt, und die Minikarte ruckelt nicht mehr.",
      ],
    },
  },
  {
    version: "1.4.0",
    notes: {
      pl: [
        "Komendy na klawiszach: przypisz komendę albo wiadomość do klawisza lub przycisku myszy (Aerion → Klawisze). Można ją wysłać od razu albo wstawić do czatu.",
        "Szybkie przenoszenie: Shift + przeciąganie przenosi każdy mijany stos, a kółko myszy nad stosem przenosi po jednej sztuce.",
        "Pasek saturacji spada na bieżąco także na serwerach z modem Aerion Screens.",
        "Mod po niemiecku.",
        "Poprawki menu: pełne nazwy na kafelkach, pasek przewijania w panelu „Wygląd”, a mod mniej obciąża pamięć w trakcie gry.",
      ],
      en: [
        "Commands on keys: put a command or a message on a key or mouse button (Aerion → Keys). It can be sent at once or put into the chat.",
        "Quick moving: Shift + drag moves every stack you pass over, and the mouse wheel over a stack moves one item at a time.",
        "The saturation bar drains live on servers with the Aerion Screens mod too.",
        "The mod in German.",
        "Menu fixes: full names on the tiles, a scroll bar in the “Look” panel, and the mod puts less load on memory while you play.",
      ],
      de: [
        "Befehle auf Tasten: lege einen Befehl oder eine Nachricht auf eine Taste oder Maustaste (Aerion → Tasten). Er wird sofort gesendet oder in den Chat gesetzt.",
        "Schnelles Verschieben: Umschalt + Ziehen verschiebt jeden überstrichenen Stapel, das Mausrad über einem Stapel ein Stück nach dem anderen.",
        "Die Sättigungsleiste sinkt auch auf Servern mit der Mod Aerion Screens laufend.",
        "Die Mod auf Deutsch.",
        "Menü-Korrekturen: ganze Namen auf den Kacheln, eine Bildlaufleiste im Bereich „Aussehen“, und die Mod belastet den Speicher beim Spielen weniger.",
      ],
    },
  },
  {
    version: "1.3.2",
    notes: {
      pl: [
        "Ochrona przed luką Java4Shell (CVE-2026-114938): gra na Javie 17 i nowszej startuje z bezpiecznym ustawieniem, więc ikonka serwera ani wiadomość na czacie nie mogą uruchomić cudzego kodu.",
      ],
      en: [
        "Protection against the Java4Shell flaw (CVE-2026-114938): games on Java 17 and newer start with a safe setting, so a server's icon or a chat message can't run someone else's code.",
      ],
    },
  },
  {
    version: "1.3.1",
    notes: {
      pl: [
        "Okna w świecie: po wciśnięciu U klawiatura idzie wprost do okna – wszystkie klawisze, skróty i polskie litery. Esc albo klik wraca do gry.",
        "Kółko myszy przewija też okna Firefoksa i programów GNOME.",
        "Aerion Screens to osobny mod: znajomi na innych launcherach pobierają tylko jego, a na serwer trafia ten sam plik.",
        "Ukrycie przycisku Realms chowa też jego ikonkę z wiadomościami.",
        "Bezpieczniej: obrazki z internetu nie sięgają do Twojej sieci domowej, modpacki mają limity rozmiaru, a uszkodzony plik HUD lub kont nie jest już nadpisywany.",
      ],
      en: [
        "Windows in the world: press U and the keyboard goes straight to the window – every key, shortcut and accented letter. Esc or a click returns to the game.",
        "The mouse wheel scrolls Firefox and GNOME programs too.",
        "Aerion Screens is its own mod: friends on other launchers get just that, and a server takes the same file.",
        "Hiding the Realms button also hides its news icon.",
        "Safer: images from the web can't reach your home network, modpacks have size limits, and a damaged HUD or accounts file is no longer overwritten.",
      ],
    },
  },
  {
    version: "1.3.0",
    notes: {
      pl: [
        "Kod instancji: wyślij znajomemu krótki tekst, a dostanie te same mody, paczki i shadery (Instancje → Importuj → Wklej kod).",
        "„Dostrój automatycznie” na stronie Wydajność: po grze jedno kliknięcie ustawia pamięć, zasięg renderowania i mody przyspieszające. Strona pokazuje też, ile kosztuje mod Aerion.",
        "Edytor skinów, kody motywów do udostępniania i język niemiecki (beta).",
        "Mod: okna z komputera w świecie gry, które możesz udostępnić znajomym razem z dźwiękiem (w świecie z „Hostuj świat” albo na serwerze z modem Aerion Screens).",
        "Mod: tryb streamera (F7), koło skrótów (`), podgląd shulkerów (Shift), mapa pamiętająca zwiedzone tereny i punkty trasy z czatu jednym kliknięciem.",
        "Mod: panel „Wygląd” na ekranie tytułowym (tło: zorza, panorama albo Twój świat), wyszukiwarka ustawień, kolor połysku zaklęć i motyw na pasku, w opisach, czacie i liście graczy.",
      ],
      en: [
        "Instance codes: send a friend a short text and they get the same mods, packs and shaders (Instances → Import → Paste code).",
        "“Tune automatically” on the Performance page: after a game one click sets the memory, render distance and speed-up mods. The page also shows what the Aerion mod costs.",
        "A skin editor, theme share codes and German (beta).",
        "Mod: your computer's windows in the game's world, which you can share with friends, sound included (in a world opened with “Host a world” or on a server with the Aerion Screens mod).",
        "Mod: streamer mode (F7), a quick wheel (`), shulker box preview (Shift), a map that remembers explored terrain and waypoints from chat in one click.",
        "Mod: a “Look” panel on the title screen (background: aurora, panorama or your world), a settings search, the enchantment glint's colour, and the theme on the hotbar, tooltips, chat and player list.",
      ],
    },
  },
  {
    version: "1.2.0",
    notes: {
      pl: [
        "Menu jako pasek na dole, jak w grze (klawisze 1–9 i kółko myszy). To nowe domyślne menu; przy pierwszym uruchomieniu wybierzesz motyw i miejsce menu.",
        "Nowe opcje wyglądu: karty „Klocki” z kwadratowymi rogami oraz scena na ekranie Start: gracz z wyspą, sam gracz albo sama wyspa.",
        "Mod: ładniejsza minimapa i mapa (kolory biomów, rzeźba terenu, głębokość wody, okrągła i obracana minimapa) oraz punkty z literą.",
        "Mod: nowe moduły (zasięg ciosu, combo, stoper, adres serwera, odnowienie przedmiotów), granice chunków, odliczanie TNT i własny nick w trzeciej osobie.",
        "Mod: jedzenie jak w AppleSkin: złoty obrys nasycenia, podgląd trzymanego jedzenia i wartości w opisie przedmiotu.",
        "Mod: menu w stylu launchera i gładkie ikony odznak.",
      ],
      en: [
        "The menu as a bar at the bottom, like in the game (keys 1–9 and the mouse wheel). It is the new default menu; on first start you pick the theme and where the menu sits.",
        "New look options: “Blocks” cards with square corners, and the Start screen scene: the player on the island, the player only or the island only.",
        "Mod: a nicer minimap and map (biome colours, relief, water depth, a round and turning minimap) and lettered waypoints.",
        "Mod: new modules (reach, combo, stopwatch, server address, item cooldowns), chunk borders, a TNT timer and your own name in third person.",
        "Mod: food like AppleSkin: a gold saturation rim, a preview of held food and food values in item tooltips.",
        "Mod: menus in the launcher's style and smooth badge icons.",
      ],
    },
  },
  {
    version: "1.1.3",
    notes: {
      pl: [
        "Nowe logo Aeriona: kostka ze skrzydłami i iskrą, w launcherze, w ikonie aplikacji i na ekranie tytułowym gry.",
        "Wyspa na ekranie Start zależy od instancji: łąka, zima, pustynia albo nether. Wybierzesz ją w ustawieniach instancji albo zostawisz według nazwy.",
      ],
      en: [
        "A new Aerion logo: a block with wings and a sparkle, in the launcher, the app icon and the game's title screen.",
        "The island on the Start screen follows the instance: a meadow, winter, a desert or the nether. Choose it in the instance's settings or let its name decide.",
      ],
    },
  },
  {
    version: "1.1.2",
    notes: {
      pl: [
        "W grze: strzałki i płomienie w piecach oraz bąbelki w stole alchemicznym mają kolory motywu zamiast szarych pasków.",
        "EntityCulling w modach przyspieszających: gra nie rysuje stworzeń i skrzyń, których i tak nie widać.",
        "Ekran tytułowy 1.21.11: przycisk „Host a world” nie zasłania już ikonki ułatwień dostępu.",
        "Postać na ekranie Start mniej odchyla głowę, gdy kursor jest wysoko albo nisko.",
      ],
      en: [
        "In game: the arrows and flames of furnaces and the brewing stand's bubbles are in the theme's colours instead of grey bars.",
        "EntityCulling joins the performance mods: the game skips mobs and chests you can't see anyway.",
        "1.21.11 title screen: the “Host a world” button no longer covers the accessibility button.",
        "The player on the Start screen tilts their head less when the cursor is high or low.",
      ],
    },
  },
  {
    version: "1.1.1",
    notes: {
      pl: [
        "Lista wyboru instancji pod przyciskiem Graj nie chowa się już pod kartami na ekranie Start.",
        "Pewniejszy start gry: ustawienia Javy z systemu nie nadpisują już pamięci ustawionej w launcherze, a wersja AppImage nie podsuwa grze swoich bibliotek.",
        "Na Javie 21 i nowszej gra dostaje moduł, z którego korzystają niektóre mody przyspieszające (np. C2ME).",
        "Mody przyspieszające (Sodium, Lithium, FerriteCore, ImmediatelyFast) jednym kliknięciem w każdej instancji Fabric i Quilt: przy tworzeniu, w zakładce Zawartość i przy podpowiedzi o niskim FPS w Wydajności.",
      ],
      en: [
        "The instance list under the Play button no longer hides behind the cards on the Start screen.",
        "A more reliable game start: Java settings from the system no longer override the memory set in the launcher, and the AppImage no longer hands its own libraries to the game.",
        "On Java 21 and newer the game gets a module some performance mods use (C2ME, for one).",
        "Performance mods (Sodium, Lithium, FerriteCore, ImmediatelyFast) in one click for every Fabric and Quilt instance: when you create it, in the Content tab and next to the low-FPS hint on the Performance page.",
      ],
    },
  },
  {
    version: "1.1.0",
    notes: {
      pl: [
        "Nowy wygląd: na ekranie Start twoja postać stoi na latającej wyspie w kolorach motywu, w nocy ze świecącą latarnią.",
        "Menu boczne jako osobny panel, nowe ikony i czcionka nagłówków.",
        "Prawy przycisk na karcie instancji otwiera szybkie akcje: graj, folder, klonuj, usuń.",
        "Czytelniejszy drobny tekst i spokojniejsze przyciski na listach.",
      ],
      en: [
        "A new look: on the Start screen your player stands on a floating island in the theme's colours, with a glowing lantern at night.",
        "The sidebar is a panel of its own, with new icons and a new heading typeface.",
        "Right-click an instance card for quick actions: play, folder, clone, delete.",
        "Easier-to-read small print and calmer buttons in lists.",
      ],
    },
  },
  {
    version: "1.0.8",
    notes: {
      pl: ["Status na Discordzie działa też z Discordem zainstalowanym jako Flatpak lub Snap."],
      en: ["The Discord status also works with Discord installed as a Flatpak or Snap."],
    },
  },
  {
    version: "1.0.7",
    notes: {
      pl: [
        "Film jako tło motywu działa na Linuksie i jest widoczny także w menu gry (pierwsze 20 sekund, zapętlone).",
        "Mniejsze zużycie pamięci w grze: tło z menu nie zajmuje jej podczas gry w świecie.",
        "Status na Discordzie: gdy grasz, znajomi widzą „Aerion: Minecraft i wersja”. Wyłączysz go w Ustawieniach → Wygląd.",
      ],
      en: [
        "A video theme background works on Linux and shows in the game's menus too (the first 20 seconds, looped).",
        "Less memory used in the game: the menu background doesn't take any while you play in a world.",
        "Discord status: while you play, your friends see “Aerion: Minecraft and the version”. Turn it off in Settings → Appearance.",
      ],
    },
  },
  {
    version: "1.0.6",
    notes: {
      pl: [
        "Windows: instalator i odinstalowanie mają teraz jedno, własne okno Aeriona zamiast klasycznego kreatora, także po kliknięciu „Odinstaluj” w Ustawieniach Windows.",
      ],
      en: [
        "Windows: installing and uninstalling now use one window of Aerion's own instead of the classic wizard, also when you click Uninstall in Windows Settings.",
      ],
    },
  },
  {
    version: "1.0.5",
    notes: {
      pl: [
        "Windows: AerionSetup wykrywa zainstalowanego Aeriona i pozwala go uruchomić, zainstalować ponownie albo odinstalować.",
        "Windows: nowe okno odinstalowania z opcją usunięcia światów i ustawień (domyślnie zostają na komputerze).",
        "Windows: zwykły instalator ma polskie napisy (na polskim systemie jego strony były puste) oraz grafiki Aeriona.",
      ],
      en: [
        "Windows: AerionSetup detects an installed Aerion and lets you start, reinstall or uninstall it.",
        "Windows: a new uninstall window with the option to delete worlds and settings (by default they stay on your computer).",
        "Windows: the regular installer has Polish texts (its pages were blank on Polish systems) and Aerion's pictures.",
      ],
    },
  },
  {
    version: "1.0.4",
    notes: {
      pl: [
        "Ekwipunek, skrzynie i inne okna w kolorach motywu. Nowa zakładka w menu moda (Prawy Shift → Mody → Wygląd gry): kolor i przezroczystość panelu i slotów, przezroczyste sloty, styl krawędzi, a także wyłączanie własnych przycisków, tła i gracza na ekranie głównym.",
        "Płynniejsze menu w grze: przyciski podświetlają się miękko i wsuwają przy otwarciu, a logo delikatnie się unosi.",
        "„Zaktualizuj wszystko”: jedno okno z aktualizacjami modów ze wszystkich instancji. Przed każdą powstaje kopia światów.",
        "Tryb lekki dla słabszych komputerów (Ustawienia → Wygląd). Launcher sam go zaproponuje, gdy działa wolno.",
        "Automatyczny dobór pamięci i parametrów Javy do komputera i liczby modów. Ręczne ustawienia zawsze wygrywają.",
        "Linux: pakiet .deb aktualizuje się teraz z launchera (poprosi tylko o hasło w okienku systemu), a ze strony zainstalujesz Aeriona jednym poleceniem.",
        "Windows: nowy instalator AerionSetup, który sam pobiera najnowszą wersję.",
      ],
      en: [
        "Inventories, chests and other windows in the theme's colours. A new page in the mod menu (Right Shift → Mods → Game look): panel and slot colour and opacity, clear slots, edge style, and switches for the custom buttons, background and the player on the title screen.",
        "Smoother game menus: buttons light up softly and slide in on opening, and the logo gently floats.",
        "“Update everything”: one window with the mod updates of all instances. The worlds are backed up before each one.",
        "Lite mode for weaker computers (Settings → Appearance). The launcher suggests it when it runs slowly.",
        "Memory and Java settings picked automatically for your computer and number of mods. Values you set by hand always win.",
        "Linux: the .deb package now updates from the launcher (it only asks for the password in a system dialog), and the website installs Aerion with one command.",
        "Windows: a new installer, AerionSetup, that downloads the newest version by itself.",
      ],
    },
  },
  {
    version: "1.0.3",
    notes: {
      pl: [
        "Animacje działają też wtedy, gdy Windows ma wyłączone efekty animacji: ustaw Efekty na „Wł.” w Ustawieniach → Wygląd → Interfejs. Wcześniej launcher po cichu je wyłączał.",
        "Płynniejszy interfejs: karty nie rozmywają już tła, a okna dialogowe używają lżejszego przyciemnienia, więc przewijanie i animacje mniej obciążają kartę graficzną.",
      ],
      en: [
        "Animations also work when Windows has animation effects turned off: set Effects to ‘On’ in Settings → Appearance → Interface. Before, the launcher silently turned them off.",
        "A smoother interface: cards no longer blur the background and dialogs use a lighter dimming, so scrolling and animations are easier on the graphics card.",
      ],
    },
  },
  {
    version: "1.0.2",
    notes: {
      pl: [
        "Menu launchera ustawisz po swojemu: z lewej, prawej, góry lub dołu, rozwijane po najechaniu albo same ikony, z własnym rozmiarem ikon i separatorami między grupami. Pozycje przeciągniesz myszką. Wszystko można ustawić w motywie, a w Ustawieniach nadpisać („Z motywu”).",
        "Animacje i efekty: przejścia między stronami, przesuwające się podświetlenie w menu, przechylane karty instancji, magnetyczny przycisk Graj z postępem startu i iskrami, sprężyste okna i powiadomienia. Jeden przełącznik wyłącza wszystko.",
        "Przy każdym modzie w przeglądarce jest przycisk szybkiej instalacji: jedno kliknięcie dodaje najnowszą zgodną wersję z zależnościami.",
        "HUD w grze: nowe style (Minimal, Szkło, Neon, Retro), gradient tła, pasek akcentu i obrys tekstu, kotwice do rogów, auto-ukrywanie zależne od sytuacji (walka, pod ziemią, mało zdrowia i inne) z czasem pokazywania, opóźnieniem i płynnym zanikaniem oraz animacje menu w grze.",
        "Możesz mieć kilka odznak i wybrać, którą widzisz przy własnym nicku.",
        "Poprawki: menu znajomych nie jest już przycinane, moduły prędkości i kierunku mają stałą szerokość, panel edytora HUD w grze nie zasłania modułu po prawej, a edytor w launcherze przyciąga moduły do krawędzi innych.",
        "Link do serwera Discord w menu i w Ustawieniach.",
      ],
      en: [
        'Arrange the launcher menu your way: left, right, top or bottom, opening on hover or icons only, with your own icon size and dividers between groups. Drag items to reorder. A theme can set all of it, and Settings can override it ("From theme").',
        "Animations and effects: page transitions, a sliding menu highlight, tilting instance cards, a magnetic Play button with launch progress and sparks, springy windows and toasts. One switch turns everything off.",
        "Every mod in the browser has a quick-install button: one click adds the newest compatible version with its dependencies.",
        "The in-game HUD: new looks (Minimal, Glass, Neon, Retro), a background gradient, an accent bar and text outline, corner anchors, auto-hide by situation (combat, underground, low health and more) with a show time, a delay and smooth fading, and animated in-game menus.",
        "You can have several badges and choose which one you see next to your own name.",
        "Fixes: the Friends menu is no longer clipped, the speed and direction modules keep a steady width, the in-game HUD editor panel no longer covers a module on the right, and the launcher editor snaps modules to each other's edges.",
        "A link to the Discord server in the menu and in Settings.",
      ],
    },
  },
  {
    version: "1.0.1",
    notes: {
      pl: [
        "Naprawione logowanie przez Microsoft w wersji 1.0.0: instalator nie miał w sobie identyfikatora aplikacji.",
      ],
      en: ["Fixed Microsoft sign-in in 1.0.0: the installer was built without the application ID."],
    },
  },
  {
    version: "1.0.0",
    notes: {
      pl: [
        "Aerion 1.0.0: logowanie kontem Microsoft działa — Mojang zatwierdził aplikację.",
        "Nowe menu moda: sekcje w pasku bocznym, kafelki modułów z dużymi ikonami, filtry Włączone/Wyłączone, każde ustawienie we własnej karcie i krótki opis każdego modułu i funkcji.",
        "W układzie HUD kliknięcie modułu otwiera z boku jego ustawienia — każdą zmianę widać od razu na ekranie.",
        "Nowy ekran główny gry: falująca zorza w kolorach motywu, napis pod logo, Twoja postać po prawej i przycisk „Hostuj świat”, który otwiera świat dla znajomych (przez internet dzięki e4mc, dodawanemu do nowych instancji Fabric + Aerion).",
        "Tło-obraz motywu, także animowany GIF, jest teraz również w menu gry.",
        "Nowe instancje Fabric + Aerion mogą od razu dostać mody optymalizacyjne — Sodium, Lithium, FerriteCore i ImmediatelyFast: więcej FPS i mniej pamięci bez zmiany rozgrywki.",
        "Wspólne ustawienia gry: sterowanie, grafika i dźwięk przechodzą między instancjami, które je włączą — zmiana w jednej grze pojawia się w pozostałych.",
        "Nowy edytor klawiszy z klawiaturą i myszą: widać, co jest pod którym klawiszem, konflikty świecą na czerwono, a przypisanie zmienia się naciśnięciem klawisza.",
        "Znajomi: lista nicków z twarzami ze skórek, kropka pokazuje, kto właśnie hostuje, a „Dołącz” wchodzi na jego świat. Wystarczy wkleić wiadomość z adresem e4mc — Aerion sam go znajdzie.",
        "Galeria zrzutów ekranu ze wszystkich instancji naraz: filtr instancji, kopiowanie obrazu do schowka, „Zapisz jako…”, pokaż w folderze i usuwanie.",
        "Strona Wydajność pokazuje podsumowanie po ostatniej grze: średnie i najniższe FPS, szczyt pamięci i podpowiedzi typu „ta instancja ma za mało RAM” z przyciskiem, który od razu to poprawia.",
        "Profile HUD: osobne układy modułów (np. PvP, budowanie, survival), przełączane w menu, klawiszem albo same po wejściu na wybrany serwer.",
        "Mapa w grze (klawisz M): kliknij miejsce, by dodać punkt trasy, kliknij punkt, by zmienić nazwę, kolor albo go usunąć.",
        "Edytor klawiszy w grze z klawiaturą jak w launcherze: konflikty świecą na czerwono, a „Zapisz pasek” nie zajmuje już klawisza C razem z zoomem.",
        "Wyłączone funkcje moda w ogóle nie zmieniają kodu gry, więc rzadziej gryzą się z innymi modami. Włączona później funkcja zadziała po ponownym uruchomieniu gry.",
        "Odznaki: gracze z odznaką Aeriona (np. Łowca błędów za zgłaszanie błędów) mają ikonkę przy nicku nad głową i na liście Tab. Można je wyłączyć w funkcjach HUD.",
        "Przenoszenie na inny komputer: eksport i import ustawień, motywów, skórek, HUD-u i wspólnych ustawień gry jednym plikiem (Ustawienia → Dane). Konta i tokeny nigdy nie trafiają do pliku.",
        "Nowe funkcje: blokada FOV, regulowana jasność pełnej jasności z klawiszami Jaśniej i Ciemniej oraz przybliżanie zooma kółkiem myszy.",
        "Nowe moduły HUD: info o bloku pod celownikiem, wykres FPS i lista graczy. Czytelniejsze nazwy dźwięków w edytorze dźwięków.",
        "Eksperymentalnie: instancje Horizon (Rust) — Minecraft 26.3 przepisany w Rust przez otwarty projekt Horizon. Aerion pobiera podpisany build i przygotowuje go z Twoich plików gry.",
        "Peleryny wczytują się same i poprawnie pokazują się wszystkie, także nowsze; link do GitHuba w ustawieniach i w pasku bocznym; podgląd w edytorze motywu pokazuje motyw w działaniu.",
      ],
      en: [
        "Aerion 1.0.0: signing in with a Microsoft account works — Mojang approved the app.",
        "A new mod menu: sections in the sidebar, module tiles with big icons, Enabled/Disabled filters, every setting on its own card and a short description of each module and feature.",
        "In the HUD layout, clicking a module opens its settings beside it — every change shows on screen at once.",
        "A new title screen in the game: a moving aurora in the theme's colours, the splash under the logo, your character on the right and a “Host a world” button that opens a world to friends (over the internet with e4mc, added to new Fabric + Aerion instances).",
        "A picture background in your theme, animated GIFs included, now shows in the game's menus too.",
        "New Fabric + Aerion instances can come with optimization mods — Sodium, Lithium, FerriteCore and ImmediatelyFast: more FPS and less memory without changing how the game plays.",
        "Shared game settings: controls, video and sound follow you between the instances that switch them on — a change in one game shows in the others.",
        "A new key binding editor with a keyboard and mouse: see what each key does, clashes light up red, and a binding changes by pressing the key.",
        "Friends: a list of names with faces from their skins, a dot showing who is hosting right now, and “Join” to enter their world. Paste the message with the e4mc address — Aerion finds the address itself.",
        "A screenshot gallery of every instance at once: filter by instance, copy the image to the clipboard, “Save as…”, show in folder and delete.",
        "The Performance page shows a summary after your last game: average and lowest FPS, the memory peak and hints like “this instance has too little RAM”, with a button that fixes it.",
        "HUD profiles: separate module layouts (e.g. PvP, building, survival), switched in the menu, with a key, or on joining a chosen server.",
        "In-game map (M key): click a place to add a waypoint, click a waypoint to rename, recolor or delete it.",
        'In-game key editor with the launcher\'s keyboard: conflicts show in red, and "Save hotbar" no longer shares C with zoom.',
        "Features that are off no longer touch the game's code at all, so they clash less with other mods. A feature switched on later works after a game restart.",
        "Badges: players with an Aerion badge (e.g. Bug hunter for reporting bugs) get an icon next to their name above their head and in the Tab list. They can be turned off in HUD features.",
        "Moving to another computer: export and import settings, themes, skins, the HUD and shared game settings in one file (Settings → Data). Accounts and tokens never go in the file.",
        "New features: FOV lock, adjustable fullbright brightness with Brighter and Darker keys, and zooming in and out with the mouse wheel.",
        "New HUD modules: block info under the crosshair, an FPS graph and a player list. Clearer sound names in the sound editor.",
        "Experimental: Horizon (Rust) instances — Minecraft 26.3 rewritten in Rust by the open-source Horizon project. Aerion downloads the signed build and prepares it from your own game files.",
        "Capes load by themselves and all of them show, newer ones too; a GitHub link in settings and the sidebar; the theme editor's preview shows the theme in action.",
      ],
    },
  },
  {
    version: "0.3.0",
    notes: {
      pl: [
        "Mod Aeriona z HUD-em i dodatkami w stylu klientów PvP: FPS, CPS, współrzędne, kierunek, ping, zegar, pamięć, zbroja, efekty mikstur, klawisze i minimapa.",
        "Każdy moduł HUD-a ustawisz po swojemu: pozycja, rozmiar, kolory, tło, ramka, zaokrąglenie, własny format tekstu. Zmiany z launchera działają w uruchomionej grze w ciągu sekundy, a w grze prawy Shift albo przycisk Aerion w menu otwiera układanie HUD-a: moduły przeciągasz z przyciąganiem do linii, rozmiar zmieniasz kwadracikami na rogach, a przycisk Mody otwiera menu z opcjami, wyglądem i klawiszem każdego modułu.",
        "Nowe funkcje gry: zoom (domyślnie C), a do włączenia osobno freelook, pełna jasność, stały sprint i stałe skradanie. Niektóre serwery zabraniają takich dodatków — sprawdź regulamin, zanim ich użyjesz.",
        "Hitboxy z własnymi kolorami, także innym kolorem, gdy cel jest w zasięgu ciosu; edytor dźwięków z głośnością każdego dźwięku osobno; overlaye: niższy i bardziej przezroczysty ogień, bez widoku z dyni, animacji totemu i innych efektów, kolor ekranu i czerwone krawędzie przy małym zdrowiu.",
        "Własny celownik, regulowany hurt cam, chroma i nowy wybór koloru oraz nowe moduły: licznik totemów, licznik przedmiotów, prędkość, pozycja śmierci, czas sesji, dzień świata i poziom światła.",
        "Liczby światła na podłodze wokół Ciebie, ikony przy efektach mikstur i wyszukiwarka w menu modów.",
        "Obrys bloku, punkty trasy (także na minimapie), opcje czatu, przełączanie perspektywy, klawisz FOV, pora i pogoda tylko u Ciebie, kolor trafienia, ostrzeżenie o zbroi i wskaźnik paczki zasobów.",
        "Pasek bossa, tablicę wyników i czat przesuniesz i przeskalujesz w układzie HUD, a kolor motywu za ekwipunkiem i menu możesz wyłączyć.",
        "W ustawieniach instancji możesz wybrać świat, do którego gra ma wejść od razu po starcie.",
        "Przyciski i suwaki w grze są teraz ostre w każdej skali, z gładkimi rogami i wyraźnym tekstem.",
        "Mod działa teraz na Fabric 26.3 i 1.21.11, bez Fabric API. Instancje z modem mają oznaczenie „Fabric + Aerion”.",
        "Eksperymentalnie: ekran główny i własne strony złożone z widgetów, które przeciągasz i skalujesz (Ustawienia → Wygląd → Widgety i własne strony).",
      ],
      en: [
        "The Aerion mod gains a HUD and PvP-client-style extras: FPS, CPS, coordinates, direction, ping, clock, memory, armor, potion effects, keystrokes and a minimap.",
        "Every HUD module is yours to set up: position, size, colors, background, border, corners and custom text formats. Changes from the launcher reach a running game within a second, and in game Right Shift or the Aerion button in the menu opens the HUD layout: drag modules with snapping guides, resize them by the squares on their corners, and use the Mods button for each module's options, look and on/off key.",
        "New game features: zoom (C by default), plus freelook, fullbright, toggle sprint and toggle sneak to switch on separately. Some servers forbid such extras — check their rules before using them.",
        "Hitboxes in your own colors, with a different color when a target is in hit range; a sound editor with a volume for every sound; overlays: lower and fainter fire, no pumpkin view, totem animation or other effects, a screen tint and red edges at low health.",
        "Your own crosshair, adjustable hurt cam, chroma and a new color picker, plus new modules: totem counter, item counter, speed, death position, session time, world day and light level.",
        "Light numbers on the floor around you, icons next to potion effects and a search box in the mods menu.",
        "Block outline, waypoints (also on the minimap), chat options, perspective switching, an FOV key, time and weather only you see, hit color, an armor warning and a resource pack module.",
        "Move and resize the boss bar, scoreboard and chat in the HUD layout, and turn off the theme color behind the inventory and menus.",
        "Instance settings let you choose a world the game enters right after start.",
        "Buttons and sliders in the game are now sharp at every scale, with smooth corners and clear text.",
        "The mod now runs on Fabric 26.3 and 1.21.11, without Fabric API. Instances with the mod are labelled “Fabric + Aerion”.",
        "Experimental: a home screen and your own pages made of widgets you drag and resize (Settings → Appearance → Widgets and your own pages).",
      ],
    },
  },
  {
    version: "0.2.0",
    notes: {
      pl: [
        "Nowa strona Wydajność: procesor, pamięć i karta graficzna na żywo, ile zużywa sam Aerion i gra, FPS z modem Aeriona oraz lista programów, które najbardziej obciążają komputer.",
        "Kontrola modów przed uruchomieniem: Aerion wykrywa duplikaty, brakujące lub za stare zależności, konflikty, mody do innego loadera i innej wersji gry — i podpowiada, jak to naprawić.",
        "Aktualizacje modów sprawdzane w tle; liczba aktualizacji widoczna na kafelkach instancji, a pojedynczy mod zaktualizujesz jednym kliknięciem.",
        "Dowolna wersja moda (także starsza) z listy „Wersje…”; wybrana wersja zostaje przypięta i nie jest aktualizowana.",
        "Zamienniki dla modów bez wersji dla Twojej gry, np. OptiFine → Sodium i Iris.",
      ],
      en: [
        "New Performance page: live processor, memory and graphics card use, what Aerion and the game use, FPS with the Aerion mod, and the programs using the computer the most.",
        "Mod check before launch: Aerion finds duplicates, missing or outdated dependencies, conflicts, mods for another loader or game version — and suggests how to fix them.",
        "Mod updates are checked in the background; the count shows on instance tiles, and a single mod updates in one click.",
        "Any version of a mod (older ones too) from the “Versions…” list; the chosen version is pinned and not updated.",
        "Replacements for mods without a version for your game, e.g. OptiFine → Sodium and Iris.",
      ],
    },
  },
  {
    version: "0.1.9",
    notes: {
      pl: [
        "Okno „Co nowego” — takie jak to — pokazuje zmiany po każdej aktualizacji.",
        "Pomoc przy awariach: Aerion wskazuje mod, który najpewniej wywołał crash, i wyłącza go jednym kliknięciem przed ponownym uruchomieniem.",
        "„Udostępnij log” wysyła raport awarii na mclo.gs i kopiuje link do wklejenia np. na Discordzie (tokeny i nazwa użytkownika komputera są usuwane).",
        "Wersja próbna moda Aeriona dla Fabric 26.3: menu gry w kolorach motywu launchera, z cząsteczkami i logo Aeriona, zmieniane na żywo. Wybierz „Fabric + Aerion” przy tworzeniu instancji albo włącz go w jej ustawieniach; każdy element wyłączysz w Ustawienia → Wygląd → W grze.",
      ],
      en: [
        'A "What\'s new" window — like this one — shows the changes after every update.',
        "Crash help: Aerion points at the mod that most likely caused a crash and can disable it before relaunching, in one click.",
        '"Share log" uploads the crash report to mclo.gs and copies a link to paste e.g. on Discord (tokens and your computer\'s user name are removed).',
        'Preview of the Aerion mod for Fabric 26.3: the game\'s menus in your launcher theme, with its particles and the Aerion logo, updated live. Pick "Fabric + Aerion" when creating an instance or turn it on in its settings; switch each part off in Settings → Appearance → In game.',
      ],
    },
  },
  {
    version: "0.1.8",
    notes: {
      pl: [
        "Postać na ekranie głównym stoi prosto z każdej strony, peleryna wyświetla się poprawnie.",
        "Rzadko zmieniane opcje są w zwijanych sekcjach „Zaawansowane”.",
        "Czytelniejsze przeglądanie modów, karty instancji i statystyki.",
      ],
      en: [
        "The player on the home screen stands upright from every side, capes display correctly.",
        'Rarely changed options live in collapsible "Advanced" sections.',
        "Clearer mod browsing, instance cards and statistics.",
      ],
    },
  },
];

function parts(v: string): number[] {
  return v.split(/[.+-]/).map((x) => Number.parseInt(x, 10) || 0);
}

/** Negative when `a` is older than `b`. */
export function compareVersions(a: string, b: string): number {
  const [x, y] = [parts(a), parts(b)];
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const d = (x[i] ?? 0) - (y[i] ?? 0);
    if (d) return d;
  }
  return 0;
}

/**
 * Notes to show when `current` starts after `lastSeen`: every version in between, newest first.
 * Without a record (updated from a version before 0.1.9) only the current version is shown.
 */
export function notesSince(lastSeen: string | null, current: string): ChangelogEntry[] {
  return CHANGELOG.filter((e) =>
    lastSeen === null
      ? e.version === current
      : compareVersions(e.version, lastSeen) > 0 && compareVersions(e.version, current) <= 0,
  );
}
