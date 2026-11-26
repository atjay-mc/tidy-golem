package dev.tidygolem.mixin;

import dev.tidygolem.GolemMemory;
import dev.tidygolem.TidyGolemConfig;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets copper golems deliver into barrels and placed shulker boxes (vanilla: only chests and trapped chests, and the
 * target search only looks at chest block entities). Pick-up stays at copper chests; only the DELIVERY side is widened,
 * and each container type has its own switch. The delivery check itself (bundle references) is in the other mixin.
 */
@Mixin(TransportItemsBetweenContainers.class)
public abstract class GolemContainerTargetsMixin {
	@Shadow private AABB getTargetSearchArea(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private int getHorizontalSearchDistance(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private static Set<GlobalPos> getVisitedPositions(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private static Set<GlobalPos> getUnreachablePositions(PathfinderMob mob) { throw new AssertionError(); }
	@Shadow private TransportItemsBetweenContainers.TransportItemTarget isTargetValidToPick(PathfinderMob body, Level level, BlockEntity blockEntity,
		Set<GlobalPos> visited, Set<GlobalPos> unreachable, AABB searchArea) { throw new AssertionError(); }

	private static boolean tidygolem$extraType(BlockState state) {
		if (TidyGolemConfig.vanilla()) return false;
		return (TidyGolemConfig.barrels() && state.is(Blocks.BARREL))
			|| (TidyGolemConfig.shulkerBoxes() && state.getBlock() instanceof ShulkerBoxBlock);
	}

	private static boolean tidygolem$extraEntity(BlockEntity be) {
		return (TidyGolemConfig.barrels() && be instanceof BarrelBlockEntity)
			|| (TidyGolemConfig.shulkerBoxes() && be instanceof ShulkerBoxBlockEntity);
	}

	/**
	 * A barrel / shulker box is a valid DESTINATION (a golem carrying something), never a pick-up source. A placed shulker box
	 * is none for a carried shulker box: vanilla's put-down would nest it, which the game otherwise forbids. Searches,
	 * remembered targets and the check during the walk all ask here.
	 */
	@Inject(method = "isWantedBlock", at = @At("RETURN"), cancellable = true)
	private void tidygolem$wantExtraDestinations(PathfinderMob mob, BlockState block, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValue() || mob.getMainHandItem().isEmpty() || !tidygolem$extraType(block)) return;
		if (block.getBlock() instanceof ShulkerBoxBlock && GolemMemory.isShulkerBox(mob.getMainHandItem())) return;
		cir.setReturnValue(true);
	}

	/** Vanilla's "blocked" test is for chests (a solid block above, a sitting cat); it would wrongly reject barrels. */
	@Inject(method = "isTargetBlocked", at = @At("HEAD"), cancellable = true)
	private void tidygolem$notBlocked(Level level, TransportItemsBetweenContainers.TransportItemTarget target, CallbackInfoReturnable<Boolean> cir) {
		if (!TidyGolemConfig.vanilla() && tidygolem$extraEntity(target.blockEntity())) cir.setReturnValue(false);
	}

	/** Vanilla's search loops over chest block entities only: look at barrels / shulker boxes too and keep the closest valid one. */
	@Inject(method = "getTransportTarget", at = @At("RETURN"), cancellable = true)
	private void tidygolem$searchExtraTargets(ServerLevel level, PathfinderMob body,
			CallbackInfoReturnable<Optional<TransportItemsBetweenContainers.TransportItemTarget>> cir) {
		if (TidyGolemConfig.vanilla() || body.getMainHandItem().isEmpty()) return; // only deliveries
		if (TidyGolemConfig.keepsApart(body.getMainHandItem())) return; // TransportItemsSeparateMixin does that whole search
		if (!TidyGolemConfig.barrels() && !TidyGolemConfig.shulkerBoxes()) return;
		AABB area = getTargetSearchArea(body);
		Set<GlobalPos> visited = getVisitedPositions(body), unreachable = getUnreachablePositions(body);
		TransportItemsBetweenContainers.TransportItemTarget best = cir.getReturnValue().orElse(null);
		double closest = best == null ? Float.MAX_VALUE : best.pos().distToCenterSqr(body.position());
		boolean changed = false;
		for (ChunkPos chunkPos : ChunkPos.rangeClosed(ChunkPos.containing(body.blockPosition()), Math.floorDiv(getHorizontalSearchDistance(body), 16) + 1).toList()) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z());
			if (chunk == null) continue;
			for (BlockEntity be : chunk.getBlockEntities().values()) {
				if (!tidygolem$extraEntity(be)) continue;
				BlockPos pos = be.getBlockPos();
				double distance = pos.distToCenterSqr(body.position());
				if (distance >= closest) continue;
				TransportItemsBetweenContainers.TransportItemTarget candidate = isTargetValidToPick(body, level, be, visited, unreachable, area);
				if (candidate != null) { best = candidate; closest = distance; changed = true; }
			}
		}
		if (changed) cir.setReturnValue(Optional.of(best));
	}
}
