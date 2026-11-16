package dev.bundlerefs.test;

import dev.bundlerefs.BundleRefsConfig;
import java.lang.reflect.Method;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;

/**
 * Tests the copper golem destination check ("does this container already hold what I carry?") that Bundle References
 * extends. The check is a private vanilla method, so it is called by reflection with a real copper golem and a plain
 * container. Run with `./gradlew runGameTest`. The tests change the mod's config; it is reset after each one.
 */
public class BundleRefsGameTests {
	private static PathfinderMob golemCarrying(GameTestHelper helper, Item item) {
		PathfinderMob golem = helper.spawnWithNoFreeWill(EntityTypes.COPPER_GOLEM, new BlockPos(1, 1, 1));
		golem.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
		return golem;
	}

	private static ItemStack bundleOf(Item... items) {
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(java.util.Arrays.stream(items).map(ItemStackTemplate::new).toList()));
		return bundle;
	}

	private static boolean accepts(PathfinderMob golem, Container container) throws Exception {
		Method m = TransportItemsBetweenContainers.class.getDeclaredMethod("hasItemMatchingHandItem", PathfinderMob.class, Container.class);
		m.setAccessible(true);
		return (boolean) m.invoke(null, golem, container);
	}

	private static Container chestWith(ItemStack... stacks) {
		SimpleContainer c = new SimpleContainer(27);
		for (ItemStack s : stacks) c.addItem(s);
		return c;
	}

	@GameTest(maxTicks = 20)
	public void bundleContentsCountAsPresent(GameTestHelper helper) throws Exception {
		try {
			BundleRefsConfig.set(false, false, false);
			Container chest = chestWith(bundleOf(Items.OAK_LOG), new ItemStack(Items.DIRT));
			helper.assertTrue(accepts(golemCarrying(helper, Items.OAK_LOG), chest), "an item listed in the bundle is accepted");
			helper.assertFalse(accepts(golemCarrying(helper, Items.STONE), chest), "an item in neither the bundle nor the chest is refused");
			helper.assertTrue(accepts(golemCarrying(helper, Items.DIRT), chest), "a loose matching item is still accepted (add mode)");
			helper.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void bundleOnlyModeIgnoresLooseItems(GameTestHelper helper) throws Exception {
		try {
			BundleRefsConfig.set(false, true, false);
			Container withBundle = chestWith(bundleOf(Items.OAK_LOG), new ItemStack(Items.DIRT));
			helper.assertTrue(accepts(golemCarrying(helper, Items.OAK_LOG), withBundle), "bundle item accepted");
			helper.assertFalse(accepts(golemCarrying(helper, Items.DIRT), withBundle), "loose item ignored while a bundle is present");
			Container noBundle = chestWith(new ItemStack(Items.DIRT));
			helper.assertTrue(accepts(golemCarrying(helper, Items.DIRT), noBundle), "no bundle: normal vanilla behaviour");
			helper.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void emptyBundleIsIgnored(GameTestHelper helper) throws Exception {
		try {
			BundleRefsConfig.set(false, true, false);
			Container chest = chestWith(bundleOf(), new ItemStack(Items.DIRT));
			helper.assertTrue(accepts(golemCarrying(helper, Items.DIRT), chest), "an empty bundle does not switch on bundle only mode");
			helper.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void vanillaModeDisablesEverything(GameTestHelper helper) throws Exception {
		try {
			BundleRefsConfig.set(true, true, true);
			Container chest = chestWith(bundleOf(Items.OAK_LOG), new ItemStack(Items.DIRT));
			helper.assertFalse(accepts(golemCarrying(helper, Items.OAK_LOG), chest), "bundle contents no longer count in vanilla mode");
			helper.assertTrue(accepts(golemCarrying(helper, Items.DIRT), chest), "loose items count as in vanilla, even with bundle only mode saved");
			helper.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void bundlesInShulkersOnlyCountWhenEnabled(GameTestHelper helper) throws Exception {
		try {
			ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
			shulker.set(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(bundleOf(Items.OAK_LOG))));
			Container chest = chestWith(shulker);
			BundleRefsConfig.set(false, false, false);
			helper.assertFalse(accepts(golemCarrying(helper, Items.OAK_LOG), chest), "ignored by default");
			BundleRefsConfig.set(false, false, true);
			helper.assertTrue(accepts(golemCarrying(helper, Items.OAK_LOG), chest), "counted when the option is on");
			helper.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}
}
