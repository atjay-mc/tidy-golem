package dev.bundlerefs.mixin;

import dev.bundlerefs.BundleRefsConfig;
import dev.bundlerefs.BundleRefsZones;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * /bundlerefs golem pause: a golem standing inside a pause zone does not start the transport behaviour and stops it if it is
 * running (the same way vanilla stops it when the golem is leashed), so it stands idle until the zone is removed or it
 * leaves. Whatever it carries stays in its hand. Vanilla mode ignores the zones, like every other hook.
 */
@Mixin(TransportItemsBetweenContainers.class)
public abstract class TransportItemsPauseMixin {
	private static boolean bundlerefs$paused(PathfinderMob body) {
		return !BundleRefsConfig.vanilla() && BundleRefsZones.isPaused(body);
	}

	@Inject(method = "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/PathfinderMob;)Z", at = @At("HEAD"), cancellable = true)
	private void bundlerefs$noStartWhenPaused(ServerLevel level, PathfinderMob body, CallbackInfoReturnable<Boolean> cir) {
		if (bundlerefs$paused(body)) cir.setReturnValue(false);
	}

	@Inject(method = "canStillUse(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/PathfinderMob;J)Z", at = @At("HEAD"), cancellable = true)
	private void bundlerefs$stopWhenPaused(ServerLevel level, PathfinderMob body, long timestamp, CallbackInfoReturnable<Boolean> cir) {
		if (bundlerefs$paused(body)) cir.setReturnValue(false);
	}
}
