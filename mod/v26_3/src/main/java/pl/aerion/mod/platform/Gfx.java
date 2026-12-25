package pl.aerion.mod.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Drawing for Minecraft 26.x (GuiGraphicsExtractor); the shared code only sees this class. */
public final class Gfx {
	private final GuiGraphicsExtractor g;

	public Gfx(GuiGraphicsExtractor g) {
		this.g = g;
	}

	public int width() {
		return g.guiWidth();
	}

	public int height() {
		return g.guiHeight();
	}

	public void fill(int x1, int y1, int x2, int y2, int argb) {
		g.fill(x1, y1, x2, y2, argb);
	}

	/** What is drawn after this goes over everything drawn before it, text included. */
	public void layer() {
		g.nextStratum();
	}

	public void gradient(int x1, int y1, int x2, int y2, int top, int bottom) {
		g.fillGradient(x1, y1, x2, y2, top, bottom);
	}

	public void text(String s, int x, int y, int argb, boolean shadow) {
		g.text(Minecraft.getInstance().font, s, x, y, argb, shadow);
	}

	public static int textWidth(String s) {
		return Minecraft.getInstance().font.width(s);
	}

	public void item(ItemStack stack, int x, int y) {
		g.item(stack, x, y);
	}

	public void itemDecorations(ItemStack stack, int x, int y) {
		g.itemDecorations(Minecraft.getInstance().font, stack, x, y);
	}

	public void push() {
		g.pose().pushMatrix();
	}

	public void pop() {
		g.pose().popMatrix();
	}

	public void translate(float x, float y) {
		g.pose().translate(x, y);
	}

	public void scale(float s) {
		g.pose().scale(s, s);
	}

	/** Turn the drawing by `radians` (clockwise on screen for positive values). */
	public void rotate(float radians) {
		g.pose().rotate(radians);
	}

	public void texture(Identifier id, int x, int y, int w, int h, int texW, int texH, int argb) {
		g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0f, 0f, w, h, texW, texH, texW, texH, argb);
	}

	/** A part of a texture, drawn at its own size in the current pose. */
	public void region(Identifier id, int x, int y, int w, int h, int u, int v, int texW, int texH, int argb) {
		g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, (float) u, (float) v, w, h, w, h, texW, texH, argb);
	}

	/**
	 * A part of a texture stretched to `w` x `h`; a negative `uw` flips it left to right (start
	 * `u` at the part's right edge then).
	 */
	public void stretch(Identifier id, int x, int y, int w, int h, int u, int v, int uw, int vh, int texW, int texH, int argb) {
		g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, (float) u, (float) v, w, h, uw, vh, texW, texH, argb);
	}

	public void scissor(int x1, int y1, int x2, int y2) {
		g.enableScissor(x1, y1, x2, y2);
	}

	public void endScissor() {
		g.disableScissor();
	}

	private static int pixels;

	/** Screen pixels per drawing unit: the GUI scale, unless a menu sets its own size. */
	public static int guiScale() {
		return pixels > 0 ? pixels : realGuiScale();
	}

	public static int realGuiScale() {
		return Minecraft.getInstance().getWindow().getGuiScale();
	}

	/** Draw at `p` screen pixels per unit (0 goes back to the GUI scale). */
	public static void pixels(int p) {
		pixels = p;
	}

	public void sprite(Identifier id, int x, int y, int w, int h) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, id, x, y, w, h);
	}

	private static java.util.function.Supplier<net.minecraft.world.entity.player.PlayerSkin> skin;

	private static net.minecraft.world.entity.player.PlayerSkin skin() {
		if (skin == null) {
			Minecraft mc = Minecraft.getInstance();
			skin = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
		}
		return skin.get();
	}

	/** The signed-in player's face (with the hat layer), `size` pixels square. */
	public void playerFace(int x, int y, int size) {
		net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g, skin(), x, y, size);
	}

	private static final java.util.Map<java.util.UUID, java.util.function.Supplier<net.minecraft.client.renderer.PlayerSkinRenderCache.RenderInfo>> SKINS = new java.util.HashMap<>();

	/** Another player's face, as the game draws player heads: the default one until theirs has loaded. */
	public void playerFace(java.util.UUID player, int x, int y, int size) {
		var theirs = SKINS.computeIfAbsent(player, id -> Minecraft.getInstance().playerSkinRenderCache()
				.createLookup(net.minecraft.world.item.component.ResolvableProfile.createUnresolved(id)));
		net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g, theirs.get().playerSkin(), x, y, size);
	}
	private static net.minecraft.world.item.ItemStack elytra;
	private static long elytraTried;

	/**
	 * An elytra to put on the preview, or null: items can't be made before the first world was
	 * joined (their components come with it), so it is tried again at most once a second.
	 */
	private static net.minecraft.world.item.ItemStack elytra() {
		long now = System.currentTimeMillis();
		if (elytra == null && now - elytraTried > 1000) {
			elytraTried = now;
			try {
				elytra = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA);
			} catch (RuntimeException e) {
				elytra = null;
			}
		}
		return elytra;
	}

	/** Whether the preview can wear an elytra yet. */
	public static boolean elytraReady() {
		return elytra() != null;
	}

	/**
	 * The signed-in player as they look now (with what the menu changed), turned `yaw` degrees from
	 * the front, standing in the box `x0,y0`-`x1,y1` of this drawing; `elytra` puts one on (the
	 * cape shows on it). Needs no world: the title screen draws it too.
	 */
	public void player(float x0, float y0, float x1, float y1, float yaw, boolean elytra) {
		var a = g.pose().transformPosition(x0, y0, new org.joml.Vector2f());
		var b = g.pose().transformPosition(x1, y1, new org.joml.Vector2f());
		int left = Math.round(a.x), top = Math.round(a.y), right = Math.round(b.x), bottom = Math.round(b.y);
		if (right - left < 4 || bottom - top < 4) return;
		var s = new net.minecraft.client.renderer.entity.state.AvatarRenderState();
		var type = net.minecraft.world.entity.EntityTypes.PLAYER;
		var size = type.getDimensions();
		s.entityType = type;
		s.boundingBoxWidth = size.width();
		s.boundingBoxHeight = size.height();
		s.eyeHeight = size.eyeHeight();
		s.skin = skin();
		s.showHat = s.showJacket = s.showLeftPants = s.showRightPants = s.showLeftSleeve = s.showRightSleeve = true;
		s.showCape = s.skin.cape() != null;
		var wings = elytra ? elytra() : null;
		s.chestEquipment = wings != null ? wings : net.minecraft.world.item.ItemStack.EMPTY;
		s.bodyRot = 180f + yaw;
		s.yRot = 0f;
		s.xRot = 0f;
		// Wings as the game holds them while standing: a little open.
		s.elytraRotX = 0.2617994f;
		s.elytraRotZ = -0.2617994f;
		s.lightCoords = 0xF000F0;
		float scale = (bottom - top) / (s.boundingBoxHeight * 1.2f);
		var camera = new org.joml.Quaternionf().rotateX(8f * (float) Math.PI / 180f);
		var turn = new org.joml.Quaternionf().rotateZ((float) Math.PI).mul(camera);
		g.entity(s, scale, new org.joml.Vector3f(0f, s.boundingBoxHeight / 2f + 0.03f, 0f), turn, camera, left, top, right, bottom);
	}
}
