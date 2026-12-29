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
 *
 * <p>Issue #152: the empty and populated states are asserted and captured at explicit GUI scales
 * 2 and 3, with horizontal fit checks inside the small scale-3 window.
 */
public class LegionScreenGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return;
		GametestBookkeeping.executed(getClass().getSimpleName());
		context.runOnClient(mc -> AxolotlClient.config().menuTheme.set(MenuTheme.IMPERIUM));

		int previousScale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());

		try {
			LegionStateRegistry.clear();
			openFromMenuFooter(context);
			for (int guiScale : new int[]{2, 3}) {
				withGuiScale(context, guiScale, () -> {
					emptyStateWhenNoLegion(context, guiScale);
					rendersLegionStateAndMembers(context, guiScale);
				});
			}
			reflectsPushWhileOpen(context);
			returnsToEmptyAfterClear(context);
			backButtonReturnsToMenu(context);
		} finally {
			context.setScreen(() -> null);
			context.waitTicks(2);
			applyGuiScale(context, previousScale);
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

	private void emptyStateWhenNoLegion(ClientGameTestContext context, int guiScale) {
		LegionStateRegistry.clear();
		context.runOnClient(mc -> requireLegionScreen(mc).refreshLayoutForTest());
		context.waitTicks(2);
		context.takeScreenshot("legion-page-empty-scale" + guiScale);

		List<String> texts = context.computeOnClient(mc -> {
			LegionScreen screen = requireLegionScreen(mc);
			screen.refreshLayoutForTest();
			return flattenTexts(screen);
		});
		check(containsAny(texts, "not in a legion") || containsAny(texts, "No legion"),
			"empty legion page must show an honest empty state at GUI scale " + guiScale + ", got: " + texts);
		check(!containsAny(texts, "Spartans"),
			"empty state must not show a legion name at GUI scale " + guiScale);
		check(context.computeOnClient(mc -> requireLegionScreen(mc).liveState() == null),
			"empty legion page must expose no live state at GUI scale " + guiScale);
		check(context.computeOnClient(mc -> requireLegionScreen(mc).liveMembers().isEmpty()),
			"empty legion page must expose no live members at GUI scale " + guiScale);
	}

	private void rendersLegionStateAndMembers(ClientGameTestContext context, int guiScale) {
		context.runOnClient(mc -> {
			LegionStateRegistry.set("Spartans", 3, 12, 4200L, 5);
			LegionStateRegistry.setMembers(List.of("Leonidas", "Brasidas", "Dienekes"));
			requireLegionScreen(mc).refreshLayoutForTest();
		});
		context.waitTicks(2);
		context.takeScreenshot("legion-page-populated-scale" + guiScale);

		List<String> texts = context.computeOnClient(mc -> {
			LegionScreen screen = requireLegionScreen(mc);
			screen.refreshLayoutForTest();
			return flattenTexts(screen);
		});
		check(containsAny(texts, "Spartans"),
			"legion page must render the legion name at GUI scale " + guiScale + ", got: " + texts);
		check(containsAny(texts, "5"),
			"legion page must render the level at GUI scale " + guiScale + ", got: " + texts);
		check(containsAny(texts, "3 / 12 online"),
			"legion page must render online/total members at GUI scale " + guiScale + ", got: " + texts);
		check(containsAny(texts, "4.2k") || containsAny(texts, "4200"),
			"legion page must render power at GUI scale " + guiScale + ", got: " + texts);
		check(containsAny(texts, "Leonidas") && containsAny(texts, "Brasidas") && containsAny(texts, "Dienekes"),
			"legion page must render known members at GUI scale " + guiScale + ", got: " + texts);

		LegionStateRegistry.LegionState liveState = context.computeOnClient(mc -> requireLegionScreen(mc).liveState());
		check(liveState != null, "populated legion page must expose live state at GUI scale " + guiScale);
		check("Spartans".equals(liveState.name()),
			"live state name should be Spartans at GUI scale " + guiScale + ", got " + liveState.name());
		check(liveState.level() == 5,
			"live state level should be 5 at GUI scale " + guiScale + ", got " + liveState.level());
		check(liveState.onlineMembers() == 3 && liveState.totalMembers() == 12,
			"live state members should be 3/12 at GUI scale " + guiScale + ", got "
				+ liveState.onlineMembers() + "/" + liveState.totalMembers());
		check(liveState.power() == 4200L,
			"live state power should be 4200 at GUI scale " + guiScale + ", got " + liveState.power());
		List<String> liveMembers = context.computeOnClient(mc -> requireLegionScreen(mc).liveMembers());
		check(liveMembers.equals(List.of("Leonidas", "Brasidas", "Dienekes")),
			"live members should match the registry at GUI scale " + guiScale + ", got " + liveMembers);

		assertHorizontallyInsideWindow(context, guiScale);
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

	private void assertHorizontallyInsideWindow(ClientGameTestContext context, int guiScale) {
		int[] window = context.computeOnClient(mc -> new int[]{
			mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()
		});
		if (guiScale == 3) {
			check(window[0] == 284 && window[1] == 160,
				"GUI scale 3 should exercise the 284x160 GUI window, got " + window[0] + "x" + window[1]);
		}
		List<int[]> cards = context.computeOnClient(mc -> {
			List<int[]> bounds = new java.util.ArrayList<>();
			for (LegionScreen.Card card : requireLegionScreen(mc).builtCards()) {
				bounds.add(new int[]{card.x, card.y, card.w, card.height});
			}
			return bounds;
		});
		check(!cards.isEmpty(), "populated legion page must show at least one card at GUI scale " + guiScale);
		for (int[] card : cards) {
			check(card[0] >= 0 && card[0] + card[2] <= window[0],
				"legion card must fit horizontally at GUI scale " + guiScale + ": x=" + card[0]
					+ " w=" + card[2] + " window=" + window[0]);
		}
		int[] back = context.computeOnClient(mc -> requireLegionScreen(mc).backButtonBounds());
		check(back[0] >= 0 && back[0] + back[2] <= window[0],
			"back button must fit horizontally at GUI scale " + guiScale + ": x=" + back[0]
				+ " w=" + back[2] + " window=" + window[0]);
	}

	private static void withGuiScale(ClientGameTestContext context, int scale, Runnable body) {
		int previous = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		applyGuiScale(context, scale);
		context.waitTicks(5);
		try {
			body.run();
		} finally {
			applyGuiScale(context, previous);
			context.waitTicks(3);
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
