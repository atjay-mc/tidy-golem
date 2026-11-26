package dev.tidygolem.mixin;

import dev.tidygolem.TidyGolemConfig;
import dev.tidygolem.GolemMemory;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Golem memory behaviour (the data is in {@link CopperGolemMixin}). A golem carrying an item first goes to the container it
 * last delivered that item to:
 *  - after a delivery that empties the golem's hand into a container that matched the item (holds it, or a bundle lists it),
 *    that container is remembered, unless the golem already remembers one for the item; a chest that took the item only
 *    because it was empty (an overflow chest) is never remembered;
 *  - a delivery into a chest that did not match (an overflow chest, taken only because it was empty) is remembered as that
 *    item's overflow chest instead, and an item with no home goes straight there (no trying every chest) while it still
 *    takes it; /tidygolem golem refresh makes golems forget overflow chests so they search again;
 *  - a golem also learns from every chest it opens with an item in hand: the items its bundles list get that chest as
 *    their home (when they have none), see {@link #tidygolem$onArrival};
 *  - the remembered container is chosen as the target before vanilla's search (skipped if it was already tried this trip,
 *    is locked or is out of range; forgotten if the block is gone);
 *  - if it no longer accepts the item (no match, bundle or not), the entry is forgotten and vanilla searches as usual;
 *  - if it is only full, the entry is kept: the golem skips it for now (vanilla may use an overflow chest) and returns once there is room;
 *  - a forgotten home that is now empty is not used on that same visit (vanilla would accept it), so the golem searches
 *    the other chests first;
 *  - a label in a golem's own overflow chest is taken to be temporary: nothing is learned from it, that chest never
 *    becomes a home, and while the label keeps the item out, the overflow entry is kept for later;
 *  - a chest that has ever been an item's overflow chest (also after a refresh or after another replaced it) holds the
 *    item loose, so it becomes that item's home only through a label listing the item;
 *  - a remembered position where a block that can't be a destination now stands counts as broken.
 * "No match" uses vanilla's own check, which Feature 1 (bundle contents) already extends, so bundles count the same way.
 * Off in vanilla mode or with golem memory switched off, and for a bundle or shulker box that is being kept apart.
 */
