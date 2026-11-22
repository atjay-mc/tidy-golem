package dev.bundlerefs;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * config/bundlerefs.json (also editable in Mod Menu):
 *  - "vanillaMode": false (default). If true the mod does nothing: golems behave exactly like vanilla.
 *  - "mode": "add" (default) bundle items count in addition to the container's items;
 *            "strict" a container holding a non-empty bundle accepts ONLY what the bundle lists (allow-list).
 *  - "golemsUseBarrels": false (default). Golems can deliver into barrels (vanilla: chests and trapped chests only).
 *  - "golemsUseShulkerBoxes": false (default). Golems can deliver into placed shulker boxes.
 *  - "golemMemory": true (default). Each golem remembers, per item, the container it last delivered to and goes there first.
 * Changes made in Mod Menu apply immediately to a singleplayer world; on a dedicated server the server's file decides.
 */
public final class BundleRefsConfig {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("bundlerefs.json");
	private static volatile boolean vanilla, strict, barrels, shulkerBoxes, memory = true;

	static {
		try {
			if (Files.exists(FILE)) {
				JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
				vanilla = o.has("vanillaMode") && o.get("vanillaMode").getAsBoolean();
				strict = o.has("mode") && o.get("mode").getAsString().equalsIgnoreCase("strict");
				barrels = o.has("golemsUseBarrels") && o.get("golemsUseBarrels").getAsBoolean();
				shulkerBoxes = o.has("golemsUseShulkerBoxes") && o.get("golemsUseShulkerBoxes").getAsBoolean();
				memory = !o.has("golemMemory") || o.get("golemMemory").getAsBoolean(); // on unless switched off
			} else {
				save();
			}
		} catch (Exception e) {
			// Unreadable file: keep the defaults.
		}
	}

	private BundleRefsConfig() {}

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
			Files.writeString(FILE, o.toString());
		} catch (Exception ignored) {}
	}
}
