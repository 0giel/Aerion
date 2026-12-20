package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.multiplayer.PlayerInfo;
import java.util.Comparator;

import static pl.aerion.mod.hud.Hud.*;

/** Players on the server, sorted by name, with their ping and game mode if wanted. */
final class PlayerList extends Lines {
	@Override
	List<String> lines(Ctx c) {
		List<String> out = new ArrayList<>();
		var connection = c.mc().getConnection();
		if (connection == null) {
			if (c.preview()) {
				out.add("Alex  32 ms");
				out.add("Steve  45 ms");
			}
			return out;
		}
		int max = Math.max(1, Math.min(50, c.num("max", 10)));
		boolean ping = c.flag("ping", true), mode = c.flag("dimension", false);
		List<PlayerInfo> players = new ArrayList<>(connection.getOnlinePlayers());
		players.sort(Comparator.comparing(pi -> pi.getProfile().name().toLowerCase(Locale.ROOT)));
		for (PlayerInfo pi : players) {
			if (out.size() >= max) break;
			String line = pl.aerion.mod.features.Streamer.name(pi.getProfile().name());
			if (ping) line += "  " + pi.getLatency() + " ms";
			if (mode && pi.getGameMode() != null) line += "  " + pi.getGameMode().getShortDisplayName().getString();
			out.add(line);
		}
		return out;
	}
}
