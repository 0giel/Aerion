package pl.aerion.mod.platform;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import pl.aerion.mod.MenuPanorama;

/** The game's resources with the player's panorama over the menu's own (see MenuPanorama). */
public record PanoramaResources(ResourceManager game, Path from) implements ResourceManager {
	@Override
	public Optional<Resource> getResource(Identifier id) {
		Resource own = MenuPanorama.side(from, id);
		return own != null ? Optional.of(own) : game.getResource(id);
	}

	@Override
	public Set<String> getNamespaces() {
		return game.getNamespaces();
	}

	@Override
	public List<Resource> getResourceStack(Identifier id) {
		return game.getResourceStack(id);
	}

	@Override
	public Map<Identifier, Resource> listResources(String path, java.util.function.Predicate<Identifier> filter) {
		return game.listResources(path, filter);
	}

	@Override
	public Map<Identifier, List<Resource>> listResourceStacks(String path, java.util.function.Predicate<Identifier> filter) {
		return game.listResourceStacks(path, filter);
	}

	@Override
	public Stream<PackResources> listPacks() {
		return game.listPacks();
	}
}
