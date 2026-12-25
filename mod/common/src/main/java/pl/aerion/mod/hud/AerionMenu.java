package pl.aerion.mod.hud;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import pl.aerion.mod.AerionClient;
import pl.aerion.mod.Colors;
import pl.aerion.mod.Draw;
import pl.aerion.mod.Icons;
import pl.aerion.mod.Lang;
import pl.aerion.mod.Particles;
import pl.aerion.mod.Theme;
import pl.aerion.mod.Txt;
import pl.aerion.mod.features.Features;
import pl.aerion.mod.features.GameMods;
import pl.aerion.mod.features.Waypoints;
import pl.aerion.mod.platform.Gfx;

/**
 * Aerion's in-game menu: a sidebar (modules, features, sounds, keys, shared look) and calm tiles;
 * a tile opens its settings on tabs, one thing at a time. A module's look is set field by field on
 * top of the shared look. Controls are rebuilt every frame and leave their clickable areas in
 * {@link #hits}; changes go straight into hud.json's tree, which is saved when the menu closes.
 *
 * <p>The code is split into layers, each one extending the one before (split 2026-12-20, when this
 * file had grown past 7000 lines; nothing was changed but where the code lives):
 * {@link MenuData} (sizes, feature list, every option) → {@link MenuBase} (state, static helpers)
 * → {@link MenuControls} (rows, switches, sliders, descriptions, tiles) → {@link MenuNav} (start
 * page, preview, sidebar, search) → {@link MenuLayouts} (cards and live layouts) → {@link MenuIslands}
 * (the islands layout) → this class
 * (opening, input, the window). A lower layer that needs a method of a higher one calls it
 * through an abstract declaration at the end of MenuBase.
 *
 * <p>Pages are classes of their own, outside the layers (2026-12-24): {@code ModuleTab} (one
 * module's or feature's settings), {@code ProfilesTab}, {@code GameTab}, {@code InventoryTab},
 * {@code LookTab}, {@code KeysTab}, {@code SettingsTab}, {@code SkinsTab}, {@code SoundsTab},
 * {@code WaypointsTab}, {@code SchematicsTab}, {@code AddModsTab}, {@code CloudTab},
 * {@code MirrorsTab}. Each gets this menu as {@code m} and draws with its controls
 * ({@code m.button(...)}, {@code m.y += ROW}); MenuBase holds one of each, made with the menu, and
 * {@code sectionBody}/{@code pageBody} call its {@code draw()}. A new page: docs/DEVELOPING.md.
 */
public final class AerionMenu extends MenuIslands implements Page {
	public AerionMenu() {}

	/** Opens directly on one module's settings. */
	public AerionMenu(String module) {
		section = Section.HUD;
		detail = module;
		reveal = true;
	}

	/** Show another module's settings in the same panel. */
	void show(String module) {
		if (module.equals(detail)) return;
		detail = module;
		sub = isFeature(module) ? Sub.GENERAL : sub;
		expanded = null;
		capturing = null;
		scroll = 0;
	}

	String module() {
		return detail;
	}

	/** The panel goes to the side away from the module being set up. */
	void dockLeft(boolean left) {
		dockLeft = left;
	}

	/** Whether a point (GUI pixels) is on the docked panel. */
	boolean contains(double gx, double gy) {
		double px = gx * toUnits, py = gy * toUnits;
		return px >= panelX && py >= panelY && px < panelX + panelW && py < panelY + panelH;
	}

	void leave() {
		if (docked) onClose.run();
		else if ((fromTitle || titleMenu) && pl.aerion.mod.platform.Game.screen() != null) pl.aerion.mod.platform.Game.screen().onClose();
		else if (fromEditor) toLayout();
		// The menu is the way in now (the HUD layout is its loud button): out goes back to the game.
		else exit(() -> {
			if (pl.aerion.mod.platform.Game.screen() instanceof pl.aerion.mod.platform.EditorScreen s) s.onClose();
		});
	}

	boolean live() {
		return !docked && liveLayout() && Minecraft.getInstance().level != null;
	}

	/** The live panel is shown (the HUD's and the game's switches); other sections open the full window. */
	boolean panelMode() {
		return !quick && live() && !liveWide && (section == Section.START || section == Section.HUD || section == Section.FEATURES || panelSection());
	}

	/** A section from the Look or More tab open in the grown panel (not the full window). */
	boolean panelSection() {
		return liveSection != null && section == liveSection && liveTab >= 2;
	}

	/** From a full window back to the live panel, on the tab it was left on. */
	void backToPanel() {
		boolean keep = liveWide && (section == Section.HUD || section == Section.FEATURES);
		if (!keep) {
			section = liveTab == 0 ? Section.HUD : liveTab == 1 ? Section.FEATURES : Section.START;
			detail = null;
		}
		liveWide = false;
		expanded = null;
		capturing = null;
		query = "";
		scroll = 0;
	}

