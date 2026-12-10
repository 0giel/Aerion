package pl.aerion.screens.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/**
 * Pictures given as ARGB pixels, row by row, as the game's textures. 26.4 keeps only GPU textures:
 * these are owned here and lent to the texture manager, as the game does with maps.
 */
final class Pixels {
	private Pixels() {}

	/** A texture made here; `scratch` is the image a changing picture is refilled in (or null). */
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

	/** A picture made once (the panels' buttons). */
	static void register(Identifier id, int w, int h, int[] argb) {
		try (NativeImage image = new NativeImage(w, h, false)) {
			fill(image, w, h, argb);
			Owned made = new Owned(TextureResources.from2dImage(id::toString, image), w, h);
			Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(made.res));
			Owned old = OWNED.put(id, made);
			if (old != null) old.close();
		}
	}

	/**
	 * A picture that changes often (a window): the same texture is written again while its size
	 * stays, instead of making a new one each time.
	 */
	static void update(Identifier id, int w, int h, int[] argb) {
		Owned t = OWNED.get(id);
		if (t == null || t.w != w || t.h != h || t.res.texture().isClosed()) {
			register(id, w, h, argb);
			return;
		}
		if (t.scratch == null) t.scratch = new NativeImage(w, h, false);
		fill(t.scratch, w, h, argb);
		t.scratch.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), t.res.texture());
	}

	static void release(Identifier id) {
		Minecraft.getInstance().getTextureManager().release(id);
		Owned t = OWNED.remove(id);
		if (t != null) t.close();
	}

	private static void fill(NativeImage image, int w, int h, int[] argb) {
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) image.setPixel(x, y, argb[y * w + x]);
		}
	}
}
