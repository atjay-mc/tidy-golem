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
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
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
 */
@Mixin(TransportItemsBetweenContainers.class)
public abstract class TransportItemsBetweenContainersMixin {
	/** Result of scanning a container's bundles. */
	private static final class Scan { boolean sawBundle, match; }

	@Inject(method = "hasItemMatchingHandItem", at = @At("HEAD"), cancellable = true)
	private static void bundlerefs$checkBundles(PathfinderMob body, Container container, CallbackInfoReturnable<Boolean> cir) {
		if (BundleRefsConfig.vanilla()) return; // vanilla mode: the mod is soft-disabled
		Item wanted = body.getMainHandItem().getItem();
		Scan scan = new Scan();
		for (ItemStack stack : container) { // top-level stacks only
			scanStack(stack, wanted, scan, false);
			if (scan.match) { cir.setReturnValue(true); return; }
		}
		if (BundleRefsConfig.strict() && scan.sawBundle) cir.setReturnValue(false); // allow-list: loose items don't count
		// otherwise fall through to vanilla's own check
	}

	private static void scanStack(ItemStack stack, Item wanted, Scan scan, boolean insideShulker) {
		BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
		if (bundle != null) {
			if (!bundle.isEmpty()) scan.sawBundle = true;
			for (ItemStackTemplate inside : bundle.items()) {
				if (inside.item().value() == wanted) scan.match = true; // item type only, like vanilla
			}
			return;
		}
		// Optional: bundles one level down, inside a shulker box in the container.
		if (!insideShulker && BundleRefsConfig.bundlesInShulkers() && Block.byItem(stack.getItem()) instanceof ShulkerBoxBlock) {
			ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
			if (contents == null) return;
			for (ItemStackTemplate inner : contents.nonEmptyItems()) {
				scanStack(inner.create(), wanted, scan, true);
				if (scan.match) return;
			}
		}
	}
}
