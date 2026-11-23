package dev.tidygolem;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * config/tidygolem.json (also editable in Mod Menu):
 *  - "vanillaMode": false (default). If true the mod does nothing: golems behave exactly like vanilla.
 *  - "mode": "add" (default) bundle items count in addition to the container's items;
 *            "strict" a container holding a non-empty bundle accepts ONLY what the bundle lists (allow-list).
 *  - "golemsUseBarrels": false (default). Golems can deliver into barrels (vanilla: chests and trapped chests only).
 *  - "golemsUseShulkerBoxes": false (default). Golems can deliver into placed shulker boxes.
 *  - "golemMemory": true (default). Each golem remembers, per item, the container it last delivered to and goes there first.
 * Changes made in Mod Menu apply immediately to a singleplayer world; on a dedicated server the server's file decides.
 */
public final class TidyGolemConfig {
	private static final Logger LOGGER = LoggerFactory.getLogger("tidygolem");
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("tidygolem.json");
	/** The file this mod used before it was renamed (1.1.0 and earlier): read once when there is no new file, then saved under the new name. */
	private static final Path OLD_FILE = FabricLoader.getInstance().getConfigDir().resolve("bundlerefs.json");
	private static volatile boolean vanilla, strict, barrels, shulkerBoxes, memory = true;

	static {
		try {
			Path source = Files.exists(FILE) ? FILE : OLD_FILE;
			if (Files.exists(source)) {
				JsonObject o = JsonParser.parseString(Files.readString(source)).getAsJsonObject();
				vanilla = o.has("vanillaMode") && o.get("vanillaMode").getAsBoolean();
				strict = o.has("mode") && o.get("mode").getAsString().equalsIgnoreCase("strict");
				barrels = o.has("golemsUseBarrels") && o.get("golemsUseBarrels").getAsBoolean();
				shulkerBoxes = o.has("golemsUseShulkerBoxes") && o.get("golemsUseShulkerBoxes").getAsBoolean();
				memory = !o.has("golemMemory") || o.get("golemMemory").getAsBoolean(); // on unless switched off
				if (source == OLD_FILE) save(); // carry the old settings over to the new file
			} else {
				save();
			}
		} catch (Exception e) {
			// Unreadable file: keep the defaults, and say why (the old file is left as it is so it can be fixed by hand).
			LOGGER.warn("Could not read the Tidy Golem config, using the defaults", e);
		}
	}

	private TidyGolemConfig() {}

	/** Vanilla mode: the mod is soft-disabled and golems behave exactly like vanilla. */
	public static boolean vanilla() { return vanilla; }
	public static boolean strict() { return strict; }
	public static boolean barrels() { return barrels; }
	public static boolean shulkerBoxes() { return shulkerBoxes; }
	public static boolean memory() { return memory; }

	/** Sets the four original switches and leaves golem memory as it is. */
	public static void set(boolean vanillaMode, boolean strictMode, boolean useBarrels, boolean useShulkerBoxes) {
		set(vanillaMode, strictMode, useBarrels, useShulkerBoxes, memory);
	}

	public static void set(boolean vanillaMode, boolean strictMode, boolean useBarrels, boolean useShulkerBoxes, boolean golemMemory) {
		vanilla = vanillaMode;
		strict = strictMode;
		barrels = useBarrels;
		shulkerBoxes = useShulkerBoxes;
		memory = golemMemory;
		save();
	}

	private static void save() {
		try {
			JsonObject o = new JsonObject();
			o.addProperty("vanillaMode", vanilla);
			o.addProperty("mode", strict ? "strict" : "add");
			o.addProperty("golemsUseBarrels", barrels);
			o.addProperty("golemsUseShulkerBoxes", shulkerBoxes);
			o.addProperty("golemMemory", memory);
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, o.toString());
		} catch (Exception e) {
			LOGGER.warn("Could not save the Tidy Golem config to {}", FILE, e);
		}
	}
}
