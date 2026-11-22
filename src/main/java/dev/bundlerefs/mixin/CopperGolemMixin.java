package dev.bundlerefs.mixin;

import com.mojang.serialization.Codec;
import dev.bundlerefs.BundleRefsConfig;
import dev.bundlerefs.GolemMemory;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Golem memory storage: item type -> the container it belongs in, plus item type -> the overflow chest it goes to.
 * Saved in the golem's own data under "bundlerefs_memory" and "bundlerefs_overflow" (an unreadable or unknown entry just
 * means the golem starts with that part empty), and a player who sneaks and right-clicks with both hands empty clears both. All behaviour that uses the memory is in
 * {@link TransportItemsMemoryMixin}.
 */
@Mixin(CopperGolem.class)
public abstract class CopperGolemMixin implements GolemMemory {
	@Unique private static final String KEY = "bundlerefs_memory";
	@Unique private static final Codec<Map<Item, GlobalPos>> CODEC = Codec.unboundedMap(BuiltInRegistries.ITEM.byNameCodec(), GlobalPos.CODEC);
	@Unique private static final String OVERFLOW_KEY = "bundlerefs_overflow";
	@Unique private final Map<Item, GlobalPos> bundlerefs$memory = new HashMap<>();
	@Unique private final Map<Item, GlobalPos> bundlerefs$overflow = new HashMap<>();

	@Override
	public Map<Item, GlobalPos> bundlerefs$memory() { return bundlerefs$memory; }

	@Override
	public Map<Item, GlobalPos> bundlerefs$overflow() { return bundlerefs$overflow; }

	@Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
	private void bundlerefs$save(ValueOutput output, CallbackInfo ci) {
		if (!bundlerefs$memory.isEmpty()) output.store(KEY, CODEC, bundlerefs$memory);
		if (!bundlerefs$overflow.isEmpty()) output.store(OVERFLOW_KEY, CODEC, bundlerefs$overflow);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void bundlerefs$load(ValueInput input, CallbackInfo ci) {
		bundlerefs$memory.clear();
		bundlerefs$overflow.clear();
		input.read(KEY, CODEC).ifPresent(bundlerefs$memory::putAll);
		input.read(OVERFLOW_KEY, CODEC).ifPresent(bundlerefs$overflow::putAll);
	}

	/**
	 * Sneak + both hands empty clears the memory. It is handled here on both sides so vanilla's "take the held item" does not
	 * run for that click (un-sneak to take the item). Off in vanilla mode or with golem memory switched off.
	 */
	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void bundlerefs$clearMemory(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (BundleRefsConfig.vanilla() || !BundleRefsConfig.memory()) return;
		// Both hands empty: vanilla calls this once per hand, so checking only `hand` would also fire for an empty off hand while the main hand holds an item.
		if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return;
		if (((Entity) (Object) this).level().isClientSide()) { cir.setReturnValue(InteractionResult.SUCCESS); return; }
		bundlerefs$memory.clear();
		bundlerefs$overflow.clear();
		player.sendOverlayMessage(Component.literal("Golem memory cleared")); // no client lang file: the mod is server-side
		cir.setReturnValue(InteractionResult.SUCCESS_SERVER);
	}
}
