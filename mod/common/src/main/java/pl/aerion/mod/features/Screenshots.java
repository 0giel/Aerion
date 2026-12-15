package pl.aerion.mod.features;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Lang;
import pl.aerion.mod.hud.HudConfig;
import pl.aerion.mod.platform.Game;

/**
 * "Saved screenshot as …" in the chat gets [Copy] [Folder] [Delete]; a new screenshot can also go
 * to the clipboard by itself. The clicks carry a marked text (as the waypoints' "[+]" does) that
 * the game would only copy; Aerion acts on it instead, and only for a screenshot that was just
 * taken in this game's screenshots folder, so a server's look-alike message can't reach other
 * files.
 */
public final class Screenshots {
	private Screenshots() {}

	private static final String MARK = "aerion-shot:";
	/** How old a screenshot may be for its buttons to work (a server could repeat the message). */
	private static final long FRESH_MS = 30_000;
	/** Delete asks for a second click within this time. */
	private static final long CONFIRM_MS = 4_000;
	private static String deleteAsked;
	private static long deleteAskedAt;

	private static boolean on() {
		return HudConfig.enabled(AerionClient.feature("screenshots"), true);
	}

	private static boolean flag(String key, boolean fallback) {
		return HudConfig.flag(AerionClient.feature("screenshots"), key, fallback);
	}

	private static Path folder() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots").toAbsolutePath().normalize();
	}

	/** The message with its buttons, when it is the game's "Saved screenshot" for a new file. */
	public static Component decorate(Component message) {
		if (!on() || !(message.getContents() instanceof TranslatableContents t) || !"screenshot.success".equals(t.getKey())) return message;
		File file = null;
		for (Object arg : t.getArgs()) {
			if (arg instanceof Component c && c.getStyle().getClickEvent() instanceof ClickEvent.OpenFile open) file = open.file();
		}
		Path shot = file == null ? null : checked(file.getName());
		if (shot == null) return message;
		if (flag("autoCopy", false)) copy(shot);
		if (!flag("buttons", true)) return message;
		String name = shot.getFileName().toString();
		return message.copy()
				.append(button("copy", name, ChatFormatting.AQUA))
				.append(button("folder", name, ChatFormatting.YELLOW))
				.append(button("delete", name, ChatFormatting.RED));
	}

	/** A button in the chat; its click comes back to {@link #clicked}. */
	public static MutableComponent button(String action, String name, ChatFormatting color) {
		return Component.literal(" [" + Lang.tr("aerion.shot." + action) + "]").withStyle(Style.EMPTY.withColor(color)
				.withClickEvent(new ClickEvent.CopyToClipboard(MARK + action + ":" + name))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(Lang.tr("aerion.shot." + action + "Hint")))));
	}

	/**
	 * A screenshot file of this game by its name: a plain ".png" name in the screenshots folder,
	 * there now, and written within the last half minute. Anything else is null.
	 */
	private static Path checked(String name) {
		if (name == null || name.length() > 128 || !name.toLowerCase(Locale.ROOT).endsWith(".png") || name.contains("/") || name.contains("\\") || name.startsWith(".")) return null;
		Path dir = folder();
		Path file = dir.resolve(name).normalize();
		if (!dir.equals(file.getParent()) || !Files.isRegularFile(file)) return null;
		try {
			if (System.currentTimeMillis() - Files.getLastModifiedTime(file).toMillis() > FRESH_MS) return null;
		} catch (Exception e) {
			return null;
		}
		return file;
	}

	/** A click on one of the buttons: true when it was one (then nothing is copied as text). */
	public static boolean clicked(ClickEvent event) {
		if (!(event instanceof ClickEvent.CopyToClipboard copy) || !copy.value().startsWith(MARK)) return false;
		String[] parts = copy.value().substring(MARK.length()).split(":", 2);
		if (parts.length < 2) return true;
		String action = parts[0], name = parts[1];
		if (action.equals("menu")) {
			pl.aerion.mod.MenuShots.useLast();
			return true;
		}
		if (action.equals("folder")) {
			Path dir = folder();
			if (Files.isDirectory(dir)) Game.openPath(dir);
			return true;
		}
		Path shot = checked(name);
		if (shot == null) {
			tell(Lang.tr("aerion.shot.gone"));
			return true;
		}
		if (action.equals("copy")) {
			copy(shot);
		} else if (action.equals("delete")) {
			long now = System.currentTimeMillis();
			if (!name.equals(deleteAsked) || now - deleteAskedAt > CONFIRM_MS) {
				deleteAsked = name;
				deleteAskedAt = now;
				tell(Lang.tr("aerion.shot.deleteAgain"));
				return true;
			}
			deleteAsked = null;
			try {
				Files.deleteIfExists(shot);
				tell(Lang.tr("aerion.shot.deleted"));
			} catch (Exception e) {
				tell(Lang.tr("aerion.shot.deleteFailed"));
			}
		}
		return true;
	}

	private static void tell(String text) {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> Game.overlayMessage(Component.literal(text)));
	}

	/**
	 * Puts the picture on the system clipboard with the system's own tool (the game's clipboard
	 * holds text only): wl-copy on Wayland, xclip on X11, PowerShell on Windows. Off the game's
	 * thread.
	 */
	public static void copy(Path shot) {
		Thread t = new Thread(() -> tell(Lang.tr(copyNow(shot) ? "aerion.shot.copied" : "aerion.shot.copyFailed")), "Aerion screenshot copy");
		t.setDaemon(true);
		t.start();
	}

	private static boolean copyNow(Path shot) {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if (os.contains("win")) {
			ProcessBuilder pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-STA", "-Command",
					"Add-Type -AssemblyName System.Windows.Forms,System.Drawing; $i=[System.Drawing.Image]::FromFile($env:AERION_SHOT); [System.Windows.Forms.Clipboard]::SetImage($i); $i.Dispose()");
			pb.environment().put("AERION_SHOT", shot.toString());
			return run(pb);
		}
		if (os.contains("mac")) return false;
		List<ProcessBuilder> tries = new java.util.ArrayList<>();
		ProcessBuilder wl = new ProcessBuilder("wl-copy", "--type", "image/png").redirectInput(shot.toFile());
		ProcessBuilder x = new ProcessBuilder("xclip", "-selection", "clipboard", "-t", "image/png", "-i", shot.toString());
		if (System.getenv("WAYLAND_DISPLAY") != null) {
			tries.add(wl);
			tries.add(x);
		} else {
			tries.add(x);
			tries.add(wl);
		}
		for (ProcessBuilder pb : tries) {
			if (run(pb)) return true;
		}
		return false;
	}

	private static boolean run(ProcessBuilder pb) {
		try {
			Process p = pb.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
			// wl-copy and xclip stay behind to serve the clipboard: the started process itself ends.
			if (!p.waitFor(8, TimeUnit.SECONDS)) {
				p.destroy();
				return false;
			}
			return p.exitValue() == 0;
		} catch (Exception e) {
			return false;
		}
	}
}
