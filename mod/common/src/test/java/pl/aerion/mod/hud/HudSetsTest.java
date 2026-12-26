package pl.aerion.mod.hud;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import pl.aerion.mod.Lang;

/** The ready HUD layouts ({@link HudSets}): what they name has to exist, and they have to stand on the screen. */
class HudSetsTest {
	/** The game's own elements can't lead a column or sit in one. */
	private static final Set<String> ELEMENTS = Set.of("bossbar", "scoreboard", "chatbox", "title", "actionbar");

	private static Modules.HudModule module(String id) {
		return Modules.HUD.stream().filter(m -> m.id().equals(id)).findFirst().orElse(null);
	}

	@Test
	void modulesAndTheirOptionsExist() {
		for (var set : HudSets.ALL) {
			Set<String> seen = new HashSet<>();
			for (var s : set.spots()) {
				String at = set.id() + "." + s.id();
				var m = module(s.id());
				assertNotNull(m, at + ": no such module");
				assertFalse(ELEMENTS.contains(s.id()), at + ": a game element");
				assertTrue(s.x() >= 0 && s.x() <= 1000 && s.y() >= 0 && s.y() <= 1000, at + ": outside the screen");
				if (s.under() != null) assertTrue(seen.contains(s.under()), at + ": its leader " + s.under() + " comes later or isn't in the set");
				assertTrue(seen.add(s.id()), at + ": twice");
				for (var o : s.options().entrySet()) {
					Option option = Option.find(m.options(), o.getKey());
					assertNotNull(option, at + ": no option " + o.getKey());
					if (option.isToggle()) assertTrue(List.of("0", "1").contains(o.getValue()), at + "." + o.getKey());
				}
			}
		}
	}

	@Test
	void helpersAreGameFeatures() {
		for (var set : HudSets.ALL) {
			for (String id : set.helpers()) assertTrue(Modules.FEATURES.stream().anyMatch(f -> f.id().equals(id) && f.defaults() != null), set.id() + ": no feature " + id);
		}
	}

	@Test
	void onlyTheSetsModulesAreOn() {
		for (var set : HudSets.ALL) {
			Set<String> on = new HashSet<>();
			for (var e : HudSets.modules(set).entrySet()) if (HudConfig.bool((JsonObject) e.getValue(), "enabled", false)) on.add(e.getKey());
			Set<String> want = new HashSet<>();
			for (var s : set.spots()) want.add(s.id());
			assertEquals(want, on, set.id());
		}
	}

	@Test
	void textsAreInEveryLanguage() throws Exception {
		JsonObject german;
		try (var in = Lang.class.getResourceAsStream("/assets/aerion/lang/de_de.json")) {
			german = JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
		}
		for (var set : HudSets.ALL) {
			for (String key : List.of("aerion.setup.set." + set.id(), "aerion.setup.set." + set.id() + "Hint")) {
				assertNotNull(Lang.english(key), key);
				assertTrue(german.has(key), "German: " + key);
			}
		}
	}
}
