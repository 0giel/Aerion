package pl.aerion.mod.features;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import com.google.gson.JsonObject;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Chroma;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Game;

/**
 * Effects (Game look): the colour and strength of the enchantment glint, glint on potions and
 * fewer particles. The glint is the game's own texture recoloured into a small resource pack in
 * the game folder (always present, empty while the glint keeps its colour), so packs, mipmaps and
 * the texture's own settings keep working; a new colour reloads the resources once the menus are
 * closed.
 */
public final class Effects {
	private Effects() {}

	/** Glint colours offered in the menu; "default" keeps the game's purple. */
	public static final Map<String, Integer> GLINTS = Map.of("red", 0xFF4040, "gold", 0xFFB020, "green", 0x40E060, "aqua", 0x30D8E8, "blue", 0x4060FF,
			"pink", 0xFF60C0, "white", 0xE8E8F0);
	private static final String[] TEXTURES = {"enchanted_glint_item", "enchanted_glint_armor"};

	private static boolean on() {
		return HudConfig.enabled(AerionClient.feature("effects"), false);
	}

	/** The chosen glint colour (0xRRGGBB), or -1 for the game's own ("custom": `glintColor`). */
	public static int glint() {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null || !on()) return -1;
		JsonObject f = cfg.feature("effects");
		String pick = HudConfig.opt(f, "glint", "default");
		if (pick.equals("custom")) {
			// `accent` or `#rrggbb`; a moving `chroma` would rewrite the pack all the time.
			String value = HudConfig.opt(f, "glintColor", "#a050ff");
			return Chroma.VALUE.equals(value) ? 0xA050FF : Chroma.parse(value, 0xFFA050FF) & 0xFFFFFF;
		}
		return GLINTS.getOrDefault(pick, -1);
	}

	/** The glint's strength in percent (0–200, 100 = as bright as the game's). */
	public static int strength() {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null || !on()) return 100;
		try {
			return Math.max(0, Math.min(200, Integer.parseInt(HudConfig.opt(cfg.feature("effects"), "glintStrength", "100"))));
		} catch (NumberFormatException e) {
			return 100;
		}
	}

	/** Glint on potions, read once a tick: the check runs for every item drawn. */
	private static boolean shinyPotions;

	/** Whether this stack is a potion with an effect that should shine. */
	public static boolean shinyPotion(net.minecraft.world.item.ItemStack stack) {
		if (!shinyPotions) return false;
		var contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
		return contents != null && contents.hasEffects();
	}

	/** Share of new particles that are kept (1 = all). */
	public static float particles() {
		HudConfig cfg = AerionClient.hud();
		if (cfg == null || !on()) return 1f;
		try {
			return Math.max(0, Math.min(100, Integer.parseInt(HudConfig.opt(cfg.feature("effects"), "particles", "100")))) / 100f;
		} catch (NumberFormatException e) {
			return 1f;
		}
	}

	private static int kept;

	/** The player hit something: crit and sharpness sparks every time, when chosen. */
	public static void attacked(net.minecraft.world.entity.Entity target) {
		JsonObject f = on() ? AerionClient.feature("effects") : null;
		if (f == null || !(target instanceof net.minecraft.world.entity.LivingEntity)) return;
		var engine = Minecraft.getInstance().particleEngine;
		if (HudConfig.flag(f, "crits", false)) engine.createTrackingEmitter(target, net.minecraft.core.particles.ParticleTypes.CRIT);
		if (HudConfig.flag(f, "sharpness", false)) engine.createTrackingEmitter(target, net.minecraft.core.particles.ParticleTypes.ENCHANTED_HIT);
	}

	/** Whether to let this particle in: the chosen share, spread evenly. */
	public static boolean keepParticle() {
		float share = particles();
		if (share >= 1f) return true;
		kept += Math.round(share * 100);
		if (kept >= 100) {
			kept -= 100;
			return true;
		}
		return false;
	}

	// --- The glint pack -------------------------------------------------------------------------

	private static Path dir() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("aerion-effects-pack");
	}

	/** The pack with the recoloured glint (written now); nothing when it can't be written. */
	public static Optional<Pack> pack() {
		try {
			write();
			PackLocationInfo info = new PackLocationInfo("aerion_effects", Component.literal("Aerion effects"), PackSource.BUILT_IN, Optional.empty());
			Pack pack = Pack.readMetaAndCreate(info, new PathPackResources.PathResourcesSupplier(dir()), PackType.CLIENT_RESOURCES,
					new PackSelectionConfig(true, Pack.Position.TOP, false));
			return Optional.ofNullable(pack);
		} catch (Exception e) {
			AerionClient.warnOnce("effects-pack", e);
			return Optional.empty();
		}
	}

	/** What the pack holds now (glint colour and glass), or null before it was first written. */
	private static String written;

	private static String wanted() {
		return glint() + "/" + strength() + "/" + ClearGlass.key();
	}

	/** Writes the pack for the chosen glint and glass (empty while both are the game's own). */
	private static void write() throws Exception {
		String want = wanted();
		Path root = dir();
		Files.createDirectories(root);
		Files.writeString(root.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"Aerion effects\",\"min_format\":75,\"max_format\":97}}", StandardCharsets.UTF_8);
		writeGlint(glint(), strength());
		ClearGlass.write(root);
		written = want;
	}

	/** The glint is added on top of the item, so its brightness is its strength. */
	private static void writeGlint(int colour, int strength) throws Exception {
		Path root = dir(), misc = root.resolve("assets/minecraft/textures/misc");
		for (String name : TEXTURES) {
			Path png = misc.resolve(name + ".png"), meta = misc.resolve(name + ".png.mcmeta");
			if (colour < 0 && strength == 100) {
				Files.deleteIfExists(png);
				Files.deleteIfExists(meta);
				continue;
			}
			BufferedImage in;
			try (InputStream s = Game.vanillaResource(Identifier.withDefaultNamespace("textures/misc/" + name + ".png"))) {
				if (s == null) continue;
				in = ImageIO.read(s);
			}
			if (in == null) continue;
			BufferedImage out = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB);
			int cr = (colour >> 16) & 0xFF, cg = (colour >> 8) & 0xFF, cb = colour & 0xFF;
			float k = strength / 100f;
			for (int y = 0; y < in.getHeight(); y++) {
				for (int x = 0; x < in.getWidth(); x++) {
					int p = in.getRGB(x, y);
					int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
					if (colour >= 0) {
						// The glint is purple: its brightness, carried over to the new colour.
						float l = Math.min(1f, Math.max(r, Math.max(g, b)) / 255f * 1.1f);
						r = Math.round(cr * l);
						g = Math.round(cg * l);
						b = Math.round(cb * l);
					}
					out.setRGB(x, y, (p & 0xFF000000) | channel(r, k) << 16 | channel(g, k) << 8 | channel(b, k));
				}
			}
			Files.createDirectories(misc);
			ImageIO.write(out, "png", png.toFile());
			Files.writeString(meta, "{\"texture\":{\"blur\":true}}", StandardCharsets.UTF_8);
		}
	}

	private static int channel(int v, float k) {
		return Math.min(255, Math.round(v * k));
	}

	/**
	 * Every tick: a glint colour or glass changed in the menu (or the launcher) is written and the
	 * resources reloaded, once no menu is open.
	 */
	public static void sync() {
		shinyPotions = on() && HudConfig.flag(AerionClient.feature("effects"), "shinyPots", false);
		ClearGlass.sync();
		if (written == null || Game.screen() != null) return;
		String want = wanted();
		if (want.equals(written)) return;
		try {
			write();
			Minecraft.getInstance().reloadResourcePacks();
		} catch (Exception e) {
			AerionClient.warnOnce("effects-pack", e);
			written = want;
		}
	}
}
