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

import io.github.axolotlclient.imperium.LegionStateRegistry;
import io.github.axolotlclient.modules.hud.HudManager;
import io.github.axolotlclient.modules.hud.gui.hud.simple.LegionHud;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Identifier;

/**
 * Issue #152: Gametest coverage for Legion section.
 *
 * <p>This test verifies that the Legion HUD module correctly:
 * - Renders legion values when LegionStateRegistry is set
 * - Collapses to empty state when LegionStateRegistry is cleared
 * - Captures screenshots at GUI scales 2 and 3 for visual regression.</p>
 */
public class LegionSectionGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // headless "ci" subset: this suite is render-heavy
		GametestBookkeeping.executed(getClass().getSimpleName());

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			// Capture at GUI scale 2
			context.runOnClient(mc -> {
				mc.getWindow().setGuiScale(2);
				if (mc.gui.screen() != null) {
					mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
				}
			});
			context.waitTicks(5);

			// Set LegionStateRegistry with test data
			context.runOnClient(mc -> {
				LegionStateRegistry.set("Spartans", 3, 12, 4200L, 5);
				LegionHud hud = getLegionHud(mc);
				hud.setEnabled(true);
				hud.onBoundsUpdate();
			});

			// Assert rendered values are visible at scale 2
			assertLegionValuesRendered(context, "scale2-populated");

			// Clear LegionStateRegistry and assert empty state
			context.runOnClient(mc -> {
				LegionStateRegistry.clear();
				LegionHud hud = getLegionHud(mc);
				hud.setEnabled(false);
				hud.onBoundsUpdate();
			});
			context.waitTicks(20);
			assertEmptyState(context, "scale2-empty");

			// Capture screenshot at scale 2
			context.takeScreenshot("legion-section-scale2");

			// Now test at GUI scale 3
			context.runOnClient(mc -> {
				mc.getWindow().setGuiScale(3);
				if (mc.gui.screen() != null) {
					mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
				}
			});
			context.waitTicks(5);

			// Set LegionStateRegistry with test data at scale 3
			context.runOnClient(mc -> {
				LegionStateRegistry.set("Spartans", 3, 12, 4200L, 5);
				LegionHud hud = getLegionHud(mc);
				hud.setEnabled(true);
				hud.onBoundsUpdate();
			});

			// Assert rendered values are visible at scale 3
			assertLegionValuesRendered(context, "scale3-populated");

			// Clear LegionStateRegistry and assert empty state at scale 3
			context.runOnClient(mc -> {
				LegionStateRegistry.clear();
				LegionHud hud = getLegionHud(mc);
				hud.setEnabled(false);
				hud.onBoundsUpdate();
			});
			context.waitTicks(20);
			assertEmptyState(context, "scale3-empty");

			// Capture screenshot at scale 3
			context.takeScreenshot("legion-section-scale3");
		} finally {
			// Clean up: clear registry and reset hud
			context.runOnClient(mc -> {
				LegionStateRegistry.clear();
				LegionHud hud = getLegionHud(mc);
				hud.setEnabled(false);
				hud.onBoundsUpdate();
			});
		}
	}

	private static LegionHud getLegionHud(Minecraft mc) {
		LegionHud hud = (LegionHud) HudManager.getInstance().get(LegionHud.ID);
		if (hud == null) {
			throw new AssertionError("LegionHud not registered");
		}
		return hud;
	}

	private static void assertLegionValuesRendered(ClientGameTestContext context, String screenshotName) {
		context.runOnClient(mc -> {
			LegionHud hud = getLegionHud(mc);
			int contentWidth = hud.getContentWidth();
			int contentHeight = hud.getContentHeight();
			// When legion is set, content should have non-zero dimensions
			if (contentWidth <= 0 || contentHeight <= 0) {
				throw new AssertionError(
					"LegionHud should have non-zero content width/height when legion is set, "
						+ "got " + contentWidth + "x" + contentHeight);
			}
		});
		context.takeScreenshot(screenshotName);
	}

	private static void assertEmptyState(ClientGameTestContext context, String screenshotName) {
		context.runOnClient(mc -> {
			LegionHud hud = getLegionHud(mc);
			int contentWidth = hud.getContentWidth();
			int contentHeight = hud.getContentHeight();
			// When legion is cleared, content should collapse to 0x0
			if (contentWidth != 0 || contentHeight != 0) {
				throw new AssertionError(
					"LegionHud must collapse to 0x0 when legion registry is empty, "
						+ "got " + contentWidth + "x" + contentHeight + " (phantom box - issue #62)");
			}
		});
		context.takeScreenshot(screenshotName);
	}
}
