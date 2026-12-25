package pl.aerion.mod.features;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.hud.AerionMenu;
import pl.aerion.mod.platform.EditorScreen;
import pl.aerion.mod.platform.Game;

/**
 * Shift and Tab open the friends' chat, as Steam's overlay does, and close it again. Tab is a
 * key binding (changeable, or cleared to switch this off); Shift is always held with it. Without
 * the chat (switched off in the launcher) Tab stays the player list alone.
 */
public final class FriendsKey {
	/** Set by {@link Features#keys()}. */
	static KeyMapping key;
	private static boolean asked;
	/** Still held since it opened the page: its repeats aren't a press to close on. */
	private static boolean held;

	private FriendsKey() {}

	/** Every key the game hands to its bindings (from the mixin). */
	public static void pressed(InputConstants.Key pressed, boolean down) {
		if (down && Game.screen() == null && is(pressed) && shift() && GameChat.shown()) asked = true;
	}

	/** Every client tick: opens what was asked for, outside the key's own handling. */
	public static void tick(Minecraft mc) {
		if (held && !Game.keyDown(InputConstants.getKey(key.saveString()).getValue())) held = false;
		if (!asked) return;
		asked = false;
		if (Game.screen() != null || mc.player == null) return;
		held = true;
		Game.setScreen(new EditorScreen(AerionMenu.friends(), null));
	}

	/** In the menu: a new press of the same keys, to close the page. */
	public static boolean closes(InputConstants.Key pressed) {
		return !held && is(pressed) && shift();
	}

	private static boolean is(InputConstants.Key pressed) {
		return key != null && !key.isUnbound() && key.saveString().equals(pressed.getName());
	}

	private static boolean shift() {
		return Game.keyDown(InputConstants.KEY_LSHIFT) || Game.keyDown(InputConstants.KEY_RSHIFT);
	}
}
