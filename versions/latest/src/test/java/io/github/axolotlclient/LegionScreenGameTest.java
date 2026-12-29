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
import net.minecraft.network.chat.Component;

/**
 * Issue #151: the Imperium shell opens a Legion page from a footer entry. The page reads only
 * {@link LegionStateRegistry}, shows an honest empty state when no legion is known, and reflects
 * pushes while open.
 *
 * <p>Issue #152: the empty-state and populated-state checks also run explicitly at GUI scales 2
 * and 3, with screenshots at both scales and geometry assertions that the cards and Back button
 * stay inside the narrow scale-3 window.</p>
 */
public class LegionScreenGameTest implements FabricClientGameTest {

	private static final int[] SCREENSHOT_SCALES = {2, 3};

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return;
		GametestBookkeeping.executed(getClass().getSimpleName());
		context.runOnClient(mc -> AxolotlClient.config().menuTheme.set(MenuTheme.IMPERIUM));
		int previousGuiScale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());

		try {
			LegionStateRegistry.clear();
			openFromMenuFooter(context);
			reflectsPushWhileOpen(context);

			// The same open Legion page is resized through both screenshot scales.
			for (int scale : SCREENSHOT_SCALES) {
				withGuiScale(context, scale, () -> scalePass(context, scale));
			}

			backButtonReturnsToMenu(context);
		} finally {
			restoreGuiScale(context, previousGuiScale);
			context.setScreen(() -> null);
			context.waitTicks(2);
			LegionStateRegistry.clear();
		}
	}

	/**
	 * One full empty -> populated -> empty cycle on the current Legion page at the current GUI
	 * scale. Captures the empty and populated screenshots for this scale and asserts the rendered
	 * values and empty-state message through the public accessors.
	 */
	private void scalePass(ClientGameTestContext context, int scale) {
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof LegionScreen),
			"the Legion page must stay open through the GUI scale " + scale + " pass, got " + screenName(context));

		LegionStateRegistry.clear();
		context.runOnClient(mc -> requireLegionScreen(mc).refreshLayoutForTest());
		context.waitTicks(2);
		context.takeScreenshot("legion-page-empty-scale" + scale);
		assertEmptyState(context, scale);
		assertGeometryFits(context, scale);

		context.runOnClient(mc -> {
			LegionStateRegistry.set("Spartans", 3, 12, 4200L, 5);
			LegionStateRegistry.setMembers(List.of("Leonidas", "Brasidas", "Dienekes"));
			requireLegionScreen(mc).refreshLayoutForTest();
		});
		context.waitTicks(2);
		context.takeScreenshot("legion-page-populated-scale" + scale);
		assertPopulatedState(context, scale);
		assertGeometryFits(context, scale);

		// Clearing while open must return the page to its empty state at this scale.
		context.runOnClient(mc -> {
			LegionStateRegistry.clear();
			requireLegionScreen(mc).refreshLayoutForTest();
		});
		context.waitTicks(2);
		assertEmptyState(context, scale);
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

	private void assertEmptyState(ClientGameTestContext context, int scale) {
		String expected = Component.translatable("imperium.legion.empty").getString();
		String expectedHint = Component.translatable("imperium.legion.empty_hint").getString();
		context.runOnClient(mc -> {
			LegionScreen screen = requireLegionScreen(mc);
			screen.refreshLayoutForTest();
			check(screen.liveState() == null,
				"an empty registry must report no live state at GUI scale " + scale);
			check(screen.liveMembers().isEmpty(),
				"an empty registry must report no live members at GUI scale " + scale);
			List<String> texts = flattenTexts(screen);
			String joined = String.join(" ", texts);
			check(joined.contains(expected),
				"empty legion page at GUI scale " + scale + " must show \"" + expected + "\", got: " + texts);
			check(joined.contains(expectedHint),
				"empty legion page at GUI scale " + scale + " must show the empty-state hint, got: " + texts);
			check(!containsAny(texts, "Spartans"),
				"empty state at GUI scale " + scale + " must not show a legion name");
		});
	}

	private void assertPopulatedState(ClientGameTestContext context, int scale) {
		String membersValue = Component.translatable("imperium.legion.members.value", 3, 12).getString();
		String membersTitle = Component.translatable("imperium.legion.members.list", 3).getString();
		String nameLabel = Component.translatable("imperium.legion.name").getString();
		String levelLabel = Component.translatable("imperium.legion.level").getString();
		String membersLabel = Component.translatable("imperium.legion.members").getString();
		String powerLabel = Component.translatable("imperium.legion.power").getString();

		context.runOnClient(mc -> {
			LegionScreen screen = requireLegionScreen(mc);
			screen.refreshLayoutForTest();

			LegionStateRegistry.LegionState state = screen.liveState();
			check(state != null, "a populated registry must expose the live state at GUI scale " + scale);
			check("Spartans".equals(state.name()),
				"live state name must be Spartans at GUI scale " + scale + ", got " + state.name());
			check(state.level() == 5,
				"live state level must be 5 at GUI scale " + scale + ", got " + state.level());
			check(state.onlineMembers() == 3 && state.totalMembers() == 12,
				"live state members must be 3/12 at GUI scale " + scale + ", got "
					+ state.onlineMembers() + "/" + state.totalMembers());
			check(state.power() == 4200L,
				"live state power must be 4200 at GUI scale " + scale + ", got " + state.power());
			check(screen.liveMembers().equals(List.of("Leonidas", "Brasidas", "Dienekes")),
				"live members must match the pushed list at GUI scale " + scale + ", got " + screen.liveMembers());

			List<String> texts = flattenTexts(screen);
			check(containsRow(screen, nameLabel, "Spartans"),
				"legion page at GUI scale " + scale + " must render the legion name, got: " + texts);
			check(containsRow(screen, levelLabel, "5"),
				"legion page at GUI scale " + scale + " must render the level, got: " + texts);
			check(containsRow(screen, membersLabel, membersValue),
				"legion page at GUI scale " + scale + " must render online/total members \"" + membersValue
					+ "\", got: " + texts);
			check(containsRow(screen, powerLabel, "4.2k"),
				"legion page at GUI scale " + scale + " must render power 4.2k, got: " + texts);
			check(containsAny(texts, membersTitle),
				"legion page at GUI scale " + scale + " must render \"" + membersTitle + "\", got: " + texts);
			check(containsAny(texts, "Leonidas") && containsAny(texts, "Brasidas") && containsAny(texts, "Dienekes"),
				"legion page at GUI scale " + scale + " must render known members, got: " + texts);
		});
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

	/** Cards and Back button must stay inside the GUI window at every scale (tightest at scale 3). */
	private void assertGeometryFits(ClientGameTestContext context, int scale) {
		int[] gui = context.computeOnClient(mc ->
			new int[]{mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});
		if (scale == 3) {
			check(gui[0] < 300,
				"GUI scale 3 harness should be the narrow ~284px GUI frame, got " + gui[0] + "x" + gui[1]);
		}
		context.runOnClient(mc -> {
			LegionScreen screen = requireLegionScreen(mc);
			List<LegionScreen.Card> cards = screen.builtCards();
			check(!cards.isEmpty(), "legion page at GUI scale " + scale + " must build at least one card");
			for (LegionScreen.Card card : cards) {
				check(card.x >= 0 && card.x + card.w <= gui[0],
					"legion card must fit horizontally at GUI scale " + scale + ": x=" + card.x
						+ " w=" + card.w + " guiW=" + gui[0]);
			}
			int[] back = screen.backButtonBounds();
			check(back[0] >= 0 && back[0] + back[2] <= gui[0] && back[1] >= 0 && back[1] + back[3] <= gui[1],
				"back button must fit inside the window at GUI scale " + scale + ": "
					+ java.util.Arrays.toString(back) + " gui=" + gui[0] + "x" + gui[1]);
		});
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

	private static boolean containsRow(LegionScreen screen, String label, String value) {
		for (LegionScreen.Card card : screen.builtCards()) {
			for (LegionScreen.Row row : card.rows) {
				if (label.equals(row.text) && value.equals(row.suffix)) {
					return true;
				}
			}
		}
		return false;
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

	private static void withGuiScale(ClientGameTestContext context, int scale, Runnable body) {
		int previous = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.runOnClient(mc -> {
			mc.getWindow().setGuiScale(scale);
			if (mc.gui.screen() != null) {
				mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
			}
		});
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.getWindow().getGuiScale()) == scale,
			"withGuiScale must set GUI scale " + scale + ", got "
				+ context.computeOnClient(mc -> mc.getWindow().getGuiScale()));
		try {
			body.run();
		} finally {
			restoreGuiScale(context, previous);
			context.waitTicks(3);
		}
	}

	private static void restoreGuiScale(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> {
			if (mc.getWindow().getGuiScale() != scale) {
				mc.getWindow().setGuiScale(scale);
				if (mc.gui.screen() != null) {
					mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
				}
			}
		});
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
