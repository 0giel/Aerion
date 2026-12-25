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
