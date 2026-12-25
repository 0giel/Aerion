package pl.aerion.mod.hud;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.aerion.mod.Lang;

/** The module list ({@link Modules}) and hud.json defaults, checked without starting the game. */
class ModulesTest {
	private static List<Modules.Feature> allFeatures() {
		var all = new java.util.ArrayList<>(Modules.FEATURES);
		all.addAll(Modules.SETTINGS);
		return all;
	}

	@Test
	void idsAreUnique() {
		Set<String> seen = new HashSet<>();
		for (var m : Modules.HUD) assertTrue(seen.add(m.id()), "HUD module twice: " + m.id());
		Set<String> features = new HashSet<>();
		for (var f : allFeatures()) assertTrue(features.add(f.id()), "feature twice: " + f.id());
	}

	@Test
	void everyGroupIsInTheMenuOrder() {
		List<String> hud = List.of(Modules.HUD_GROUP_ORDER), game = List.of(Modules.GAME_GROUP_ORDER);
		for (var m : Modules.HUD) assertTrue(hud.contains(m.group()), m.id() + ": HUD group " + m.group() + " not in HUD_GROUP_ORDER");
		for (var f : Modules.FEATURES) assertTrue(game.contains(f.group()), f.id() + ": group " + f.group() + " not in GAME_GROUP_ORDER");
	}

	@Test
	void positionsAreInsideTheScreen() {
		for (var m : Modules.HUD) {
			assertTrue(m.x() >= 0 && m.x() <= 1000 && m.y() >= 0 && m.y() <= 1000, m.id() + ": position outside 0..1000");
		}
	}

	@Test
	void optionKeysAreUniquePerEntry() {
		for (var e : Modules.options().entrySet()) {
			Set<String> keys = new HashSet<>();
			for (var o : e.getValue()) assertTrue(keys.add(o.key), e.getKey() + ": option twice: " + o.key);
		}
	}

	/** An option that needs another one follows it, and asks for something that one can be set to. */
	@Test
	void dependentOptionsFollowTheirMaster() {
		for (var e : Modules.options().entrySet()) {
			for (var o : e.getValue()) {
				for (var need : o.needs) {
					String at = e.getKey() + "." + o.key + " needs " + need.key();
					Option master = Option.find(e.getValue(), need.key());
					assertNotNull(master, at + ", which isn't there");
					assertTrue(e.getValue().indexOf(master) < e.getValue().indexOf(o), at + ", which comes later");
					List<String> can = master.isToggle() ? List.of("0", "1") : List.of(master.choices);
					assertTrue(can.containsAll(need.values()), at + " = " + need.values());
				}
			}
		}
	}

	@Test
	void aDetailIsSetInOnlyUnderTheOptionThatBringsItUp() {
		var armor = Modules.options().get("armor");
		Option split = Option.find(armor, "split");
		assertTrue(split.isDetail(armor, o -> "1"));
		assertFalse(split.isDetail(armor, o -> o.key.equals("offhand") ? "0" : "1"), "the option above is off");
		var fps = Modules.options().get("fps");
		Option good = Option.find(fps, "good");
		assertTrue(good.isDetail(fps, o -> o.key.equals("colored") ? "1" : o.def));
		assertFalse(good.isDetail(fps, o -> o.key.equals("show") ? "warn" : o.key.equals("colored") ? "0" : o.def));
	}

	@Test
	void theDefaultIsOneOfTheChoices() {
		for (var e : Modules.options().entrySet())
			for (var o : e.getValue())
				if (o.choices != null && o.choices.length > 0 && !o.isToggle())
					assertTrue(List.of(o.choices).contains(o.def), e.getKey() + "." + o.key + ": " + o.def);
	}

	@Test
	void partsHaveNamesAndStayTogether() {
		for (var e : Modules.options().entrySet()) {
			Set<String> seen = new HashSet<>();
			String part = null;
			for (var o : e.getValue()) {
				if (java.util.Objects.equals(o.part, part)) continue;
				part = o.part;
				assertNotNull(part, e.getKey() + "." + o.key + ": no part after a part");
				assertTrue(seen.add(part), e.getKey() + ": part " + part + " in two places");
				assertNotNull(Lang.english("aerion.part." + part), "no name for part " + part);
			}
		}
	}

	@Test
	void anOptionIsLeftOutWithItsMaster() {
		List<Option> all = Modules.options().get("crosshair");
		Option color = Option.find(all, "targetColor");
		java.util.function.Function<Option, String> off = o -> o.def, on = o -> o.key.equals("target") ? "1" : o.def;
		assertFalse(color.relevant(all, off));
		assertTrue(color.relevant(all, on));
		assertEquals("target", color.reachable(all, off).key, "search leads to the switch that shows it");
	}

	@Test
	void defaultsHoldEveryModuleAndFeature() {
		JsonObject root = HudConfig.defaults().root;
		JsonObject modules = root.getAsJsonObject("modules");
		for (var m : Modules.HUD) {
			JsonObject o = modules.getAsJsonObject(m.id());
			assertNotNull(o, m.id());
			assertEquals(m.on(), o.get("enabled").getAsBoolean(), m.id());
			assertEquals(100, o.get("scale").getAsInt(), m.id());
		}
		JsonObject features = root.getAsJsonObject("features");
		for (var f : allFeatures()) {
			if (f.defaults() != null) assertTrue(features.get(f.id()).isJsonObject(), f.id() + ": defaults are not a JSON object");
		}
	}

	@Test
	void readFillsMissingPartsAndKeepsUnknownOnes(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("hud.json");
		Files.writeString(file, "{\"enabled\":false,\"modules\":{\"fps\":{\"enabled\":false,\"x\":5,\"y\":6,\"scale\":120,\"future\":7}},\"newThing\":1}");
		HudConfig c = HudConfig.read(file);
		assertFalse(c.root.get("enabled").getAsBoolean());
		assertTrue(c.root.get("style").isJsonObject(), "missing style comes from the defaults");
		assertTrue(c.root.get("features").isJsonObject(), "missing features come from the defaults");
		JsonObject modules = c.root.getAsJsonObject("modules");
		assertEquals(Modules.HUD.size(), modules.size(), "missing modules come from the defaults");
		assertEquals(7, modules.getAsJsonObject("fps").get("future").getAsInt());
		c.write(file);
		JsonObject again = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		assertEquals(1, again.get("newThing").getAsInt(), "options this version doesn't know survive a save");
	}

	@Test
	void everyEntryHasAName() {
		for (var m : Modules.HUD) {
			assertNotNull(Lang.english("aerion.module." + m.id()), "no name for HUD module " + m.id());
			assertNotNull(Lang.english("aerion.desc." + m.id()), "no description for HUD module " + m.id());
		}
		for (var f : Modules.FEATURES) assertNotNull(Lang.english("aerion.feature." + f.id()), "no name for feature " + f.id());
		for (String[] order : new String[][] {Modules.HUD_GROUP_ORDER, Modules.GAME_GROUP_ORDER}) {
			for (String g : order) assertNotNull(Lang.english("aerion.live.group." + g), "no name for group " + g);
		}
	}
}
