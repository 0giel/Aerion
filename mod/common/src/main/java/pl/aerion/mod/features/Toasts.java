package pl.aerion.mod.features;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.NowPlayingToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.hud.HudConfig;

/** Hides the game's pop-ups in the corner (advancements, recipes, tutorial hints…) by kind. */
public final class Toasts {
	private Toasts() {}

	public static boolean hidden(Toast toast) {
		JsonObject f = AerionClient.featureOn("toasts");
		if (f == null) return false;
		if (toast instanceof AdvancementToast) return HudConfig.flag(f, "advancements", true);
		if (toast instanceof RecipeToast) return HudConfig.flag(f, "recipes", true);
		if (toast instanceof TutorialToast) return HudConfig.flag(f, "tutorial", true);
		if (toast instanceof NowPlayingToast) return HudConfig.flag(f, "music", false);
		if (toast instanceof SystemToast) return HudConfig.flag(f, "system", false);
		return false;
	}
}
