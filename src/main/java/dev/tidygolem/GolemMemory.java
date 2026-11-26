package dev.tidygolem;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/**
 * Added to the copper golem by a mixin (nothing is registered for it, so removing the mod is safe). Saved with the golem;
 * the golem mixin, the delivery hooks and the refresh command share it.
 */
public interface GolemMemory {
	/** Per item type, the container the golem knows it belongs in (delivered there before, or read from a bundle label). */
	Map<Item, GlobalPos> tidygolem$memory();

	/**
	 * Per item type with no home, the overflow chest (it took the item only because it was empty) the golem delivers it to,
	 * so it goes there directly instead of trying every chest. /tidygolem golem refresh forgets these, so the golem
	 * checks all the chests again.
	 */
	Map<Item, GlobalPos> tidygolem$overflow();

	/**
	 * Per item type, every chest that took the item without being its chest, also after the overflow entry was refreshed or
	 * replaced. Such a chest holds the item loose by then, so only a label listing the item can make it the item's home.
	 * Refresh keeps this; clear wipes it.
	 */
	Map<Item, Set<GlobalPos>> tidygolem$pastOverflow();

	/** Is this stack a shulker box (of any colour, filled or empty)? */
	static boolean isShulkerBox(ItemStack stack) {
		return isShulkerBoxItem(stack.getItem());
	}

	/** The same question for an item type. */
	static boolean isShulkerBoxItem(Item item) {
		return Block.byItem(item) instanceof ShulkerBoxBlock;
	}

	/** Is this stack a bundle or a shulker box, an item that holds other items and acts as a label in a container? */
	static boolean isBundleOrShulkerBox(ItemStack stack) {
		return stack.has(DataComponents.BUNDLE_CONTENTS) || isShulkerBox(stack);
	}

	/** The items listed by a stack that is a bundle; nothing for any other stack. */
	static Iterable<ItemStackTemplate> inBundle(ItemStack stack) {
		BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
		return bundle == null ? List.of() : bundle.items();
	}

	/**
	 * The items inside a stack that is a shulker box (an item shulker box, like one stored in a chest); nothing for any other
	 * stack. This reads one level only: a bundle inside a shulker box is just an item in it, its contents are not read.
	 * Also nothing when {@code container}, where the stack lies, is itself a placed shulker box: there is no strict label
	 * inside a shulker box, only bundles count there (vanilla does not nest shulker boxes, but commands or mods can).
	 */
	static Iterable<ItemStackTemplate> inShulkerBox(Container container, ItemStack stack) {
		if (container instanceof ShulkerBoxBlockEntity) return List.of();
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		if (contents == null || !isShulkerBox(stack)) return List.of();
		return contents.nonEmptyItems();
	}

	/**
	 * The container's explicit labels, from the bundles and shulker boxes lying directly in it. Filled shulker boxes are the
	 * strict label: if there is any, only their items are labels and bundles are ignored, matching what the delivery check
	 * accepts. Otherwise the bundles' items. The one exception, as in the delivery check: a carried shulker box skips the
	 * strict rule, so for shulker box items it is the bundles that label. Loose items never count here, because an overflow
	 * chest holds loose items by accident and must never be learned as a home.
	 */
	static Set<Item> labelsOf(Container container) {
		Set<Item> fromShulkerBoxes = new HashSet<>(), fromBundles = new HashSet<>();
		boolean strict = false;
		for (ItemStack stack : container) { // top-level stacks only, like the delivery check
			for (ItemStackTemplate inside : inShulkerBox(container, stack)) {
				strict = true;
				if (!isShulkerBoxItem(inside.item().value())) fromShulkerBoxes.add(inside.item().value());
			}
			for (ItemStackTemplate inside : inBundle(stack)) fromBundles.add(inside.item().value());
		}
		if (!strict) return fromBundles;
		for (Item listed : fromBundles) {
			if (isShulkerBoxItem(listed)) fromShulkerBoxes.add(listed);
		}
		return fromShulkerBoxes;
	}
}
