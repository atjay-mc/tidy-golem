package dev.bundlerefs.mixin;

import dev.bundlerefs.BundleRefsConfig;
import dev.bundlerefs.GolemMemory;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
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
 *    takes it; /bundlerefs golem refresh makes golems forget overflow chests so they search again;
 *  - a golem also learns from every chest it opens with an item in hand: the items its bundles list get that chest as
 *    their home (when they have none), see {@link #bundlerefs$onArrival};
 *  - the remembered container is chosen as the target before vanilla's search (skipped if it was already tried this trip,
 *    is locked or is out of range; forgotten if the block is gone);
 *  - if it no longer accepts the item (no match, bundle or not), the entry is forgotten and vanilla searches as usual;
 *  - if it is only full, the entry is kept: the golem skips it for now (vanilla may use an overflow chest) and returns once there is room.
 * "No match" uses vanilla's own check, which Feature 1 (bundle contents) already extends, so bundles count the same way.
 * Off in vanilla mode or with golem memory switched off.
 */
@Mixin(TransportItemsBetweenContainers.class)
public abstract class TransportItemsMemoryMixin {
	@Shadow private TransportItemsBetweenContainers.TransportItemTarget target;
	@Shadow private AABB getTargetSearchArea(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private static Set<GlobalPos> getVisitedPositions(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private static Set<GlobalPos> getUnreachablePositions(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private static boolean hasItemMatchingHandItem(PathfinderMob body, Container container) { throw new AssertionError(); }
	@Shadow private TransportItemsBetweenContainers.TransportItemTarget isTargetValidToPick(PathfinderMob body, Level level, BlockEntity blockEntity,
		Set<GlobalPos> visited, Set<GlobalPos> unreachable, AABB searchArea) { throw new AssertionError(); }

	/** What the golem was carrying and where it was heading when the put-down started (vanilla clears the target during it). */
	@Unique private Item bundlerefs$item;
	@Unique private BlockPos bundlerefs$pos;
	/** The container already matched the item (it holds it, or a bundle lists it) before the put-down, so it is a real home, not just an empty chest. */
	@Unique private boolean bundlerefs$matched;

	/** The golem's memory map, or null when the feature is off or the mob is not a copper golem. */
	@Unique
	private static Map<Item, GlobalPos> bundlerefs$memoryOf(PathfinderMob body) {
		if (BundleRefsConfig.vanilla() || !BundleRefsConfig.memory()) return null;
		return body instanceof GolemMemory m ? m.bundlerefs$memory() : null;
	}

	/**
	 * Before vanilla's search: a delivering golem tries its remembered chest for the item first, then its overflow chest for
	 * the item (so an item with no home does not make it try every chest). If neither works, vanilla searches as usual.
	 */
	@Inject(method = "getTransportTarget", at = @At("HEAD"), cancellable = true)
	private void bundlerefs$rememberedTarget(ServerLevel level, PathfinderMob body,
			CallbackInfoReturnable<Optional<TransportItemsBetweenContainers.TransportItemTarget>> cir) {
		Map<Item, GlobalPos> memory = bundlerefs$memoryOf(body);
		if (memory == null || body.getMainHandItem().isEmpty()) return; // only deliveries
		Item carried = body.getMainHandItem().getItem();
		Map<Item, GlobalPos> overflow = ((GolemMemory) body).bundlerefs$overflow();

		GlobalPos home = memory.get(carried);
		if (home != null) {
			if (bundlerefs$isGone(level, home)) memory.remove(carried); // the container was broken
			else {
				// Full right now: skip it for this trip but KEEP the entry, so the golem comes back once there is room again.
				TransportItemsBetweenContainers.TransportItemTarget candidate = bundlerefs$candidate(level, body, home);
				if (candidate != null && bundlerefs$hasRoom(candidate.getBlockEntityContainer(level), body.getMainHandItem())) { cir.setReturnValue(Optional.of(candidate)); return; }
			}
		}

		GlobalPos spill = overflow.get(carried);
		if (spill == null) return;
		if (bundlerefs$isGone(level, spill)) { overflow.remove(carried); return; }
		TransportItemsBetweenContainers.TransportItemTarget candidate = bundlerefs$candidate(level, body, spill);
		if (candidate == null) return; // not usable this trip (already tried, out of range, locked): keep it, vanilla searches
		Container container = candidate.getBlockEntityContainer(level);
		// An overflow chest only takes the item while it is empty or holds it (vanilla's own rule) and has room; otherwise it is no overflow chest any more.
		if ((container.isEmpty() || hasItemMatchingHandItem(body, container)) && bundlerefs$hasRoom(container, body.getMainHandItem())) cir.setReturnValue(Optional.of(candidate));
		else overflow.remove(carried);
	}

	/** The position is in this level and its chunk is loaded, so looking at it never loads a chunk. */
	@Unique
	private static boolean bundlerefs$loaded(ServerLevel level, GlobalPos pos) {
		return pos.dimension().equals(level.dimension())
			&& level.hasChunk(SectionPos.blockToSectionCoord(pos.pos().getX()), SectionPos.blockToSectionCoord(pos.pos().getZ()));
	}

	/** The block entity at a remembered position is missing (the chest was broken). False for another dimension or an unloaded chunk. */
	@Unique
	private static boolean bundlerefs$isGone(ServerLevel level, GlobalPos pos) {
		return bundlerefs$loaded(level, pos) && level.getBlockEntity(pos.pos()) == null;
	}

	/** The target for a remembered position if vanilla's own validity test accepts it (range, wanted block, not yet visited, not locked), else null. */
	@Unique
	private TransportItemsBetweenContainers.TransportItemTarget bundlerefs$candidate(ServerLevel level, PathfinderMob body, GlobalPos pos) {
		if (!bundlerefs$loaded(level, pos)) return null;
		BlockEntity be = level.getBlockEntity(pos.pos());
		if (be == null) return null;
		return isTargetValidToPick(body, level, be, getVisitedPositions(body), getUnreachablePositions(body), getTargetSearchArea(body));
	}

	/** Same slot rule as vanilla's put-down: an empty slot, or a stack of the same item with space left. */
	@Unique
	private static boolean bundlerefs$hasRoom(Container container, ItemStack carried) {
		for (ItemStack stack : container) {
			if (stack.isEmpty() || (ItemStack.isSameItemSameComponents(stack, carried) && stack.getCount() < stack.getMaxStackSize())) return true;
		}
		return false;
	}

	/**
	 * A golem with an item in its hand has arrived at a chest (pick-up visits with an empty hand are ignored: copper chests
	 * are sources, not homes). Vanilla calls this twice per visit; both steps below are safe to repeat.
	 *  - Forget: if the chest is the remembered one for the item and no longer matches it (nothing of it inside, no bundle
	 *    listing it), the entry is dropped. An empty container does not count as a match, even though vanilla would still
	 *    accept the item there. Vanilla then carries on as usual.
	 *  - Learn: the chest's bundle labels (also when it refuses what the golem carries) become the chest for each listed
	 *    item the golem has none for yet.
	 */
	@Inject(method = "doReachedTargetInteraction", at = @At("HEAD"))
	private void bundlerefs$onArrival(PathfinderMob body, Container container,
			BiConsumer<PathfinderMob, Container> onPickupSuccess, BiConsumer<PathfinderMob, Container> onPickupFailure,
			BiConsumer<PathfinderMob, Container> onPlaceSuccess, BiConsumer<PathfinderMob, Container> onPlaceFailure, CallbackInfo ci) {
		Map<Item, GlobalPos> memory = bundlerefs$memoryOf(body);
		if (memory == null || target == null || body.getMainHandItem().isEmpty()) return;
		Item carried = body.getMainHandItem().getItem();
		GlobalPos here = new GlobalPos(body.level().dimension(), target.pos());
		if (here.equals(memory.get(carried)) && !hasItemMatchingHandItem(body, container)) memory.remove(carried);
		Map<Item, GlobalPos> overflow = ((GolemMemory) body).bundlerefs$overflow();
		for (Item labelled : GolemMemory.labelsOf(container)) {
			memory.putIfAbsent(labelled, here);
			overflow.remove(labelled); // it has a chest now
		}
	}

	@Inject(method = "putDownItem", at = @At("HEAD"))
	private void bundlerefs$beforePutDown(PathfinderMob body, Container container, CallbackInfo ci) {
		bundlerefs$item = body.getMainHandItem().getItem();
		bundlerefs$pos = target == null ? null : target.pos();
		bundlerefs$matched = hasItemMatchingHandItem(body, container);
	}

	/**
	 * Everything delivered into a container that matched the item: remember it, but never replace an existing entry. An
	 * overflow chest (accepted only because it was empty) is never remembered, and one used while the real chest is full
	 * does not take over; a refusal (see above) is the only thing that clears an entry.
	 */
	@Inject(method = "putDownItem", at = @At("RETURN"))
	private void bundlerefs$afterPutDown(PathfinderMob body, Container container, CallbackInfo ci) {
		Map<Item, GlobalPos> memory = bundlerefs$memoryOf(body);
		if (memory == null || bundlerefs$item == null || bundlerefs$pos == null) return;
		if (body.getMainHandItem().isEmpty()) {
			Map<Item, GlobalPos> overflow = ((GolemMemory) body).bundlerefs$overflow();
			GlobalPos here = new GlobalPos(body.level().dimension(), bundlerefs$pos);
			if (here.equals(overflow.get(bundlerefs$item))) {
				// Its overflow chest again. By now that chest holds the item loose, so it would count as a match: it must
				// stay an overflow chest, or /bundlerefs golem refresh could not undo it.
			} else if (bundlerefs$matched) {
				memory.putIfAbsent(bundlerefs$item, here);
				overflow.remove(bundlerefs$item);
			} else if (!memory.containsKey(bundlerefs$item)) {
				overflow.put(bundlerefs$item, here); // taken only because the chest was empty: remember it as this item's overflow chest
			}
		}
		bundlerefs$item = null;
		bundlerefs$pos = null;
	}
}
