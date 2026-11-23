package dev.tidygolem;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server commands (they work for players who don't have the mod installed). Radius is in blocks, default 16, up to 128,
 * and the area is a cube of 2 * radius blocks around the command's position. pause, resume and refresh need game master
 * permission (they change other players' golems or the world-wide zone list); clear and zones are open to everyone, like
 * the sneak + right-click clear. The old root /bundlerefs is kept as an alias of /tidygolem for now.
 *  - /tidygolem golem clear [radius]: one-off, clears the golem memory of every copper golem in the area (for golems you can't
 *    reach to sneak + right-click).
 *  - /tidygolem golem refresh [radius]: the golems there keep what they remember but forget their overflow chests, so on
 *    their next trips they check all the chests again (for when you added a chest an overflow item belongs in).
 *  - /tidygolem golem pause [radius] [name]: adds a named pause zone there; golems inside it do no work (e.g. during
 *    maintenance of a sorting system). Several zones can exist at once.
 *  - /tidygolem golem zones: lists the pause zones.
 *  - /tidygolem golem resume <name|all>: removes that zone (or every zone), so its golems work again.
 */
public final class TidyGolemCommand {
	private static final int DEFAULT_RADIUS = 16, MAX_RADIUS = 128;
	/** Game master permission (what vanilla's Commands.LEVEL_GAMEMASTERS was before 26.4 dropped that constant). */
	private static final PermissionCheck GAMEMASTER = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

	private TidyGolemCommand() {}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralCommandNode<CommandSourceStack> root = dispatcher.register(Commands.literal("tidygolem").then(Commands.literal("golem")
			.then(Commands.literal("clear")
				.executes(c -> clear(c, DEFAULT_RADIUS))
				.then(Commands.argument("radius", IntegerArgument.integer(1, MAX_RADIUS))
					.executes(c -> clear(c, IntegerArgument.getInteger(c, "radius")))))
			.then(Commands.literal("refresh").requires(Commands.hasPermission(GAMEMASTER))
				.executes(c -> refresh(c, DEFAULT_RADIUS))
				.then(Commands.argument("radius", IntegerArgument.integer(1, MAX_RADIUS))
					.executes(c -> refresh(c, IntegerArgument.getInteger(c, "radius")))))
			.then(Commands.literal("pause").requires(Commands.hasPermission(GAMEMASTER))
				.executes(c -> pause(c, DEFAULT_RADIUS, null))
				.then(Commands.argument("radius", IntegerArgument.integer(1, MAX_RADIUS))
					.executes(c -> pause(c, IntegerArgument.getInteger(c, "radius"), null))
					.then(Commands.argument("name", StringArgument.word())
						.executes(c -> pause(c, IntegerArgument.getInteger(c, "radius"), StringArgument.getString(c, "name"))))))
			.then(Commands.literal("zones").executes(TidyGolemCommand::zones))
			.then(Commands.literal("resume").requires(Commands.hasPermission(GAMEMASTER))
				.then(Commands.argument("name", StringArgument.word())
					.suggests(SuggestionProviders.serverOnly((server, c, b) -> suggestZones(b)))
					.executes(c -> resume(c, StringArgument.getString(c, "name")))))));
		// The name before the rename (1.1.0 and earlier): command blocks, functions and scripts that still call it keep working.
		dispatcher.register(Commands.literal("bundlerefs").redirect(root));
	}

	/** Tab completion for resume: the zone names plus "all", filtered by what was typed. 26.4 only accepts custom suggestions registered through SuggestionProviders.serverOnly. */
	private static CompletableFuture<Suggestions> suggestZones(SuggestionsBuilder builder) {
		String typed = builder.getRemainingLowerCase();
		for (String name : zoneNames()) if (name.toLowerCase().startsWith(typed)) builder.suggest(name);
		return builder.buildFuture();
	}

	private static List<String> zoneNames() {
		List<String> names = new ArrayList<>(TidyGolemZones.all().stream().map(TidyGolemZones.Zone::name).toList());
		names.add("all");
		return names;
	}

	private static int clear(CommandContext<CommandSourceStack> context, int radius) {
		CommandSourceStack source = context.getSource();
		int cleared = clearNear(source.getLevel(), source.getPosition(), radius);
		source.sendSuccess(() -> Component.literal("Cleared the memory of " + cleared + " copper golem(s) within " + radius + " blocks"), false);
		return cleared;
	}

	private static int refresh(CommandContext<CommandSourceStack> context, int radius) {
		CommandSourceStack source = context.getSource();
		int forgotten = refreshNear(source.getLevel(), source.getPosition(), radius);
		source.sendSuccess(() -> Component.literal("Refreshed golems within " + radius + " blocks: forgot " + forgotten + " overflow chest(s); those items check all the chests again"), false);
		return forgotten;
	}

	private static int pause(CommandContext<CommandSourceStack> context, int radius, String requestedName) {
		CommandSourceStack source = context.getSource();
		String name = requestedName == null ? TidyGolemZones.freeName() : requestedName;
		if (name.equalsIgnoreCase("all")) { // "resume all" removes every zone, so a zone cannot use that name
			source.sendFailure(Component.literal("\"all\" is reserved, pick another name"));
			return 0;
		}
		Vec3 pos = source.getPosition();
		String dimension = source.getLevel().dimension().identifier().toString();
		if (!TidyGolemZones.add(new TidyGolemZones.Zone(name, dimension, pos.x, pos.y, pos.z, radius))) {
			source.sendFailure(Component.literal("A pause zone named " + name + " already exists (see /tidygolem golem zones)"));
			return 0;
		}
		source.sendSuccess(() -> Component.literal("Pause zone " + name + " added: golems within " + radius + " blocks stop working. Remove it with /tidygolem golem resume " + name), true);
		return 1;
	}

	private static int zones(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		List<TidyGolemZones.Zone> zones = TidyGolemZones.all();
		if (zones.isEmpty()) {
			source.sendSuccess(() -> Component.literal("No pause zones"), false);
			return 0;
		}
		for (TidyGolemZones.Zone z : zones) {
			source.sendSuccess(() -> Component.literal(String.format("%s: %s at %.0f %.0f %.0f, radius %d", z.name(), z.dimension(), z.x(), z.y(), z.z(), z.radius())), false);
		}
		return zones.size();
	}

	private static int resume(CommandContext<CommandSourceStack> context, String name) {
		CommandSourceStack source = context.getSource();
		if (name.equalsIgnoreCase("all")) {
			int removed = TidyGolemZones.removeAll();
			source.sendSuccess(() -> Component.literal("Removed " + removed + " pause zone(s)"), true);
			return removed;
		}
		if (!TidyGolemZones.remove(name)) {
			source.sendFailure(Component.literal("No pause zone named " + name + " (see /tidygolem golem zones)"));
			return 0;
		}
		source.sendSuccess(() -> Component.literal("Pause zone " + name + " removed"), true);
		return 1;
	}

	/** The copper golems in a cube of 2 * radius blocks around the position. */
	private static List<CopperGolem> golemsNear(ServerLevel level, Vec3 center, int radius) {
		return level.getEntitiesOfClass(CopperGolem.class, AABB.ofSize(center, 2.0 * radius, 2.0 * radius, 2.0 * radius));
	}

	/** Clears the memory (homes and overflow chests) of the copper golems near the position; returns how many golems were cleared. */
	public static int clearNear(ServerLevel level, Vec3 center, int radius) {
		int cleared = 0;
		for (CopperGolem golem : golemsNear(level, center, radius)) {
			if (golem instanceof GolemMemory memory) {
				memory.tidygolem$memory().clear();
				memory.tidygolem$overflow().clear();
				cleared++;
			}
		}
		return cleared;
	}

	/**
	 * The copper golems near the position forget their overflow chests and keep their homes, so an item that was going
	 * to an overflow chest is searched for again (and learned from any labelled chest the golem opens). Returns how many
	 * overflow chests were forgotten in total.
	 */
	public static int refreshNear(ServerLevel level, Vec3 center, int radius) {
		int forgotten = 0;
		for (CopperGolem golem : golemsNear(level, center, radius)) {
			if (golem instanceof GolemMemory memory) {
				forgotten += memory.tidygolem$overflow().size();
				memory.tidygolem$overflow().clear();
			}
		}
		return forgotten;
	}
}
