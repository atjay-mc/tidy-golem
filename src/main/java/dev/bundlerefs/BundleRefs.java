package dev.bundlerefs;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/**
 * Entry point. All behavior lives in the mixins; the only things registered are the /bundlerefs commands and the server
 * start / stop hooks that load and drop the pause zones. Nothing is written to the game's own world data, so the mod can
 * still be removed safely.
 */
public class BundleRefs implements ModInitializer {
	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> BundleRefsCommand.register(dispatcher));
		ServerLifecycleEvents.SERVER_STARTED.register(BundleRefsZones::load);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BundleRefsZones.unload());
	}
}
