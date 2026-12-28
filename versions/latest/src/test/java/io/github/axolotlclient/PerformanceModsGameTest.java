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
 */

package io.github.axolotlclient;

import java.util.HashSet;

import io.github.axolotlclient.AxolotlClient;
import io.github.axolotlclient.AxolotlClientConfigCommon;
import io.github.axolotlclient.AxolotlClientConfig.impl.options.IntegerOption;
import io.github.axolotlclient.imperium.performance.PerformanceMods;
import io.github.axolotlclient.util.options.ForceableBooleanOption;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Pins the mod-detection layer (issue #187): the runtime snapshot must match
 * FabricLoader.isModLoaded for every supported perf mod id, the ownership view must
 * report the options owned in the gametest environment (no perf mod is loaded there),
 * and the handled-by mapping (hide_distant_entities / entity_render_distance handled
 * by EntityCulling; entity_render_distance is exposed as handled but not force-off)
 * must be exposed through the pure ownership function.
 */
public class PerformanceModsGameTest implements FabricClientGameTest {

	private static final String[] SUPPORTED_MOD_IDS = {
		"sodium", "lithium", "entityculling", "immediatelyfast", "modernfix", "sodium-extra", "iris"
	};

	@Override
	public void runTest(ClientGameTestContext context) {
		GametestBookkeeping.executed(getClass().getSimpleName());

		testSnapshotMatchesFabricLoader();
		testOwnershipPure();
		testOwnershipHandledByEntityCulling();
		testConfigPathOptions();
	}

	private void testSnapshotMatchesFabricLoader() {
		for (String id : SUPPORTED_MOD_IDS) {
			check(FabricLoader.getInstance().isModLoaded(id) == PerformanceMods.isLoaded(id),
				"the snapshot for " + id + " must match FabricLoader.isModLoaded");
		}
	}

	private void testOwnershipPure() {
		PerformanceMods.OptionOwnership own = PerformanceMods.ownership("hide_distant_entities", new HashSet<String>());
		check(own.getOwned(), "hide_distant_entities must be owned when no duplicate mod is loaded");
		check(own.getHandledByModId() == null, "an owned option must not have a handled-by mod");

		PerformanceMods.OptionOwnership other = PerformanceMods.ownership("entity_render_distance", new HashSet<String>());
		check(other.getOwned(), "entity_render_distance must be owned when no duplicate mod is loaded");
		check(other.getHandledByModId() == null, "an owned option must not have a handled-by mod");
	}

	private void testOwnershipHandledByEntityCulling() {
		HashSet<String> loaded = new HashSet<>();
		loaded.add(PerformanceMods.ENTITY_CULLING);

		PerformanceMods.OptionOwnership own = PerformanceMods.ownership("hide_distant_entities", loaded);
		check(!own.getOwned(), "hide_distant_entities must be handled by EntityCulling when it is loaded");
		check(PerformanceMods.ENTITY_CULLING.equals(own.getHandledByModId()),
			"hide_distant_entities must be handled by EntityCulling, got " + own.getHandledByModId());

		PerformanceMods.OptionOwnership other = PerformanceMods.ownership("entity_render_distance", loaded);
		check(!other.getOwned(), "entity_render_distance must be handled by EntityCulling when it is loaded");
		check(PerformanceMods.ENTITY_CULLING.equals(other.getHandledByModId()),
			"entity_render_distance must be handled by EntityCulling, got " + other.getHandledByModId());
	}

	private void testConfigPathOptions() {
		AxolotlClientConfigCommon config = AxolotlClient.config();

		// hide_distant_entities is the only option with a forceable widget, so the handled-by
		// force-off can be applied to it; in the gametest environment no duplicate mod is
		// loaded, so it must stay usable. entity_render_distance is exposed as handled by
		// EntityCulling but is not force-off (no forceable integer widget is registered).
		ForceableBooleanOption hideDistantEntities = config.hideDistantEntities;
		check(hideDistantEntities != null && !hideDistantEntities.isForceOff(),
			"hide_distant_entities must not be force-off without EntityCulling");
		check(config.entityRenderDistance instanceof IntegerOption,
			"entity_render_distance must remain a plain IntegerOption");
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
