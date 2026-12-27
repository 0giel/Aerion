package pl.aerion.mod.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Game state whose place differs between versions (26.x keeps screens in Gui). */
public final class Game {
	private Game() {}

	/** Builds every chunk's look again (after something that changes how blocks are drawn). */
	public static void rebuildChunks() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.level != null) mc.levelExtractor.allChanged();
	}

	/** Screens the game goes through on its way into a world, which want no answer. */
	public static boolean passing(Screen s) {
		return s instanceof net.minecraft.client.gui.screens.LevelLoadingScreen || s instanceof net.minecraft.client.gui.screens.GenericMessageScreen
				|| s instanceof net.minecraft.client.gui.screens.ProgressScreen || s instanceof net.minecraft.client.gui.screens.ConnectScreen;
	}

	public static boolean maximized() {
		return (org.lwjgl.sdl.SDLVideo.SDL_GetWindowFlags(Minecraft.getInstance().getWindow().handle()) & org.lwjgl.sdl.SDLVideo.SDL_WINDOW_MAXIMIZED) != 0;
	}

	/** Brings out a window that was kept hidden, at a place when it is known. */
	public static void showWindow(boolean at, int x, int y, boolean maximized) {
		long w = Minecraft.getInstance().getWindow().handle();
		boolean move = at && !maximized && !Minecraft.getInstance().options.fullscreen().get();
		if (move) org.lwjgl.sdl.SDLVideo.SDL_SetWindowPosition(w, x, y);
		org.lwjgl.sdl.SDLVideo.SDL_ShowWindow(w);
		// Some window managers place a new window themselves.
		if (move) org.lwjgl.sdl.SDLVideo.SDL_SetWindowPosition(w, x, y);
		if (maximized) org.lwjgl.sdl.SDLVideo.SDL_MaximizeWindow(w);
		org.lwjgl.sdl.SDLVideo.SDL_RaiseWindow(w);
	}

	/** Reads the menu's panorama again (see MenuPanorama). */
	public static void reloadPanorama() {
		Minecraft mc = Minecraft.getInstance();
		mc.gameRenderer.registerPanoramaTextures(mc.getTextureManager());
		// This version reads a texture when it is first asked for; while the menu is being drawn that
		// would be too late (the game stops with an error), so it is asked for here.
		mc.getTextureManager().getTexture(net.minecraft.resources.Identifier.withDefaultNamespace("textures/gui/title/background/panorama"));
	}

	/** How many times a second the monitor the game is on refreshes, or 0 when unknown. */
	public static int refreshRate() {
		var monitor = Minecraft.getInstance().getWindow().findBestMonitor();
		return monitor == null ? 0 : Math.round((float) monitor.currentMode().getRefreshRate());
	}

	/** The loading screen covers the game. */
	public static boolean loading() {
		return Minecraft.getInstance().gui.overlay() != null;
	}

	public static Screen screen() {
		return Minecraft.getInstance().gui.screen();
	}

	public static void setScreen(Screen s) {
		Minecraft.getInstance().gui.setScreen(s);
	}

	/** F1 hides the HUD. */
	public static boolean hudHidden() {
		return Minecraft.getInstance().gui.hud.isHidden();
	}

	public static void clearToasts() {
		Minecraft.getInstance().gui.toastManager().clear();
	}

	/** Ticks since the world began, by its clock. */
	public static long dayTime(net.minecraft.client.multiplayer.ClientLevel level) {
		return level.getOverworldClockTime();
	}

	public static net.minecraft.resources.Identifier effectSprite(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
		return net.minecraft.client.gui.Hud.getMobEffectSprite(effect);
	}

	/** A short message above the hotbar. */
	/** A file of the game's own resources (not the packs on top), or null. */
	public static java.io.InputStream vanillaResource(net.minecraft.resources.Identifier id) throws java.io.IOException {
		var supplier = Minecraft.getInstance().getVanillaPackResources().fullResources().getResource(net.minecraft.server.packs.PackType.CLIENT_RESOURCES, id);
		return supplier == null ? null : supplier.get();
	}

	/** Whether a keyboard key is held now (also while a screen is open). */
	public static boolean keyDown(int code) {
		return code > 0 && com.mojang.blaze3d.platform.InputConstants.isKeyDown(code);
	}

	/** Opens a web page in the system's browser. */
	public static void openUri(java.net.URI uri) {
		com.mojang.blaze3d.Blaze3D.openUri(uri);
	}

	/** Opens a file or folder with the system's program for it. */
	public static void openPath(java.nio.file.Path path) {
		com.mojang.blaze3d.Blaze3D.openPath(path);
	}

	/** Asks the game to pass typed characters on (or stop) for a text box that isn't the game's own. */
	public static void textInput(Object owner, boolean on) {
		var input = Minecraft.getInstance().textInputManager();
		if (on) input.startTextInput(owner);
		else input.stopTextInput(owner);
	}

	public static void overlayMessage(net.minecraft.network.chat.Component message) {
		Minecraft.getInstance().gui.hud.setOverlayMessage(message, false);
	}

	/** Opens the running single-player world to others on `port`. */
	public static boolean publish(net.minecraft.client.server.IntegratedServer server, int port) {
		return server.publishServer(net.minecraft.server.MinecraftServer.MultiplayerScope.LAN, port);
	}

	/** A line in the chat from the client, not from a player. */
	public static void chat(net.minecraft.network.chat.Component message) {
		Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(message);
	}

	/** Where the camera is this frame. */
	public static net.minecraft.world.phys.Vec3 cameraPosition() {
		return net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera().position();
	}


	/** The picture the world is drawn into. */
	public static com.mojang.blaze3d.pipeline.RenderTarget mainTarget() {
		return Minecraft.getInstance().gameRenderer.mainRenderTarget();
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
			mc.gameRenderer.update(net.minecraft.client.DeltaTracker.ONE);
			mc.gameRenderer.extract(net.minecraft.client.DeltaTracker.ONE, true);
			mc.gameRenderer.renderLevel();
		} finally {
			window.setWidth(w);
			window.setHeight(h);
			mainTarget().resize(w, h);
		}
	}

	/** Reads the frame as it is now; `done` gets it a moment later (on the render thread). */
	public static void grabFrame(java.util.function.Consumer<Frame> done) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		net.minecraft.client.Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), img -> {
			try {
				done.accept(new Frame(img.getWidth(), img.getHeight(), img.getPixels()));
			} finally {
				img.close();
			}
		});
	}

	/** The same at a chosen loudness (0..1). */
	public static void uiSound(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	/** A sound in the menus' channel (no position, heard as is) at `pitch`. */
	public static void uiSound(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound, float pitch) {
		Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, pitch, 0.25f));
	}

	/** Each run of a message's text with its style, in order. */
	public static void eachPart(net.minecraft.network.chat.Component message, java.util.function.BiConsumer<net.minecraft.network.chat.Style, String> part) {
		message.visitWithoutResult((style, text) -> {
			part.accept(style, text);
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
	}

	/** A dye's colour as the game tints textures with it (RGB). */
	public static int dyeColor(net.minecraft.world.item.DyeColor dye) {
		return net.minecraft.util.CommonColors.TEXTURE_TINT_COLORS.pick(dye);
	}

	public static boolean visible(net.minecraft.client.gui.components.AbstractWidget w) {
		return w.isVisible();
	}

	public static void setVisible(net.minecraft.client.gui.components.AbstractWidget w, boolean visible) {
		w.setVisible(visible);
	}
}
