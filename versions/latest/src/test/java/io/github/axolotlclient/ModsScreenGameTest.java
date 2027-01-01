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

import com.mojang.blaze3d.platform.InputConstants;
import io.github.axolotlclient.AxolotlClient;
import io.github.axolotlclient.AxolotlClientConfigCommon.MenuTheme;
import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen;
import io.github.axolotlclient.imperium.mods.ModsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/**
 * Issue #236: boot, join a world, open the Mods screen from the Imperium menu, assert it
 * lists the loaded mods and capture a screenshot.
 */
public class ModsScreenGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return;
		GametestBookkeeping.executed(getClass().getSimpleName());
		setTheme(context, MenuTheme.IMPERIUM);

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			check(context.computeOnClient(mc -> mc.player != null && mc.level != null),
				"the player must be joined to the world");

			openModsScreenFromMenu(context);
			check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ModsScreen,
				"the Mods pill must open ModsScreen");
			context.waitTicks(5);
			check(context.computeOnClient(mc -> modsScreen(mc).mods().size()) > 0,
				"ModsScreen must list the loaded mods");

			context.takeScreenshot("imperium-mods-screen");
		}
	}

	private static void openModsScreenFromMenu(ClientGameTestContext context) {
		context.getInput().pressKey(InputConstants.KEY_RSHIFT);
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);

		clickGui(context, context.computeOnClient(mc -> menu(mc).modsPillCenter()));
		context.waitForScreen(ModsScreen.class);
		context.waitTicks(5);
	}

	private static void setTheme(ClientGameTestContext context, MenuTheme theme) {
		context.runOnClient(client -> AxolotlClient.config().menuTheme.set(theme));
	}

	private static ImperiumMenuScreen menu(Minecraft mc) {
		if (mc.gui.screen() instanceof ImperiumMenuScreen screen) return screen;
		throw new AssertionError("Expected ImperiumMenuScreen, got " + mc.gui.screen());
	}

	private static ModsScreen modsScreen(Minecraft mc) {
		if (mc.gui.screen() instanceof ModsScreen screen) return screen;
		throw new AssertionError("Expected ModsScreen, got " + mc.gui.screen());
	}

	private static void clickGui(ClientGameTestContext context, int[] guiPos) {
		double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.getInput().setCursorPos(guiPos[0] * scale, guiPos[1] * scale);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
	}
}
