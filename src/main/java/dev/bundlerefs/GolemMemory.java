package dev.bundlerefs;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;

/**
 * Added to the copper golem by a mixin (nothing is registered for it, so removing the mod is safe). Saved with the golem;
 * the golem mixin, the delivery hooks and the refresh command share it.
 */
public interface GolemMemory {
	/** Per item type, the container the golem knows it belongs in (delivered there before, or read from a bundle label). */
	Map<Item, GlobalPos> bundlerefs$memory();

	/**
	 * Per item type with no home, the overflow chest (it took the item only because it was empty) the golem delivers it to,
	 * so it goes there directly instead of trying every chest. /bundlerefs golem refresh forgets these, so the golem
	 * checks all the chests again.
	 */
	Map<Item, GlobalPos> bundlerefs$overflow();

	/**
	 * The item types that bundles lying directly in the container list: its explicit labels. Loose items do not count here,
	 * because an overflow chest holds loose items by accident and must never be learned as a home.
	 */
	static Set<Item> labelsOf(Container container) {
		Set<Item> labels = new HashSet<>();
		for (ItemStack stack : container) { // top-level stacks only, like the delivery check
			BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
			if (bundle == null) continue;
			for (ItemStackTemplate inside : bundle.items()) labels.add(inside.item().value());
		}
		return labels;
	}
}
