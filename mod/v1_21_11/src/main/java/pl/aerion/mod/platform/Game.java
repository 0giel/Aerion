package pl.aerion.mod.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Game state whose place differs between versions. */
public final class Game {
	private Game() {}

	/** Builds every chunk's look again (after something that changes how blocks are drawn). */
	public static void rebuildChunks() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.level != null) mc.levelRenderer.allChanged();
	}

	/** Screens the game goes through on its way into a world, which want no answer. */
	public static boolean passing(Screen s) {
		return s instanceof net.minecraft.client.gui.screens.LevelLoadingScreen || s instanceof net.minecraft.client.gui.screens.GenericMessageScreen
				|| s instanceof net.minecraft.client.gui.screens.ProgressScreen || s instanceof net.minecraft.client.gui.screens.ConnectScreen;
	}

	public static boolean maximized() {
		return org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(Minecraft.getInstance().getWindow().handle(), org.lwjgl.glfw.GLFW.GLFW_MAXIMIZED) != 0;
	}

	/** Brings out a window that was kept hidden, at a place when it is known. */
	public static void showWindow(boolean at, int x, int y, boolean maximized) {
		long w = Minecraft.getInstance().getWindow().handle();
		// Wayland has no window positions and calls them an error.
		boolean move = at && !maximized && org.lwjgl.glfw.GLFW.glfwGetPlatform() != org.lwjgl.glfw.GLFW.GLFW_PLATFORM_WAYLAND;
		if (move) org.lwjgl.glfw.GLFW.glfwSetWindowPos(w, x, y);
		org.lwjgl.glfw.GLFW.glfwShowWindow(w);
		// Some window managers place a new window themselves.
		if (move) org.lwjgl.glfw.GLFW.glfwSetWindowPos(w, x, y);
		if (maximized) org.lwjgl.glfw.GLFW.glfwMaximizeWindow(w);
		org.lwjgl.glfw.GLFW.glfwFocusWindow(w);
	}

	/** Reads the menu's panorama again (see MenuPanorama). */
	public static void reloadPanorama() {
		Minecraft mc = Minecraft.getInstance();
		var id = net.minecraft.resources.Identifier.withDefaultNamespace("textures/gui/title/background/panorama");
		// Read at once: the game only does that while it loads, and a cube without pictures stops it.
		mc.getTextureManager().registerAndLoad(id, new net.minecraft.client.renderer.texture.CubeMapTexture(id));
	}

	/** How many times a second the monitor the game is on refreshes, or 0 when unknown. */
	public static int refreshRate() {
		var monitor = Minecraft.getInstance().getWindow().findBestMonitor();
		return monitor == null ? 0 : Math.round((float) monitor.getCurrentMode().getRefreshRate());
	}

	/** The loading screen covers the game. */
	public static boolean loading() {
		return Minecraft.getInstance().getOverlay() != null;
	}

	public static Screen screen() {
		return Minecraft.getInstance().screen;
	}

	public static void setScreen(Screen s) {
		Minecraft.getInstance().setScreen(s);
	}

	/** F1 hides the HUD. */
	public static boolean hudHidden() {
		return Minecraft.getInstance().options.hideGui;
	}

	public static void clearToasts() {
		Minecraft.getInstance().getToastManager().clear();
	}

	/** Ticks since the world began, by its clock. */
	public static long dayTime(net.minecraft.client.multiplayer.ClientLevel level) {
		return level.getDayTime();
	}

	public static net.minecraft.resources.Identifier effectSprite(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
		return net.minecraft.client.gui.Gui.getMobEffectSprite(effect);
	}

	/** A short message above the hotbar. */
	/** A file of the game's own resources (not the packs on top), or null. */
	public static java.io.InputStream vanillaResource(net.minecraft.resources.Identifier id) throws java.io.IOException {
		var supplier = Minecraft.getInstance().getVanillaPackResources().getResource(net.minecraft.server.packs.PackType.CLIENT_RESOURCES, id);
		return supplier == null ? null : supplier.get();
	}

	/** Whether a keyboard key is held now (also while a screen is open). */
	public static boolean keyDown(int code) {
		return code > 0 && com.mojang.blaze3d.platform.InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), code);
	}

	/** Opens a web page in the system's browser. */
	public static void openUri(java.net.URI uri) {
		net.minecraft.util.Util.getPlatform().openUri(uri);
	}

	/** Opens a file or folder with the system's program for it. */
	public static void openPath(java.nio.file.Path path) {
		net.minecraft.util.Util.getPlatform().openPath(path);
	}

	/** Asks the game to pass typed characters on (or stop) for a text box that isn't the game's own. */
	public static void textInput(Object owner, boolean on) {
		// This version always hands typed characters to the screen.
	}

	public static void overlayMessage(net.minecraft.network.chat.Component message) {
		Minecraft.getInstance().gui.setOverlayMessage(message, false);
	}

	/** Opens the running single-player world to others on `port`. */
	public static boolean publish(net.minecraft.client.server.IntegratedServer server, int port) {
		var mode = Minecraft.getInstance().gameMode;
		return server.publishServer(mode != null ? mode.getPlayerMode() : net.minecraft.world.level.GameType.SURVIVAL, false, port);
	}

	/** A line in the chat from the client, not from a player. */
	public static void chat(net.minecraft.network.chat.Component message) {
		Minecraft.getInstance().gui.getChat().addMessage(message);
	}

	/** Where the camera is this frame. */
	public static net.minecraft.world.phys.Vec3 cameraPosition() {
		return net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().position();
	}


	/** The picture the world is drawn into. */
	public static com.mojang.blaze3d.pipeline.RenderTarget mainTarget() {
		return Minecraft.getInstance().getMainRenderTarget();
	}

	/** A picture of the game's frame, ARGB row by row. */
	public record Frame(int width, int height, int[] argb) {}

	/** Draws the world once at this size, off the screen, the way the game draws its panorama. */
	public static void drawWorld(int width, int height) {
		Minecraft mc = Minecraft.getInstance();
		com.mojang.blaze3d.platform.Window window = mc.getWindow();
		int w = window.getWidth(), h = window.getHeight();
		try {
			window.setWidth(width);
			window.setHeight(height);
			mainTarget().resize(width, height);
			mc.gameRenderer.updateCamera(net.minecraft.client.DeltaTracker.ONE);
			mc.gameRenderer.renderLevel(net.minecraft.client.DeltaTracker.ONE);
		} finally {
			window.setWidth(w);
			window.setHeight(h);
			mainTarget().resize(w, h);
		}
	}

	/** Reads the frame as it is now; `done` gets it a moment later (on the render thread). */
	public static void grabFrame(java.util.function.Consumer<Frame> done) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget(), img -> {
			try {
				done.accept(new Frame(img.getWidth(), img.getHeight(), img.getPixels()));
			} finally {
				img.close();
			}
		});
	}

	/** The same at a chosen loudness (0..1). */
	public static void uiSound(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound.value(), pitch, volume));
	}

	/** A sound in the menus' channel (no position, heard as is) at `pitch`. */
	public static void uiSound(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound, float pitch) {
		Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, pitch));
	}

	/** Each run of a message's text with its style, in order. */
	public static void eachPart(net.minecraft.network.chat.Component message, java.util.function.BiConsumer<net.minecraft.network.chat.Style, String> part) {
		message.visit((style, text) -> {
			part.accept(style, text);
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
	}

	/** A dye's colour as the game tints textures with it (RGB). */
	public static int dyeColor(net.minecraft.world.item.DyeColor dye) {
		return dye.getTextureDiffuseColor();
	}

	public static boolean visible(net.minecraft.client.gui.components.AbstractWidget w) {
		return w.visible;
	}

	public static void setVisible(net.minecraft.client.gui.components.AbstractWidget w, boolean visible) {
		w.visible = visible;
	}
}
