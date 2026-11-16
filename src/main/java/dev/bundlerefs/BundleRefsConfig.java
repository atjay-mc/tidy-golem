package dev.bundlerefs;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * config/bundlerefs.json (also editable in Mod Menu):
 *  - "vanillaMode": false (default). If true the mod does nothing (the two options below are ignored).
 *  - "mode": "add" (default) bundle items count in addition to the container's items;
 *            "strict" a container holding a non-empty bundle accepts ONLY what the bundle lists (allow-list).
 *  - "bundlesInShulkers": false (default). If true, bundles inside shulker boxes that sit in the container count too.
 * Changes made in Mod Menu apply immediately to a singleplayer world; on a dedicated server the server's file decides.
 */
public final class BundleRefsConfig {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("bundlerefs.json");
	private static volatile boolean vanilla, strict, bundlesInShulkers;

	static {
		try {
			if (Files.exists(FILE)) {
				JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
				vanilla = o.has("vanillaMode") && o.get("vanillaMode").getAsBoolean();
				strict = o.has("mode") && o.get("mode").getAsString().equalsIgnoreCase("strict");
				bundlesInShulkers = o.has("bundlesInShulkers") && o.get("bundlesInShulkers").getAsBoolean();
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
	public static boolean bundlesInShulkers() { return bundlesInShulkers; }

	public static void set(boolean vanillaMode, boolean strictMode, boolean inShulkers) {
		vanilla = vanillaMode;
		strict = strictMode;
		bundlesInShulkers = inShulkers;
		save();
	}

	private static void save() {
		try {
			JsonObject o = new JsonObject();
			o.addProperty("vanillaMode", vanilla);
			o.addProperty("mode", strict ? "strict" : "add");
			o.addProperty("bundlesInShulkers", bundlesInShulkers);
			Files.writeString(FILE, o.toString());
		} catch (Exception ignored) {}
	}
}
