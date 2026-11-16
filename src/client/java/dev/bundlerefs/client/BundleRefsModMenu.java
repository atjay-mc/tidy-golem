package dev.bundlerefs.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Adds the config button in Mod Menu (only loaded when Mod Menu is installed). */
public class BundleRefsModMenu implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return BundleRefsConfigScreen::new;
	}
}
