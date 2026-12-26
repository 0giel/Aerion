package pl.aerion.mod.mixin;

import com.mojang.realmsclient.gui.screens.RealmsNotificationsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which icons the game puts on the Realms button: the layouts leave room for as many as there are. */
@Mixin(RealmsNotificationsScreen.class)
public interface RealmsNotificationsAccessor {
	@Accessor("hasUnseenNotifications")
	static boolean aerion$unseen() {
		throw new AssertionError();
	}

	@Accessor("hasUnreadNews")
	static boolean aerion$news() {
		throw new AssertionError();
	}

	@Accessor("trialAvailable")
	static boolean aerion$trial() {
		throw new AssertionError();
	}

	@Accessor("numberOfPendingInvites")
	int aerion$invites();
}
