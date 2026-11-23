package dev.tidygolem;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The pause zones made by /tidygolem golem pause: named cubes (centre + radius, in one dimension). A copper golem standing
 * inside any zone does no transport work; it works again as soon as the zone is removed or the golem leaves it. Zones are
 * kept in memory while a server runs and saved to {@code <world>/data/tidygolem_zones.json} whenever they change (a plain
 * file, not game data, so removing the mod leaves nothing the game reads). Server thread only.
 */
public final class TidyGolemZones {
	/** A pause zone: the cube of 2 * radius blocks around (x, y, z) in the given dimension (like "minecraft:overworld"). */
	public record Zone(String name, String dimension, double x, double y, double z, int radius) {
		boolean contains(String dimensionId, Vec3 pos) {
			return dimension.equals(dimensionId) && Math.abs(pos.x - x) <= radius && Math.abs(pos.y - y) <= radius && Math.abs(pos.z - z) <= radius;
		}
	}

	private static final Logger LOGGER = LoggerFactory.getLogger("tidygolem");
	private static final List<Zone> ZONES = new ArrayList<>();
	private static Path file;

	private TidyGolemZones() {}

	/** Server start: reads the zones of this world (none if the file is missing or unreadable). */
	public static void load(MinecraftServer server) {
		ZONES.clear();
		file = server.getWorldPath(LevelResource.DATA).resolve("tidygolem_zones.json");
		// Zones saved before the rename (1.1.0 and earlier) are read from the old file name once, then saved under the new one.
		Path source = Files.exists(file) ? file : server.getWorldPath(LevelResource.DATA).resolve("bundlerefs_zones.json");
		try {
			if (!Files.exists(source)) return;
			for (JsonElement e : JsonParser.parseString(Files.readString(source)).getAsJsonArray()) {
				try { // a bad entry is skipped on its own, so it cannot take the other zones with it
					JsonObject o = e.getAsJsonObject();
					ZONES.add(new Zone(o.get("name").getAsString(), o.get("dimension").getAsString(),
						o.get("x").getAsDouble(), o.get("y").getAsDouble(), o.get("z").getAsDouble(), o.get("radius").getAsInt()));
				} catch (Exception bad) {
					LOGGER.warn("Skipping an unreadable pause zone in {}", source, bad);
				}
			}
			// Even with no zones left: the new file then exists, so the old one is not read (and its bad entries not reported) again.
			if (source != file) save();
		} catch (Exception ex) {
			ZONES.clear(); // the file as a whole is unreadable: start without zones
			LOGGER.warn("Could not read the pause zones in {}", source, ex);
		}
	}

	/** Server stop: forget this world's zones so another world in the same game session starts clean. */
	public static void unload() {
		ZONES.clear();
		file = null;
	}

	public static List<Zone> all() { return List.copyOf(ZONES); }

	/** The first free name "pause-1", "pause-2", ... */
	public static String freeName() {
		for (int i = 1; ; i++) {
			String name = "pause-" + i;
			if (find(name) == null) return name;
		}
	}

	private static Zone find(String name) {
		for (Zone zone : ZONES) if (zone.name.equalsIgnoreCase(name)) return zone;
		return null;
	}

	/** Adds a zone; false if the name is taken. */
	public static boolean add(Zone zone) {
		if (find(zone.name) != null) return false;
		ZONES.add(zone);
		save();
		return true;
	}

	/** Removes the zone with that name; false if there is none. */
	public static boolean remove(String name) {
		Zone zone = find(name);
		if (zone == null) return false;
		ZONES.remove(zone);
		save();
		return true;
	}

	/** Removes every zone; returns how many there were. */
	public static int removeAll() {
		int count = ZONES.size();
		ZONES.clear();
		save();
		return count;
	}

	/** Is this entity inside any pause zone? (Called every tick for idle golems, so it stays a plain loop over a few zones.) */
	public static boolean isPaused(Entity entity) {
		if (ZONES.isEmpty()) return false;
		String dimension = entity.level().dimension().identifier().toString();
		for (Zone zone : ZONES) if (zone.contains(dimension, entity.position())) return true;
		return false;
	}

	private static void save() {
		if (file == null) return;
		try {
			JsonArray array = new JsonArray();
			for (Zone z : ZONES) {
				JsonObject o = new JsonObject();
				o.addProperty("name", z.name);
				o.addProperty("dimension", z.dimension);
				o.addProperty("x", z.x);
				o.addProperty("y", z.y);
				o.addProperty("z", z.z);
				o.addProperty("radius", z.radius);
				array.add(o);
			}
			Files.createDirectories(file.getParent()); // the world's data folder may not exist yet
			Files.writeString(file, array.toString());
		} catch (Exception e) {
			LOGGER.warn("Could not save the pause zones to {}: they stay active until the server stops but will be lost after that", file, e);
		}
	}
}
