package dev.tidygolem.test;

import dev.tidygolem.TidyGolemConfig;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Tests the copper golem destination check ("does this container already hold what I carry?") that Tidy Golem
 * extends. The check is a private vanilla method, so it is called by reflection with a real copper golem and a plain
 * container. Run with `./gradlew runGameTest`. The tests change the mod's config; it is reset after each one.
 */
public class TidyGolemGameTests {
	static PathfinderMob golemCarrying(GameTestHelper helper, Item item) {
		PathfinderMob golem = helper.spawnWithNoFreeWill(EntityTypes.COPPER_GOLEM, new BlockPos(1, 1, 1));
		golem.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
		return golem;
	}

	static ItemStack bundleOf(Item... items) {
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(java.util.Arrays.stream(items).map(ItemStackTemplate::new).toList()));
		return bundle;
	}

	static ItemStack shulkerBoxOf(ItemStack... stacks) {
		ItemStack box = new ItemStack(Items.SHULKER_BOX);
		box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(stacks)));
		return box;
	}

	/** A transport behaviour of its own, to call vanilla's private steps; its destinations are plain chests. */
	static TransportItemsBetweenContainers behaviour() {
		return new TransportItemsBetweenContainers(1.0F, state -> false, state -> state.is(Blocks.CHEST), 32, 8, Map.of(), mob -> {}, target -> false);
	}

	/** Vanilla's target search, with the mod's hooks. */
	static Optional<?> search(GameTestHelper helper, PathfinderMob golem) throws Exception {
		Method m = TransportItemsBetweenContainers.class.getDeclaredMethod("getTransportTarget", ServerLevel.class, PathfinderMob.class);
		m.setAccessible(true);
		return (Optional<?>) m.invoke(behaviour(), helper.getLevel(), golem);
	}

	static boolean accepts(PathfinderMob golem, Container container) throws Exception {
		Method m = TransportItemsBetweenContainers.class.getDeclaredMethod("hasItemMatchingHandItem", PathfinderMob.class, Container.class);
		m.setAccessible(true);
		return (boolean) m.invoke(null, golem, container);
	}

	static Container chestWith(ItemStack... stacks) {
		SimpleContainer c = new SimpleContainer(27);
		for (ItemStack s : stacks) c.addItem(s);
		return c;
	}

	@GameTest(maxTicks = 20)
	public void bundleContentsCountAsPresent(GameTestHelper helper) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, false);
			Container chest = chestWith(bundleOf(Items.OAK_LOG), new ItemStack(Items.DIRT));
			helper.assertTrue(accepts(golemCarrying(helper, Items.OAK_LOG), chest), "an item listed in the bundle is accepted");
			helper.assertFalse(accepts(golemCarrying(helper, Items.STONE), chest), "an item in neither the bundle nor the chest is refused");
			helper.assertTrue(accepts(golemCarrying(helper, Items.DIRT), chest), "a loose matching item is still accepted");
			helper.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void shulkerBoxAcceptsOnlyWhatItHolds(GameTestHelper helper) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, false);
			Container chest = chestWith(shulkerBoxOf(new ItemStack(Items.OAK_LOG)), bundleOf(Items.STONE), new ItemStack(Items.DIRT));
			helper.assertTrue(accepts(golemCarrying(helper, Items.OAK_LOG), chest), "an item in the shulker box is accepted");
			helper.assertFalse(accepts(golemCarrying(helper, Items.DIRT), chest), "a loose item is ignored next to a filled shulker box");
			helper.assertFalse(accepts(golemCarrying(helper, Items.STONE), chest), "a bundle is ignored next to a filled shulker box");
			Container two = chestWith(shulkerBoxOf(new ItemStack(Items.OAK_LOG)), shulkerBoxOf(new ItemStack(Items.SAND)));
			helper.assertTrue(accepts(golemCarrying(helper, Items.SAND), two), "several shulker boxes are combined");
			helper.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void carriedShulkerBoxSkipsTheStrictRule(GameTestHelper helper) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, false);
			Container boxes = chestWith(shulkerBoxOf(new ItemStack(Items.COBBLESTONE)));
			helper.assertTrue(accepts(golemCarrying(helper, Items.SHULKER_BOX), boxes), "a second box of the same kind can join a filled one");
			helper.assertFalse(accepts(golemCarrying(helper, Items.DIRT), boxes), "other items are still refused");
			Container other = chestWith(new ItemStack(Items.DIRT));
			helper.assertFalse(accepts(golemCarrying(helper, Items.SHULKER_BOX), other), "the normal rules still apply to a carried box");
			helper.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void separateSettingKeepsBundlesAndShulkerBoxesApart(GameTestHelper helper) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, true);
			PathfinderMob boxGolem = golemCarrying(helper, Items.SHULKER_BOX);
			helper.assertTrue(mayDeliver(boxGolem, chestWith()), "an empty chest takes a box");
			helper.assertFalse(mayDeliver(boxGolem, chestWith(shulkerBoxOf())), "not a chest that already has a box");
			helper.assertFalse(mayDeliver(boxGolem, chestWith(new ItemStack(Items.DIRT))), "nor one with another item");
			PathfinderMob bundleGolem = golemCarrying(helper, Items.BUNDLE);
			helper.assertTrue(mayDeliver(bundleGolem, chestWith()), "bundles go into an empty chest too");
			helper.assertFalse(mayDeliver(bundleGolem, chestWith(bundleOf())), "and not into one with a bundle");
			helper.assertTrue(mayDeliver(golemCarrying(helper, Items.DIRT), chestWith(new ItemStack(Items.DIRT))), "other items are unaffected");
			TidyGolemConfig.set(false, false, false, true, false);
			helper.assertTrue(mayDeliver(boxGolem, chestWith(shulkerBoxOf())), "with the setting off, a box may join one like it, as in vanilla");
			helper.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void separateSearchPicksAnEmptyContainerOnly(GameTestHelper helper) throws Exception {
		try {
			TidyGolemConfig.set(false, false, true, true, true);
			BlockPos filled = new BlockPos(2, 1, 1), box = new BlockPos(1, 1, 2), empty = new BlockPos(4, 1, 1);
			helper.setBlock(filled, Blocks.CHEST);
			helper.getBlockEntity(filled, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIRT));
			helper.setBlock(box, Blocks.SHULKER_BOX); // empty and closer than the empty chest, but no place for a shulker box
			helper.setBlock(empty, Blocks.CHEST);
			Object found = search(helper, golemCarrying(helper, Items.SHULKER_BOX)).orElse(null);
			helper.assertTrue(found instanceof TransportItemsBetweenContainers.TransportItemTarget target && target.pos().equals(helper.absolutePos(empty)),
				"the empty chest is chosen over the closer filled chest and placed shulker box, got " + found);
			helper.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void placedShulkerBoxIsNoTargetForACarriedShulkerBox(GameTestHelper helper) throws Exception {
		try {
			TidyGolemConfig.set(false, false, true, true, false);
			Method wanted = TransportItemsBetweenContainers.class.getDeclaredMethod("isWantedBlock", PathfinderMob.class, BlockState.class);
			wanted.setAccessible(true);
			BlockState placed = Blocks.SHULKER_BOX.defaultBlockState();
			helper.assertTrue((boolean) wanted.invoke(behaviour(), golemCarrying(helper, Items.DIRT), placed), "other items may go into a placed shulker box");
			helper.assertFalse((boolean) wanted.invoke(behaviour(), golemCarrying(helper, Items.SHULKER_BOX), placed), "a shulker box may not");
			helper.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	private static boolean mayDeliver(PathfinderMob golem, Container container) throws Exception {
		Method m = TransportItemsBetweenContainers.class.getDeclaredMethod("matchesLeavingItemsRequirement", PathfinderMob.class, Container.class);
		m.setAccessible(true);
		return (boolean) m.invoke(null, golem, container);
	}

	@GameTest(maxTicks = 20)
	public void emptyShulkerBoxHasNoEffect(GameTestHelper helper) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, false);
			Container chest = chestWith(shulkerBoxOf(), bundleOf(Items.STONE), new ItemStack(Items.DIRT));
			helper.assertTrue(accepts(golemCarrying(helper, Items.DIRT), chest), "loose items still count");
			helper.assertTrue(accepts(golemCarrying(helper, Items.STONE), chest), "bundles still count");
			helper.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void emptyBundleIsIgnored(GameTestHelper helper) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, false);
			Container chest = chestWith(bundleOf(), new ItemStack(Items.DIRT));
			helper.assertTrue(accepts(golemCarrying(helper, Items.DIRT), chest), "an empty bundle changes nothing");
			helper.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void vanillaModeDisablesEverything(GameTestHelper helper) throws Exception {
		try {
			TidyGolemConfig.set(true, true, true, true, true);
			Container chest = chestWith(bundleOf(Items.OAK_LOG), new ItemStack(Items.DIRT));
			helper.assertFalse(accepts(golemCarrying(helper, Items.OAK_LOG), chest), "bundle contents no longer count in vanilla mode");
			Container withShulkerBox = chestWith(shulkerBoxOf(new ItemStack(Items.OAK_LOG)), new ItemStack(Items.DIRT));
			helper.assertTrue(accepts(golemCarrying(helper, Items.DIRT), withShulkerBox), "loose items count as in vanilla, even next to a filled shulker box");
			helper.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}
}
