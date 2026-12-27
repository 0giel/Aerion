package pl.aerion.mod.features;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.platform.Game;
import pl.aerion.mod.platform.Textures;

/**
 * Adding mods, resource packs and shaders from the game (More → Add mods). The launcher does the
 * work, as it keeps the list of what an instance has: the game asks with a file in the folder the
 * launcher gave it ({@code -Daerion.mods}) and reads the answer from another. Resource packs take
 * effect at once; mods after a restart, as Minecraft loads them only while it starts.
 */
public final class GameMods {
	private GameMods() {}

	public static final String MOD = "mod", PACK = "resourcePack", SHADER = "shader";

	/** Something the instance has. */
	public static final class Item {
		public String file, kind, title, version, pending, update, project, icon;
		public boolean enabled, loaded;

		/** Whether it will be in use after the next start. */
		public boolean on() {
			return enabled && !"off".equals(pending) && !"remove".equals(pending);
		}

		/** Whether a restart will change anything about it. */
		public boolean waits() {
			return kind.equals(MOD) && (pending != null || on() != loaded);
		}
	}

	/** Something found on Modrinth. */
	public static final class Hit {
		public String project, title, description, author, icon;
		public long downloads;
		public boolean installed;
	}

	/** A piece of a paragraph: text (bold, italic, a link) or a picture (a PNG file, its size in pixels). */
	public record Run(String text, boolean bold, boolean italic, String link, String picture, int w, int h) {}

	/** A heading (`h`, level `n`), paragraph (`p`), list item (`li`, depth `n`, `mark`), quote (`q`), `code` or rule (`hr`). */
	public record Block(String kind, int n, String mark, boolean center, List<Run> runs) {}

	public record Picture(String file, int w, int h, String title) {}

	public record Version(String name, String number, String kind, String published, long downloads) {}

	/** A project's page as the launcher shows it. */
	public static final class Info {
		public String title = "", description = "", author = "", url, license, icon, gameVersions, client, server;
		public long downloads = -1;
		public List<String> loaders = List.of();
		/** Kind (`source`, `issues`, `wiki`, `discord`, `donation`, `website`) and address. */
		public final List<String[]> links = new ArrayList<>();
		public final List<Block> blocks = new ArrayList<>();
		public final List<Picture> gallery = new ArrayList<>();
		/** Still asking Modrinth. */
		public boolean loading;
		/** Versions for this game, asked when their tab opens (null until then). */
		public List<Version> versions;
		public boolean versionsLoading;
		public String versionsFor = "";
		String project;
		/** When the page or its versions couldn't be loaded, to ask again later (0: they could). */
		long failedAt, versionsFailedAt;
	}

	private static final Map<String, Info> INFO = new java.util.HashMap<>();

	/**
	 * What is known about a Modrinth project (asked once, kept while the game runs; again after a
	 * while when it couldn't be loaded); `project` null
	 * gives an empty one. Its own description and authors come from the mod itself when the game
	 * has it loaded, so a mod from elsewhere, or a launcher too old to ask, still shows them.
	 */
	public static Info info(String project, Item item) {
		String key = project != null ? project : item != null ? "file:" + item.file : "";
		Info known = INFO.get(key);
		if (known != null && !askAgain(known.failedAt)) return known;
		Info i = new Info();
		i.project = project;
		INFO.put(key, i);
		if (item != null) local(i, item);
		if (project == null || !available()) return i;
		i.loading = true;
		JsonObject r = op("describe");
		r.addProperty("project", project);
		ask(r, a -> {
			i.loading = false;
			if (text(a, "error") != null) {
				i.failedAt = System.currentTimeMillis();
				return;
			}
			i.title = plain(text(a, "title"));
			if (text(a, "description") != null) i.description = plain(text(a, "description"));
			if (text(a, "author") != null) i.author = text(a, "author");
			if (a.get("downloads") instanceof JsonElement d && !d.isJsonNull()) i.downloads = d.getAsLong();
			i.url = text(a, "url");
			i.license = text(a, "license");
			i.icon = text(a, "icon");
			i.gameVersions = text(a, "gameVersions");
			i.client = text(a, "client");
			i.server = text(a, "server");
			List<String> loaders = new ArrayList<>();
			if (a.get("loaders") instanceof JsonArray l) for (JsonElement e : l) if (!e.isJsonNull()) loaders.add(e.getAsString());
			i.loaders = loaders;
			for (JsonObject l : objects(a, "links")) {
				String url = text(l, "url");
				if (url != null && url.startsWith("https://")) i.links.add(new String[] {text(l, "kind"), url});
			}
			for (JsonObject b : objects(a, "blocks")) {
				List<Run> runs = new ArrayList<>();
				for (JsonObject r2 : objects(b, "r")) {
					String t = text(r2, "t");
					runs.add(new Run(t == null ? "" : keepBreaks(t), flag(r2, "b"), flag(r2, "i"), text(r2, "l"), text(r2, "img"), number(r2, "w"), number(r2, "h")));
				}
				String m = text(b, "m");
				i.blocks.add(new Block(text(b, "k"), number(b, "n"), m == null ? "" : m, flag(b, "center"), runs));
			}
			for (JsonObject p : objects(a, "gallery")) {
				String title = text(p, "title");
				i.gallery.add(new Picture(text(p, "img"), number(p, "w"), number(p, "h"), title == null ? "" : plain(title)));
			}
		});
		return i;
	}

