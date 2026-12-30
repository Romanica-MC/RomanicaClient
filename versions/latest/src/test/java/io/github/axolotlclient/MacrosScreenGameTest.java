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
import io.github.axolotlclient.imperium.macros.Macros;
import io.github.axolotlclient.imperium.macros.MacrosScreen;
import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/**
 * Issue #137: MacrosScreen opens from the menu shell, shows an empty state, supports adding
 * a macro (list updates), and works at GUI scales 2 and 3 with screenshots.
 */
public class MacrosScreenGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return;
		GametestBookkeeping.executed(getClass().getSimpleName());

		setTheme(context, MenuTheme.IMPERIUM);
		clearMacros(context);

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			openMacrosScreenFromMenu(context);

			// Empty state
			check(context.computeOnClient(mc -> macrosScreen(mc).isEmptyStateShown()),
				"Macros screen must show an empty state when no macros are configured");
			check(context.computeOnClient(mc -> macrosScreen(mc).rowCount()) == 0,
				"Macros screen must show no rows when empty");

			context.takeScreenshot("imperium-macros-empty-scale2");

			// Add a macro and assert the list updates
			clickGui(context, context.computeOnClient(mc -> center(macrosScreen(mc).addBounds())));
			context.waitTicks(5);
			check(context.computeOnClient(mc -> macrosScreen(mc).rowCount()) == 1,
				"Adding a macro must update the list to show one row");
			check(!context.computeOnClient(mc -> macrosScreen(mc).isEmptyStateShown()),
				"Empty state must be gone after adding a macro");

			// Fill action text so the macro is meaningful (and persisted as present).
			context.runOnClient(mc -> macrosScreen(mc).setActionValue(0, "/spawn"));
			context.waitTicks(2);
			check("/spawn".equals(context.computeOnClient(mc -> macrosScreen(mc).actionValue(0))),
				"Macro action text must be editable");

			context.takeScreenshot("imperium-macros-one-scale2");

			// GUI scale 3
			withGuiScale(context, 3, () -> {
				context.waitTicks(3);
				check(context.computeOnClient(mc -> mc.gui.screen()) instanceof MacrosScreen,
					"Macros screen must remain open at GUI scale 3");
				check(context.computeOnClient(mc -> macrosScreen(mc).rowCount()) == 1,
					"Macro row must remain visible at GUI scale 3");
				context.takeScreenshot("imperium-macros-scale3");
			});

			// Back to menu
			withGuiScale(context, 2, () -> {
				context.waitTicks(2);
			});
			context.waitTicks(2);
			clickGui(context, context.computeOnClient(mc -> center(macrosScreen(mc).backBounds())));
			context.waitTicks(5);
			check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
				"Back must return to the menu shell");
		} finally {
			clearMacros(context);
		}
	}

	private static void openMacrosScreenFromMenu(ClientGameTestContext context) {
		context.getInput().pressKey(InputConstants.KEY_RSHIFT);
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);

		boolean opened = context.computeOnClient(mc -> menu(mc).openEntrySettingsById("macros"));
		check(opened, "Macros module card must be present in the menu shell");
		context.waitForScreen(MacrosScreen.class);
		context.waitTicks(5);
	}

	private static void clearMacros(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			Macros macros = Macros.getInstance();
			for (int i = 0; i < macros.slotCount(); i++) {
				macros.deleteSlot(i);
			}
			io.github.axolotlclient.AxolotlClientCommon.getInstance().saveConfig();
		});
	}

	private static void setTheme(ClientGameTestContext context, MenuTheme theme) {
		context.runOnClient(client -> AxolotlClient.config().menuTheme.set(theme));
	}

	private static ImperiumMenuScreen menu(Minecraft mc) {
		if (!(mc.gui.screen() instanceof ImperiumMenuScreen m)) {
			throw new AssertionError("Expected ImperiumMenuScreen, got " + mc.gui.screen());
		}
		return m;
	}

	private static MacrosScreen macrosScreen(Minecraft mc) {
		if (!(mc.gui.screen() instanceof MacrosScreen m)) {
			throw new AssertionError("Expected MacrosScreen, got " + mc.gui.screen());
		}
		return m;
	}

	private static int[] center(int[] bounds) {
		return new int[]{bounds[0] + bounds[2] / 2, bounds[1] + bounds[3] / 2};
	}

	private static void clickGui(ClientGameTestContext context, int[] guiPos) {
		double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.getInput().setCursorPos(guiPos[0] * scale, guiPos[1] * scale);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void withGuiScale(ClientGameTestContext context, int scale, Runnable body) {
		int previous = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.runOnClient(mc -> {
			mc.getWindow().setGuiScale(scale);
			if (mc.gui.screen() != null) {
				mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
			}
		});
		context.waitTicks(2);
		try {
			body.run();
		} finally {
			context.runOnClient(mc -> {
				mc.getWindow().setGuiScale(previous);
				if (mc.gui.screen() != null) {
					mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
				}
			});
			context.waitTicks(1);
		}
	}

	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
	}
}
