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

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import io.github.axolotlclient.AxolotlClientConfigCommon.MenuButtonMode;
import io.github.axolotlclient.imperium.hud.ImperiumHudEditScreen;
import io.github.axolotlclient.imperium.menu.ImperiumButton;
import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen;
import io.github.axolotlclient.imperium.menu.ImperiumThemesScreen;
import io.github.axolotlclient.imperium.menu.PauseButtonsLayout;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The pause screen shell entry points (docs/design/README.md, "Pause screen" row; issue #143):
 * a themed "Romanica Client" and a themed "HUD Editor" button must sit under the vanilla grid,
 * visible by default, in ImperiumButton materials (not vanilla grey sprites), each opening its
 * screen on click. The legacy 20x20 badge stays governed by game_menu_screen_button_mode and
 * must disappear when that option is DISABLED. Screenshots at GUI scales 2 and 3 go next to the
 * docs/design mockups.
 */
public class PauseButtonsGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // headless "ci" subset: this suite is render-heavy, see ImperiumGametestSubsets
		GametestBookkeeping.executed(getClass().getSimpleName());

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			openPauseScreen(context);

			// Both buttons exist on a fresh pause screen, visible by default, in bounds, and
			// overlapping no other widget (the vanilla grid and the API shortcut buttons).
			List<int[]> rects = context.computeOnClient(mc -> imperiumButtonRects(mc, true));
			check(rects.size() == 2, "the pause screen must show both Imperium buttons, found " + rects.size()
				+ ": " + rects);
			noOverlap(context);
			followsThePureRule(context);
			int[] clientRect = rects.get(0);
			int[] editorRect = rects.get(1);
			for (int[] r : List.of(clientRect, editorRect)) {
				check(r[2] == 120 && r[3] == 20, "the Imperium pause buttons keep their layout size, got " + r[2] + "x" + r[3]);
			}

			// The legacy badge (the only plain 20x20 Button here) is present under the default
			// game_menu_screen_button_mode and still disappears when it is set to DISABLED.
			check(context.computeOnClient(PauseButtonsGameTest::badgePresent),
				"the legacy badge must still show under the default game_menu_screen_button_mode");
			context.runOnClient(mc -> AxolotlClientConfigCommon.instance().gameMenuScreenOptionButtonMode
				.set(MenuButtonMode.DISABLED));
			openPauseScreen(context);
			check(!context.computeOnClient(PauseButtonsGameTest::badgePresent),
				"game_menu_screen_button_mode=DISABLED must remove the legacy badge");
			check(context.computeOnClient(mc -> imperiumButtonRects(mc, true).size()) == 2,
				"the Imperium pause buttons stay visible when the legacy badge is disabled");
			context.runOnClient(mc -> AxolotlClientConfigCommon.instance().gameMenuScreenOptionButtonMode
				.set(MenuButtonMode.MODMENU));

			// Screenshot at the asserted default scale (854x480 / scale 2 = a 427x240 GUI window).
			openPauseScreen(context);
			context.waitTicks(10);
			context.takeScreenshot("pause-v3-buttons-scale2");

			// Themes entry (#176): a third themed button centred on its own row under the pair,
			// opening the Themes screen. At GUI scale 3 the row collapses (#57): only the pair stays.
			int[] themesRect = context.computeOnClient(PauseButtonsGameTest::themesButtonRect);
			check(themesRect != null, "the Themes button must show at the default GUI scale");
			clickButton(context, themesRect);
			context.waitForScreen(ImperiumThemesScreen.class);
			openPauseScreen(context);

			// Clicking opens the right screen: first the Romanica Client menu.
			clickButton(context, clientRect);
			context.waitForScreen(ImperiumMenuScreen.class);
			openPauseScreen(context);

			// ... then the HUD editor.
			List<int[]> rectsAgain = context.computeOnClient(mc -> imperiumButtonRects(mc, true));
			check(rectsAgain.size() == 2, "the pause screen must show both Imperium buttons after re-init");
			clickButton(context, rectsAgain.get(1));
			context.waitForScreen(ImperiumHudEditScreen.class);

			// GUI scale 3: tiny-height layout path (854x480 / 3 = a 284x160 GUI window).
			openPauseScreen(context);
			withGuiScale(context, 3, () -> {
				context.waitTicks(5);
				check(context.computeOnClient(mc -> imperiumButtonRects(mc, true).size()) == 2,
					"both Imperium pause buttons stay visible at GUI scale 3");
				check(context.computeOnClient(PauseButtonsGameTest::themesButtonRect) == null,
					"the Themes row must collapse at GUI scale 3 (no room under the clamped pair)");
				context.takeScreenshot("pause-v3-buttons-scale3");
			});
		} finally {
			context.setScreen(() -> null);
			context.waitTicks(2);
			// The run directory keeps config between runs; hand the next suite the default mode.
			context.runOnClient(mc -> AxolotlClientConfigCommon.instance().gameMenuScreenOptionButtonMode
				.set(MenuButtonMode.MODMENU));
		}
	}

	/** Re-initializes the pause screen so createPauseMenu (and the mixin) runs again. */
	private static void openPauseScreen(ClientGameTestContext context) {
		Object previous = context.computeOnClient(mc -> mc.gui.screen());
		context.setScreen(() -> new PauseScreen(true));
		// waitForScreen(PauseScreen.class) would return immediately on the stale screen,
		// so wait for the new screen instance to take over.
		for (int i = 0; i < 20; i++) {
			Object current = context.computeOnClient(mc -> mc.gui.screen());
			if (current != previous) break;
			context.waitTicks(1);
		}
		context.waitTicks(2);
	}

	/**
	 * The rectangles of the two themed pause buttons, keyed by their lang key, ordered
	 * [client, hud editor]. Reads the live geometry from the open screen.
	 */
	private static List<int[]> imperiumButtonRects(Minecraft mc, boolean requireVisible) {
		Screen screen = mc.gui.screen();
		if (!(screen instanceof PauseScreen)) {
			throw new AssertionError("expected PauseScreen, got " + screen);
		}
		List<int[]> rects = new ArrayList<>();
		for (String key : List.of("imperium.pause.client", "imperium.pause.hud_editor")) {
			String label = Component.translatable(key).getString();
			ImperiumButton found = null;
			for (var listener : screen.children()) {
				if (listener instanceof ImperiumButton button && button.getMessage().getString().equals(label)) {
					found = button;
					break;
				}
			}
			check(found != null, "no ImperiumButton labeled " + label + " on the pause screen");
			check(!requireVisible || found.visible, "the " + label + " button must be visible by default");
			rects.add(new int[] { found.getX(), found.getY(), found.getWidth(), found.getHeight() });
		}
		return rects;
	}

	/**
	 * The Imperium buttons must not collide with the vanilla grid or the API shortcut buttons:
	 * their rects intersect no other widget's rect. Runs against the open pause screen.
	 */
	private static void noOverlap(ClientGameTestContext context) {
		List<String> offenders = context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			if (!(screen instanceof PauseScreen)) throw new AssertionError("expected PauseScreen, got " + screen);
			List<int[]> imperium = imperiumButtonRects(mc, true);
			List<String> problems = new ArrayList<>();
			for (var listener : screen.children()) {
				if (!(listener instanceof AbstractWidget widget) || listener instanceof ImperiumButton) continue;
				for (int[] r : imperium) {
					if (overlap(r, new int[] { widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight() })) {
						problems.add(widget.getClass().getSimpleName() + " at "
							+ widget.getX() + "," + widget.getY() + " " + widget.getWidth() + "x" + widget.getHeight());
					}
				}
			}
			return problems;
		});
		check(offenders.isEmpty(), "the Imperium pause buttons must not overlap other widgets, overlapping: " + offenders);
	}

	private static boolean overlap(int[] a, int[] b) {
		return a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3];
	}

	/**
	 * Ties the live screen to the pure rule: the buttons must sit exactly where
	 * {@link PauseButtonsLayout} dictates for the real frame and vanilla grid (the unit test
	 * pins the rule itself, this stops the screen from silently diverging from it).
	 */
	private static void followsThePureRule(ClientGameTestContext context) {
		String problems = context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			if (!(screen instanceof PauseScreen)) throw new AssertionError("expected PauseScreen, got " + screen);
			int gridBottom = 0;
			for (var listener : screen.children()) {
				if (listener instanceof AbstractWidget widget && !(listener instanceof ImperiumButton)) {
					gridBottom = Math.max(gridBottom, widget.getY() + widget.getHeight());
				}
			}
			List<int[]> live = imperiumButtonRects(mc, true);
			List<PauseButtonsLayout.ButtonRect> expected =
				PauseButtonsLayout.INSTANCE.buttons(screen.width, screen.height, gridBottom);
			StringBuilder out = new StringBuilder();
			for (int i = 0; i < expected.size(); i++) {
				if (live.get(i)[0] != expected.get(i).getX() || live.get(i)[1] != expected.get(i).getY()) {
					out.append(expected.get(i).getTarget()).append(" at ")
						.append(live.get(i)[0]).append(',').append(live.get(i)[1])
						.append(" but the rule says ").append(expected.get(i).getX()).append(',')
						.append(expected.get(i).getY()).append("; ");
				}
			}
			return out.toString();
		});
		check(problems.isEmpty(), "the Imperium pause buttons must follow PauseButtonsLayout: " + problems);
	}

	/**
	 * The Themes button's rect, or null when its row collapsed (see PauseButtonsLayout.themesButton:
	 * the row only renders when it fits the frame, like the v3 search pill at GUI scale 3, #57).
	 */
	private static int[] themesButtonRect(Minecraft mc) {
		Screen screen = mc.gui.screen();
		if (!(screen instanceof PauseScreen)) throw new AssertionError("expected PauseScreen, got " + screen);
		String label = Component.translatable("imperium.pause.themes").getString();
		for (var listener : screen.children()) {
			if (listener instanceof ImperiumButton button && button.getMessage().getString().equals(label)) {
				return new int[] { button.getX(), button.getY(), button.getWidth(), button.getHeight() };
			}
		}
		return null;
	}

	/** The legacy badge is the only plain 20x20 Button here (the grid's icon buttons are SpriteIconButtons). */
	private static boolean badgePresent(Minecraft mc) {
		Screen screen = mc.gui.screen();
		if (!(screen instanceof PauseScreen)) throw new AssertionError("expected PauseScreen, got " + screen);
		for (var listener : screen.children()) {
			if (listener instanceof Button button && !(listener instanceof SpriteIconButton)
				&& button.getWidth() == 20 && button.getHeight() == 20) {
				return true;
			}
		}
		return false;
	}

	/** Clicks the center of a GUI-space rect (TestInput positions the cursor in window pixels). */
	private static void clickButton(ClientGameTestContext context, int[] rect) {
		double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.getInput().setCursorPos((rect[0] + rect[2] / 2.0) * scale, (rect[1] + rect[3] / 2.0) * scale);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
	}

	/**
	 * Runs [body] with the window at a different GUI scale, then restores it. The real window
	 * resize relays the open screen through Screen.resize, the same route a real scale change
	 * takes through Minecraft.resizeDisplay.
	 */
	private static void withGuiScale(ClientGameTestContext context, int scale, Runnable body) {
		int previous = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.runOnClient(mc -> {
			mc.getWindow().setGuiScale(scale);
			if (mc.gui.screen() != null) {
				mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
			}
		});
		context.waitTicks(5);
		try {
			body.run();
		} finally {
			context.runOnClient(mc -> {
				mc.getWindow().setGuiScale(previous);
				if (mc.gui.screen() != null) {
					mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
				}
			});
			context.waitTicks(3);
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
