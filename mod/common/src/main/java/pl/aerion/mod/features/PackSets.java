package pl.aerion.mod.features;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;
import pl.aerion.mod.platform.Game;

/**
 * Pack sets (Game → Tools): the resource packs in use saved under a name and put back with one
 * click, from the menu, the quick wheel or a key. Kept per game folder in aerion-pack-sets.json, as
 * every instance has its own packs; the switch lives there too.
 */
public final class PackSets {
	private PackSets() {}

	public static final int MAX = 12;

	public static final class Set {
		public String name;
		/** Pack ids from the bottom up, as the game's options keep them. */
		public List<String> packs;

		Set(String name, List<String> packs) {
			this.name = name;
			this.packs = new ArrayList<>(packs);
		}
	}

	private static List<Set> sets;
	private static boolean enabled = true;

	private static Path file() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-pack-sets.json");
	}

	public static List<Set> sets() {
		if (sets == null) {
			sets = new ArrayList<>();
			try {
				Path f = file();
				if (Files.exists(f)) {
					JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
					enabled = !o.has("enabled") || o.get("enabled").getAsBoolean();
					if (o.get("sets") instanceof JsonArray a) {
						for (JsonElement e : a) {
							if (!(e instanceof JsonObject s) || sets.size() >= MAX) continue;
							List<String> packs = new ArrayList<>();
							if (s.get("packs") instanceof JsonArray p) for (JsonElement id : p) packs.add(id.getAsString());
							String name = s.has("name") ? s.get("name").getAsString() : "";
							sets.add(new Set(name.isBlank() ? Lang.tr("aerion.packSets.name").replace("{}", String.valueOf(sets.size() + 1)) : name, packs));
						}
					}
				}
			} catch (Exception e) {
				AerionClient.warnOnce("pack-sets", e);
			}
		}
		return sets;
	}

	public static boolean enabled() {
		sets();
		return enabled;
	}

	public static void setEnabled(boolean on) {
		sets();
		enabled = on;
		save();
	}

	public static void save() {
		JsonObject o = new JsonObject();
		o.addProperty("enabled", enabled);
		JsonArray a = new JsonArray();
		for (Set s : sets()) {
			JsonObject j = new JsonObject();
			j.addProperty("name", s.name);
			JsonArray p = new JsonArray();
			s.packs.forEach(p::add);
			j.add("packs", p);
			a.add(j);
		}
		o.add("sets", a);
		try {
			Path f = file(), tmp = f.resolveSibling("aerion-pack-sets.json.tmp");
			Files.writeString(tmp, o.toString(), StandardCharsets.UTF_8);
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (Exception e) {
			AerionClient.warnOnce("pack-sets-save", e);
		}
	}

	private static PackRepository repo() {
		return Minecraft.getInstance().getResourcePackRepository();
	}

	/** The packs in use now, bottom up (the ones the game pins in place left out, as in its options). */
	public static List<String> current() {
		List<String> out = new ArrayList<>();
		for (Pack p : repo().getSelectedPacks()) if (chosen(p)) out.add(p.getId());
		return out;
	}

	/** A pack the player picks: not pinned in place and not one the game always keeps on. */
	private static boolean chosen(Pack p) {
		return p != null && !p.isFixedPosition() && !p.isRequired();
	}

	/** A pack's name as the game shows it, or its id when the pack is gone. */
	public static String title(String id) {
		Pack p = repo().getPack(id);
		return p == null ? id : p.getTitle().getString();
	}

	/** Whether the game always keeps this pack (its own, the mod's): not worth listing. */
	public static boolean builtIn(String id) {
		Pack p = repo().getPack(id);
		return p != null && p.isRequired();
	}

	/** How many of the set's packs are no longer in the packs folder. */
	public static int missing(Set s) {
		int n = 0;
		for (String id : s.packs) if (repo().getPack(id) == null) n++;
		return n;
	}

	public static boolean isCurrent(Set s) {
		List<String> have = new ArrayList<>();
		for (String id : s.packs) {
			if (chosen(repo().getPack(id))) have.add(id);
		}
		return have.equals(current());
	}

	/** The packs in use now as a new set; null when there are already as many as fit. */
	public static Set saveCurrent() {
		if (sets().size() >= MAX) return null;
		int n = sets.size() + 1;
		String name;
		do {
			name = Lang.tr("aerion.packSets.name").replace("{}", String.valueOf(n++));
		} while (named(name));
		Set s = new Set(name, current());
		sets.add(s);
		save();
		return s;
	}

	private static boolean named(String name) {
		for (Set s : sets()) if (s.name.equalsIgnoreCase(name)) return true;
		return false;
	}

	public static void update(Set s) {
		s.packs = current();
		save();
	}

	public static void remove(Set s) {
		sets().remove(s);
		save();
	}

	/** Puts the set's packs in use (missing ones skipped) and reloads the resources once. */
	public static void apply(Set s) {
		Minecraft mc = Minecraft.getInstance();
		PackRepository repo = repo();
		// Packs added to the folder since the game started are found too.
		repo.reload();
		repo.setSelected(s.packs);
		mc.options.updateResourcePacks(repo);
		if (mc.player != null) Game.overlayMessage(Component.literal(Lang.tr("aerion.feature.packSets") + ": " + s.name));
	}

	/** The next set after the one in use (the quick wheel, the key). */
	public static void next() {
		List<Set> list = sets();
		if (!enabled || list.isEmpty()) {
			if (Minecraft.getInstance().player != null) Game.overlayMessage(Component.literal(Lang.tr("aerion.packSets.empty")));
			return;
		}
		int at = -1;
		for (int i = 0; i < list.size(); i++) {
			if (isCurrent(list.get(i))) {
				at = i;
				break;
			}
		}
		apply(list.get((at + 1) % list.size()));
	}
}
