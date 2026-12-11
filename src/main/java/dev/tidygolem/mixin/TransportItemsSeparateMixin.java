package dev.tidygolem.mixin;

import dev.tidygolem.TidyGolemConfig;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Optional setting (off by default): golems keep bundles and shulker boxes apart from everything else. They still pick them
 * up (so a copper chest empties, which matters to comparators on it), but put them only into an empty container, so a
 * carried one never turns a chest of other items into a labelled chest. The golem walks to no other container while
 * carrying one, and keeps hold of it until it finds an empty one. Golem memory is not used for them (see
 * {@link TransportItemsMemoryMixin}). Off in vanilla mode.
 */
@Mixin(TransportItemsBetweenContainers.class)
public abstract class TransportItemsSeparateMixin {
	@Shadow private AABB getTargetSearchArea(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private int getHorizontalSearchDistance(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private static Set<GlobalPos> getVisitedPositions(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private static Set<GlobalPos> getUnreachablePositions(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private TransportItemsBetweenContainers.TransportItemTarget isTargetValidToPick(PathfinderMob body, Level level, BlockEntity blockEntity,
		Set<GlobalPos> visited, Set<GlobalPos> unreachable, AABB searchArea) { throw new AssertionError(); }

	@Inject(method = "matchesLeavingItemsRequirement", at = @At("HEAD"), cancellable = true)
	private static void tidygolem$onlyIntoAnEmptyContainer(PathfinderMob body, Container container, CallbackInfoReturnable<Boolean> cir) {
		if (TidyGolemConfig.keepsApart(body.getMainHandItem())) cir.setReturnValue(container.isEmpty());
	}

	/**
	 * Replaces the whole search for such a golem (chests and, with their switches on, barrels and placed shulker boxes): the
	 * closest empty container.
	 */
	@Inject(method = "getTransportTarget", at = @At("HEAD"), cancellable = true)
	private void tidygolem$searchForAnEmptyContainer(ServerLevel level, PathfinderMob body,
			CallbackInfoReturnable<Optional<TransportItemsBetweenContainers.TransportItemTarget>> cir) {
		if (!TidyGolemConfig.keepsApart(body.getMainHandItem())) return;
		AABB area = getTargetSearchArea(body);
		Set<GlobalPos> visited = getVisitedPositions(body), unreachable = getUnreachablePositions(body);
		TransportItemsBetweenContainers.TransportItemTarget closest = null;
		double closestDistance = Double.MAX_VALUE;
		for (ChunkPos chunkPos : ChunkPos.rangeClosed(ChunkPos.containing(body.blockPosition()), Math.floorDiv(getHorizontalSearchDistance(body), 16) + 1).toList()) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z());
			if (chunk == null) continue;
			for (BlockEntity be : chunk.getBlockEntities().values()) {
				TransportItemsBetweenContainers.TransportItemTarget candidate = isTargetValidToPick(body, level, be, visited, unreachable, area);
				if (candidate == null || !candidate.getBlockEntityContainer(level).isEmpty()) continue;
				double distance = be.getBlockPos().distToCenterSqr(body.position());
				if (distance < closestDistance) { closest = candidate; closestDistance = distance; }
			}
		}
		cir.setReturnValue(Optional.ofNullable(closest));
	}
}
