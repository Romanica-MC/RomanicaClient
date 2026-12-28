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
import io.github.axolotlclient.imperium.hud.ImperiumHudEditScreen;
import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Issue #12 / design spec #4 §5: the pause screen exposes the Imperium menu and HUD editor. The
 * gametest opens the pause screen in a world, asserts both buttons exist inside the window bounds,
 * presses each and verifies the resulting screen, and captures screenshots at GUI scales 2 and 3.
 */
public class PauseScreenButtonsGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // render-heavy: opens screens and takes screenshots
		GametestBookkeeping.executed(getClass().getSimpleName());

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			openPauseScreen(context);
			assertBothButtonsInside(context);

			// Pressing Imperium Client opens the Imperium menu.
			clickGui(context, context.computeOnClient(mc -> centerOf(findButton(mc, "imperiumclient.pause.imperium_client"))));
			context.waitForScreen(ImperiumMenuScreen.class);
			context.waitTicks(3);

			// Pressing HUD Editor opens the HUD editor.
			openPauseScreen(context);
			clickGui(context, context.computeOnClient(mc -> centerOf(findButton(mc, "imperiumclient.pause.hud_editor"))));
			context.waitForScreen(ImperiumHudEditScreen.class);
			context.waitTicks(3);

			// Screenshot at GUI scale 3 (pause screen with both buttons visible).
			openPauseScreen(context);
			withGuiScale(context, 3, () -> {
				context.waitTicks(3);
				context.runOnClient(mc -> {
					findButton(mc, "imperiumclient.pause.imperium_client");
					findButton(mc, "imperiumclient.pause.hud_editor");
				});
				context.takeScreenshot("pause-buttons-scale3");
			});
		}
	}

	private static void assertBothButtonsInside(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			int[] window = new int[]{mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()};
			AbstractWidget ic = findButton(mc, "imperiumclient.pause.imperium_client");
			AbstractWidget he = findButton(mc, "imperiumclient.pause.hud_editor");
			assertInside(ic.getX(), ic.getY(), ic.getWidth(), ic.getHeight(), window, "Imperium Client");
			assertInside(he.getX(), he.getY(), he.getWidth(), he.getHeight(), window, "HUD Editor");
		});
		context.takeScreenshot("pause-buttons-scale2");
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static void assertInside(int x, int y, int w, int h, int[] window, String what) {
		check(x >= 0 && y >= 0, what + " starts off-screen: (" + x + "," + y + ") in " + window[0] + "x" + window[1]);
		check(x + w <= window[0] && y + h <= window[1], what + " overflows the window: " + x + "," + y + " " + w + "x" + h + " in " + window[0] + "x" + window[1]);
	}

	private static void openPauseScreen(ClientGameTestContext context) {
		context.runOnClient(mc -> mc.gui.setScreen(new PauseScreen(true)));
		context.waitForScreen(PauseScreen.class);
		context.waitTicks(5);
	}

	private static AbstractWidget findButton(Minecraft mc, String translationKey) {
		Screen screen = mc.gui.screen();
		if (screen == null) {
			throw new AssertionError("no screen open while looking for " + translationKey);
		}
		String expected = Component.translatable(translationKey).getString();
		for (var child : screen.children()) {
			if (child instanceof AbstractWidget widget && expected.equals(widget.getMessage().getString())) {
				return widget;
			}
		}
		throw new AssertionError("button not found: " + translationKey + " (label: " + expected + ") on " + screen.getClass().getName());
	}

	private static int[] centerOf(AbstractWidget widget) {
		return new int[]{widget.getX() + widget.getWidth() / 2, widget.getY() + widget.getHeight() / 2};
	}

	private static void clickGui(ClientGameTestContext context, int[] guiPos) {
		double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.getInput().setCursorPos(guiPos[0] * scale, guiPos[1] * scale);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void withGuiScale(ClientGameTestContext context, int scale, Runnable body) {
		int previous = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		applyGuiScale(context, scale);
		context.waitTicks(3);
		try {
			body.run();
		} finally {
			applyGuiScale(context, previous);
			context.waitTicks(2);
		}
	}

	private static void applyGuiScale(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> {
			mc.getWindow().setGuiScale(scale);
			if (mc.gui.screen() != null) {
				mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
			}
		});
	}
}