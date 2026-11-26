package dev.tidygolem;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/**
 * Entry point. All behavior lives in the mixins; the only things registered are the /tidygolem commands and the server
 * start / stop hooks that load and drop the pause zones. Nothing is written to the game's own world data, so the mod can
 * still be removed safely.
 */
public class TidyGolem implements ModInitializer {
	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> TidyGolemCommand.register(dispatcher, registryAccess));
		ServerLifecycleEvents.SERVER_STARTED.register(TidyGolemZones::load);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> TidyGolemZones.unload());
	}
}
