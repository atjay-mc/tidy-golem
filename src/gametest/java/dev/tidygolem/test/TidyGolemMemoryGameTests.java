package dev.tidygolem.test;

import static dev.tidygolem.test.TidyGolemGameTests.bundleOf;
import static dev.tidygolem.test.TidyGolemGameTests.chestWith;
import static dev.tidygolem.test.TidyGolemGameTests.golemCarrying;

import dev.tidygolem.TidyGolemCommand;
import dev.tidygolem.TidyGolemConfig;
import dev.tidygolem.TidyGolemZones;
import dev.tidygolem.GolemMemory;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Golem memory: the data side only (the golem carries the map, it starts empty, entries are per item type, clear empties it,
 * golem memory is on by default). Golem walks and saving to disk are manual checks in docs/CLIENT_CHECKLIST.md.
 */
public class TidyGolemMemoryGameTests {
	@GameTest(maxTicks = 20)
	public void golemHasAnEmptyMemoryThatKeepsOneEntryPerItem(GameTestHelper h) {
		PathfinderMob golem = golemCarrying(h, Items.OAK_LOG);
		h.assertTrue(golem instanceof GolemMemory, "the copper golem carries the memory");
		GolemMemory memory = (GolemMemory) golem;
		h.assertTrue(memory.tidygolem$memory().isEmpty(), "a new golem remembers nothing");
		GlobalPos a = GlobalPos.of(h.getLevel().dimension(), new BlockPos(1, 2, 3));
		GlobalPos b = GlobalPos.of(h.getLevel().dimension(), new BlockPos(4, 5, 6));
		memory.tidygolem$memory().put(Items.OAK_LOG, a);
		memory.tidygolem$memory().put(Items.OAK_LOG, b); // the map holds one entry per item
		memory.tidygolem$memory().put(Items.STONE, a);
		h.assertTrue(b.equals(memory.tidygolem$memory().get(Items.OAK_LOG)), "one container per item type");
		h.assertTrue(a.equals(memory.tidygolem$memory().get(Items.STONE)), "other item types are independent");
		h.succeed();
	}

