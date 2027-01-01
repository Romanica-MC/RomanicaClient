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
import io.github.axolotlclient.imperium.mods.ModsCatalog;
import io.github.axolotlclient.imperium.mods.ModsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Issue #236/#232: boot, join a world, open the Mods screen from the Imperium menu, assert it
 * lists the loaded mods, renders state tags, filter chip counts, search filtering and keyboard
 * navigation, and capture screenshots at GUI scales 2 and 3.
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

			checkStateTags(context);
			checkFilterChips(context);
			checkSearch(context);
			checkKeyboardNavigation(context);
			checkGuiScales(context);

			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(2);
			check(context.computeOnClient(mc -> !(mc.gui.screen() instanceof ModsScreen)),
				"Escape must close the Mods screen");
		}
	}

	private static void checkStateTags(ClientGameTestContext context) {
		boolean allTagged = context.computeOnClient(mc -> {
			ModsScreen screen = modsScreen(mc);
			List<String> localized = screen.stateTagStrings();
			check(screen.builtCards().size() > 0, "the Mods list must render cards");
			for (ModsScreen.Card card : screen.builtCards()) {
				check(card.rows.size() >= 3, "every card must carry a state-tag row");
				String tagRow = card.rows.get(2).text;
				boolean matched = false;
				for (String tag : localized) {
					if (tagRow.contains(tag)) { matched = true; break; }
				}
				if (!matched) return false;
			}
			return true;
		});
		check(allTagged, "every mod card must render its localized state tag");
	}

	private static void checkFilterChips(ClientGameTestContext context) {
		int total = context.computeOnClient(mc -> modsScreen(mc).visibleModCount());
		check(total > 0, "the unfiltered list must not be empty");
		check(context.computeOnClient(mc -> modsScreen(mc).chipCount(ModsCatalog.Filter.ALL)) == total,
			"the All chip count must equal the visible row count");

		for (ModsCatalog.Filter filter : ModsCatalog.Filter.values()) {
			int expected = context.computeOnClient(mc -> modsScreen(mc).chipCount(filter));
			int[] center = context.computeOnClient(mc -> modsScreen(mc).chipCenter(filter));
			check(center.length == 2, "chip " + filter + " must have bounds");
			clickGui(context, center);
			context.waitTicks(2);
			check(context.computeOnClient(mc -> modsScreen(mc).activeFilter()) == filter,
				"clicking the " + filter + " chip must activate that filter");
			check(context.computeOnClient(mc -> modsScreen(mc).visibleModCount()) == expected,
				"the " + filter + " chip must filter the list to exactly its counted rows");
		}
	}

	private static void checkSearch(ClientGameTestContext context) {
		context.runOnClient(mc -> modsScreen(mc).setActiveFilter(ModsCatalog.Filter.ALL));
		context.runOnClient(mc -> modsScreen(mc).setSearchQuery(""));
		context.waitTicks(2);
		int total = context.computeOnClient(mc -> modsScreen(mc).visibleModCount());

		String prefix = context.computeOnClient(mc -> {
			String name = modsScreen(mc).visibleModNames().get(0);
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < name.length() && sb.length() < 3; i++) {
				char c = name.charAt(i);
				if (Character.isLetterOrDigit(c)) sb.append(Character.toUpperCase(c));
			}
			return sb.length() == 0 ? "a" : sb.toString();
		});
		int[] center = context.computeOnClient(mc -> modsScreen(mc).searchCenter());
		check(center.length == 2, "the search box must have bounds");
		clickGui(context, center);
		context.waitTicks(2);
		context.getInput().typeChars(prefix);
		context.waitTicks(2);

		check(prefix.equalsIgnoreCase(context.computeOnClient(mc -> modsScreen(mc).searchQuery())),
			"typing into the search box must update the query");
		int filtered = context.computeOnClient(mc -> modsScreen(mc).visibleModCount());
		check(filtered >= 1 && filtered <= total, "search must narrow the visible mods");
		check(filtered == context.computeOnClient(mc -> modsScreen(mc).chipCount(ModsCatalog.Filter.ALL)),
			"search must update the All chip count");
		boolean allMatch = context.computeOnClient(mc -> {
			String query = prefix.toLowerCase(Locale.ROOT);
			ModsScreen screen = modsScreen(mc);
			List<String> names = screen.visibleModNames();
			List<String> ids = screen.visibleModIds();
			for (int i = 0; i < names.size(); i++) {
				if (!names.get(i).toLowerCase(Locale.ROOT).contains(query)
					&& !ids.get(i).toLowerCase(Locale.ROOT).contains(query)) {
					return false;
				}
			}
			return true;
		});
		check(allMatch, "search must be case-insensitive and filter by name/id");
		for (ModsCatalog.Filter filter : ModsCatalog.Filter.values()) {
			int expected = context.computeOnClient(mc -> modsScreen(mc).chipCount(filter));
			context.runOnClient(mc -> modsScreen(mc).setActiveFilter(filter));
			context.waitTicks(1);
			check(context.computeOnClient(mc -> modsScreen(mc).visibleModCount()) == expected,
				"search-updated chip counts must match filtered rows for " + filter);
		}

		context.runOnClient(mc -> modsScreen(mc).setActiveFilter(ModsCatalog.Filter.ALL));
		context.runOnClient(mc -> modsScreen(mc).setSearchQuery(""));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> modsScreen(mc).visibleModCount()) == total,
			"clearing the search must restore the full list");
	}

	private static void checkKeyboardNavigation(ClientGameTestContext context) {
		context.runOnClient(mc -> modsScreen(mc).setActiveFilter(ModsCatalog.Filter.ALL));
		context.runOnClient(mc -> modsScreen(mc).setSearchQuery(""));
		context.waitTicks(2);

		int steps = context.computeOnClient(mc -> modsScreen(mc).keyboardFocusOrder().size()) + 2;
		Set<String> visited = new HashSet<>();
		for (int i = 0; i < steps; i++) {
			String focused = context.computeOnClient(mc -> modsScreen(mc).focusedControl());
			if (focused != null) visited.add(focused);
			context.getInput().pressKey(InputConstants.KEY_TAB);
			context.waitTick();
		}
		check(visited.contains("back"), "Tab must reach the Back pill");
		check(visited.contains("search"), "Tab must reach the search box");
		for (ModsCatalog.Filter filter : ModsCatalog.Filter.values()) {
			check(visited.contains("chip:" + filter.name()), "Tab must reach the " + filter + " chip");
		}
		check(visited.stream().anyMatch(c -> c.startsWith("card:")), "Tab must reach a visible mod card");

		for (int i = 0; i < 20; i++) {
			String focused = context.computeOnClient(mc -> modsScreen(mc).focusedControl());
			if ("chip:ENABLED".equals(focused)) break;
			context.getInput().pressKey(InputConstants.KEY_TAB);
			context.waitTick();
		}
		check("chip:ENABLED".equals(context.computeOnClient(mc -> modsScreen(mc).focusedControl())),
			"Tab must reach the Enabled chip");
		context.getInput().pressKey(InputConstants.KEY_SPACE);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> modsScreen(mc).activeFilter()) == ModsCatalog.Filter.ENABLED,
			"Space must activate the focused chip");

		context.runOnClient(mc -> modsScreen(mc).setActiveFilter(ModsCatalog.Filter.ALL));
		context.waitTicks(2);
		int nonToggle = context.computeOnClient(mc -> {
			List<ModsScreen.Card> cards = modsScreen(mc).builtCards();
			for (int i = 0; i < cards.size(); i++) {
				if (!cards.get(i).toggleable) return i;
			}
			return -1;
		});
		if (nonToggle >= 0) {
			String target = "card:" + nonToggle;
			int maxTabs = context.computeOnClient(mc -> modsScreen(mc).keyboardFocusOrder().size()) + 2;
			for (int i = 0; i < maxTabs; i++) {
				String focused = context.computeOnClient(mc -> modsScreen(mc).focusedControl());
				if (target.equals(focused)) break;
				context.getInput().pressKey(InputConstants.KEY_TAB);
				context.waitTick();
			}
			check(target.equals(context.computeOnClient(mc -> modsScreen(mc).focusedControl())),
				"Tab must reach a visible card");
			context.getInput().pressKey(InputConstants.KEY_RETURN);
			context.waitTicks(2);
			check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ModsScreen,
				"Enter on a card must keep the screen open");
		}
	}

	private static void checkGuiScales(ClientGameTestContext context) {
		context.runOnClient(mc -> modsScreen(mc).setActiveFilter(ModsCatalog.Filter.ALL));
		context.waitTicks(2);
		withGuiScale(context, 2, () -> {
			context.takeScreenshot("imperium-mods-screen-scale2");
			check(context.computeOnClient(mc ->
					modsScreen(mc).visibleModCount() == modsScreen(mc).chipCount(ModsCatalog.Filter.ALL)),
				"scale 2: chip counts must match visible rows");
		});
		withGuiScale(context, 3, () -> {
			context.takeScreenshot("imperium-mods-screen-scale3");
			check(context.computeOnClient(mc ->
					modsScreen(mc).builtCards().size() > 0
						&& modsScreen(mc).visibleModCount() == modsScreen(mc).chipCount(ModsCatalog.Filter.ALL)),
				"scale 3: chip counts must match visible rows");
		});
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
		context.waitTick();
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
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
		try {
			body.run();
		} finally {
			context.runOnClient(mc -> {
				mc.getWindow().setGuiScale(previous);
				if (mc.gui.screen() != null) {
					mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
				}
			});
			context.waitTicks(5);
		}
	}

	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
	}
}
