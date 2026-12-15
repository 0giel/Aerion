package pl.aerion.mod.features;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;

/**
 * The particle editor (hud.json "features.particles"): how many of each particle the game makes,
 * as a percentage stored under the particle's id (0 hides it, 2000 is twenty times as many),
 * and how big they are (under "size:" and the id);
 * particles without an entry are left alone. Breaking a block and hitting one make their bits
 * without a particle type, so they have ids of their own (BREAK, HIT). Particles seen lately are
 * kept, so one can be found right after it showed up.
 */
public final class ParticleEditor {
	private ParticleEditor() {}

	public static final String BREAK = "aerion:block_break", HIT = "aerion:block_hit";
	/** The most, in percent: how many, and how big. The size is kept under this and the id. */
	public static final int MAX = 2000, MAX_SIZE = 1000;
	public static final String SIZE = "size:";

	/** Per particle type: the chosen percentage, and what is left over towards the next copy. */
	private static final class Amount {
		final int percent;
		int carry;

		Amount(int percent) {
			this.percent = percent;
		}
	}

	private static final Map<Object, Amount> AMOUNTS = new IdentityHashMap<>();
	private static final Map<String, Amount> BY_ID = new HashMap<>();
	/** Sizes other than the game's, by type and (block bits) by id. */
	private static final Map<Object, Float> SIZES = new IdentityHashMap<>();
	private static final Map<String, Float> SIZE_BY_ID = new HashMap<>();
	/** Which bits of a block are being made now (BREAK or HIT), or null. */
	private static String bits;
	private static long readAt;
	private static JsonObject readFrom;
	private static boolean on;

	/** When each particle type was last made (render thread only), for the "recent" list. */
	private static final Map<ParticleType<?>, Long> SEEN = new IdentityHashMap<>();
	private static long hitSeen, breakSeen;
	/** Set while extra copies are being made, so they aren't multiplied again. */
	private static boolean extra;

	/** Reads the settings again at most four times a second (this runs for every particle). */
	private static void refresh() {
		long now = System.nanoTime();
		JsonObject f = AerionClient.feature("particles");
		if (f == readFrom && now - readAt < 250_000_000L) return;
		readAt = now;
		readFrom = f;
		on = HudConfig.enabled(f, false);
		Map<String, Integer> wanted = new HashMap<>();
		SIZES.clear();
		SIZE_BY_ID.clear();
		if (on && f.get("options") instanceof JsonObject o) {
			for (Map.Entry<String, JsonElement> e : o.entrySet()) {
				try {
					if (e.getKey().startsWith(SIZE)) {
						String id = e.getKey().substring(SIZE.length());
						int size = Math.max(10, Math.min(MAX_SIZE, Integer.parseInt(e.getValue().getAsString().trim())));
						if (size == 100) continue;
						SIZE_BY_ID.put(id, size / 100f);
						Identifier type = Identifier.tryParse(id);
						ParticleType<?> t = type == null ? null : BuiltInRegistries.PARTICLE_TYPE.getValue(type);
						if (t != null) SIZES.put(t, size / 100f);
						continue;
					}
					int p = Math.max(0, Math.min(MAX, Integer.parseInt(e.getValue().getAsString().trim())));
					if (p != 100) wanted.put(e.getKey(), p);
				} catch (Exception ignored) {
					// not a number: left alone
				}
			}
		}
		// Keep the leftovers of amounts that did not change.
		Map<String, Amount> old = new HashMap<>(BY_ID);
		BY_ID.clear();
		AMOUNTS.clear();
		for (Map.Entry<String, Integer> e : wanted.entrySet()) {
			Amount prev = old.get(e.getKey());
			Amount a = prev != null && prev.percent == e.getValue() ? prev : new Amount(e.getValue());
			BY_ID.put(e.getKey(), a);
			Identifier id = Identifier.tryParse(e.getKey());
			ParticleType<?> type = id == null ? null : BuiltInRegistries.PARTICLE_TYPE.getValue(id);
			if (type != null) AMOUNTS.put(type, a);
		}
	}

	private static int copies(Amount a) {
		if (a == null) return 1;
		a.carry += a.percent;
		int n = a.carry / 100;
		a.carry -= n * 100;
		return n;
	}

	/** How many of this particle to make (0 = none, 1 = as the game does). */
	public static int copies(ParticleType<?> type) {
		if (extra) return 1;
		SEEN.put(type, System.currentTimeMillis());
		refresh();
		return on ? copies(AMOUNTS.get(type)) : 1;
	}

	/** The same for the bits of a broken (BREAK) or hit (HIT) block. */
	public static int blockCopies(String id) {
		if (extra) return 1;
		if (id.equals(HIT)) hitSeen = System.currentTimeMillis();
		else breakSeen = System.currentTimeMillis();
		refresh();
		int n = on ? copies(BY_ID.get(id)) : 1;
		bits = n > 0 ? id : null;
		return n;
	}

	/** How much bigger this particle is drawn (1 = the game's size). */
	public static float size(ParticleType<?> type) {
		Float k = on ? SIZES.get(type) : null;
		return k == null ? 1f : k;
	}

	/** The bits of a block are made (the extra copies come before the last ones). */
	public static void bitsDone() {
		if (!extra) bits = null;
	}

	/** The same as {@link #size} for the bits being made now. */
	public static float bitsSize() {
		Float k = on && bits != null ? SIZE_BY_ID.get(bits) : null;
		return k == null ? 1f : k;
	}

	/** Makes the extra copies (`copies` - 1 more). */
	public static void again(Runnable make, int copies) {
		extra = true;
		try {
			for (int i = 1; i < copies; i++) make.run();
		} finally {
			extra = false;
		}
	}

	/** Every particle id, the two block ones first. */
	public static List<String> all() {
		List<String> out = new ArrayList<>(List.of(BREAK, HIT));
		List<String> types = new ArrayList<>();
		for (Identifier id : BuiltInRegistries.PARTICLE_TYPE.keySet()) types.add(id.toString());
		java.util.Collections.sort(types);
		out.addAll(types);
		return out;
	}

	/** Particles made in the last minute, newest first. */
	public static List<String> recent() {
		long since = System.currentTimeMillis() - 60_000;
		List<Map.Entry<String, Long>> seen = new ArrayList<>();
		for (Map.Entry<ParticleType<?>, Long> e : new ArrayList<>(SEEN.entrySet())) {
			Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(e.getKey());
			if (id != null && e.getValue() > since) seen.add(Map.entry(id.toString(), e.getValue()));
		}
		if (breakSeen > since) seen.add(Map.entry(BREAK, breakSeen));
		if (hitSeen > since) seen.add(Map.entry(HIT, hitSeen));
		seen.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
		List<String> out = new ArrayList<>();
		for (Map.Entry<String, Long> e : seen) out.add(e.getKey());
		return out;
	}
}