	/** How long a page that couldn't be loaded stays as it is before it is asked for again. */
	private static final long ASK_AGAIN = 15_000;

	private static boolean askAgain(long failedAt) {
		return failedAt != 0 && System.currentTimeMillis() - failedAt > ASK_AGAIN;
	}

	/** The project's versions for this game, asked once (again when they couldn't be loaded). */
	public static void versions(Info i) {
		if (i.versions != null && !askAgain(i.versionsFailedAt) || i.versionsLoading || i.project == null || !available()) return;
		i.versionsLoading = true;
		JsonObject r = op("versions");
		r.addProperty("project", i.project);
		ask(r, a -> {
			i.versionsLoading = false;
			i.versionsFailedAt = text(a, "error") != null ? System.currentTimeMillis() : 0;
			List<Version> out = new ArrayList<>();
			for (JsonObject v : objects(a, "versions")) {
				out.add(new Version(plain(text(v, "name")), text(v, "number"), text(v, "kind"), text(v, "published"),
						v.get("downloads") instanceof JsonElement d && !d.isJsonNull() ? d.getAsLong() : 0));
			}
			String game = text(a, "game"), loader = text(a, "loader");
			if (game != null) i.versionsFor = game + (loader == null ? "" : " · " + Character.toUpperCase(loader.charAt(0)) + loader.substring(1));
			i.versions = out;
		});
	}

	static int number(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e == null || e.isJsonNull() ? 0 : e.getAsInt();
	}

	/** As {@link #plain} for each line, the line breaks kept. */
	private static String keepBreaks(String s) {
		if (s.isBlank()) return s.contains("\n") ? "\n" : " ";
		StringBuilder out = new StringBuilder();
		String[] parts = s.split("\n", -1);
		for (int k = 0; k < parts.length; k++) {
			if (k > 0) out.append('\n');
			String p = parts[k];
			String clean = plain(p);
			// Keep the spaces at the edges: the next run may follow without one.
			if (!p.isEmpty() && Character.isWhitespace(p.charAt(0)) && !clean.isEmpty()) out.append(' ');
			out.append(clean);
			if (!p.isEmpty() && Character.isWhitespace(p.charAt(p.length() - 1)) && !clean.isEmpty()) out.append(' ');
		}
		return out.toString();
	}

	private static final Map<String, Identifier> PICTURES = new HashMap<>();
	private static long pictureAt;

	/**
	 * A picture of a page as a texture, loaded the first time it shows (one per frame, so a long
	 * page doesn't stop the game); let go of with {@link #dropPictures}.
	 */
	public static Identifier picture(String path) {
		if (path == null) return null;
		Identifier have = PICTURES.get(path);
		if (have != null || PICTURES.containsKey(path)) return have;
		long now = System.nanoTime();
		if (now - pictureAt < 8_000_000) return null;
		pictureAt = now;
		Identifier id = Identifier.fromNamespaceAndPath("aerion", "mod_page/" + icons++);
		try (InputStream in = Files.newInputStream(Path.of(path))) {
			Textures.registerSmooth(id, in);
			PICTURES.put(path, id);
			return id;
		} catch (Exception e) {
			PICTURES.put(path, null);
			return null;
		}
	}

