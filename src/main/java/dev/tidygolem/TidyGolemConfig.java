package dev.tidygolem;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * config/tidygolem.json (also editable in Mod Menu):
 *  - "vanillaMode": false (default). If true the mod does nothing: golems behave exactly like vanilla.
 *  - "golemsUseBarrels": false (default). Golems can deliver into barrels (vanilla: chests and trapped chests only).
 *  - "golemsUseShulkerBoxes": false (default). Golems can deliver into placed shulker boxes.
 *  - "golemMemory": true (default). Each golem remembers, per item, the container it last delivered to and goes there first.
 *  - "golemsSeparateBundlesAndShulkerBoxes": false (default). Golems put bundles and shulker boxes, filled or empty, only
 *    into empty containers.
 * Changes made in Mod Menu apply immediately to a singleplayer world; on a dedicated server the server's file decides.
 */
public final class TidyGolemConfig {
	private static final Logger LOGGER = LoggerFactory.getLogger("tidygolem");
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("tidygolem.json");
	/** The file this mod used before it was renamed (1.1.0 and earlier): read once when there is no new file, then saved under the new name. */
	private static final Path OLD_FILE = FabricLoader.getInstance().getConfigDir().resolve("bundlerefs.json");
	private static volatile boolean vanilla, barrels, shulkerBoxes, separatePacked, memory = true;

	static {
		try {
			Path source = Files.exists(FILE) ? FILE : OLD_FILE;
			if (Files.exists(source)) {
				JsonObject o = JsonParser.parseString(Files.readString(source)).getAsJsonObject();
				vanilla = o.has("vanillaMode") && o.get("vanillaMode").getAsBoolean();
				barrels = o.has("golemsUseBarrels") && o.get("golemsUseBarrels").getAsBoolean();
				shulkerBoxes = o.has("golemsUseShulkerBoxes") && o.get("golemsUseShulkerBoxes").getAsBoolean();
				memory = !o.has("golemMemory") || o.get("golemMemory").getAsBoolean(); // on unless switched off
				separatePacked = o.has("golemsSeparateBundlesAndShulkerBoxes") && o.get("golemsSeparateBundlesAndShulkerBoxes").getAsBoolean();
				boolean wasBundleOnly = o.has("mode") && o.get("mode").getAsString().equalsIgnoreCase("strict");
				if (wasBundleOnly) {
					LOGGER.warn("Bundle only mode has been removed: chests with a bundle accept their loose items again. For a chest that takes only listed items, put a filled shulker box in it.");
				}
				// Carries old settings over to the new file; saving also drops the removed "mode" entry, so the warning shows once.
				if (source == OLD_FILE || wasBundleOnly) save();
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
	public static boolean barrels() { return barrels; }
	public static boolean shulkerBoxes() { return shulkerBoxes; }
	public static boolean memory() { return memory; }
	public static boolean separateBundlesAndShulkerBoxes() { return separatePacked; }

	/** Does a golem carrying this stack keep it apart from other items? (The setting is on and it is a bundle or a shulker box.) */
	public static boolean keepsApart(ItemStack carried) {
		return !vanilla && separatePacked && GolemMemory.isBundleOrShulkerBox(carried);
	}

	public static void set(boolean vanillaMode, boolean useBarrels, boolean useShulkerBoxes, boolean golemMemory, boolean separateBundlesAndShulkerBoxes) {
		separatePacked = separateBundlesAndShulkerBoxes;
		vanilla = vanillaMode;
		barrels = useBarrels;
		shulkerBoxes = useShulkerBoxes;
		memory = golemMemory;
		save();
	}

	private static void save() {
		try {
			JsonObject o = new JsonObject();
			o.addProperty("vanillaMode", vanilla);
			o.addProperty("golemsUseBarrels", barrels);
			o.addProperty("golemsUseShulkerBoxes", shulkerBoxes);
			o.addProperty("golemMemory", memory);
			o.addProperty("golemsSeparateBundlesAndShulkerBoxes", separatePacked);
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, o.toString());
		} catch (Exception e) {
			LOGGER.warn("Could not save the Tidy Golem config to {}", FILE, e);
		}
	}
}
