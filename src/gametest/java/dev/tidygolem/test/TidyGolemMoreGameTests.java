package dev.tidygolem.test;

import static dev.tidygolem.test.TidyGolemGameTests.accepts;
import static dev.tidygolem.test.TidyGolemGameTests.bundleOf;
import static dev.tidygolem.test.TidyGolemGameTests.chestWith;
import static dev.tidygolem.test.TidyGolemGameTests.golemCarrying;
import static dev.tidygolem.test.TidyGolemGameTests.shulkerBoxOf;

import dev.tidygolem.GolemMemory;
import dev.tidygolem.TidyGolemConfig;
import java.nio.file.Files;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/** More golem-check edge cases, and the config file. The mod config is reset after each test. */
public class TidyGolemMoreGameTests {
	/** The golem only closes what it opened if the container lists it as an opener; shulker boxes didn't (lid stayed open). */
	@GameTest(maxTicks = 20)
	public void shulkerBoxListsTheGolemThatOpenedItAndForgetsIt(GameTestHelper h) {
		BlockPos pos = new BlockPos(1, 2, 1);
		h.setBlock(pos, Blocks.SHULKER_BOX);
		ShulkerBoxBlockEntity box = h.getBlockEntity(pos, ShulkerBoxBlockEntity.class);
		ContainerUser golem = (ContainerUser) golemCarrying(h, Items.OAK_LOG);
		h.assertTrue(box.getEntitiesWithContainerOpen().isEmpty(), "nobody has opened a fresh box");
		box.startOpen(golem);
		h.assertTrue(box.getEntitiesWithContainerOpen().contains(golem), "the box reports the golem that opened it");
		try {
			TidyGolemConfig.set(true, false, false, true, false);
			h.assertTrue(box.getEntitiesWithContainerOpen().isEmpty(), "vanilla mode reports nobody, as vanilla does");
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
		box.stopOpen(golem);
		h.assertTrue(box.getEntitiesWithContainerOpen().isEmpty(), "and forgets it once it closes the lid");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void severalBundlesAllCount(GameTestHelper h) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, false);
			Container chest = chestWith(bundleOf(Items.OAK_LOG), bundleOf(Items.STONE, Items.DIRT));
			h.assertTrue(accepts(golemCarrying(h, Items.OAK_LOG), chest), "item of the first bundle");
			h.assertTrue(accepts(golemCarrying(h, Items.DIRT), chest), "item of the second bundle");
			h.assertFalse(accepts(golemCarrying(h, Items.SAND), chest), "item in no bundle");
			h.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void largeBundleContentsAllCount(GameTestHelper h) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, false);
			// like an enlarged bundle (Bundle Upgrade): many entries in the same vanilla component
			Container chest = chestWith(bundleOf(Items.OAK_LOG, Items.STONE, Items.DIRT, Items.SAND, Items.GRAVEL, Items.COBBLESTONE,
				Items.BIRCH_LOG, Items.SPRUCE_LOG, Items.GLASS, Items.CLAY_BALL));
			h.assertTrue(accepts(golemCarrying(h, Items.CLAY_BALL), chest), "the last entry still counts");
			h.assertTrue(accepts(golemCarrying(h, Items.OAK_LOG), chest), "the first entry counts");
			h.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void emptyContainerIsNotHandledByTheMod(GameTestHelper h) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, false);
			h.assertFalse(accepts(golemCarrying(h, Items.OAK_LOG), chestWith()), "an empty container has nothing to match (vanilla accepts it elsewhere)");
			h.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void worksOnRealBarrels(GameTestHelper h) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, false);
			BlockPos pos = new BlockPos(1, 2, 1);
			h.setBlock(pos, Blocks.BARREL);
			BarrelBlockEntity barrel = h.getBlockEntity(pos, BarrelBlockEntity.class);
			barrel.setItem(0, bundleOf(Items.OAK_LOG));
			h.assertTrue(accepts(golemCarrying(h, Items.OAK_LOG), barrel), "a bundle in a real barrel counts");
			h.assertFalse(accepts(golemCarrying(h, Items.STONE), barrel), "other items don't");
			h.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void placedShulkerBoxIsNeverStrict(GameTestHelper h) throws Exception {
		try {
			TidyGolemConfig.set(false, false, true, true, false);
			BlockPos pos = new BlockPos(1, 2, 1);
			h.setBlock(pos, Blocks.SHULKER_BOX);
			ShulkerBoxBlockEntity box = h.getBlockEntity(pos, ShulkerBoxBlockEntity.class);
			// setItem skips vanilla's no-nesting rule, like a command or a mod would
			box.setItem(0, shulkerBoxOf(new ItemStack(Items.OAK_LOG)));
			box.setItem(1, bundleOf(Items.STONE));
			box.setItem(2, new ItemStack(Items.DIRT));
			h.assertTrue(accepts(golemCarrying(h, Items.STONE), box), "a bundle in a placed shulker box counts");
			h.assertTrue(accepts(golemCarrying(h, Items.DIRT), box), "loose items still count");
			h.assertFalse(accepts(golemCarrying(h, Items.OAK_LOG), box), "a shulker box inside it is not read");
			h.assertTrue(GolemMemory.labelsOf(box).equals(java.util.Set.of(Items.STONE)), "golems learn only the bundle's items there");
			h.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	@GameTest(maxTicks = 20)
	public void configIsWrittenToTheFile(GameTestHelper h) throws Exception {
		try {
			TidyGolemConfig.set(true, true, true, true, true);
			String json = Files.readString(FabricLoader.getInstance().getConfigDir().resolve("tidygolem.json"));
			h.assertTrue(json.contains("\"vanillaMode\":true"), "vanillaMode saved");
			h.assertTrue(json.contains("\"golemsUseBarrels\":true") && json.contains("\"golemsUseShulkerBoxes\":true"), "barrel and shulker switches saved");
			h.assertTrue(json.contains("\"golemsSeparateBundlesAndShulkerBoxes\":true"), "separate switch saved");
			h.assertFalse(json.contains("\"mode\""), "the removed bundle only mode is not written any more");
			TidyGolemConfig.set(false, false, false, true, false);
			json = Files.readString(FabricLoader.getInstance().getConfigDir().resolve("tidygolem.json"));
			h.assertTrue(json.contains("\"vanillaMode\":false") && json.contains("\"golemsUseBarrels\":false") && json.contains("\"golemsUseShulkerBoxes\":false"), "defaults saved");
			h.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}
}
