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

import io.github.axolotlclient.imperium.BoostRegistry;
import io.github.axolotlclient.imperium.ImperiumClientSession;
import io.github.axolotlclient.imperium.LegionStateRegistry;
import io.github.axolotlclient.imperium.rank.RankChangeTracker;
import io.github.axolotlclient.imperium.rank.RankNotifications;
import io.github.axolotlclient.modules.hud.HudManager;
import io.github.axolotlclient.modules.hud.gui.hud.simple.BoostsHud;
import io.github.axolotlclient.modules.hud.gui.hud.simple.LegionHud;
import io.github.axolotlclient.modules.hud.gui.hud.simple.RankHud;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Issue #62: BoostsHud and LegionHud kept their last measured box after their registry
 * emptied, because their {@code render()} guards returned before the zero-sizing in
 * {@code renderComponent()} could run. The entry must collapse to 0x0 when empty (the
 * CooldownsHud behaviour) and grow back when data returns. RankHud follows the same shell
 * rule for the rank-perks session data, so it is checked here too.
 *
 * <p>Driven through the real in-game HUD render pass: the entries are enabled in a test
 * world, the registries/session are populated and cleared, and the entry content size is
 * read back after frames have rendered.</p>
 */
public class BoostsLegionHudCollapseGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // headless "ci" subset: this suite is render-heavy, see ImperiumGametestSubsets
		GametestBookkeeping.executed(getClass().getSimpleName());
		boolean boostsWasEnabled = context.computeOnClient(mc -> boostsHud().isEnabled());
		boolean legionWasEnabled = context.computeOnClient(mc -> legionHud().isEnabled());
		boolean rankWasEnabled = context.computeOnClient(mc -> rankHud().isEnabled());
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			context.runOnClient(mc -> {
				BoostRegistry.clear();
				LegionStateRegistry.clear();
				boostsHud().setEnabled(true);
				legionHud().setEnabled(true);
				rankHud().setEnabled(true);
				boostsHud().onBoundsUpdate();
				legionHud().onBoundsUpdate();
				rankHud().onBoundsUpdate();
				// Rank HUD reads the session directly; start from no rank and no toast baseline.
				ImperiumClientSession.getInstance().reset();
				RankNotifications.reset();
			});

			// Non-empty: both entries measure real content.
			populateRegistries();
			context.waitTicks(20);
			int[] boostsLive = contentSize(context, true);
			check(boostsLive[0] > 0 && boostsLive[1] > 0,
				"BoostsHud should measure non-zero content with a boost active, got "
					+ boostsLive[0] + "x" + boostsLive[1]);
			int[] legionLive = contentSize(context, false);
			check(legionLive[0] > 0 && legionLive[1] > 0,
				"LegionHud should measure non-zero content with a legion set, got "
					+ legionLive[0] + "x" + legionLive[1]);
			context.takeScreenshot("shell-huds-populated");

			// Empty again: both entries must collapse to 0x0 (issue #62).
			context.runOnClient(mc -> {
				BoostRegistry.clear();
				LegionStateRegistry.clear();
			});
			context.waitTicks(20);
			int[] boostsEmpty = contentSize(context, true);
			check(boostsEmpty[0] == 0 && boostsEmpty[1] == 0,
				"BoostsHud must collapse to 0x0 once the boost registry empties, got "
					+ boostsEmpty[0] + "x" + boostsEmpty[1] + " (phantom box)");
			int[] legionEmpty = contentSize(context, false);
			check(legionEmpty[0] == 0 && legionEmpty[1] == 0,
				"LegionHud must collapse to 0x0 once the legion registry empties, got "
					+ legionEmpty[0] + "x" + legionEmpty[1] + " (phantom box)");

			// Data returns: both entries measure content again.
			populateRegistries();
			context.waitTicks(20);
			int[] boostsBack = contentSize(context, true);
			check(boostsBack[0] > 0 && boostsBack[1] > 0,
				"BoostsHud should measure content again after a boost returns, got "
					+ boostsBack[0] + "x" + boostsBack[1]);
			int[] legionBack = contentSize(context, false);
			check(legionBack[0] > 0 && legionBack[1] > 0,
				"LegionHud should measure content again after a legion returns, got "
					+ legionBack[0] + "x" + legionBack[1]);

			// Rank HUD: renders only while a rank is known, and the rank-change tracker (which
			// drives the toast) baselines the first rank, toasts a change and resets on
			// disconnect. The rank-perks payload is the plugin's real shape.
			context.runOnClient(mc -> ImperiumClientSession.getInstance()
				.applyFeatures("{\"version\":1,\"rank\":\"EQUES\",\"perks\":[\"waypoints_extra\"]}"));
			context.waitTicks(10);
			int[] rankLive = rankContentSize(context);
			check(rankLive[0] > 0 && rankLive[1] > 0,
				"RankHud should measure content once a rank is known, got "
					+ rankLive[0] + "x" + rankLive[1]);
			check("EQUES".equals(RankNotifications.lastRank()),
				"the first rank must become the toast baseline, got " + RankNotifications.lastRank());
			context.takeScreenshot("rank-hud-populated");

			context.runOnClient(mc -> {
				ImperiumClientSession.getInstance()
					.applyFeatures("{\"version\":1,\"rank\":\"CONSUL\",\"perks\":[]}");
				RankChangeTracker.Change change = RankNotifications.poll();
				check(change instanceof RankChangeTracker.Change.Changed,
					"a changed rank must be the toast case, got " + change);
			});
			context.waitTicks(2);
			context.takeScreenshot("rank-up-toast");

			context.runOnClient(mc -> {
				ImperiumClientSession.getInstance().reset();
				RankChangeTracker.Change change = RankNotifications.poll();
				check(change instanceof RankChangeTracker.Change.Cleared,
					"a session reset must clear the toast baseline, got " + change);
			});
			context.waitTicks(10);
			int[] rankEmpty = rankContentSize(context);
			check(rankEmpty[0] == 0 && rankEmpty[1] == 0,
				"RankHud must collapse to 0x0 when the session resets (disconnect), got "
					+ rankEmpty[0] + "x" + rankEmpty[1]);
		} finally {
			context.runOnClient(mc -> {
				BoostRegistry.clear();
				LegionStateRegistry.clear();
				ImperiumClientSession.getInstance().reset();
				RankNotifications.reset();
				boostsHud().setEnabled(boostsWasEnabled);
				legionHud().setEnabled(legionWasEnabled);
				rankHud().setEnabled(rankWasEnabled);
			});
		}
	}

	private static void populateRegistries() {
		BoostRegistry.put("collapse-test-boost", "Speed Boost", System.currentTimeMillis() + 600_000L);
		LegionStateRegistry.set("Spartans", 3, 12, 4200L, 5);
	}

	private static int[] contentSize(ClientGameTestContext context, boolean boosts) {
		return context.computeOnClient(mc -> boosts
			? new int[]{boostsHud().getContentWidth(), boostsHud().getContentHeight()}
			: new int[]{legionHud().getContentWidth(), legionHud().getContentHeight()});
	}

	private static int[] rankContentSize(ClientGameTestContext context) {
		return context.computeOnClient(mc ->
			new int[]{rankHud().getContentWidth(), rankHud().getContentHeight()});
	}

	private static BoostsHud boostsHud() {
		BoostsHud hud = (BoostsHud) HudManager.getInstance().get(BoostsHud.ID);
		if (hud == null) {
			throw new AssertionError("BoostsHud not registered");
		}
		return hud;
	}

	private static LegionHud legionHud() {
		LegionHud hud = (LegionHud) HudManager.getInstance().get(LegionHud.ID);
		if (hud == null) {
			throw new AssertionError("LegionHud not registered");
		}
		return hud;
	}

	private static RankHud rankHud() {
		RankHud hud = (RankHud) HudManager.getInstance().get(RankHud.ID);
		if (hud == null) {
			throw new AssertionError("RankHud not registered");
		}
		return hud;
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
