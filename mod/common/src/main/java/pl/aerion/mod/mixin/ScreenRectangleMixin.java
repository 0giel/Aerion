package pl.aerion.mod.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The game decides what is drawn over what by where things overlap, and rounds their place down
 * but their size on its own: something from 5.7 to 6.7 counts as 5 to 6. With menus and HUD
 * modules drawn at a size of their own such halves are common, and a slider's track came out on
 * top of its knob. Here the far edges are rounded up, so nothing is taken for smaller than it is.
 */
@Mixin(ScreenRectangle.class)
abstract class ScreenRectangleMixin {
	@ModifyReturnValue(method = "transformMaxBounds", at = @At("RETURN"))
	private ScreenRectangle aerion$whole(ScreenRectangle made, Matrix3x2fc pose) {
		ScreenRectangle self = (ScreenRectangle) (Object) this;
		Vector2f p = new Vector2f();
		float right = Float.NEGATIVE_INFINITY, bottom = Float.NEGATIVE_INFINITY;
		for (int i = 0; i < 4; i++) {
			pose.transformPosition((i & 1) == 0 ? self.left() : self.right(), (i & 2) == 0 ? self.top() : self.bottom(), p);
			right = Math.max(right, p.x);
			bottom = Math.max(bottom, p.y);
		}
		// A hair over a whole number is only the arithmetic, not a part of the next pixel.
		int r = Mth.ceil(right - 0.001f), b = Mth.ceil(bottom - 0.001f);
		if (r <= made.right() && b <= made.bottom()) return made;
		return new ScreenRectangle(made.left(), made.top(), Math.max(made.right(), r) - made.left(), Math.max(made.bottom(), b) - made.top());
	}
}
