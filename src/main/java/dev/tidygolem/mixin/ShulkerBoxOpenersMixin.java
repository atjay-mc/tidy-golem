package dev.tidygolem.mixin;

import dev.tidygolem.TidyGolemConfig;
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
 * opened it and reports them. Vanilla mode reports nobody, as vanilla does.
 */
@Mixin(ShulkerBoxBlockEntity.class)
public abstract class ShulkerBoxOpenersMixin {
	@Unique private final List<ContainerUser> tidygolem$openers = new ArrayList<>(1);

	@Inject(method = "startOpen", at = @At("TAIL"))
	private void tidygolem$rememberOpener(ContainerUser user, CallbackInfo ci) {
		if (!tidygolem$openers.contains(user)) tidygolem$openers.add(user);
	}

	@Inject(method = "stopOpen", at = @At("HEAD"))
	private void tidygolem$forgetOpener(ContainerUser user, CallbackInfo ci) {
		tidygolem$openers.remove(user);
	}

	/** Same method as Container's default, now answering with the entities that really opened this box. */
	public List<ContainerUser> getEntitiesWithContainerOpen() {
		tidygolem$openers.removeIf(u -> u.getLivingEntity().isRemoved()); // a golem that died or left must not hold the lid
		// the list is kept up in vanilla mode too (it changes nothing by itself), so switching back finds it correct
		return TidyGolemConfig.vanilla() ? List.of() : List.copyOf(tidygolem$openers);
	}
}