	/** The pages' pictures are big: they go when the page closes. */
	public static void dropPictures() {
		PICTURES.values().stream().filter(java.util.Objects::nonNull).forEach(Textures::release);
		PICTURES.clear();
	}

	/** The description and authors in a loaded mod's own `fabric.mod.json`. */
	private static void local(Info i, Item item) {
		i.title = item.title;
		for (var c : FabricLoader.getInstance().getAllMods()) {
			boolean same;
			try {
				same = c.getOrigin().getPaths().stream().anyMatch(p -> p.getFileName() != null && p.getFileName().toString().equals(item.file));
			} catch (Exception e) {
				same = false;
			}
			if (!same) continue;
			var m = c.getMetadata();
			i.description = plain(m.getDescription());
			i.author = String.join(", ", m.getAuthors().stream().map(p -> p.getName()).toList());
			return;
		}
	}

	/** A mod that won't work after the next start, and why. */
	public record Problem(String kind, String name, String other) {}

	/** What the player has to agree to first: these mods need the one being switched off. */
	public record Confirm(Item item, boolean remove, List<String> names) {}

	private static final Path DIR = dir();
	/** No launcher takes a request: it was closed while the game runs. */
	private static final long UNANSWERED = 6_000;
	/** A request it took but didn't answer in this time: is the launcher still there? */
	private static final long LONG = 20_000;
	private static long pingedAt;

	private record Waiting(long since, Path request, Path reply, Consumer<JsonObject> done) {}

	private static final Map<String, Waiting> WAITING = new LinkedHashMap<>();
	private static int requests;

	public static List<Item> items = List.of();
	public static List<Problem> problems = List.of();
	/** Something changed since the game started: it needs a restart. */
	public static boolean changed;
	/** The list came at least once. */
	public static boolean listed;
	private static boolean checking, checked;
	/** What went wrong last: a text key, or null. */
	public static String error;
	/** A sentence about the last change (already translated), or null. */
	public static String message;
	public static Confirm confirm;

	public static String kind = MOD;
	public static List<Hit> hits = List.of();
	public static long total;
	private static String asked;
	private static long typedAt;
	private static String typed;
	public static boolean searching;
	/** Projects and files being changed now. */
	private static final java.util.Set<String> BUSY = new java.util.HashSet<>();

	private static Path dir() {
		String p = System.getProperty("aerion.mods");
		return p == null || p.isBlank() ? null : Path.of(p);
	}

	/** Whether the launcher that started this game answers (older ones don't give the folder). */
	public static boolean available() {
		return DIR != null;
	}

	/** The folder the game and the launcher talk through (null without one). */
	static Path folder() {
		return DIR;
	}

	public static boolean shaders() {
		return FabricLoader.getInstance().isModLoaded("iris");
	}

	public static boolean busy(String what) {
		return BUSY.contains(what);
	}

	public static boolean checking() {
		return checking;
	}

	// --- asking the launcher -------------------------------------------------------------------
	static JsonObject op(String name) {
		JsonObject o = new JsonObject();
		o.addProperty("op", name);
		return o;
	}