	/** The menu floats over the game with the HUD in view: the live panel or the islands. */
	boolean overHud() {
		return panelMode() || islandsOverHud();
	}

	@Override
	public boolean veil() {
		return !overHud();
	}

	void toLayout() {
		exit(() -> Page.go(new HudEditor()));
	}

	void exit(Runnable after) {
		if (closingAt != 0) return;
		MenuSounds.close();
		if (!animationsOn()) {
			after.run();
			return;
		}
		closingAt = System.nanoTime();
		afterClose = after;
	}

	// --- input -------------------------------------------------------------------------------

	@Override
	public boolean pressed(double gx, double gy, int button) {
		if (closingAt != 0) return false;
		double px = gx * toUnits, py = gy * toUnits;
		if (capturing != null) {
			// Left click cancels, so the mouse can still leave this state; other buttons bind.
			if (button != InputConstants.MOUSE_BUTTON_LEFT) bind(InputConstants.Type.MOUSE.getOrCreate(button));
			capturing = null;
			return false;
		}
		if (capturingCmd != null) {
			if (button != InputConstants.MOUSE_BUTTON_LEFT) bindCommand(InputConstants.Type.MOUSE.getOrCreate(button));
			capturingCmd = null;
			return false;
		}
		if (capturingProfile != null) {
			if (button != InputConstants.MOUSE_BUTTON_LEFT) Profiles.setKey(AerionClient.hud(), capturingProfile, InputConstants.Type.MOUSE.getOrCreate(button).getName());
			capturingProfile = null;
			return false;
		}
		if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
		commitField();
		hexRow = null;
		naming = null;
		if (overHud() && dragHud() && !onPanel(px, py)) {
			// A corner of the marked module: pulled, it makes the module bigger or smaller.
			String target = handlesOn;
			int[] open = resizable(target) ? Hud.BOUNDS.get(target) : null;
			int c = open == null ? -1 : HudEditor.cornerAt(open, gx, gy);
			if (c >= 0) {
				hudDrag = target;
				hudMoved = true;
				hudCorner = c;
				int[] fixed = HudEditor.cornerPoint(open, 3 - c);
				hudFixedX = fixed[0];
				hudFixedY = fixed[1];
				hudStartW = open[2];
				hudStartH = open[3];
				hudStartScale = Hud.scaleOf(AerionClient.hud().module(target));
				return false;
			}
			String id = HudEditor.at(gx, gy);
			int[] b = id == null ? null : Hud.BOUNDS.get(id);
			if (b != null) {
				// Grabbed beside the panel: dragged, it moves with the pointer; only clicked (let go
				// without moving), its settings open. Opening them while dragging would widen the
				// panel over where the module is going.
				hudDrag = id;
				hudMoved = false;
				hudGrabX = gx - b[0];
				hudGrabY = gy - b[1];
				hudPressX = gx;
				hudPressY = gy;
				return false;
			}
		}
		for (Hit h : List.copyOf(hits)) {
			if (h.clipped && (py < h.clipTop || py >= h.clipBottom)) continue;
			if (h.contains(px, py)) {
				if (h.slider) sliding = h;
				else MenuSounds.click();
				hitY = Math.max(0, Math.min(1, (py - h.y) / Math.max(1, h.h - 1)));
				h.fire(px);
				break;
			}
		}
		return false;
	}