@Mixin(TransportItemsBetweenContainers.class)
public abstract class TransportItemsMemoryMixin {
	@Shadow private TransportItemsBetweenContainers.TransportItemTarget target;
	@Shadow @Final private Predicate<BlockState> destinationBlockType;
	@Shadow private AABB getTargetSearchArea(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private static Set<GlobalPos> getVisitedPositions(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private static Set<GlobalPos> getUnreachablePositions(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private static boolean hasItemMatchingHandItem(PathfinderMob body, Container container) { throw new AssertionError(); }
	@Shadow private TransportItemsBetweenContainers.TransportItemTarget isTargetValidToPick(PathfinderMob body, Level level, BlockEntity blockEntity,
		Set<GlobalPos> visited, Set<GlobalPos> unreachable, AABB searchArea) { throw new AssertionError(); }

	/** What the golem was carrying and where it was heading when the put-down started (vanilla clears the target during it). */
	@Unique private Item tidygolem$item;
	@Unique private BlockPos tidygolem$pos;
	/** The container already matched the item (it holds it, or a bundle lists it) before the put-down, so it is a real home, not just an empty chest. */
	@Unique private boolean tidygolem$matched;
	/** A home forgotten on this visit because it is now empty: refused until the golem searches again. */
	@Unique private BlockPos tidygolem$emptiedHome;

	/** The golem's memory map, or null when the feature is off, the carried stack is kept apart or the mob is not a copper golem. */
	@Unique
	private static Map<Item, GlobalPos> tidygolem$memoryOf(PathfinderMob body) {
		if (TidyGolemConfig.vanilla() || !TidyGolemConfig.memory() || TidyGolemConfig.keepsApart(body.getMainHandItem())) return null;
		return body instanceof GolemMemory m ? m.tidygolem$memory() : null;
	}

	/**
	 * Before vanilla's search: a delivering golem tries its remembered chest for the item first, then its overflow chest for
	 * the item (so an item with no home does not make it try every chest). If neither works, vanilla searches as usual.
	 */
	@Inject(method = "getTransportTarget", at = @At("HEAD"), cancellable = true)
	private void tidygolem$rememberedTarget(ServerLevel level, PathfinderMob body,
			CallbackInfoReturnable<Optional<TransportItemsBetweenContainers.TransportItemTarget>> cir) {
		tidygolem$emptiedHome = null; // a new search: the visit is over
		Map<Item, GlobalPos> memory = tidygolem$memoryOf(body);
		if (memory == null || body.getMainHandItem().isEmpty()) return; // only deliveries
		Item carried = body.getMainHandItem().getItem();
		Map<Item, GlobalPos> overflow = ((GolemMemory) body).tidygolem$overflow();

		GlobalPos home = memory.get(carried);
		if (home != null) {
			if (tidygolem$isGone(level, home)) memory.remove(carried); // the container was broken
			else {
				// Full right now: skip it for this trip but KEEP the entry, so the golem comes back once there is room again.
				TransportItemsBetweenContainers.TransportItemTarget candidate = tidygolem$candidate(level, body, home);
				if (candidate != null && tidygolem$hasRoom(candidate.getBlockEntityContainer(level), body.getMainHandItem())) { cir.setReturnValue(Optional.of(candidate)); return; }
			}
		}

		GlobalPos spill = overflow.get(carried);
		if (spill == null) return;
		if (tidygolem$isGone(level, spill)) { overflow.remove(carried); return; }
		TransportItemsBetweenContainers.TransportItemTarget candidate = tidygolem$candidate(level, body, spill);
		if (candidate == null) return; // not usable this trip (already tried, out of range, locked): keep it, vanilla searches
		Container container = candidate.getBlockEntityContainer(level);
		// An overflow chest only takes the item while it is empty or holds it (vanilla's own rule); otherwise it is no overflow
		// chest any more, unless a label is in it: that is taken to be temporary, so the entry waits. A full one is kept too:
		// forgotten, it would count as a match once it had room again, and become the item's home.
		if (container.isEmpty() || hasItemMatchingHandItem(body, container)) {
			if (tidygolem$hasRoom(container, body.getMainHandItem())) cir.setReturnValue(Optional.of(candidate));
		} else if (GolemMemory.labelsOf(container).isEmpty()) overflow.remove(carried);
	}

	/** Is the remembered position the container at {@code at}? Either half of a double chest counts: vanilla's search can pick both. */
	@Unique
	private static boolean tidygolem$isAt(Level level, GlobalPos remembered, BlockPos at) {
		if (remembered == null || !remembered.dimension().equals(level.dimension())) return false;
		if (remembered.pos().equals(at)) return true;
		BlockState state = level.getBlockState(at);
		return state.getValueOrElse(ChestBlock.TYPE, ChestType.SINGLE) != ChestType.SINGLE
			&& remembered.pos().equals(ChestBlock.getConnectedBlockPos(at, state));
	}

	/** Is the container at {@code at} one of these positions (the current overflow chests, or one item's past ones)? */
	@Unique
	private static boolean tidygolem$isAnyAt(Level level, Collection<GlobalPos> positions, BlockPos at) {
		return positions.stream().anyMatch(remembered -> tidygolem$isAt(level, remembered, at));
	}

	/** The position is in this level and its chunk is loaded, so looking at it never loads a chunk. */
	@Unique
	private static boolean tidygolem$loaded(ServerLevel level, GlobalPos pos) {
		return pos.dimension().equals(level.dimension())
			&& level.hasChunk(SectionPos.blockToSectionCoord(pos.pos().getX()), SectionPos.blockToSectionCoord(pos.pos().getZ()));
	}

	/**
	 * The remembered container was broken: nothing there, or a block that can never be a destination (a furnace, say). A
	 * barrel or shulker box counts as one even while its setting is off. False for another dimension or an unloaded chunk.
	 */
	@Unique
	private boolean tidygolem$isGone(ServerLevel level, GlobalPos pos) {
		if (!tidygolem$loaded(level, pos)) return false;
		BlockState state = level.getBlockState(pos.pos());
		return level.getBlockEntity(pos.pos()) == null
			|| !(destinationBlockType.test(state) || state.is(Blocks.BARREL) || state.getBlock() instanceof ShulkerBoxBlock);
	}

	/** The target for a remembered position if vanilla's own validity test accepts it (range, wanted block, not yet visited, not locked), else null. */
	@Unique
	private TransportItemsBetweenContainers.TransportItemTarget tidygolem$candidate(ServerLevel level, PathfinderMob body, GlobalPos pos) {
		if (!tidygolem$loaded(level, pos)) return null;
		BlockEntity be = level.getBlockEntity(pos.pos());
		if (be == null) return null;
		return isTargetValidToPick(body, level, be, getVisitedPositions(body), getUnreachablePositions(body), getTargetSearchArea(body));
	}

	/** Same slot rule as vanilla's put-down: an empty slot, or a stack of the same item with space left. */
	@Unique
	private static boolean tidygolem$hasRoom(Container container, ItemStack carried) {
		for (ItemStack stack : container) {
			if (stack.isEmpty() || (ItemStack.isSameItemSameComponents(stack, carried) && stack.getCount() < stack.getMaxStackSize())) return true;
		}
		return false;
	}

	/** Is there a label in the overflow chest at this position, keeping other items out for now? False if it can't be looked at. */
	@Unique
	private static boolean tidygolem$labelledForNow(Level level, GlobalPos pos) {
		if (pos == null || !(level instanceof ServerLevel server) || !tidygolem$loaded(server, pos)) return false;
		TransportItemsBetweenContainers.TransportItemTarget there = TransportItemsBetweenContainers.TransportItemTarget.tryCreatePossibleTarget(pos.pos(), level);
		return there != null && !GolemMemory.labelsOf(there.getBlockEntityContainer(level)).isEmpty();
	}

	/**
	 * A golem with an item in its hand has arrived at a chest (pick-up visits with an empty hand are ignored: copper chests
	 * are sources, not homes). Vanilla calls this twice per visit; both steps below are safe to repeat.
	 *  - Forget: if the chest is the remembered one for the item and no longer matches it (nothing of it inside, no bundle
	 *    listing it), the entry is dropped. An empty container does not count as a match, even though vanilla would still
	 *    accept the item there; in that case the golem refuses it for this visit, otherwise vanilla carries on as usual.
	 *  - Learn: the chest's labels (see {@link GolemMemory#labelsOf}; also when it refuses what the golem carries) become the
	 *    chest for each listed item the golem has none for yet. Not from the golem's own overflow chests.
	 */
	@Inject(method = "doReachedTargetInteraction", at = @At("HEAD"), cancellable = true)
	private void tidygolem$onArrival(PathfinderMob body, Container container,
			BiConsumer<PathfinderMob, Container> onPickupSuccess, BiConsumer<PathfinderMob, Container> onPickupFailure,
			BiConsumer<PathfinderMob, Container> onPlaceSuccess, BiConsumer<PathfinderMob, Container> onPlaceFailure, CallbackInfo ci) {
		Map<Item, GlobalPos> memory = tidygolem$memoryOf(body);
		if (memory == null || target == null || body.getMainHandItem().isEmpty()) return;
		Item carried = body.getMainHandItem().getItem();
		GlobalPos here = new GlobalPos(body.level().dimension(), target.pos());
		if (tidygolem$isAt(body.level(), memory.get(carried), target.pos()) && !hasItemMatchingHandItem(body, container)) {
			memory.remove(carried);
			if (container.isEmpty()) tidygolem$emptiedHome = target.pos();
		}
		if (target.pos().equals(tidygolem$emptiedHome) && container.isEmpty()) {
			onPlaceFailure.accept(body, container);
			ci.cancel();
			return;
		}
		Map<Item, GlobalPos> overflow = ((GolemMemory) body).tidygolem$overflow();
		if (tidygolem$isAnyAt(body.level(), overflow.values(), target.pos())) return;
		for (Item labelled : GolemMemory.labelsOf(container)) {
			memory.putIfAbsent(labelled, here);
			overflow.remove(labelled); // it has a chest now
		}
	}

	@Inject(method = "putDownItem", at = @At("HEAD"))
	private void tidygolem$beforePutDown(PathfinderMob body, Container container, CallbackInfo ci) {
		// null: nothing to record (checked here, because the hand is empty by the time the put-down returns)
		tidygolem$item = TidyGolemConfig.keepsApart(body.getMainHandItem()) ? null : body.getMainHandItem().getItem();
		tidygolem$pos = target == null ? null : target.pos();
		tidygolem$matched = hasItemMatchingHandItem(body, container);
	}

	/**
	 * Everything delivered into a container that matched the item: remember it, but never replace an existing entry. An
	 * overflow chest (accepted only because it was empty) is never remembered, and one used while the real chest is full
	 * does not take over; a refusal (see above) is the only thing that clears an entry. Every delivery into a chest that is
	 * not the item's is added to its past overflow chests, whether or not it becomes the current one.
	 */
	@Inject(method = "putDownItem", at = @At("RETURN"))
	private void tidygolem$afterPutDown(PathfinderMob body, Container container, CallbackInfo ci) {
		Map<Item, GlobalPos> memory = tidygolem$memoryOf(body);
		if (memory == null || tidygolem$item == null || tidygolem$pos == null) return;
		if (body.getMainHandItem().isEmpty()) {
			Map<Item, GlobalPos> overflow = ((GolemMemory) body).tidygolem$overflow();
			Map<Item, Set<GlobalPos>> past = ((GolemMemory) body).tidygolem$pastOverflow();
			GlobalPos here = new GlobalPos(body.level().dimension(), tidygolem$pos);
			if (tidygolem$isAt(body.level(), overflow.get(tidygolem$item), tidygolem$pos)) {
				// Its overflow chest again. By now that chest holds the item loose, so it would count as a match: it must
				// stay an overflow chest, or /tidygolem golem refresh could not undo it.
			} else if (tidygolem$matched && !tidygolem$isAnyAt(body.level(), overflow.values(), tidygolem$pos)
					&& (!tidygolem$isAnyAt(body.level(), past.getOrDefault(tidygolem$item, Set.of()), tidygolem$pos)
						|| GolemMemory.labelsOf(container).contains(tidygolem$item))) {
				memory.putIfAbsent(tidygolem$item, here);
				overflow.remove(tidygolem$item);
			} else {
				past.computeIfAbsent(tidygolem$item, key -> new HashSet<>()).add(here);
				if (!memory.containsKey(tidygolem$item) && !tidygolem$labelledForNow(body.level(), overflow.get(tidygolem$item))) {
					overflow.put(tidygolem$item, here); // remember it as this item's overflow chest
				}
			}
		}
		tidygolem$item = null;
		tidygolem$pos = null;
	}
}
