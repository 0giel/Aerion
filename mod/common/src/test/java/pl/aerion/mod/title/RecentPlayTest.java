package pl.aerion.mod.title;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecentPlayTest {
	private static RecentPlay.Entry entry(String name, long at) {
		return new RecentPlay.Entry(false, name, name, "", at, null, null, 0);
	}

	@Test
	void theNewestComeFirstAndOnlySoMany() {
		var all = List.of(entry("old", 1), entry("new", 3), entry("middle", 2));
		assertEquals(List.of("new", "middle"), RecentPlay.newest(all, 2).stream().map(RecentPlay.Entry::name).toList());
	}

	@Test
	void aServerIsNotedOnceAndTheListStaysShort() {
		List<JsonObject> before = new ArrayList<>();
		for (int i = 0; i < 12; i++) before = servers(RecentPlay.noted(before, "Server " + i, "s" + i + ".example", i));
		assertEquals(8, before.size());
		assertEquals("s11.example", before.get(0).get("ip").getAsString());
		List<JsonObject> again = servers(RecentPlay.noted(before, "Renamed", "S9.example", 99));
		assertEquals(8, again.size());
		assertEquals("Renamed", again.get(0).get("name").getAsString());
		assertEquals(1, again.stream().filter(o -> o.get("ip").getAsString().equalsIgnoreCase("s9.example")).count());
	}

	private static List<JsonObject> servers(JsonObject file) {
		List<JsonObject> out = new ArrayList<>();
		file.getAsJsonArray("servers").forEach(e -> out.add(e.getAsJsonObject()));
		return out;
	}
}