	static void ask(JsonObject request, Consumer<JsonObject> done) {
		String id = String.format(java.util.Locale.ROOT, "%08d", ++requests);
		Path file = DIR.resolve(id + ".request.json"), tmp = DIR.resolve(id + ".request.tmp");
		try {
			Files.writeString(tmp, request.toString(), StandardCharsets.UTF_8);
			Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE);
			WAITING.put(id, new Waiting(System.currentTimeMillis(), file, DIR.resolve(id + ".reply.json"), done));
		} catch (Exception e) {
			AerionClient.warnOnce("game-mods", e);
			done.accept(failed("launcher"));
		}
	}

	private static JsonObject failed(String code) {
		JsonObject o = new JsonObject();
		o.addProperty("error", code);
		return o;
	}

	/** Every client tick: answers that came. Nothing to do while nothing was asked. */
	public static void tick() {
		if (dropIcons) {
			dropIcons = false;
			ICONS.values().forEach(Textures::release);
			ICONS.clear();
			LOOKED.clear();
		}
		if (WAITING.isEmpty()) return;
		ping();
		List<Runnable> ready = new ArrayList<>();
		for (Iterator<Waiting> it = WAITING.values().iterator(); it.hasNext();) {
			Waiting w = it.next();
			JsonObject answer;
			if (Files.exists(w.reply)) {
				try {
					answer = JsonParser.parseString(Files.readString(w.reply, StandardCharsets.UTF_8)).getAsJsonObject();
					Files.deleteIfExists(w.reply);
				} catch (Exception e) {
					AerionClient.warnOnce("game-mods-reply", e);
					answer = failed("other");
				}
			} else if (System.currentTimeMillis() - w.since > UNANSWERED && Files.exists(w.request)) {
				try {
					// Or the launcher would act on it much later.
					Files.deleteIfExists(w.request);
				} catch (Exception ignored) {
					// it has just been taken after all; the list shows what came of it
				}
				answer = failed("launcher");
			} else {
				continue;
			}
			it.remove();
			JsonObject a = answer;
			ready.add(() -> w.done.accept(a));
		}
		ready.forEach(Runnable::run);
	}

	/**
	 * Some requests take long (a world from the Drive), so waiting alone says nothing. Only a
	 * launcher that is gone leaves an easy question untaken; then nothing it took gets an answer.
	 */
	private static void ping() {
		long now = System.currentTimeMillis();
		if (now - pingedAt < LONG || WAITING.values().stream().noneMatch(w -> now - w.since > LONG)) return;
		pingedAt = now;
		ask(op("ping"), a -> {
			if (!"launcher".equals(text(a, "error"))) return;
			List<Waiting> lost = List.copyOf(WAITING.values());
			WAITING.clear();
			for (Waiting w : lost) w.done.accept(failed("launcher"));
		});
	}

	/** Notes what failed; true when the answer is good. */
	private static boolean good(JsonObject a) {
		String code = text(a, "error");
		if (code == null) return true;
		error = "aerion.add.error." + switch (code) {
			case "launcher" -> "launcher";
			case "download.noCompatible", "mods.noCompatibleFile" -> "version";
			default -> code.startsWith("net.") ? "net" : "other";
		};
		return false;
	}

	static String text(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e == null || e.isJsonNull() ? null : e.getAsString();
	}

	/** Without emoji and other pictures, which the menu's letters don't have. */
	static String plain(String s) {
		if (s == null) return "";
		StringBuilder out = new StringBuilder();
		s.codePoints().forEach(c -> {
			int t = Character.getType(c);
			if (Character.isWhitespace(c)) out.append(' ');
			else if (c < 0x10000 && t != Character.OTHER_SYMBOL && t != Character.SURROGATE && t != Character.FORMAT && t != Character.CONTROL && !(c >= 0xFE00 && c <= 0xFE0F)) out.appendCodePoint(c);
		});
		String clean = out.toString().replaceAll(" {2,}", " ").trim();
		return clean.isEmpty() ? s : clean;
	}

	static boolean flag(JsonObject o, String key) {
		JsonElement e = o.get(key);
		return e != null && !e.isJsonNull() && e.getAsBoolean();
	}

	static List<JsonObject> objects(JsonObject o, String key) {
		List<JsonObject> out = new ArrayList<>();
		if (o.get(key) instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject x) out.add(x);
		return out;
	}

	private static List<String> texts(JsonObject o, String key) {
		List<String> out = new ArrayList<>();
		if (o.get(key) instanceof JsonArray a) for (JsonElement e : a) out.add(e.getAsString());
		return out;
	}

	// --- what the instance has -------------------------------------------------------------------
	/** The page was opened: the list again (the launcher may have changed it), updates once a game. */
	public static void opened() {
		error = null;
		message = null;
		confirm = null;
		refresh();
		if (!checked) {
			checked = true;
			checking = true;
			ask(op("check"), a -> {
				checking = false;
				// Without a connection the list itself is still good: nothing to complain about here.
				if (text(a, "error") == null) take(a);
			});
		}
	}

	private static void refresh() {
		ask(op("list"), a -> {
			if (good(a)) take(a);
		});
	}

	private static void take(JsonObject a) {
		List<Item> list = new ArrayList<>();
		for (JsonObject o : objects(a, "items")) {
			Item i = new Item();
			i.file = text(o, "file");
			i.kind = text(o, "kind");
			i.title = plain(text(o, "title"));
			i.version = text(o, "version");
			i.pending = text(o, "pending");
			i.update = text(o, "update");
			i.project = text(o, "project");
			i.icon = text(o, "icon");
			i.enabled = flag(o, "enabled");
			i.loaded = flag(o, "loaded");
			list.add(i);
		}
		items = list;
		List<Problem> bad = new ArrayList<>();
		for (JsonObject o : objects(a, "problems")) {
			String other = text(o, "other");
			bad.add(new Problem(text(o, "kind"), text(o, "name"), other == null ? "" : other));
		}
		problems = bad;
		changed = flag(a, "changed");
		listed = true;
		java.util.Set<String> have = new java.util.HashSet<>();
		for (Item i : list) if (i.project != null) have.add(i.project);
		for (Hit h : hits) h.installed = have.contains(h.project);
	}

	public static List<Item> of(String kind) {
		List<Item> out = new ArrayList<>();
		for (Item i : items) if (i.kind.equals(kind)) out.add(i);
		return out;
	}

	public static int updates() {
		int n = 0;
		for (Item i : items) if (i.update != null && i.pending == null) n++;
		return n;
	}

	/** One change at a time per thing; the list is read again after it. */
	private static void change(String what, JsonObject request, Consumer<JsonObject> done) {
		if (!BUSY.add(what)) return;
		error = null;
		message = null;
		ask(request, a -> {
			BUSY.remove(what);
			if (good(a)) done.accept(a);
			refresh();
		});
	}

	public static void switchMod(Item i, boolean on, boolean also) {
		confirm = null;
		JsonObject r = op("switch");
		r.addProperty("file", i.file);
		r.addProperty("on", on);
		r.addProperty("also", also);
		change(i.file, r, a -> {
			List<String> ask = texts(a, "confirm"), with = texts(a, "also");
			if (!ask.isEmpty()) confirm = new Confirm(i, false, ask);
			else if (on && !with.isEmpty()) message = say("aerion.add.alsoOn", String.join(", ", with));
		});
	}

	public static void remove(Item i, boolean also) {
		confirm = null;
		// The game lets go of the pack first.
		if (i.kind.equals(PACK)) usePack(i.file, false);
		JsonObject r = op("remove");
		r.addProperty("kind", i.kind);
		r.addProperty("file", i.file);
		r.addProperty("also", also);
		change(i.file, r, a -> {
			List<String> ask = texts(a, "confirm");
			if (!ask.isEmpty()) confirm = new Confirm(i, true, ask);
			if (i.kind.equals(PACK)) Minecraft.getInstance().getResourcePackRepository().reload();
		});
	}

	/** Update one mod, or all of them (null). */
	public static void update(Item i) {
		JsonObject r = op("update");
		if (i != null) r.addProperty("file", i.file);
		change(i == null ? "updates" : i.file, r, a -> {});
	}

	/** Take back what waits for the restart. */
	public static void undo(Item i) {
		JsonObject r = op("undo");
		r.addProperty("file", i.file);
		change(i.file, r, a -> {});
	}

	// --- Modrinth ----------------------------------------------------------------------------------
	/** Called while the search shows: asks once the player stops typing for a moment. */
	public static void search(String query) {
		String want = kind + "\n" + query.trim();
		if (want.equals(asked)) return;
		long now = System.currentTimeMillis();
		if (!want.equals(typed)) {
			typed = want;
			// The first list and another kind come at once, only typing waits.
			typedAt = asked == null || !asked.startsWith(kind + "\n") ? 0 : now;
		}
		if (now - typedAt < 350) return;
		asked = want;
		page(want, query.trim(), 0);
	}

	public static void more() {
		if (searching || asked == null) return;
		page(asked, asked.substring(asked.indexOf('\n') + 1), hits.size());
	}

	/** Ask again after it failed. */
	public static void retry() {
		error = null;
		asked = null;
		typed = null;
		refresh();
	}

	private static void page(String want, String query, int offset) {
		JsonObject r = op("search");
		r.addProperty("kind", kind);
		r.addProperty("query", query);
		r.addProperty("offset", offset);
		searching = true;
		if (offset == 0) error = null;
		ask(r, a -> {
			// The player has typed on: only the last search counts.
			if (!want.equals(asked)) return;
			searching = false;
			if (!good(a)) {
				if (offset == 0) hits = List.of();
				total = hits.size();
				return;
			}
			List<Hit> list = new ArrayList<>(offset == 0 ? List.of() : hits);
			for (JsonObject o : objects(a, "hits")) {
				Hit h = new Hit();
				h.project = text(o, "project");
				h.title = plain(text(o, "title"));
				h.description = plain(text(o, "description"));
				h.author = text(o, "author");
				h.icon = text(o, "icon");
				h.downloads = o.get("downloads").getAsLong();
				h.installed = flag(o, "installed");
				// A list that moved between two pages can repeat one.
				if (list.stream().noneMatch(x -> x.project.equals(h.project))) list.add(h);
			}
			hits = list;
			total = a.get("total").getAsLong();
		});
	}

	public static void install(Hit h) {
		String of = kind;
		JsonObject r = op("install");
		r.addProperty("kind", of);
		r.addProperty("project", h.project);
		change(h.project, r, a -> {
			String missing = text(a, "missing"), main = text(a, "main");
			if (missing != null) {
				message = say("aerion.add.missing", missing);
				return;
			}
			h.installed = true;
			int with = texts(a, "installed").size() - 1;
			if (of.equals(PACK) && main != null) {
				usePack(main, true);
				message = say("aerion.add.packOn", h.title);
			} else if (of.equals(SHADER)) {
				message = say("aerion.add.shaderAdded", h.title);
			} else if (with > 0) {
				message = say("aerion.add.with", h.title).replace("{n}", String.valueOf(with));
			}
		});
	}

	private static String say(String key, String what) {
		return pl.aerion.mod.Lang.tr(key).replace("{}", what);
	}

	// --- resource packs, live ------------------------------------------------------------------------
	public static boolean packInUse(String file) {
		return PackSets.current().contains("file/" + file);
	}

	/** Puts a pack from the folder on top of the others, or takes it out; resources reload once. */
	public static void usePack(String file, boolean on) {
		Minecraft mc = Minecraft.getInstance();
		PackRepository repo = mc.getResourcePackRepository();
		repo.reload();
		List<String> use = new ArrayList<>(PackSets.current());
		String id = "file/" + file;
		if (use.contains(id) == on || (on && repo.getPack(id) == null)) return;
		if (on) use.add(id);
		else use.remove(id);
		repo.setSelected(use);
		mc.options.updateResourcePacks(repo);
	}

	// --- Mod Menu ----------------------------------------------------------------------------------------
	/** Mod Menu keeps the list of loaded mods and their settings; this page only leads to it. */
	public static boolean modMenu() {
		return FabricLoader.getInstance().isModLoaded("modmenu");
	}

	public static void openModMenu() {
		try {
			Class<?> api = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi");
			Object screen = api.getMethod("createModsScreen", Screen.class).invoke(null, Game.screen());
			if (screen instanceof Screen s) Game.setScreen(s);
		} catch (ReflectiveOperationException | LinkageError e) {
			AerionClient.warnOnce("mod-menu", e);
		}
	}

	// --- icons -----------------------------------------------------------------------------------------------
	/** Pictures the launcher fetched, by path; null while there is none yet. */
	private static final Map<String, Identifier> ICONS = new HashMap<>();
	private static final Map<String, Long> LOOKED = new HashMap<>();
	private static int icons;
	private static long loadedAt;

	/** The icon's texture, or null until the launcher has fetched it. One is loaded a frame at most. */
	public static Identifier icon(String path) {
		if (path == null) return null;
		Identifier have = ICONS.get(path);
		if (have != null) return have;
		long now = System.currentTimeMillis();
		if (now == loadedAt || now - LOOKED.getOrDefault(path, 0L) < 500) return null;
		LOOKED.put(path, now);
		Path file = Path.of(path);
		if (!Files.isRegularFile(file)) return null;
		loadedAt = now;
		Identifier id = Identifier.fromNamespaceAndPath("aerion", "mod_icon/" + icons++);
		try (InputStream in = Files.newInputStream(file)) {
			Textures.registerSmooth(id, in);
			ICONS.put(path, id);
			return id;
		} catch (Exception e) {
			LOOKED.put(path, Long.MAX_VALUE / 2);
			return null;
		}
	}

	private static boolean dropIcons;

	/** The menu closed: its pictures leave the graphics memory (at the next tick, not mid-frame). */
	public static void closed() {
		dropIcons = !ICONS.isEmpty();
		confirm = null;
	}
}
