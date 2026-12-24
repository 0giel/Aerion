package pl.aerion.mod.hud;

import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import pl.aerion.mod.features.Features;

/**
 * Bottom layer of {@link AerionMenu}: fixed data the pages read: sizes, the feature list, every
 * module's and feature's options ({@link Option}) and the clickable places ({@link Hit}).
 */
abstract class MenuData {
	static final int[] SWATCHES = {
		0xFFFFFFFF, 0xFF000000, 0xFFFF5555, 0xFFFFAA33, 0xFFFFE25A, 0xFF55DD77, 0xFF55AAFF, 0xFFB98CFF
	};
	/** Unbounded is wider than Inter, so headings in it are a size smaller. */
	static final float TEXT = 8f, SMALL = 7f, HEADING = 9f;
	static final int ROW = 16, SIDE = 104, GAP = 5;
	/** Space inside a setting's own panel: above and below its row, and on the sides. */
	static final int ROW_PAD = 4, ROW_IN = 8;
	/** Every game feature (see Modules). */
	static final String[] FEATURES = Modules.FEATURE_IDS;
	/** What a quick wheel slot can be (Features.WHEEL_ACTIONS). */
	static final String[] W = Features.WHEEL_ACTIONS.toArray(new String[0]);
	static final String[] SOUND_GROUPS = {"recent", "hostile", "friendly", "player", "block", "item", "ambient", "music", "other"};
	static final int WIN_W = 480, WIN_H = 296;
	/** The new layout's window: wider, so a module's settings fit beside the list. */
	static final int WIN_W_NEW = 600;
	/** Narrowest content where the list and the inspector go side by side. */
	static final int SPLIT_MIN = 430;
	/** Settings too wide for the inspector: they open as a page. */
	static final List<String> FULL_PAGE = List.of("hotkeys", "crosshair", "particles", "packSets");

	/** A module setting; `formats` lists {value, label} choices for a text format. */
	/** One setting of a module or feature: a switch, a choice, a slider or a colour. */
	static final class Option {
		final String key, def, unit;
		final String[] choices, labels;
		final int min, max, step;
		final boolean color;

		Option(String key, String def, String[] choices, String[] labels, int min, int max, boolean color, int step, String unit) {
			this.key = key;
			this.def = def;
			this.choices = choices;
			this.labels = labels;
			this.min = min;
			this.max = max;
			this.color = color;
			this.step = step;
			this.unit = unit;
		}

		String key() {
			return key;
		}

		String def() {
			return def;
		}

		String[] choices() {
			return choices;
		}

		String[] labels() {
			return labels;
		}

		int min() {
			return min;
		}

		int max() {
			return max;
		}

		boolean color() {
			return color;
		}

		int step() {
			return step;
		}

		String unit() {
			return unit;
		}

		static Option toggle(String key, boolean on) {
			return new Option(key, on ? "1" : "0", null, null, 0, 0, false, 1, "");
		}

		static Option select(String key, String def, String... choices) {
			return new Option(key, def, choices, null, 0, 0, false, 1, "");
		}

		static Option format(String... pairs) {
			String[] values = new String[pairs.length / 2], labels = new String[pairs.length / 2];
			for (int i = 0; i < values.length; i++) {
				values[i] = pairs[2 * i];
				labels[i] = pairs[2 * i + 1];
			}
			return new Option("format", values[0], values, labels, 0, 0, false, 1, "");
		}

		static Option number(String key, int def, int min, int max) {
			return new Option(key, String.valueOf(def), null, null, min, max, false, 1, "");
		}

		/** A percentage slider that moves in `step`s. */
		static Option percent(String key, int def, int min, int max, int step) {
			return new Option(key, String.valueOf(def), null, null, min, max, false, step, "%");
		}

		static Option colour(String key, String def) {
			return new Option(key, def, null, null, 0, 0, true, 1, "");
		}

		boolean isToggle() {
			return choices == null && max == 0 && !color;
		}
	}


	/** Every module's, feature's and setting's options by id (see Modules). */
	static final Map<String, List<Option>> OPTIONS = java.util.Collections.unmodifiableMap(Modules.options());

	/** `clipTop`..`clipBottom`: the scrolled view it was made in (a column of its own may have another). */
	static final class Hit {
		final int x;
		final int y;
		final int w;
		final int h;
		final DoubleConsumer action;
		final boolean slider;
		final boolean clipped;
		final int clipTop;
		final int clipBottom;

		Hit(int x, int y, int w, int h, DoubleConsumer action, boolean slider, boolean clipped, int clipTop, int clipBottom) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
			this.action = action;
			this.slider = slider;
			this.clipped = clipped;
			this.clipTop = clipTop;
			this.clipBottom = clipBottom;
		}

		int x() {
			return x;
		}

		int y() {
			return y;
		}

		int w() {
			return w;
		}

		int h() {
			return h;
		}

		DoubleConsumer action() {
			return action;
		}

		boolean slider() {
			return slider;
		}

		boolean clipped() {
			return clipped;
		}

		int clipTop() {
			return clipTop;
		}

		int clipBottom() {
			return clipBottom;
		}

		boolean contains(double px, double py) {
			return px >= x && py >= y && px < x + w && py < y + h;
		}

		void fire(double px) {
			action.accept(Math.max(0, Math.min(1, (px - x) / Math.max(1, w - 1))));
		}
	
	}
}
