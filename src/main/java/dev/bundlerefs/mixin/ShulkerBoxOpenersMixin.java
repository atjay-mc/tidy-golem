package dev.bundlerefs.mixin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fixes a golem leaving a shulker box open. The golem closes what it opened only if the container lists it in
 * getEntitiesWithContainerOpen(); chests and barrels do, but ShulkerBoxBlockEntity keeps just a counter and inherits the
 * default (an empty list), so the golem never called stopOpen and the lid stayed up. The shulker box now remembers who
 * opened it and reports them.
 */
@Mixin(ShulkerBoxBlockEntity.class)
public abstract class ShulkerBoxOpenersMixin {
	@Unique private final List<ContainerUser> bundlerefs$openers = new ArrayList<>(1);

	@Inject(method = "startOpen", at = @At("TAIL"))
	private void bundlerefs$rememberOpener(ContainerUser user, CallbackInfo ci) {
		if (!bundlerefs$openers.contains(user)) bundlerefs$openers.add(user);
	}

	@Inject(method = "stopOpen", at = @At("HEAD"))
	private void bundlerefs$forgetOpener(ContainerUser user, CallbackInfo ci) {
		bundlerefs$openers.remove(user);
	}

	/** Same method as Container's default, now answering with the entities that really opened this box. */
	public List<ContainerUser> getEntitiesWithContainerOpen() {
		bundlerefs$openers.removeIf(u -> u.getLivingEntity().isRemoved()); // a golem that died or left must not hold the lid
		return List.copyOf(bundlerefs$openers);
	}
}
