package dev.tidygolem.mixin;

import dev.tidygolem.GolemMemory;
import dev.tidygolem.TidyGolemConfig;
import net.minecraft.world.Container;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Copper golem destination check. Vanilla accepts a container for the carried item when the container is empty
 * or holds a stack of the same item type. Bundles and shulker boxes lying in the container add two rules (one level only):
 *  - a bundle is a soft label: an item type inside it counts as present too, otherwise vanilla decides;
 *  - a filled shulker box is a strict label: ONLY the item types inside the shulker boxes are accepted; loose items and
 *    bundles in that container are ignored. An empty shulker box has no effect. This never applies when the container is a
 *    placed shulker box (only bundles count there), or when the golem is carrying a shulker box (the other rules decide).
 * Placing is untouched: vanilla's put-down only fills empty slots and matching stacks, so the golem never inserts
 * into a bundle or a shulker box. Bundles are read from the vanilla bundle_contents component, which Bundle Upgrade also uses.
 * Vanilla mode switches all of this off.
 */
@Mixin(TransportItemsBetweenContainers.class)
public abstract class TransportItemsBetweenContainersMixin {
	@Inject(method = "hasItemMatchingHandItem", at = @At("HEAD"), cancellable = true)
	private static void tidygolem$checkBundles(PathfinderMob body, Container container, CallbackInfoReturnable<Boolean> cir) {
		if (TidyGolemConfig.vanilla()) return; // vanilla mode: the mod is soft-disabled
		Item wanted = body.getMainHandItem().getItem();
		// A carried shulker box skips the strict rule: otherwise a filled box in a chest would refuse further boxes like it.
		boolean carryingShulkerBox = GolemMemory.isShulkerBox(body.getMainHandItem());
		boolean sawShulkerItem = false, inABundle = false;
		for (ItemStack stack : container) { // top-level stacks only
			if (!carryingShulkerBox) {
				for (ItemStackTemplate inside : GolemMemory.inShulkerBox(container, stack)) {
					if (inside.item().value() == wanted) { cir.setReturnValue(true); return; } // item type only, like vanilla
					sawShulkerItem = true;
				}
			}
			for (ItemStackTemplate inside : GolemMemory.inBundle(stack)) inABundle |= inside.item().value() == wanted;
		}
		if (sawShulkerItem) cir.setReturnValue(false); // allow-list: loose items and bundles don't count
		else if (inABundle) cir.setReturnValue(true);
		// otherwise fall through to vanilla's own check
	}
}