	@Override
	public boolean keyPressed(InputConstants.Key key) {
		if (closingAt != 0) return true;
		boolean escape = key.getValue() == InputConstants.KEY_ESCAPE;
		justBound = capturing != null || capturingCmd != null || capturingProfile != null;
		if (capturingProfile != null) {
			// Esc: as it was; Backspace or Delete: no key.
			int k = key.getValue();
			if (k == InputConstants.KEY_BACKSPACE || k == InputConstants.KEY_DELETE) Profiles.setKey(AerionClient.hud(), capturingProfile, "");
			else if (!escape) Profiles.setKey(AerionClient.hud(), capturingProfile, key.getName());
			capturingProfile = null;
			return true;
		}
		if (capturing != null) {
			if (!escape) bind(key);
			capturing = null;
			return true;
		}
		if (capturingCmd != null) {
			if (!escape) bindCommand(key);
			capturingCmd = null;
			return true;
		}
		if (section == Section.FRIENDS && pl.aerion.mod.features.FriendsKey.closes(key)) {
			// An unsent message stays as the draft, as with Esc.
			if (fieldKey != null) commitField();
			exit(() -> {
				if (pl.aerion.mod.platform.Game.screen() instanceof pl.aerion.mod.platform.EditorScreen s) s.onClose();
			});
			return true;
		}
		if (finding) {
			int k = key.getValue();
			if (k == InputConstants.KEY_BACKSPACE) {
				if (!find.isEmpty()) find = find.substring(0, find.length() - 1);
				scroll = 0;
				findPick = 0;
			} else if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_UP) {
				int n = results().size();
				if (n > 0) findPick = Math.floorMod(findPick + (k == InputConstants.KEY_DOWN ? 1 : -1), n);
			} else if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
				List<Result> r = results();
				if (!r.isEmpty()) open(r.get(Math.min(findPick, r.size() - 1)));
			} else if (escape && quick && find.isEmpty()) {
				exit(() -> {
					if (pl.aerion.mod.platform.Game.screen() instanceof pl.aerion.mod.platform.EditorScreen s) s.onClose();
				});
			} else if (escape) {
				if (find.isEmpty()) finding = false;
				find = "";
				scroll = 0;
			} else {
				return false;
			}
			return true;
		}
		if (fieldKey != null) {
			int k = key.getValue();
			if (k == InputConstants.KEY_BACKSPACE && !fieldText.isEmpty()) fieldText = fieldText.substring(0, fieldText.length() - 1);
			else if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
				// A message is sent and the field stays open for the next one; other fields keep the text.
				if (fieldEnter != null) fieldEnter.accept(fieldText);
				else commitField();
			} else if (escape) {
				// Esc leaves the message unsent but kept, like a click elsewhere.
				if (fieldEnter != null) commitField();
				else fieldKey = null;
			}
			return true;
		}
		if (wheelPicking != null && (escape || key.getValue() == InputConstants.KEY_BACKSPACE)) {
			if (!escape) {
				if (!wheelFind.isEmpty()) wheelFind = wheelFind.substring(0, wheelFind.length() - 1);
			} else if (wheelFind.isEmpty()) {
				wheelPicking = null;
			} else {
				wheelFind = "";
			}
			return true;
		}
		if (naming != null) {
			if (key.getValue() == InputConstants.KEY_BACKSPACE) {
				naming.name = namingFresh || naming.name.isEmpty() ? "" : naming.name.substring(0, naming.name.length() - 1);
				namingFresh = false;
			} else if (escape || key.getValue() == InputConstants.KEY_RETURN) {
				if (naming.name.isBlank()) naming.name = Lang.tr("aerion.waypoint.default");
				naming = null;
			}
			return true;
		}
		if (hexRow != null) {
			if (key.getValue() == InputConstants.KEY_BACKSPACE && !hexText.isEmpty()) hexText = hexText.substring(0, hexText.length() - 1);
			else if (escape || key.getValue() == InputConstants.KEY_RETURN) hexRow = null;
			return true;
		}
		if (searchable() && !query.isEmpty()) {
			if (escape) {
				query = "";
				scroll = 0;
				return true;
			}
			if (key.getValue() == InputConstants.KEY_BACKSPACE) {
				query = query.substring(0, query.length() - 1);
				scroll = 0;
				return true;
			}
		}
		// Esc steps back: settings to the list, the list out of the menu.
		if (escape && docked) {
			onClose.run();
			return true;
		}
		if (escape) {
			if (detail != null) {
				detail = null;
				expanded = null;
				scroll = 0;
			} else if (islands() && section == Section.FRIENDS && ChatTab.talking()) {
				chatTab.closeTalk();
			} else if (section == Section.ADD && (infoHit != null || infoItem != null)) {
				addModsTab.closeInfo();
			} else if (live() && panelSection()) {
				closePanelSection();
			} else if (live() && !panelMode()) {
				backToPanel();
			} else {
				leave();
			}
			return true;
		}
		// The menu key back to the game: with the same slide away as the other ways out.
		if (!docked && Features.isMenuKey(key)) {
			// Still held from opening the control panel (the key repeats): not a press to close on.
			if (!Features.menuKeyHeld()) exit(() -> {
				if (pl.aerion.mod.platform.Game.screen() instanceof pl.aerion.mod.platform.EditorScreen s) s.onClose();
			});
			return true;
		}
		return false;
	}

	@Override
	public boolean charTyped(int codepoint) {
		if (justBound) return true;
		if (fieldKey != null) {
			int max = fieldKey.startsWith("cmd:") ? pl.aerion.mod.features.CommandKeys.MAX_TEXT : fieldKey.startsWith("chat:") ? ChatTab.MAX_TEXT : 400;
			if (fieldText.length() < max && !Character.isISOControl(codepoint)) fieldText += new String(Character.toChars(codepoint));
			return true;
		}
		if (naming != null) {
			if (namingFresh) naming.name = "";
			namingFresh = false;
			if (naming.name.length() < 32 && !Character.isISOControl(codepoint)) naming.name += new String(Character.toChars(codepoint));
			return true;
		}
		if (hexRow != null) {
			if (Character.digit(codepoint, 16) >= 0 && hexText.length() < 6) {
				hexText += Character.toLowerCase((char) codepoint);
				if (hexText.length() == 6) {
					hexSet.accept("#" + hexText);
					touch();
					hexRow = null;
				}
			}
			return true;
		}
		if (wheelPicking != null) {
			if (wheelFind.length() < 30 && !Character.isISOControl(codepoint)) wheelFind += new String(Character.toChars(codepoint));
			return true;
		}
		if (finding) {
			if (find.length() < 40 && Character.isValidCodePoint(codepoint) && !Character.isISOControl(codepoint)) {
				find += new String(Character.toChars(codepoint));
				scroll = 0;
				findPick = 0;
			}
			return true;
		}
		// On the pages that add mods, list schematics and set sounds typing searches there, also beside the
		// list of sections.
		boolean adding = (section == Section.ADD || section == Section.SCHEMATICS || section == Section.SOUNDS) && detail == null && (!panelMode() || panelSection());
		if (!adding && (panelMode() || islands() || (live() && (section == Section.HUD || section == Section.FEATURES || section == Section.START)))) {
			if (find.isEmpty() && Character.isWhitespace(codepoint)) return true;
			if (find.length() < 40 && Character.isValidCodePoint(codepoint) && !Character.isISOControl(codepoint)) {
				finding = true;
				find += new String(Character.toChars(codepoint));
				scroll = 0;
			}
			return true;
		}
		if (!searchable()) return false;
		if (query.length() < 40 && Character.isValidCodePoint(codepoint) && !Character.isISOControl(codepoint)) {
			query += new String(Character.toChars(codepoint));
			scroll = 0;
		}
		return true;
	}

	/** Schematics dropped on the window while their page is open go into the folder. */
	@Override
	public void filesDropped(java.util.List<java.nio.file.Path> paths) {
		if (section != Section.SCHEMATICS || detail != null) return;
		int n = pl.aerion.mod.features.Schematics.add(paths);
		schematicsTab.schematicsSay(Lang.tr(n > 0 ? "aerion.schematics.added" : "aerion.schematics.noneAdded").replace("{}", String.valueOf(n)));
	}

	void bindCommand(InputConstants.Key key) {
		capturingCmd.key = key.getName();
		pl.aerion.mod.features.CommandKeys.save();
	}

	void bind(InputConstants.Key key) {
		capturing.setKey(key);
		KeyMapping.resetMapping();
		Minecraft.getInstance().options.save();
	}

	@Override
	public void dragged(double px, double py, int screenW, int screenH) {
		if (hudDrag != null && hudCorner >= 0) {
			HudEditor.resizeAt(hudDrag, hudCorner, hudFixedX, hudFixedY, hudStartW, hudStartH, hudStartScale, px, py, guiW, guiH);
			changed = true;
			return;
		}
		if (hudDrag != null) {
			int[] b = Hud.BOUNDS.get(hudDrag);
			if (b == null) return;
			if (!hudMoved && Math.abs(px - hudPressX) + Math.abs(py - hudPressY) < 3) return;
			// A locked module stays put; letting go still opens its settings.
			if (HudEditor.locked(hudDrag)) return;
			hudMoved = true;
			int[] guides = HudEditor.moveTo(hudDrag, b, px - hudGrabX, py - hudGrabY, guiW, guiH);
			guideX = guides[0];
			guideY = guides[1];
			changed = true;
			return;
		}
		if (sliding != null) {
			hitY = Math.max(0, Math.min(1, (py * toUnits - sliding.y) / Math.max(1, sliding.h - 1)));
			sliding.fire(px * toUnits);
			MenuSounds.tick((int) (px * toUnits));
		}
	}

	@Override
	public void released() {
		sliding = null;
		previewGrab = Float.NaN;
		if (hudDrag != null && !hudMoved && !hudDrag.equals(detail)) {
			section = Section.HUD;
			liveTab = 0;
			detail = hudDrag;
			sub = Sub.GENERAL;
			expanded = null;
			capturing = null;
			scroll = 0;
			reveal = true;
			find = "";
			finding = false;
		}
		hudDrag = null;
		hudCorner = -1;
		guideX = -1;
		guideY = -1;
	}

	@Override
	public void scrolled(double px, double py, double amount) {
		// The wheel over a module beside the panel makes it bigger or smaller.
		if (overHud() && dragHud() && hudDrag == null && !onPanel(px * toUnits, py * toUnits)) {
			String id = HudEditor.at(px, py);
			if (id != null && !isFeature(id) && HudEditor.wheelScale(id, amount, guiW, guiH)) {
				changed = true;
				return;
			}
		}
		if (wheelOnList(px * toUnits, py * toUnits)) listScroll -= (int) Math.signum(amount) * ROW * 2;
		else scroll -= (int) Math.signum(amount) * ROW * 2;
	}

	/** In singleplayer the world stops while the menu is open, unless the player turned that off. */
	@Override
	public boolean pauses() {
		HudConfig cfg = AerionClient.hud();
		return cfg == null || HudConfig.flag(cfg.feature("menus"), "pause", true);
	}

	@Override
	public void close() {
		closedAt = System.currentTimeMillis();
		if (changed) AerionClient.saveHud();
		changed = false;
		Recent.save();
		if (gameOptionsChanged) Features.saveOptions();
		gameOptionsChanged = false;
		Waypoints.save();
		GameMods.closed();
		addOpen = false;
	}

	// --- window ------------------------------------------------------------------------------

	@Override
	public void render(Gfx gfx, int mx, int my) {
		hits.clear();
		rowsDrawn.clear();
		cardSeq = 0;
		inCard = false;
		foldCard = false;
		g = gfx;
		Theme t = AerionClient.theme();
		text = t != null ? t.text : 0xFFFFFFFF;
		muted = t != null ? t.textMuted : 0xFFAAAAAA;
		accent = t != null ? t.accent : 0xFF7AA2FF;
		accentText = t != null ? t.accentText : 0xFF111111;
		surface = Colors.alpha(t != null ? t.surface : 0xFF1A1A1A, 0xFF);
		sidebar = Colors.mix(surface, 0xFF000000, t != null && t.light ? 0.04f : 0.18f);
		tile = Colors.mix(surface, text, 0.05f);
		line = Colors.mix(surface, text, 0.14f);
		control = Colors.mix(surface, text, 0.09f);
		track = Colors.mix(surface, text, 0.2f);
		String look = menuLook();
		int[] base = {surface, sidebar, tile, control, line, track, text, muted};
		int[] lookTo = lookPalette(look, base, accent);
		long lookNow = System.nanoTime();
		if (shownLook == null) shownLook = look;
		if (!look.equals(shownLook)) {
			// From what was on screen (also when it was itself still changing).
			lookFrom = lookShown != null ? lookShown : lookPalette(shownLook, base, accent);
			shownLook = look;
			lookAt = lookNow;
		}
		float lt = lookFrom == null || !animationsOn() ? 1f : Math.min(1f, (lookNow - lookAt) / 4.5e8f);
		int[] pal = lookTo;
		if (lt < 1f) {
			float e = lt * lt * lt * (lt * (lt * 6 - 15) + 10);
			pal = new int[lookTo.length];
			for (int i = 0; i < 8; i++) pal[i] = Colors.mix(lookFrom[i], lookTo[i], e);
			for (int i = 8; i < lookTo.length; i++) pal[i] = Math.round(lookFrom[i] + (lookTo[i] - lookFrom[i]) * e);
		} else {
			lookFrom = null;
		}
		lookShown = pal;
		surface = pal[0];
		sidebar = pal[1];
		tile = pal[2];
		control = pal[3];
		line = pal[4];
		track = pal[5];
		text = pal[6];
		muted = pal[7];
		glassBlend = pal[8];
		cornersNow = pal[9] / 1000f;
		long now = System.nanoTime();
		if (!openSounded) {
			openSounded = true;
			if (!docked) MenuSounds.open();
		}
		if (flashRow != null && now - flashAt > 2_400_000_000L) flashRow = null;
		if (lastFrame != 0) dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
		lastFrame = now;

		// Out of a world the chosen menu background is already there, blurred, as behind the game's own menus.
		if (!docked && !veil() && Minecraft.getInstance().level == null && t != null) {
			Draw.background(g, t, 0xFF);
			Particles.draw(g, t);
		}
		// A whole number of screen pixels per unit keeps text and lines sharp; about 60% of the
		// window's height, so a large window with a high GUI scale doesn't get a huge menu.
		int k = Gfx.realGuiScale(), realH = g.height() * k, realW = g.width() * k;
		// At 100% a whole number of pixels per unit; another size (the menu's own setting) scales from there.
		float p = Math.max(2, (int) (realH * 0.62f / 280));
		float size = menuScale();
		if (size != 1f) p = Math.max(1f, p * size);
		toUnits = k / p;
		unitsW = (int) (realW / p);
		unitsH = (int) (realH / p);
		mouseX = (int) (mx * toUnits);
		mouseY = (int) (my * toUnits);
		// Live: the HUD stays in view, as in game; the module under the pointer (or open) is marked
		// on it, a switched-off one shown faintly where it would be.
		boolean panel = overHud();
		int[] focus = null;
		String focusId = null;
		boolean focusOn = false;
		guiW = g.width();
		guiH = g.height();
		if (panel) {
			// Not under the islands, except the one being dragged there (it must stay in sight).
			Hud.covered = islands() && leaving == 0f ? (id, b) -> !id.equals(hudDrag) && covers(b) : null;
			Hud.render(g, true, false);
			// A module under the pointer (beside the panel) can be dragged: it is marked as on hover.
			hudHover = hudDrag == null && dragHud() && !onPanel(mouseX, mouseY) ? HudEditor.at(mx, my) : null;
			// Its corner squares stick out of it: on one, the module stays marked.
			if (hudHover == null && hudDrag == null && handlesOn != null && Hud.BOUNDS.get(handlesOn) != null
					&& HudEditor.cornerAt(Hud.BOUNDS.get(handlesOn), mx, my) >= 0) hudHover = handlesOn;
			handlesOn = null;
			if (hudDrag != null) {
				if (guideX >= 0) Draw.vline(g, guideX, 0, guiH, accent);
				if (guideY >= 0) Draw.hline(g, 0, guideY, guiW, accent);
			}
			focusId = hudDrag != null ? hudDrag : liveHover != null ? liveHover : hudHover != null ? hudHover : detail;
			if (focusId != null && !isFeature(focusId) && !pl.aerion.mod.features.Streamer.hides(focusId)) {
				focusOn = enabled(AerionClient.hud(), focusId);
				focus = focusOn && Hud.BOUNDS.containsKey(focusId) ? Hud.BOUNDS.get(focusId) : Hud.drawGhost(g, focusId);
			}
			if (islands()) islandsMakeWay(focusId, focus);
			// Marked only where it can be seen; its preview is beside its settings.
			if (focus != null && Hud.covered != null && Hud.covered.test(focusId, focus)) focus = null;
			Hud.covered = null;
			// Not while a module is dragged: the panel would jump about under the pointer.
			if (hudDrag == null && !islands()) liveSide(focusId, focus);
		}
		Draw.corners = cornersNow;
		g.push();
		g.scale(1f / toUnits);
		Gfx.pixels(Math.max(1, Math.round(p)));
		String anim = openAnim();
		float animTime = animTime();
		float open = animationsOn() && !anim.equals("none") ? Hud.spring(Math.min(1f, (now - openedAt) / (3.2e8f * animTime))) : 1f;
		// Leaving: speeding up as it goes, then the next page (or the game) takes over.
		float gone = 0f;
		if (closingAt > 0) {
			float et = anim.equals("none") ? 1f : Math.min(1f, (now - closingAt) / (EXIT_NS * animTime));
			gone = et * et * et;
			if (et >= 1f) {
				closingAt = -1;
				Runnable after = afterClose;
				afterClose = null;
				if (after != null) Minecraft.getInstance().execute(after);
			}
		}
		if (closingAt < 0) gone = 1f;
		if (panel) {
			if (focus != null && gone == 0f) mark(focus, focusId, focusOn);
		}
		leaving = gone;
		if (islands()) {
			// Each island comes and goes on its own.
		} else if (panel) {
			// The panel slides in from its edge, and back out past it when leaving.
			float away = (1f - open) * 30f + gone * (panelW + 12f);
			g.translate(liveLeft ? -away : away, 0);
		} else {
			// The window springs open: it grows from a little smaller and settles with a small
			// overshoot; leaving, it shrinks and sinks away.
			if (anim.equals("slide")) {
				// Rises from a little lower into place; leaving, it sinks away again.
				g.translate(0, (1f - open) * 40f + gone * 40f);
			} else {
				float pop = (0.9f + 0.1f * open) * (1f - 0.25f * gone);
				g.translate(unitsW / 2f * (1 - pop), unitsH / 2f * (1 - pop) + gone * 30f);
				g.scale(pop);
			}
		}
		// Between the live panel and the full window the frame morphs from one to the other, the new
		// view showing inside it as it goes.
		if (lastPanel != null && lastPanel != panel && lastRect != null && animationsOn()) {
			morphFrom = lastRect;
			morphAt = now;
		}
		lastPanel = panel;
		float mt = morphFrom == null ? 1f : Math.min(1f, (now - morphAt) / 2.8e8f);
		if (mt >= 1f) morphFrom = null;
		try {
			if (morphFrom != null) {
				int[] to = targetRect(panel);
				float e = 1f - (float) Math.pow(1f - mt, 3);
				int rx = Math.round(morphFrom[0] + (to[0] - morphFrom[0]) * e), ry = Math.round(morphFrom[1] + (to[1] - morphFrom[1]) * e);
				int rw = Math.round(morphFrom[2] + (to[2] - morphFrom[2]) * e), rh = Math.round(morphFrom[3] + (to[3] - morphFrom[3]) * e);
				Draw.shadow(g, rx, ry, rw, rh, 6);
				Draw.rounded(g, rx, ry, rw, rh, 6, Colors.alpha(surface, glass() * 3 / 4));
				g.scissor(rx, ry, rx + rw, ry + rh);
				try {
					window();
				} finally {
					g.endScissor();
				}
				Draw.control(g, rx, ry, rw, rh, 6, line, 0);
			} else {
				window();
			}
			drawHoverTip();
			lastRect = new int[] {panelX, panelY, panelW, panelH};
		} finally {
			Draw.corners = 1f;
			Gfx.pixels(0);
			g.pop();
		}
	}

	/** Where the panel or the full window will be (menu units), for the morph between them. */
	int[] targetRect(boolean panel) {
		if (panel) {
			int w = Math.min(unitsW - 12, liveW < 0 ? LIVE_W : Math.round(liveW));
			return new int[] {liveLeft ? 6 : unitsW - w - 6, 6, w, unitsH - 12};
		}
		int w = Math.min(unitsW - 12, newLayout() ? WIN_W_NEW : WIN_W), h = Math.min(unitsH - 12, WIN_H);
		return new int[] {(unitsW - w) / 2, (unitsH - h) / 2, w, h};
	}

	void window() {
		if (quick) {
			quickWindow();
			return;
		}
		// The start page belongs to the new layout.
		if (section == Section.START && (!newLayout() || docked)) section = Section.HUD;
		if (islands()) {
			islandsWindow();
			return;
		}
		if (panelMode()) {
			liveWindow();
			return;
		}
		if (cards()) {
			cardsWindow();
			return;
		}
		int winW, winH, left, top, side;
		if (docked) {
			// Full height at the screen's edge, so the HUD stays in view beside it.
			winW = Math.min(unitsW - 12, DOCK_W);
			winH = unitsH - 12;
			left = dockLeft ? 6 : unitsW - winW - 6;
			top = 6;
			side = 0;
		} else {
			winW = Math.min(unitsW - 12, newLayout() ? WIN_W_NEW : WIN_W);
			winH = Math.min(unitsH - 12, WIN_H);
			left = (unitsW - winW) / 2;
			top = (unitsH - winH) / 2;
			side = SIDE;
		}
		panelX = left;
		panelY = top;
		panelW = winW;
		panelH = winH;
		surface(left, top, winW, winH);
		if (fromTitle) {
			if (titleSkins) skinsTab.skinsSidebar(left, top, winH);
			else addModsTab.modsSidebar(left, top, winH);
			Draw.vline(g, left + SIDE, top + 1, winH - 2, line);
		} else if (!docked) {
			sidebar(left, top, winH);
			Draw.vline(g, left + SIDE, top + 1, winH - 2, line);
		}
		Draw.control(g, left, top, winW, winH, 6, line, 0);

		int mainX = left + side + 10, mainW = winW - side - 20;
		iconButton(left + winW - 20, top + 6, 14, "close", this::leave);
		if (live()) cornersIcon(left + winW - 36, top + 6, 14, false, this::backToPanel);
		boolean searching = !find.isEmpty();
		splitX = -1;
		if (live() && !searching && (section == Section.HUD || section == Section.FEATURES) && mainW >= SPLIT_MIN && (detail == null || !FULL_PAGE.contains(detail))) {
			liveSplit(left, top, winW, winH, mainX, mainW);
			return;
		}
		if (!docked && !searching && detail != null && newLayout() && (section == Section.HUD || section == Section.FEATURES) && mainW >= SPLIT_MIN && !FULL_PAGE.contains(detail)) {
			split(left, top, winW, winH, mainX, mainW);
			return;
		}
		if (docked && !searching && detail != null) {
			dockedPage(top, winH, mainX, mainW, left + winW);
			return;
		}
		int head;
		if (searching) {
			Txt.Display.draw(g, Lang.tr("aerion.find.title"), mainX, top + 13, HEADING, text);
			Txt.draw(g, Lang.tr("aerion.find.hint"), mainX, top + 25, SMALL, muted);
			head = 34;
		} else {
			// Room on the right for the close button, and the shrink-to-panel one in the live layout.
			head = detail != null ? pageHead(mainX, top + 6, mainW - (live() ? 34 : 18)) : listHead(mainX, top + 7);
			if (detail == null && (section == Section.HUD || section == Section.FEATURES)) searchBox(left + winW - 134, top + 6, 110);
		}

		pageBody(left + side, left + winW - 1, top + head, top + winH - 4, mainX, mainW, searching, left + winW - 5);
	}

	/**
	 * The open page under its heading, between `vTop` and `vBottom`: clipped, scrolled, sliding in
	 * when it changes, with its scroll bar at `barX`.
	 */
	void pageBody(int clipL, int clipR, int vTop, int vBottom, int mainX, int mainW, boolean searching, int barX) {
		viewTop = vTop;
		viewBottom = vBottom;
		int maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		clipping = true;
		g.scissor(clipL, viewTop, clipR, viewBottom);
		x = mainX;
		colW = mainW;
		y = viewTop + 2 - scroll;
		int start = y;
		// A new page slides in from the side with a little overshoot.
		String key = section + "/" + detail + "/" + sub;
		if (!key.equals(pageKey)) {
			pageKey = key;
			pageAt = System.nanoTime();
		}
		float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
		g.push();
		g.translate((1f - slideIn) * 14f, 0);
		if (searching) resultsPage();
		else if (detail != null) moduleTab.detailBody();
		else switch (section) {
			case START -> startPage();
			case HUD, FEATURES -> {
				if (cards()) cardGrid(mainX, mainW);
				else tiles(mainX, mainW, found(List.of(section == Section.HUD ? Features.MODULE_IDS : FEATURES)));
			}
			default -> pages.get(section).draw();
		}
		g.pop();
		contentHeight = y - start + 6;
		g.endScissor();
		clipping = false;
		if (maxScroll > 0) {
			int view = viewBottom - viewTop;
			int barH = Math.max(12, view * view / Math.max(1, contentHeight));
			int barY = viewTop + (view - barH) * scroll / maxScroll;
			Draw.rounded(g, barX, barY + 1, 2, barH - 2, 1, Colors.mix(surface, text, 0.3f));
		}
	}

	/**
	 * The list and one module's settings side by side: the list keeps its place and scroll while
	 * modules are set up one after another; each side scrolls on its own.
	 */
	void split(int left, int top, int winW, int winH, int mainX, int mainW) {
		int inspW = Math.min(250, mainW * 52 / 100), listW = mainW - inspW - 14;
		int inspX = mainX + listW + 14;
		splitX = inspX - 7;
		int head = listHead(mainX, top + 7);
		searchBox(mainX + listW - 110, top + 6, 110);
		// The inspector's own heading: what it is and its switch (the window's close button beside).
		HudConfig cfg = AerionClient.hud();
		Icons.draw(g, detail, inspX, top + 9, 11, accent);
		Txt.Display.draw(g, ellipsize(name(detail), inspW - 60), inspX + 15, top + 14, HEADING, text);
		boolean on = enabled(cfg, detail);
		int sx = inspX + inspW - 46;
		switchAt("head" + detail, sx, top + 9, on);
		hit(sx - 2, top + 6, 24, 14, f -> {
			setEnabled(cfg, detail, !on);
			touch();
		}, false);
		viewTop = top + head;
		viewBottom = top + winH - 4;
		Draw.vline(g, splitX, viewTop - 6, viewBottom - viewTop + 2, line);
		clipping = true;

		// The list.
		int maxList = Math.max(0, listHeight - (viewBottom - viewTop));
		listScroll = Math.max(0, Math.min(maxList, listScroll));
		g.scissor(mainX - 2, viewTop, mainX + listW + 2, viewBottom);
		x = mainX;
		colW = listW;
		y = viewTop + 2 - listScroll;
		int start = y;
		tiles(mainX, listW, found(List.of(section == Section.HUD ? Features.MODULE_IDS : FEATURES)));
		listHeight = y - start + 6;
		g.endScissor();
		bar(mainX + listW + 2, listScroll, maxList, listHeight);

		// The inspector, under the module's preview.
		viewTop = pinPreview(inspX, viewTop, inspW);
		int maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		g.scissor(inspX - 2, viewTop, left + winW - 1, viewBottom);
		x = inspX;
		colW = inspW;
		y = viewTop + 2 - scroll;
		start = y;
		String key = section + "/" + detail;
		if (!key.equals(pageKey)) {
			pageKey = key;
			pageAt = System.nanoTime();
		}
		float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
		g.push();
		g.translate((1f - slideIn) * 10f, 0);
		inspector();
		g.pop();
		contentHeight = y - start + 6;
		g.endScissor();
		clipping = false;
		bar(left + winW - 5, scroll, maxScroll, contentHeight);
	}

	/**
	 * The panel beside the HUD layout: the same settings as the menu's own side panel (the module's
	 * preview, its sections as tabs), under a heading with its name and switch.
	 */
	void dockedPage(int top, int winH, int mainX, int mainW, int right) {
		HudConfig cfg = AerionClient.hud();
		Icons.draw(g, detail, mainX, top + 9, 11, accent);
		Txt.Display.draw(g, ellipsize(name(detail), mainW - 62), mainX + 15, top + 14, HEADING, text);
		boolean on = enabled(cfg, detail);
		int sx = mainX + mainW - 44;
		switchAt("head" + detail, sx, top + 9, on);
		hit(sx - 2, top + 6, 24, 14, f -> {
			setEnabled(cfg, detail, !on);
			touch();
		}, false);
		viewTop = pinPreview(mainX, top + 28, mainW);
		viewBottom = top + winH - 4;
		int maxScroll = Math.max(0, contentHeight - (viewBottom - viewTop));
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		clipping = true;
		g.scissor(mainX - 2, viewTop, right - 1, viewBottom);
		x = mainX;
		colW = mainW;
		y = viewTop + 2 - scroll;
		int start = y;
		String key = "docked/" + detail;
		if (!key.equals(pageKey)) {
			pageKey = key;
			pageAt = System.nanoTime();
		}
		float slideIn = animationsOn() ? Hud.spring(Math.min(1f, (System.nanoTime() - pageAt) / 2.8e8f)) : 1f;
		g.push();
		g.translate((1f - slideIn) * 10f, 0);
		try {
			inspector();
		} finally {
			g.pop();
		}
		contentHeight = y - start + 6;
		g.endScissor();
		clipping = false;
		bar(right - 5, scroll, maxScroll, contentHeight);
	}
}
