package pl.aerion.mod.platform;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Textures for Minecraft 26.4. The game keeps only GPU textures (no pixels in memory): Aerion's own
 * pictures are written into textures it owns and lends to the texture manager, as the game does
 * with maps and server icons.
 */
public final class Textures {
	private Textures() {}

	/** A texture Aerion made; `scratch` is the image a changing picture is refilled in (or null). */
	private static final class Owned {
		final TextureResources res;
		final int w, h;
		NativeImage scratch;

		Owned(TextureResources res, int w, int h) {
			this.res = res;
			this.w = w;
			this.h = h;
		}

		void close() {
			if (scratch != null) scratch.close();
			res.close();
		}
	}

	private static final Map<Identifier, Owned> OWNED = new HashMap<>();

	private static GpuSampler smooth() {
		return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
	}

	private static GpuSampler sharp() {
		return RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
	}

	private static NativeImage image(int w, int h, int[] argb) {
		NativeImage image = new NativeImage(w, h, false);
		fill(image, w, h, argb);
		return image;
	}

	private static void fill(NativeImage image, int w, int h, int[] argb) {
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) image.setPixel(x, y, argb[y * w + x]);
		}
	}

	private static Owned put(Identifier id, NativeImage image, GpuSampler sampler) {
		try (image) {
			Owned made = new Owned(TextureResources.from2dImage(id::toString, image, sampler), image.getWidth(), image.getHeight());
			Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(made.res));
			Owned old = OWNED.put(id, made);
			if (old != null) old.close();
			return made;
		}
	}

	public static void registerSmooth(Identifier id, InputStream png) throws IOException {
		put(id, NativeImage.read(png), smooth());
	}

	/** A PNG kept pixel-sharp (skins). */
	public static void registerPixels(Identifier id, InputStream png) throws IOException {
		put(id, NativeImage.read(png), sharp());
	}

	/** A picture given as ARGB pixels, row by row, sampled smoothly. */
	public static void registerSmooth(Identifier id, int w, int h, int[] argb) {
		put(id, image(w, h, argb), smooth());
	}

	/** A picture given as ARGB pixels, row by row, kept pixel-sharp (maps). */
	public static void registerPixels(Identifier id, int w, int h, int[] argb) {
		put(id, image(w, h, argb), sharp());
	}

	/**
	 * A pixel-sharp picture that changes often (the minimap): the same texture is written again
	 * while its size stays, instead of making a new one each time.
	 */
	public static void update(Identifier id, int w, int h, int[] argb) {
		Owned t = OWNED.get(id);
		if (t == null || t.w != w || t.h != h || t.res.texture().isClosed()) {
			put(id, image(w, h, argb), sharp());
			return;
		}
		if (t.scratch == null) t.scratch = new NativeImage(w, h, false);
		fill(t.scratch, w, h, argb);
		t.scratch.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), t.res.texture());
	}

	public static void release(Identifier id) {
		Minecraft.getInstance().getTextureManager().release(id);
		Owned t = OWNED.remove(id);
		if (t != null) t.close();
	}

	private static GpuTexture hitOverlay;

	/** The game's hit overlay texture, kept open by OverlayTextureMixin. */
	public static void hitOverlay(GpuTexture texture) {
		hitOverlay = texture;
	}

	/** Paint the hit overlay's tint rows (the upper half) one colour each; false while it can't be. */
	public static boolean hitTint(int[] rows) {
		if (hitOverlay == null || hitOverlay.isClosed()) return false;
		try (NativeImage pixels = new NativeImage(16, 16, false)) {
			for (int y = 0; y < 16; y++) {
				for (int x = 0; x < 16; x++) {
					// The lower half as the game makes it: the white flash, fading across.
					pixels.setPixel(x, y, y < 8 ? rows[y] : ARGB.white((int) ((1f - x / 15f * 0.75f) * 255f)));
				}
			}
			pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), hitOverlay);
		}
		return true;
	}

	/** Downloaded skins' pixels, copied as they arrive (SkinDownloadMixin): the game keeps none. */
	private static final Map<Identifier, int[]> SKINS = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Identifier, int[]> eldest) {
			return size() > 512;
		}
	};

	/** Keep a copy of a downloaded skin (64 wide) as it is registered. Any thread. */
	public static void rememberSkin(Identifier id, NativeImage image) {
		if (image.getWidth() != 64) return;
		int h = image.getHeight();
		int[] argb = new int[64 * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < 64; x++) argb[y * 64 + x] = image.getPixel(x, y);
		}
		synchronized (SKINS) {
			SKINS.put(id, argb);
		}
	}

	/**
	 * A downloaded skin's pixels (ARGB, 64 wide, row by row) while the game keeps them, else null.
	 * May be called from any thread.
	 */
	public static int[] heldSkin(Identifier id) {
		synchronized (SKINS) {
			return SKINS.get(id);
		}
	}
}
