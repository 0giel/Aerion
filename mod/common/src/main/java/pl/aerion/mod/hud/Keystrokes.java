package pl.aerion.mod.hud;

import java.util.HashMap;
import java.util.Map;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.platform.Gfx;

import pl.aerion.mod.hud.Hud.Module;

import static pl.aerion.mod.hud.Hud.*;

/** Movement keys and mouse buttons, lit while held; CPS under the mouse buttons. */
final class Keystrokes implements Module {
	static final int GAP = 2;
	private static final Map<String, Float> PRESS = new HashMap<>();

	private static int keySize(Ctx c) {
		try {
			return Math.max(12, Math.min(30, Integer.parseInt(c.opt("keySize", "18"))));
		} catch (NumberFormatException e) {
			return 18;
		}
	}

	@Override
	public int[] size(Ctx c) {
		int p = c.style().padding(), k = keySize(c);
		int full = (c.flag("wasd", true) ? 2 : 0) + (c.flag("mouse", true) ? 1 : 0);
		int h = full * k + Math.max(0, full - 1) * GAP;
		if (c.flag("space", true)) h += (full > 0 ? GAP : 0) + k / 2;
		return new int[] {3 * k + 2 * GAP + 2 * p, Math.max(k / 2, h) + 2 * p};
	}

	private void key(Ctx c, Gfx g, int x, int y, int w, int h, String label, boolean down) {
		Style s = c.style();
		String pressed = c.opt("pressed", "accent");
		int accent = Chroma.parse(pressed, 0xFF7AA2FF);
		int body = down ? Colors.alpha(accent, 0xCC) : (s.background() != 0 ? s.background() : 0x66000000);
		// Presses fade in and out and sink a pixel, rather than switching.
		String id = x + "," + y + label;
		float t = c.flag("animate", true) && AerionMenu.animationsOn() ? PRESS.merge(id, 0f, (old, z) -> old) : down ? 1f : 0f;
		t += ((down ? 1f : 0f) - t) * Math.min(1f, Hud.dt * 18f);
		if (Math.abs((down ? 1f : 0f) - t) < 0.02f) t = down ? 1f : 0f;
		PRESS.put(id, t);
		int idle = s.background() != 0 ? s.background() : 0x66000000;
		body = Colors.mix(idle, Colors.alpha(accent, 0xCC), t);
		int dy = Math.round(t);
		Draw.rounded(g, x, y + dy, w, h - dy, s.radius(), body);
		int color = Colors.mix(s.text(), 0xFF111111, t);
		Hud.text(c, g, label, x + (w - Hud.width(c, label)) / 2, y + dy + (h - 8) / 2, color, s.shadow() && t < 0.5f);
	}

	@Override
	public void draw(Ctx c, Gfx g) {
		var o = c.mc().options;
		int p = c.style().padding(), k = keySize(c);
		int col = k + GAP;
		int y = p;
		if (c.flag("wasd", true)) {
			key(c, g, p + col, y, k, k, o.keyUp.getTranslatedKeyMessage().getString(), o.keyUp.isDown());
			y += col;
			key(c, g, p, y, k, k, o.keyLeft.getTranslatedKeyMessage().getString(), o.keyLeft.isDown());
			key(c, g, p + col, y, k, k, o.keyDown.getTranslatedKeyMessage().getString(), o.keyDown.isDown());
			key(c, g, p + 2 * col, y, k, k, o.keyRight.getTranslatedKeyMessage().getString(), o.keyRight.isDown());
			y += col;
		}
		if (c.flag("mouse", true)) {
			int w = (3 * k + GAP) / 2;
			boolean cps = c.flag("cps", true);
			key(c, g, p, y, w, k, cps ? Cps.left() + " CPS" : "LMB", o.keyAttack.isDown());
			key(c, g, p + w + GAP, y, w, k, cps ? Cps.right() + " CPS" : "RMB", o.keyUse.isDown());
			y += col;
		}
		if (c.flag("space", true)) {
			key(c, g, p, y, 3 * k + 2 * GAP, k / 2, "", o.keyJump.isDown());
		}
	}
}
