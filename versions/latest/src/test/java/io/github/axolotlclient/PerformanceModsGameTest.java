/*
 * Copyright © 2026 moehreag <moehreag@gmail.com> & Contributors
 *
 * This file is part of AxolotlClient.
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 *
 * For more information, see the LICENSE file.
 */

package io.github.axolotlclient;

import io.github.axolotlclient.imperium.performance.PerformanceMod;
import io.github.axolotlclient.imperium.performance.PerformanceMods;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The performance layer's mod-detection foundation (issue #187), read from the real
 * running client: the snapshot {@link PerformanceMods#init} took at client init must
 * match what FabricLoader reports for every known mod id, and the ownership state must
 * be readable from the config/menu path (the config's own limiter option carries the
 * applied ownership, which on a bare gametest environment is "owned").
 */
public class PerformanceModsGameTest implements FabricClientGameTest {

	/** The ownership table's rows plus a few options that have no duplicate at all. */
	private static final String[] OWNERSHIP_KEYS = {
		"limiter", "background_fps", "afk_fps", "afk_delay", "long_afk_fps", "long_afk_delay",
		"hide_hoppers", "disable_tnt_flash", "hud_frame_limit", "text_render_distance"
	};

	@Override
	public void runTest(ClientGameTestContext context) {
		GametestBookkeeping.executed(getClass().getSimpleName());

		// The init-time snapshot agrees with the loader on every known id. In the gametest
		// environment none of the perf mods is loaded, so both sides report false — but the
		// comparison itself is the rule; with any of these mods installed, both sides flip.
		for (PerformanceMod mod : PerformanceMod.values()) {
			boolean loaderSays = FabricLoader.getInstance().isModLoaded(mod.getModId());
			check(PerformanceMods.isModLoaded(mod) == loaderSays,
				"snapshot disagrees with FabricLoader for " + mod.getModId());
		}

		// From the config/menu path: no perf mod is loaded here, so every performance
		// option is owned and the limiter carries no force-off.
		for (String key : OWNERSHIP_KEYS) {
			check(PerformanceMods.isOwned(key), key + " should be owned in the bare environment");
		}
		check(!AxolotlClient.config().frameLimiter.isForceOff(),
			"the limiter option must not be force-off while no duplicate mod is loaded");
		check(!PerformanceMods.isIrisLoaded(), "no Iris in the bare environment");
		check(!PerformanceMods.getShadersActive(), "shadersActive defaults false");
	}

	static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
