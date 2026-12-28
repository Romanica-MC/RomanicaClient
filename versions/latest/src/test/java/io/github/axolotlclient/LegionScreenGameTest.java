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

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.axolotlclient.AxolotlClientConfigCommon.MenuTheme;
import io.github.axolotlclient.imperium.LegionStateRegistry;
import io.github.axolotlclient.imperium.legion.LegionScreen;
import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Issue #151: the Imperium shell opens a Legion page from a footer entry. The page reads only
 * {@link LegionStateRegistry}, shows an honest empty state when no legion is known, and reflects
 * pushes while open.
 */
public class LegionScreenGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return;
		GametestBookkeeping.executed(getClass().getSimpleName());
		context.runOnClient(mc -> AxolotlClient.config().menuTheme.set(MenuTheme.IMPERIUM));

		try {
			LegionStateRegistry.clear();
			openFromMenuFooter(context);
			emptyStateWhenNoLegion(context);
			rendersLegionStateAndMembers(context);
			reflectsPushWhileOpen(context);
			returnsToEmptyAfterClear(context);
			backButtonReturnsToMenu(context);
		} finally {
			context.setScreen(() -> null);
			context.waitTicks(2);
			LegionStateRegistry.clear();
		}
	}

	private void openFromMenuFooter(ClientGameTestContext context) {
		LegionStateRegistry.clear();
		context.setScreen(() -> new ImperiumMenuScreen(null));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);

		clickGui(context, context.computeOnClient(mc -> {
			ImperiumMenuScreen menu = requireMenu(mc);
			int[] c = menu.legionPillCenter();
			return new int[]{c[0], c[1]};
		}));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof LegionScreen),
			"clicking the Legion footer entry must open LegionScreen, got " + screenName(context));
	}

	private void emptyStateWhenNoLegion(ClientGameTestContext context) {
		LegionStateRegistry.clear();
		context.runOnClient(mc -> requireLegionScreen(mc).refreshLayoutForTest());
		context.waitTicks(2);
		context.takeScreenshot("legion-page-empty");

		List<String> texts = context.computeOnClient(mc -> {
			LegionScreen screen = requireLegionScreen(mc);
			screen.refreshLayoutForTest();
			return flattenTexts(screen);
		});
		check(containsAny(texts, "not in a legion") || containsAny(texts, "No legion"),
			"empty legion page must show an honest empty state, got: " + texts);
		check(!containsAny(texts, "Spartans"), "empty state must not show a legion name");
	}

	private void rendersLegionStateAndMembers(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			LegionStateRegistry.set("Spartans", 3, 12, 4200L, 5);
			LegionStateRegistry.setMembers(List.of("Leonidas", "Brasidas", "Dienekes"));
			requireLegionScreen(mc).refreshLayoutForTest();
		});
		context.waitTicks(2);
		context.takeScreenshot("legion-page-populated");

		List<String> texts = context.computeOnClient(mc -> {
			LegionScreen screen = requireLegionScreen(mc);
			screen.refreshLayoutForTest();
			return flattenTexts(screen);
		});
		check(containsAny(texts, "Spartans"), "legion page must render the legion name, got: " + texts);
		check(containsAny(texts, "5"), "legion page must render the level, got: " + texts);
		check(containsAny(texts, "3") && containsAny(texts, "12"),
			"legion page must render online/total members, got: " + texts);
		check(containsAny(texts, "4.2k") || containsAny(texts, "4200"),
			"legion page must render power, got: " + texts);
		check(containsAny(texts, "Leonidas") && containsAny(texts, "Brasidas") && containsAny(texts, "Dienekes"),
			"legion page must render known members, got: " + texts);
	}

	private void reflectsPushWhileOpen(ClientGameTestContext context) {
		// Simulate a server push while the screen is open.
		context.runOnClient(mc -> {
			LegionStateRegistry.set("Athenians", 7, 20, 9900L, 9);
			LegionStateRegistry.setMembers(List.of("Pericles", "Themistocles"));
			requireLegionScreen(mc).refreshLayoutForTest();
		});
		context.waitTicks(2);

		List<String> texts = context.computeOnClient(mc -> {
			LegionScreen screen = requireLegionScreen(mc);
			screen.refreshLayoutForTest();
			return flattenTexts(screen);
		});
		check(containsAny(texts, "Athenians"), "legion page must reflect a pushed name while open, got: " + texts);
		check(!containsAny(texts, "Spartans"), "old legion name must be gone after push, got: " + texts);
		check(containsAny(texts, "7") && containsAny(texts, "20"),
			"legion page must reflect pushed member counts, got: " + texts);
		check(containsAny(texts, "9.9k") || containsAny(texts, "9900"),
			"legion page must reflect pushed power, got: " + texts);
		check(containsAny(texts, "Pericles") && containsAny(texts, "Themistocles"),
			"legion page must reflect pushed member list, got: " + texts);
		check(!containsAny(texts, "Leonidas"), "old member list must be gone after push, got: " + texts);
	}

	private void returnsToEmptyAfterClear(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			LegionStateRegistry.clear();
			requireLegionScreen(mc).refreshLayoutForTest();
		});
		context.waitTicks(2);

		List<String> texts = context.computeOnClient(mc -> {
			LegionScreen screen = requireLegionScreen(mc);
			screen.refreshLayoutForTest();
			return flattenTexts(screen);
		});
		check(containsAny(texts, "not in a legion") || containsAny(texts, "No legion"),
			"clearing the registry while open must return to the empty state, got: " + texts);
	}

	private void backButtonReturnsToMenu(ClientGameTestContext context) {
		// Re-open from menu to have a clean parent chain.
		context.setScreen(() -> new ImperiumMenuScreen(null));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);
		clickGui(context, context.computeOnClient(mc -> {
			int[] c = requireMenu(mc).legionPillCenter();
			return new int[]{c[0], c[1]};
		}));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof LegionScreen),
			"Legion screen must be open before back test, got " + screenName(context));

		clickGui(context, context.computeOnClient(mc -> {
			int[] b = requireLegionScreen(mc).backButtonBounds();
			return new int[]{b[0] + b[2] / 2, b[1] + b[3] / 2};
		}));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof ImperiumMenuScreen),
			"back button must return to the Imperium menu, got " + screenName(context));
	}

	// ── helpers ──────────────────────────────────────────────────────────────────────────────

	private static List<String> flattenTexts(LegionScreen screen) {
		List<String> out = new java.util.ArrayList<>();
		for (LegionScreen.Card card : screen.builtCards()) {
			out.add(card.title);
			for (LegionScreen.Row row : card.rows) {
				out.add(row.text);
				if (row.suffix != null) {
					out.add(row.suffix);
				}
			}
		}
		return out;
	}

	private static boolean containsAny(List<String> texts, String needle) {
		for (String text : texts) {
			if (text != null && text.contains(needle)) {
				return true;
			}
		}
		return false;
	}

	private static ImperiumMenuScreen requireMenu(Minecraft mc) {
		Screen screen = mc.gui.screen();
		if (screen instanceof ImperiumMenuScreen menu) {
			return menu;
		}
		throw new AssertionError("expected ImperiumMenuScreen, got " + screen);
	}

	private static LegionScreen requireLegionScreen(Minecraft mc) {
		Screen screen = mc.gui.screen();
		if (screen instanceof LegionScreen legion) {
			return legion;
		}
		throw new AssertionError("expected LegionScreen, got " + screen);
	}

	private static String screenName(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			Screen s = mc.gui.screen();
			return s == null ? "null" : s.getClass().getName();
		});
	}

	private static void clickGui(ClientGameTestContext context, int[] guiPos) {
		double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.getInput().setCursorPos(guiPos[0] * scale, guiPos[1] * scale);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
