package pl.aerion.mod.platform;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import pl.aerion.mod.features.Tooltips;

/** A filled map's picture in its tooltip ({@link Tooltips}). */
public record MapTooltip(Tooltips.MapImage map) implements ClientTooltipComponent {
	@Override
	public int getHeight(Font font) {
		return Tooltips.MAP_SIZE + 4;
	}

	@Override
	public int getWidth(Font font) {
		return Tooltips.MAP_SIZE + 2;
	}

	@Override
	public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
		Tooltips.drawMap(new Gfx(g), map, x + 1, y + 2);
	}
}
