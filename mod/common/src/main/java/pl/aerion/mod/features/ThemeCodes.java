package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Theme;

/**
 * Theme codes in the game's menu, the same `aerion1:` codes as the launcher's (the theme's JSON,
 * raw deflate, URL-safe base64; see the launcher's `shareCode.ts`). Copy puts the launcher's code of
 * the theme in use on the clipboard; paste reads a code only to show its name and colours, and on
 * "Add" hands it to the launcher, which reads it again, adds the theme and switches to it.
 */
public final class ThemeCodes {
	private ThemeCodes() {}

	private static final String PREFIX = "aerion1:";
	/** As the launcher: the longest code, and the most JSON one may unpack to. */
	private static final int MAX_CODE = 24_000;
	private static final int MAX_JSON = 64_000;

	/** A pasted theme waiting for "Add?". */
	public record Preview(String code, String name, int bg, int surface, int accent) {}

	/** The pasted theme shown for a yes or no, or null. */
	public static volatile Preview pending;

	/** Whether the launcher sent a code, so it can also take one back. */
	public static boolean available() {
		Theme t = AerionClient.theme();
		return t != null && t.code != null;
	}

	/** The code of the theme in use onto the clipboard; false when there is none. */
	public static boolean copy() {
		Theme t = AerionClient.theme();
		if (t == null || t.code == null) return false;
		Minecraft.getInstance().keyboardHandler.setClipboard(t.code);
		return true;
	}

	/** Reads the clipboard: null when a theme waits for a yes, or the language key of what's wrong. */
	public static String paste() {
		String text;
		try {
			text = Minecraft.getInstance().keyboardHandler.getClipboard();
		} catch (RuntimeException e) {
			text = "";
		}
		try {
			pending = read(text);
			return null;
		} catch (IllegalArgumentException e) {
			pending = null;
			return "aerion.themeCode." + e.getMessage();
		}
	}

	/** Hands the waiting theme to the launcher. */
	public static void add(Preview p) {
		AerionClient.requestThemeCode(p.code());
		pending = null;
	}

	/** A code's theme, or an `IllegalArgumentException` named `notCode`, `tooLong` or `damaged`. */
	public static Preview read(String text) {
		String s = text == null ? "" : text.trim();
		if (!s.startsWith(PREFIX)) throw new IllegalArgumentException("notCode");
		if (s.length() > MAX_CODE) throw new IllegalArgumentException("tooLong");
		byte[] raw;
		try {
			raw = Base64.getUrlDecoder().decode(s.substring(PREFIX.length()));
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException("damaged");
		}
		JsonObject o;
		try {
			o = JsonParser.parseString(inflate(raw)).getAsJsonObject();
		} catch (IllegalArgumentException e) {
			throw e;
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("damaged");
		}
		String name = o.has("name") && o.get("name").isJsonPrimitive() ? o.get("name").getAsString().trim() : "";
		if (name.isEmpty()) name = "Theme";
		if (name.length() > 60) name = name.substring(0, 60);
		JsonObject c = o.has("colors") && o.get("colors").isJsonObject() ? o.getAsJsonObject("colors") : new JsonObject();
		return new Preview(s, name, color(c, "bg", 0xFF101218), color(c, "surface", 0xFF181B22), color(c, "accent", 0xFF7AA2FF));
	}

	private static int color(JsonObject c, String key, int fallback) {
		return c.has(key) && c.get(key).isJsonPrimitive() ? Theme.color(c.get(key).getAsString(), fallback) : fallback;
	}

	private static String inflate(byte[] raw) {
		Inflater inf = new Inflater(true);
		try {
			// Raw deflate: one spare byte at the end, as zlib's "nowrap" mode may ask for.
			inf.setInput(Arrays.copyOf(raw, raw.length + 1));
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			while (!inf.finished()) {
				int n = inf.inflate(buf);
				if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break;
				out.write(buf, 0, n);
				if (out.size() > MAX_JSON) throw new IllegalArgumentException("tooLong");
			}
			if (!inf.finished()) throw new IllegalArgumentException("damaged");
			return out.toString(StandardCharsets.UTF_8);
		} catch (DataFormatException e) {
			throw new IllegalArgumentException("damaged");
		} finally {
			inf.end();
		}
	}
}
