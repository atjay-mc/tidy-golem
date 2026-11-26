package dev.tidygolem.test;

import static dev.tidygolem.test.TidyGolemGameTests.bundleOf;
import static dev.tidygolem.test.TidyGolemGameTests.chestWith;
import static dev.tidygolem.test.TidyGolemGameTests.golemCarrying;
import static dev.tidygolem.test.TidyGolemGameTests.shulkerBoxOf;

import dev.tidygolem.TidyGolemCommand;
import dev.tidygolem.TidyGolemConfig;
import dev.tidygolem.TidyGolemZones;
import dev.tidygolem.GolemMemory;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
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
		int cleared = TidyGolemCommand.clearNear(h.getLevel(), near.position(), 4, null);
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
	public void shulkerBoxesInAChestAreLabelsButOnlyOneLevelDeep(GameTestHelper h) {
		ItemStack shulker = shulkerBoxOf(new ItemStack(Items.OAK_LOG), bundleOf(Items.STONE));
		var labels = GolemMemory.labelsOf(chestWith(shulker, bundleOf(Items.SAND)));
		h.assertTrue(labels.contains(Items.OAK_LOG), "an item inside a shulker box in the chest is a label");
		h.assertFalse(labels.contains(Items.STONE), "a bundle inside that shulker box is not read");
		h.assertFalse(labels.contains(Items.SAND), "a bundle next to a filled shulker box teaches nothing");
		ItemStack plainChest = new ItemStack(Items.CHEST);
		plainChest.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIRT))));
		h.assertTrue(GolemMemory.labelsOf(chestWith(plainChest)).isEmpty(), "only shulker boxes count, not other items that carry contents");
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
		// radius 1 in these two tests: exact counts must not pick up golems from neighbouring test structures
		int forgotten = TidyGolemCommand.refreshNear(h.getLevel(), golem.position(), 1, null);
		h.assertTrue(forgotten == 2, "two overflow chests were forgotten, got " + forgotten);
		h.assertTrue(memory.tidygolem$overflow().isEmpty(), "no overflow chest is remembered after a refresh");
		h.assertTrue(home.equals(memory.tidygolem$memory().get(Items.STONE)), "the golem's homes are untouched");
		memory.tidygolem$overflow().put(Items.DIRT, spill);
		TidyGolemCommand.clearNear(h.getLevel(), golem.position(), 1, null);
		h.assertTrue(memory.tidygolem$memory().isEmpty() && memory.tidygolem$overflow().isEmpty(), "clear wipes both the homes and the overflow chests");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void clearAndRefreshForOneItemLeaveTheOtherItemsAlone(GameTestHelper h) {
		PathfinderMob golem = golemCarrying(h, Items.SAND);
		GolemMemory memory = (GolemMemory) golem;
		GlobalPos home = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(5, 2, 5)));
		GlobalPos spill = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(6, 2, 5)));
		memory.tidygolem$memory().put(Items.STONE, home);
		memory.tidygolem$memory().put(Items.OAK_LOG, home);
		memory.tidygolem$overflow().put(Items.DIRT, spill);
		memory.tidygolem$overflow().put(Items.GRAVEL, spill);
		int forgotten = TidyGolemCommand.refreshNear(h.getLevel(), golem.position(), 1, Items.DIRT);
		h.assertTrue(forgotten == 1, "one overflow chest forgotten, got " + forgotten);
		h.assertFalse(memory.tidygolem$overflow().containsKey(Items.DIRT), "dirt's overflow chest is forgotten");
		h.assertTrue(memory.tidygolem$overflow().containsKey(Items.GRAVEL), "gravel's overflow chest is kept");
		h.assertTrue(TidyGolemCommand.refreshNear(h.getLevel(), golem.position(), 1, Items.STONE) == 0, "refresh never touches a home");
		h.assertTrue(memory.tidygolem$memory().containsKey(Items.STONE), "stone keeps its home");
		int cleared = TidyGolemCommand.clearNear(h.getLevel(), golem.position(), 1, Items.STONE);
		h.assertTrue(cleared == 1, "one golem cleared for stone, got " + cleared);
		h.assertFalse(memory.tidygolem$memory().containsKey(Items.STONE), "stone's home is cleared");
		h.assertTrue(memory.tidygolem$memory().containsKey(Items.OAK_LOG), "oak log keeps its home");
		h.assertTrue(TidyGolemCommand.clearNear(h.getLevel(), golem.position(), 1, Items.SAND) == 0, "a golem that remembers nothing of the item is not counted");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void anEmptiedHomeIsRefusedForThatVisit(GameTestHelper h) throws Exception {
		PathfinderMob golem = golemCarrying(h, Items.SAND);
		Visit visit = Visit.to(h, chestWith());
		((GolemMemory) golem).tidygolem$memory().put(Items.SAND, visit.pos());
		for (int call = 0; call < 2; call++) { // vanilla asks twice per visit
			List<String> outcome = visit.arrive(golem);
			h.assertTrue(outcome.equals(List.of("refused")), "the emptied home is refused, got " + outcome);
		}
		h.assertFalse(((GolemMemory) golem).tidygolem$memory().containsKey(Items.SAND), "and forgotten");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void nothingIsLearnedFromTheGolemsOwnOverflowChest(GameTestHelper h) throws Exception {
		PathfinderMob golem = golemCarrying(h, Items.SAND);
		GolemMemory memory = (GolemMemory) golem;
		Visit visit = Visit.to(h, chestWith(bundleOf(Items.STONE)));
		memory.tidygolem$overflow().put(Items.DIRT, visit.pos());
		visit.arrive(golem);
		h.assertFalse(memory.tidygolem$memory().containsKey(Items.STONE), "a label in the overflow chest teaches nothing");
		memory.tidygolem$overflow().clear();
		visit.arrive(golem);
		h.assertTrue(visit.pos().equals(memory.tidygolem$memory().get(Items.STONE)), "the same label in any other chest is learned");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void eitherHalfOfADoubleChestIsTheSameOverflowChest(GameTestHelper h) throws Exception {
		PathfinderMob golem = golemCarrying(h, Items.SAND);
		GolemMemory memory = (GolemMemory) golem;
		BlockPos left = h.absolutePos(new BlockPos(5, 1, 5));
		BlockState leftState = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.LEFT);
		BlockPos right = ChestBlock.getConnectedBlockPos(left, leftState);
		h.getLevel().setBlockAndUpdate(left, leftState);
		h.getLevel().setBlockAndUpdate(right, leftState.setValue(ChestBlock.TYPE, ChestType.RIGHT));
		memory.tidygolem$overflow().put(Items.DIRT, GlobalPos.of(h.getLevel().dimension(), left));
		Visit.at(h, chestWith(bundleOf(Items.STONE)), right).arrive(golem);
		h.assertFalse(memory.tidygolem$memory().containsKey(Items.STONE), "nothing is learned through the other half");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void aFullOverflowChestIsNotForgotten(GameTestHelper h) throws Exception {
		PathfinderMob golem = golemCarrying(h, Items.DIRT);
		GolemMemory memory = (GolemMemory) golem;
		BlockPos pos = new BlockPos(3, 1, 1);
		h.setBlock(pos, Blocks.CHEST);
		ChestBlockEntity chest = h.getBlockEntity(pos, ChestBlockEntity.class);
		for (int slot = 0; slot < chest.getContainerSize(); slot++) chest.setItem(slot, new ItemStack(Items.DIRT, 64));
		memory.tidygolem$overflow().put(Items.DIRT, GlobalPos.of(h.getLevel().dimension(), h.absolutePos(pos)));
		TidyGolemGameTests.search(h, golem);
		h.assertTrue(memory.tidygolem$overflow().containsKey(Items.DIRT), "the entry waits for room");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void aPastOverflowChestBecomesAHomeOnlyThroughALabel(GameTestHelper h) throws Exception {
		PathfinderMob golem = golemCarrying(h, Items.SAND);
		GolemMemory memory = (GolemMemory) golem;
		Container chest = chestWith();
		Visit.to(h, chest).putDown(golem); // taken because it was empty
		GlobalPos pos = Visit.to(h, chest).pos();
		h.assertTrue(pos.equals(memory.tidygolem$overflow().get(Items.SAND)), "it is the overflow chest");
		memory.tidygolem$overflow().clear(); // what a refresh does, and what a replacement does to the old entry
		golem.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.SAND));
		Visit.to(h, chest).putDown(golem); // it matches now, through the loose sand
		h.assertFalse(memory.tidygolem$memory().containsKey(Items.SAND), "loose items never make it a home");
		h.assertTrue(pos.equals(memory.tidygolem$overflow().get(Items.SAND)), "it is the overflow chest again");
		memory.tidygolem$overflow().clear();
		chest.setItem(5, bundleOf(Items.SAND));
		golem.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.SAND));
		Visit.to(h, chest).putDown(golem);
		h.assertTrue(pos.equals(memory.tidygolem$memory().get(Items.SAND)), "a label listing the item does");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void aHomeReplacedByAnotherBlockIsForgotten(GameTestHelper h) throws Exception {
		PathfinderMob golem = golemCarrying(h, Items.SAND);
		GolemMemory memory = (GolemMemory) golem;
		BlockPos pos = new BlockPos(3, 1, 1);
		h.setBlock(pos, Blocks.FURNACE);
		memory.tidygolem$memory().put(Items.SAND, GlobalPos.of(h.getLevel().dimension(), h.absolutePos(pos)));
		TidyGolemGameTests.search(h, golem);
		h.assertFalse(memory.tidygolem$memory().containsKey(Items.SAND), "a furnace is no home");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void bundleListedShulkerBoxesStayLabelsNextToAFilledOne(GameTestHelper h) {
		var labels = GolemMemory.labelsOf(chestWith(shulkerBoxOf(new ItemStack(Items.OAK_LOG)), bundleOf(Items.SHULKER_BOX, Items.STONE)));
		h.assertTrue(labels.equals(java.util.Set.of(Items.OAK_LOG, Items.SHULKER_BOX)), "as the delivery check accepts them, got " + labels);
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void memoryIsLeftAloneForAKeptApartBox(GameTestHelper h) throws Exception {
		try {
			TidyGolemConfig.set(false, false, false, true, true);
			PathfinderMob golem = golemCarrying(h, Items.SHULKER_BOX);
			GolemMemory memory = (GolemMemory) golem;
			BlockPos filled = new BlockPos(2, 1, 1);
			h.setBlock(filled, Blocks.CHEST);
			h.getBlockEntity(filled, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIRT));
			GlobalPos home = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(filled));
			memory.tidygolem$memory().put(Items.SHULKER_BOX, home);
			Object found = TidyGolemGameTests.search(h, golem).orElse(null);
			h.assertFalse(found instanceof TransportItemsBetweenContainers.TransportItemTarget target && target.pos().equals(home.pos()),
				"the remembered chest is not empty, so it is no target");
			Visit.to(h, chestWith()).putDown(golem);
			h.assertTrue(golem.getMainHandItem().isEmpty(), "the box was delivered");
			h.assertTrue(home.equals(memory.tidygolem$memory().get(Items.SHULKER_BOX)) && memory.tidygolem$overflow().isEmpty()
				&& memory.tidygolem$pastOverflow().isEmpty(), "and nothing was recorded or changed");
			h.succeed();
		} finally {
			TidyGolemConfig.set(false, false, false, true, false);
		}
	}

	/** One golem's transport behaviour heading for a container, to call vanilla's (private) arrival step without a walk. */
	private record Visit(TransportItemsBetweenContainers behaviour, Container container, GlobalPos pos) {
		static Visit to(GameTestHelper h, Container container) throws Exception {
			return at(h, container, h.absolutePos(new BlockPos(5, 2, 5)));
		}

		/** The same, with the target at this (absolute) position. */
		static Visit at(GameTestHelper h, Container container, BlockPos at) throws Exception {
			TransportItemsBetweenContainers behaviour = TidyGolemGameTests.behaviour();
			Field target = TransportItemsBetweenContainers.class.getDeclaredField("target");
			target.setAccessible(true);
			target.set(behaviour, new TransportItemsBetweenContainers.TransportItemTarget(at, null, null)); // the container is passed to each step instead
			return new Visit(behaviour, container, GlobalPos.of(h.getLevel().dimension(), at));
		}

		/** Vanilla's put-down into the container (it ends the visit, so use a new Visit for the next one). */
		void putDown(PathfinderMob golem) throws Exception {
			Method m = TransportItemsBetweenContainers.class.getDeclaredMethod("putDownItem", PathfinderMob.class, Container.class);
			m.setAccessible(true);
			m.invoke(behaviour, golem, container);
		}

		/** Which of vanilla's delivery outcomes the arrival leads to. */
		List<String> arrive(PathfinderMob golem) throws Exception {
			Method m = TransportItemsBetweenContainers.class.getDeclaredMethod("doReachedTargetInteraction",
				PathfinderMob.class, Container.class, BiConsumer.class, BiConsumer.class, BiConsumer.class, BiConsumer.class);
			m.setAccessible(true);
			List<String> outcome = new ArrayList<>();
			BiConsumer<PathfinderMob, Container> pickup = (mob, c) -> outcome.add("pickup");
			BiConsumer<PathfinderMob, Container> placed = (mob, c) -> outcome.add("placed");
			BiConsumer<PathfinderMob, Container> refused = (mob, c) -> outcome.add("refused");
			m.invoke(behaviour, golem, container, pickup, pickup, placed, refused);
			return outcome;
		}
	}

	@GameTest(maxTicks = 20)
	public void golemMemoryIsOnByDefault(GameTestHelper h) {
		h.assertTrue(TidyGolemConfig.memory(), "golem memory defaults to on");
		h.succeed();
	}
}
