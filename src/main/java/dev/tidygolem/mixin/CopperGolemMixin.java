package dev.tidygolem.mixin;

import com.mojang.serialization.Codec;
import dev.tidygolem.TidyGolemConfig;
import dev.tidygolem.GolemMemory;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 * Golem memory storage: item type -> the container it belongs in, item type -> the overflow chest it goes to, and item
 * type -> every chest that has been its overflow chest.
 * Saved in the golem's own data under "tidygolem_memory", "tidygolem_overflow" and "tidygolem_past_overflow" (an
 * unreadable or unknown entry just means the golem starts with that part empty). The keys of 1.1.0 and earlier ("bundlerefs_memory", "bundlerefs_overflow")
 * are still read when the new ones are missing. A player who sneaks and right-clicks with both hands empty clears it all.
 * All behaviour that uses the memory is in {@link TransportItemsMemoryMixin}.
 */
@Mixin(CopperGolem.class)
public abstract class CopperGolemMixin implements GolemMemory {
	@Unique private static final String KEY = "tidygolem_memory";
	@Unique private static final Codec<Map<Item, GlobalPos>> CODEC = Codec.unboundedMap(BuiltInRegistries.ITEM.byNameCodec(), GlobalPos.CODEC);
	@Unique private static final String OVERFLOW_KEY = "tidygolem_overflow";
	@Unique private static final String OLD_KEY = "bundlerefs_memory", OLD_OVERFLOW_KEY = "bundlerefs_overflow";
	@Unique private final Map<Item, GlobalPos> tidygolem$memory = new HashMap<>();
	@Unique private final Map<Item, GlobalPos> tidygolem$overflow = new HashMap<>();
	@Unique private static final String PAST_OVERFLOW_KEY = "tidygolem_past_overflow";
	@Unique private static final Codec<Map<Item, Set<GlobalPos>>> PAST_CODEC = Codec.unboundedMap(BuiltInRegistries.ITEM.byNameCodec(),
		GlobalPos.CODEC.listOf().<Set<GlobalPos>>xmap(HashSet::new, List::copyOf));
	@Unique private final Map<Item, Set<GlobalPos>> tidygolem$pastOverflow = new HashMap<>();

	@Override
	public Map<Item, GlobalPos> tidygolem$memory() { return tidygolem$memory; }

	@Override
	public Map<Item, GlobalPos> tidygolem$overflow() { return tidygolem$overflow; }

	@Override
	public Map<Item, Set<GlobalPos>> tidygolem$pastOverflow() { return tidygolem$pastOverflow; }

	@Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
	private void tidygolem$save(ValueOutput output, CallbackInfo ci) {
		if (!tidygolem$memory.isEmpty()) output.store(KEY, CODEC, tidygolem$memory);
		if (!tidygolem$overflow.isEmpty()) output.store(OVERFLOW_KEY, CODEC, tidygolem$overflow);
		if (!tidygolem$pastOverflow.isEmpty()) output.store(PAST_OVERFLOW_KEY, PAST_CODEC, tidygolem$pastOverflow);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
	private void tidygolem$load(ValueInput input, CallbackInfo ci) {
		tidygolem$memory.clear();
		tidygolem$overflow.clear();
		// The old keys (1.1.0 and earlier) are read when the new ones are missing; the next save writes the new ones only.
		input.read(KEY, CODEC).or(() -> input.read(OLD_KEY, CODEC)).ifPresent(tidygolem$memory::putAll);
		input.read(OVERFLOW_KEY, CODEC).or(() -> input.read(OLD_OVERFLOW_KEY, CODEC)).ifPresent(tidygolem$overflow::putAll);
		tidygolem$pastOverflow.clear();
		input.read(PAST_OVERFLOW_KEY, PAST_CODEC).ifPresent(tidygolem$pastOverflow::putAll);
		// data from before the history existed: the overflow chests it knows are the first entries
		tidygolem$overflow.forEach((item, chest) -> tidygolem$pastOverflow.computeIfAbsent(item, key -> new HashSet<>()).add(chest));
	}

	/**
	 * Sneak + both hands empty clears the memory. It is handled here on both sides so vanilla's "take the held item" does not
	 * run for that click (un-sneak to take the item). Off in vanilla mode or with golem memory switched off.
	 */
	@Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
	private void tidygolem$clearMemory(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (TidyGolemConfig.vanilla() || !TidyGolemConfig.memory()) return;
		// Both hands empty: vanilla calls this once per hand, so checking only `hand` would also fire for an empty off hand while the main hand holds an item.
		if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return;
		if (((Entity) (Object) this).level().isClientSide()) { cir.setReturnValue(InteractionResult.SUCCESS); return; }
		tidygolem$memory.clear();
		tidygolem$overflow.clear();
		tidygolem$pastOverflow.clear();
		player.sendOverlayMessage(Component.literal("Golem memory cleared")); // no client lang file: the mod is server-side
		cir.setReturnValue(InteractionResult.SUCCESS_SERVER);
	}
}
