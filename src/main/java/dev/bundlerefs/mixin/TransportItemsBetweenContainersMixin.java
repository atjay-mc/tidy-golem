package dev.bundlerefs.mixin;

import dev.bundlerefs.BundleRefsConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Copper golem destination check. Vanilla accepts a container for the carried item when the container is empty
 * or holds a stack of the same item type. Here, an item type inside a bundle in the container counts as present too.
 *  - "add" mode (default): a bundle match makes the container valid, otherwise vanilla decides.
 *  - "strict" mode: if the container holds a non-empty bundle, ONLY the bundle's item types are accepted.
 * Placing is untouched: vanilla's put-down only fills empty slots and matching stacks, so the golem never inserts
 * into a bundle. Bundles are read from the vanilla bundle_contents component, which Bundle Upgrade also uses.
 * Vanilla mode switches all of this off.
 */
@Mixin(TransportItemsBetweenContainers.class)
public abstract class TransportItemsBetweenContainersMixin {
	@Inject(method = "hasItemMatchingHandItem", at = @At("HEAD"), cancellable = true)
	private static void bundlerefs$checkBundles(PathfinderMob body, Container container, CallbackInfoReturnable<Boolean> cir) {
		if (BundleRefsConfig.vanilla()) return; // vanilla mode: the mod is soft-disabled
		Item wanted = body.getMainHandItem().getItem();
		boolean sawBundle = false;
		for (ItemStack stack : container) { // top-level stacks only
			BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
			if (bundle == null) continue;
			if (!bundle.isEmpty()) sawBundle = true;
			for (ItemStackTemplate inside : bundle.items()) {
				if (inside.item().value() == wanted) { cir.setReturnValue(true); return; } // item type only, like vanilla
			}
		}
		if (BundleRefsConfig.strict() && sawBundle) cir.setReturnValue(false); // allow-list: loose items don't count
		// otherwise fall through to vanilla's own check
	}
}
