package pl.aerion.mod.hud;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import pl.aerion.mod.Lang;
import pl.aerion.mod.hud.MenuBase.Section;

/** The islands layout's menu ({@link Place}): every section can be reached, from one place only. */
class PlaceTest {
	@Test
	void everySectionIsInOnePlace() {
		Set<Section> seen = new HashSet<>();
		for (Place p : Place.ALL) for (Section s : p.sections()) assertTrue(seen.add(s), "in two places: " + s);
		for (Section s : Section.values()) if (s != Section.START) assertTrue(seen.contains(s), "in no place: " + s);
	}

	@Test
	void aSectionFindsItsPlace() {
		for (Place p : Place.ALL) for (Section s : p.sections()) assertSame(p, Place.with(s));
		assertSame(Place.ALL.get(0), Place.with(Section.START));
	}

	@Test
	void everyPlaceHasAName() {
		for (Place p : Place.ALL) assertNotNull(Lang.get(p.label()), p.label());
	}
}
