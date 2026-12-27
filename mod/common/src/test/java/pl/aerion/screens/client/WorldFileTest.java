package pl.aerion.screens.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WorldFileTest {
	private static JsonObject json(String text) {
		return JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
	}

	@Test
	void thingsMoveFromNamesToFolders() {
		JsonObject data = json("{'server:a.b': [1], 'world:New World': [2, 3], 'share:world:New World': {'everyone': false}, 'world:Deleted': [4]}");
		assertTrue(WorldFile.toFolders(data, Map.of("New World", List.of("New World", "New World (1)"), "Other", List.of("Other"))));
		assertEquals(json("{'server:a.b': [1], 'save:New World': [2, 3], 'save:New World (1)': [2, 3],"
				+ "'share:save:New World': {'everyone': false}, 'share:save:New World (1)': {'everyone': false}, 'gone:Deleted': [4]}"), data);
		assertFalse(WorldFile.toFolders(data, Map.of("Deleted", List.of("Deleted"))), "a new world doesn't get a gone one's things");
	}

	@Test
	void whatAWorldAlreadyHasStays() {
		JsonObject data = json("{'world:A': [1], 'save:A': [2]}");
		assertTrue(WorldFile.toFolders(data, Map.of("A", List.of("A"))));
		assertEquals(json("{'save:A': [2]}"), data);
	}
}
