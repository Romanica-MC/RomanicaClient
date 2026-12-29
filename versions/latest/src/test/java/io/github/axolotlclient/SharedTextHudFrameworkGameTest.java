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

import io.github.axolotlclient.modules.hud.HudManager;
import io.github.axolotlclient.modules.hud.gui.hud.simple.FPSHud;
import io.github.axolotlclient.modules.hud.util.InfoHudRow;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Shared text HUD module framework (issue #196): a SimpleTextHudEntry module
 * (FPSHud) exposes its current row through the InfoHudRowSource adapter with
 * the label ("FPS") and the live value, each row carrying its own label/value
 * colours, and the module's editor placeholder ("60") is intact.
 */
public class SharedTextHudFrameworkGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // headless "ci" subset: this suite is render-heavy, see ImperiumGametestSubsets
		GametestBookkeeping.executed(getClass().getSimpleName());
		boolean fpsWasEnabled = context.computeOnClient(mc -> fpsHud().isEnabled());
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			context.runOnClient(mc -> {
				fpsHud().setEnabled(true);
				fpsHud().onBoundsUpdate();
			});
			context.waitTicks(5);

			context.runOnClient(mc -> {
				java.util.List rows = fpsHud().infoRows();
				check(rows.size() == 1, "FPSHud should expose exactly one row, got " + rows);
				InfoHudRow row = (InfoHudRow) rows.get(0);
				check("FPS".equals(row.getLabel()), "row label should be FPS, got " + row.getLabel());
				check(row.getValue() != null && !row.getValue().isEmpty(),
					"row value should be the live fps text, got " + row.getValue());
				check(row.getLabelColor() != null, "row should carry the label colour");
				check(row.getValueColor() != null, "row should carry the value colour");
				check("60".equals(fpsHud().getPlaceholderValue()),
					"FPSHud editor placeholder should be 60, got " + fpsHud().getPlaceholderValue());
			});
		} finally {
			context.runOnClient(mc -> fpsHud().setEnabled(fpsWasEnabled));
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static FPSHud fpsHud() {
		FPSHud hud = (FPSHud) HudManager.getInstance().get(FPSHud.ID);
		if (hud == null) {
			throw new AssertionError("FPSHud not registered");
		}
		return hud;
	}
}