	/** Golem data saved by 1.1.0 and earlier used the keys bundlerefs_memory / bundlerefs_overflow; they still have to load. */
	@GameTest(maxTicks = 20)
	public void golemDataSavedBeforeTheRenameStillLoads(GameTestHelper h) {
		GlobalPos home = GlobalPos.of(h.getLevel().dimension(), new BlockPos(1, 2, 3));
		GlobalPos spill = GlobalPos.of(h.getLevel().dimension(), new BlockPos(4, 5, 6));
		PathfinderMob saved = golemCarrying(h, Items.OAK_LOG);
		((GolemMemory) saved).tidygolem$memory().put(Items.OAK_LOG, home);
		((GolemMemory) saved).tidygolem$overflow().put(Items.DIRT, spill);
		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
		saved.saveWithoutId(output);
		CompoundTag tag = output.buildResult();
		h.assertTrue(tag.contains("tidygolem_memory") && tag.contains("tidygolem_overflow"), "a golem saves under the new keys");
		// make it look like old data: the same content under the old keys only
		tag.put("bundlerefs_memory", tag.get("tidygolem_memory"));
		tag.put("bundlerefs_overflow", tag.get("tidygolem_overflow"));
		tag.remove("tidygolem_memory");
		tag.remove("tidygolem_overflow");

		PathfinderMob loaded = h.spawnWithNoFreeWill(EntityTypes.COPPER_GOLEM, new BlockPos(1, 1, 1));
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag));
		h.assertTrue(home.equals(((GolemMemory) loaded).tidygolem$memory().get(Items.OAK_LOG)), "the old memory key still loads");
		h.assertTrue(spill.equals(((GolemMemory) loaded).tidygolem$overflow().get(Items.DIRT)), "the old overflow key still loads");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void clearCommandClearsOnlyGolemsInRange(GameTestHelper h) {
		PathfinderMob near = golemCarrying(h, Items.OAK_LOG);
		// spawned far away (moving it with setPos would not update the world's entity lookup until it ticks)
		PathfinderMob far = h.spawnWithNoFreeWill(EntityTypes.COPPER_GOLEM, new BlockPos(12, 1, 1));
		GlobalPos pos = GlobalPos.of(h.getLevel().dimension(), new BlockPos(1, 2, 3));
		((GolemMemory) near).tidygolem$memory().put(Items.OAK_LOG, pos);
		((GolemMemory) far).tidygolem$memory().put(Items.OAK_LOG, pos);
		int cleared = TidyGolemCommand.clearNear(h.getLevel(), near.position(), 4);
		h.assertTrue(cleared == 1, "only the golem within 4 blocks is cleared, got " + cleared);
		h.assertTrue(((GolemMemory) near).tidygolem$memory().isEmpty(), "the nearby golem forgot everything");
		h.assertFalse(((GolemMemory) far).tidygolem$memory().isEmpty(), "the golem 11 blocks away kept its memory");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void pauseZonesPauseOnlyGolemsInsideAndCanBeRemovedByName(GameTestHelper h) {
		try {
			PathfinderMob near = golemCarrying(h, Items.OAK_LOG);
			PathfinderMob far = h.spawnWithNoFreeWill(EntityTypes.COPPER_GOLEM, new BlockPos(1, 1, 1));
			far.setPos(far.getX() + 40, far.getY(), far.getZ());
			String dimension = h.getLevel().dimension().identifier().toString();
			h.assertFalse(TidyGolemZones.isPaused(near), "no zone: nobody is paused");
			h.assertTrue(TidyGolemZones.add(new TidyGolemZones.Zone("a", dimension, near.getX(), near.getY(), near.getZ(), 16)), "a zone is added");
			h.assertFalse(TidyGolemZones.add(new TidyGolemZones.Zone("A", dimension, 0, 0, 0, 1)), "a name can only be used once (case does not matter)");
			h.assertTrue(TidyGolemZones.add(new TidyGolemZones.Zone("b", "minecraft:the_nether", near.getX(), near.getY(), near.getZ(), 16)), "zones in other dimensions are separate");
			h.assertTrue(TidyGolemZones.isPaused(near), "the golem inside zone a is paused");
			h.assertFalse(TidyGolemZones.isPaused(far), "the golem 40 blocks away is not");
			h.assertTrue("pause-1".equals(TidyGolemZones.freeName()), "the automatic name is the first free pause-N");
			h.assertTrue(TidyGolemZones.remove("a"), "removing a zone by name");
			h.assertFalse(TidyGolemZones.isPaused(near), "after removing zone a the golem works again (zone b is in another dimension)");
			h.succeed();
		} finally {
			TidyGolemZones.removeAll();
		}
	}

	@GameTest(maxTicks = 20)
	public void bundleLabelsAreTheListedItemsOnlyNotLooseOnes(GameTestHelper h) {
		var labels = GolemMemory.labelsOf(chestWith(bundleOf(Items.OAK_LOG, Items.STONE), new ItemStack(Items.DIRT)));
		h.assertTrue(labels.equals(java.util.Set.of(Items.OAK_LOG, Items.STONE)), "only what bundles list counts, got " + labels);
		h.assertTrue(GolemMemory.labelsOf(chestWith(new ItemStack(Items.DIRT))).isEmpty(), "a chest with only loose items has no labels");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void refreshForgetsOverflowChestsButKeepsHomesAndClearWipesBoth(GameTestHelper h) {
		PathfinderMob golem = golemCarrying(h, Items.SAND);
		GolemMemory memory = (GolemMemory) golem;
		GlobalPos home = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(5, 2, 5)));
		GlobalPos spill = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(6, 2, 5)));
		memory.tidygolem$memory().put(Items.STONE, home);
		memory.tidygolem$overflow().put(Items.OAK_LOG, spill);
		memory.tidygolem$overflow().put(Items.DIRT, spill);
		int forgotten = TidyGolemCommand.refreshNear(h.getLevel(), golem.position(), 16);
		h.assertTrue(forgotten == 2, "two overflow chests were forgotten, got " + forgotten);
		h.assertTrue(memory.tidygolem$overflow().isEmpty(), "no overflow chest is remembered after a refresh");
		h.assertTrue(home.equals(memory.tidygolem$memory().get(Items.STONE)), "the golem's homes are untouched");
		memory.tidygolem$overflow().put(Items.DIRT, spill);
		TidyGolemCommand.clearNear(h.getLevel(), golem.position(), 16);
		h.assertTrue(memory.tidygolem$memory().isEmpty() && memory.tidygolem$overflow().isEmpty(), "clear wipes both the homes and the overflow chests");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void golemMemoryIsOnByDefault(GameTestHelper h) {
		h.assertTrue(TidyGolemConfig.memory(), "golem memory defaults to on");
		h.succeed();
	}
}
