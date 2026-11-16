package dev.bundlerefs.test;

import static dev.bundlerefs.test.BundleRefsGameTests.accepts;
import static dev.bundlerefs.test.BundleRefsGameTests.bundleOf;
import static dev.bundlerefs.test.BundleRefsGameTests.chestWith;
import static dev.bundlerefs.test.BundleRefsGameTests.golemCarrying;

import dev.bundlerefs.BundleRefsConfig;
import java.nio.file.Files;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** More golem-check edge cases, and the config file. The mod config is reset after each test. */
public class BundleRefsMoreGameTests {
	private static ItemStack shulkerWith(ItemStack... inside) {
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(inside)));
		return shulker;
	}

	@GameTest(maxTicks = 20)
	public void severalBundlesAllCount(GameTestHelper h) throws Exception {
		try {
			BundleRefsConfig.set(false, false, false);
			Container chest = chestWith(bundleOf(Items.OAK_LOG), bundleOf(Items.STONE, Items.DIRT));
			h.assertTrue(accepts(golemCarrying(h, Items.OAK_LOG), chest), "item of the first bundle");
			h.assertTrue(accepts(golemCarrying(h, Items.DIRT), chest), "item of the second bundle");
			h.assertFalse(accepts(golemCarrying(h, Items.SAND), chest), "item in no bundle");
			h.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void largeBundleContentsAllCount(GameTestHelper h) throws Exception {
		try {
			BundleRefsConfig.set(false, false, false);
			// like an enlarged bundle (Bundle Upgrade): many entries in the same vanilla component
			Container chest = chestWith(bundleOf(Items.OAK_LOG, Items.STONE, Items.DIRT, Items.SAND, Items.GRAVEL, Items.COBBLESTONE,
				Items.BIRCH_LOG, Items.SPRUCE_LOG, Items.GLASS, Items.CLAY_BALL));
			h.assertTrue(accepts(golemCarrying(h, Items.CLAY_BALL), chest), "the last entry still counts");
			h.assertTrue(accepts(golemCarrying(h, Items.OAK_LOG), chest), "the first entry counts");
			h.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void emptyContainerIsNotHandledByTheMod(GameTestHelper h) throws Exception {
		try {
			BundleRefsConfig.set(false, true, true);
			h.assertFalse(accepts(golemCarrying(h, Items.OAK_LOG), chestWith()), "an empty container has nothing to match (vanilla accepts it elsewhere)");
			h.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void worksOnRealBarrels(GameTestHelper h) throws Exception {
		try {
			BundleRefsConfig.set(false, false, false);
			BlockPos pos = new BlockPos(1, 2, 1);
			h.setBlock(pos, Blocks.BARREL);
			BarrelBlockEntity barrel = h.getBlockEntity(pos, BarrelBlockEntity.class);
			barrel.setItem(0, bundleOf(Items.OAK_LOG));
			h.assertTrue(accepts(golemCarrying(h, Items.OAK_LOG), barrel), "a bundle in a real barrel counts");
			h.assertFalse(accepts(golemCarrying(h, Items.STONE), barrel), "other items don't");
			h.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void shulkerBundlesOnlyGoOneLevelDeep(GameTestHelper h) throws Exception {
		try {
			ItemStack inner = shulkerWith(bundleOf(Items.OAK_LOG));
			Container chest = chestWith(shulkerWith(inner));
			BundleRefsConfig.set(false, false, true);
			h.assertFalse(accepts(golemCarrying(h, Items.OAK_LOG), chest), "a bundle inside a shulker inside a shulker is ignored");
			Container direct = chestWith(inner);
			h.assertTrue(accepts(golemCarrying(h, Items.OAK_LOG), direct), "one level down is counted");
			h.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void bundleOnlyModeSeesBundlesInShulkersOnlyWhenEnabled(GameTestHelper h) throws Exception {
		try {
			Container chest = chestWith(shulkerWith(bundleOf(Items.OAK_LOG)), new ItemStack(Items.DIRT));
			BundleRefsConfig.set(false, true, false);
			h.assertTrue(accepts(golemCarrying(h, Items.DIRT), chest), "shulker bundles ignored: normal behaviour, loose dirt accepted");
			BundleRefsConfig.set(false, true, true);
			h.assertFalse(accepts(golemCarrying(h, Items.DIRT), chest), "shulker bundle counted: loose dirt now ignored");
			h.assertTrue(accepts(golemCarrying(h, Items.OAK_LOG), chest), "and the bundle's item is accepted");
			h.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void configIsWrittenToTheFile(GameTestHelper h) throws Exception {
		try {
			BundleRefsConfig.set(true, true, true);
			String json = Files.readString(FabricLoader.getInstance().getConfigDir().resolve("bundlerefs.json"));
			h.assertTrue(json.contains("\"vanillaMode\":true"), "vanillaMode saved");
			h.assertTrue(json.contains("\"mode\":\"strict\""), "strict mode saved");
			h.assertTrue(json.contains("\"bundlesInShulkers\":true"), "bundlesInShulkers saved");
			BundleRefsConfig.set(false, false, false);
			json = Files.readString(FabricLoader.getInstance().getConfigDir().resolve("bundlerefs.json"));
			h.assertTrue(json.contains("\"vanillaMode\":false") && json.contains("\"mode\":\"add\""), "defaults saved");
			h.succeed();
		} finally {
			BundleRefsConfig.set(false, false, false);
		}
	}
}
