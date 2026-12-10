package pl.aerion.mod.platform;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationTrigger;

/**
 * Something drawn as one of a screen's own parts, so it sits in order among the widgets. Added like
 * a widget (every game version has that), but it takes no clicks, focus or narration.
 */
public final class Painter implements Renderable, GuiEventListener, NarratableEntry {
	private final Consumer<Gfx> paint;

	private Painter(Consumer<Gfx> paint) {
		this.paint = paint;
	}

	public static Painter of(Consumer<Gfx> paint) {
		return new Painter(paint);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		paint.accept(new Gfx(g));
	}

	@Override
	public void setFocused(boolean focused) {}

	@Override
	public boolean isFocused() {
		return false;
	}

	@Override
	public NarratableEntry.NarrationPriority narrationPriority(NarrationTrigger trigger) {
		return NarratableEntry.NarrationPriority.NONE;
	}

	@Override
	public void updateNarration(NarrationElementOutput out) {}
}
