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

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import io.github.axolotlclient.AxolotlClientConfigCommon.MenuTheme;
import io.github.axolotlclient.AxolotlClientConfigCommon.UiFont;
import io.github.axolotlclient.imperium.ImperiumClientSession;
import io.github.axolotlclient.imperium.UrlOpener;
import io.github.axolotlclient.imperium.account.AccountScreen;
import io.github.axolotlclient.imperium.account.FakeAccountOverviewApi;
import io.github.axolotlclient.imperium.online.ClientApi;
import io.github.axolotlclient.imperium.theme.ImperiumFonts;
import io.github.axolotlclient.imperium.theme.ImperiumTheme;
import io.github.axolotlclient.imperium.hud.ImperiumHudEditScreen;
import io.github.axolotlclient.imperium.menu.CarvedTheme;
import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen;
import io.github.axolotlclient.imperium.menu.ImperiumTitleScreen;
import io.github.axolotlclient.imperium.menu.MenuCategory;
import io.github.axolotlclient.imperium.menu.MenuEntry;
import io.github.axolotlclient.imperium.menu.ButtonVisualState;
import io.github.axolotlclient.imperium.menu.SettingsBand;
import io.github.axolotlclient.imperium.menu.StoreLinks;
import io.github.axolotlclient.config.profiles.Profiles;
import io.github.axolotlclient.modules.hud.HudEditScreen;
import io.github.axolotlclient.modules.auth.AccountsScreen;
import io.github.axolotlclient.modules.auth.Auth;
import io.github.axolotlclient.modules.hud.HudManager;
import io.github.axolotlclient.modules.hud.gui.component.HudEntry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import kotlin.Unit;
import kotlin.jvm.functions.Function2;

public class ImperiumMenuGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // headless "ci" subset: this suite is render-heavy, see ImperiumGametestSubsets
		GametestBookkeeping.executed(getClass().getSimpleName());
		// The run directory keeps config between runs; pin the theme so screenshots are deterministic.
		setTheme(context, MenuTheme.IMPERIUM);
		context.runOnClient(mc -> AxolotlClient.config().menuUiFont.set(UiFont.IMPERIUM));
		// The review's acceptance pins the screenshots to GUI scale 2 (the spec's measurements
		// are CSS px at 1080p / scale 2).
		double guiScale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		check(guiScale == 2.0, "menu screenshots must be taken at GUI scale 2, got " + guiScale);

		// #23 readability, checked numerically: body text reaches at least 4.5:1 against its
		// panel, secondary text at least 3:1 (WCAG ratios, alpha-blended over the panel).
		contrastCheck("TEXT", ImperiumTheme.TEXT, 4.5);
		contrastCheck("TEXT_SECONDARY", ImperiumTheme.TEXT_SECONDARY, 4.5);
		contrastCheck("TEXT_TERTIARY", ImperiumTheme.TEXT_TERTIARY, 4.5);
		contrastCheck("TEXT_ACCENT", ImperiumTheme.TEXT_ACCENT, 4.5);
		contrastCheck("BLOCKED_TAG", ImperiumTheme.BLOCKED_TAG, 4.5);
		contrastCheck("TEXT_DISABLED", ImperiumTheme.TEXT_DISABLED, 3.0);

		// Issue #172: interactive states resolve to distinct colours on the real palette.
		buttonAndCardStatesDistinct();

		titleShellScreenshot(context);
		blockedCardOnTitleScreen(context);
		settingSearchOnTitleScreen(context);
		qoLCardBlockedOnlyOnDeny(context);

		// Keybinds only fire in-game with no screen open, so test the menu from a world like a player would.
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			context.takeScreenshot("imperium-ingame-hud");

			// #57: layout problems found at the narrow scales are collected (not thrown) so every
			// screenshot is captured, then asserted together after the scale-2/scale-3 passes.
			List<String> layoutProblems = new ArrayList<>();

			context.getInput().pressKey(InputConstants.KEY_RSHIFT);
			context.waitForScreen(ImperiumMenuScreen.class);
			context.waitTicks(5);
			// Pin the backdrop blur explicitly: the menu's dim must sit over the vanilla
			// menu-blur pass while the option is on (the shell's soft world backdrop).
			context.runOnClient(mc -> mc.options.menuBackgroundBlurriness().set(5));
			context.waitTicks(5);
			context.takeScreenshot("imperium-menu-all");
			context.takeScreenshot("imperium-menu-scale2");
			storePillOpensTheStore(context);
			accountPillOpensTheAccountScreen(context);
			cosmeticsSectionInShell(context);
			profilesPageInPlace(context);
			layoutProblems.addAll(context.computeOnClient(mc -> headerProblems(menu(mc), "scale 2")));

			int total = context.computeOnClient(mc -> menu(mc).visibleEntries().size());
			check(total > 20, "menu should list the client's modules, got " + total);

			// The harness window is 854x480 physical: at GUI scale 2 the GUI frame is 427px wide,
			// so contentW is 248px (< 300) and the grid must already be 1 column here (#44).
			// The 3-column band is proven below via an explicit resize instead.
			int[] defaultGrid = context.computeOnClient(mc -> {
				var m = menu(mc);
				return new int[]{m.gridColumns(), m.contentWidthPx(), m.cardLeftPx(0), m.cardLeftPx(1)};
			});
			check(defaultGrid[1] < 300, "scale-2 harness content width should be < 300px, got " + defaultGrid[1]);
			check(defaultGrid[0] == 1, "scale-2 narrow grid should render 1 column, got " + defaultGrid[0]);
			check(defaultGrid[2] == defaultGrid[3],
				"scale-2 narrow grid should stack cards at the same x, got " + java.util.Arrays.toString(defaultGrid));
			// Scrolling must still reach the last entry in the 1-column layout (band is sane at scale 2).
			check(context.computeOnClient(mc -> menu(mc).maxScrollAmount()) > 0,
				"1-column grid with many modules should scroll at scale 2");
			context.runOnClient(mc -> menu(mc).scrollGridToEndForTest());
			context.waitTicks(2);
			int[] lastAtScale2 = context.computeOnClient(mc -> {
				var m = menu(mc);
				int last = m.visibleEntries().size() - 1;
				int[] center = m.cardBodyCenter(last);
				int[] band = m.contentBand();
				return new int[]{center[1], band[0], band[1]};
			});
			check(lastAtScale2[2] > lastAtScale2[1], "scale-2 content band should have positive height, got " + java.util.Arrays.toString(lastAtScale2));
			check(lastAtScale2[0] >= lastAtScale2[1] && lastAtScale2[0] < lastAtScale2[2],
				"last card should be inside the content band at max scroll (scale 2), y=" + lastAtScale2[0] + " band=[" + lastAtScale2[1] + "," + lastAtScale2[2] + ")");
			context.runOnClient(mc -> menu(mc).clearGridScrollForTest());
			context.waitTicks(2);

			// Every module card must resolve its OWN vanilla item (the keyword mapping), not the
			// category fallback; the test fails naming the offenders.
			List<String> missing = context.computeOnClient(mc -> {
				List<String> offenders = new ArrayList<>();
				for (MenuEntry e : menu(mc).visibleEntries()) {
					if (CarvedTheme.specificIconFor(e) == null) {
						offenders.add(e.id());
					}
				}
				return offenders;
			});
			check(missing.isEmpty(), "every module card needs its own item icon, missing: " + missing);

			uiFontSwitch(context);

			// The spec's acceptance: the shell at GUI scales 2 AND 3 (measurements are CSS px at
			// scale 2; scale 3 must not break the layout).
			withGuiScale(context, 3, () -> {
				context.waitTicks(5);
				// Issue #44: in this 854x480 window at GUI scale 3 the GUI frame is 284x160, so
				// contentW is ~105px. The grid must drop to 1 column (cards stacked, full-width
				// names) instead of crushing two ~48px cards side by side with a 4px name span.
				int[] narrowGrid = context.computeOnClient(mc -> {
					var m = menu(mc);
					return new int[]{m.gridColumns(), m.contentWidthPx(), m.cardWidthPx(), m.cardLeftPx(0), m.cardLeftPx(1)};
				});
				check(narrowGrid[1] < 300, "scale-3 content width should be < 300px, got " + narrowGrid[1]);
				check(narrowGrid[0] == 1, "narrow grid should render 1 column, got " + narrowGrid[0]);
				check(narrowGrid[3] == narrowGrid[4],
					"1-column grid should stack cards at the same x, got x0=" + narrowGrid[3] + " x1=" + narrowGrid[4]);
				check(narrowGrid[2] == narrowGrid[1],
					"1-column cards should span the full content width, cardW=" + narrowGrid[2] + " contentW=" + narrowGrid[1]);
				// Scrolling in the 1-column layout must move the last entry up by maxScroll.
				double maxScroll3 = context.computeOnClient(mc -> menu(mc).maxScrollAmount());
				check(maxScroll3 > 0, "1-column grid with many modules should scroll, maxScroll=" + maxScroll3);
				int lastYBefore = context.computeOnClient(mc -> {
					var m = menu(mc);
					return m.cardBodyCenter(m.visibleEntries().size() - 1)[1];
				});
				context.runOnClient(mc -> menu(mc).scrollGridToEndForTest());
				context.waitTicks(2);
				int lastYAtEnd = context.computeOnClient(mc -> {
					var m = menu(mc);
					return m.cardBodyCenter(m.visibleEntries().size() - 1)[1];
				});
				check(lastYAtEnd < lastYBefore,
					"scrolling to the end should move the last card up, before=" + lastYBefore + " atEnd=" + lastYAtEnd);
				context.runOnClient(mc -> menu(mc).clearGridScrollForTest());
				context.waitTicks(2);
				context.takeScreenshot("imperium-menu-scale3");
				// #57: the chips must not exhaust the list and the first card must be in frame.
				layoutProblems.addAll(context.computeOnClient(mc -> narrowLayoutProblems(menu(mc), "scale 3")));
				// Category filtering still works at this width through the sidebar nav (the chip
				// row is collapsed here), then back to ALL for the search that follows.
				clickGui(context, context.computeOnClient(mc -> menu(mc).categoryCenter(MenuCategory.CHAT)));
				context.waitTicks(3);
				check(context.computeOnClient(mc -> menu(mc).visibleEntries().stream()
					.allMatch(e -> e.category() == MenuCategory.CHAT)), "the sidebar nav should filter at GUI scale 3");
				clickGui(context, context.computeOnClient(mc -> menu(mc).categoryCenter(MenuCategory.ALL)));
				context.waitTicks(3);
				context.runOnClient(mc -> menu(mc).setSearchQuery("fps"));
				context.waitTicks(3);
				int fpsAt3 = context.computeOnClient(mc -> indexOfAny(menu(mc), "fps"));
				check(fpsAt3 >= 0, "searching \"fps\" should show the FPS card at GUI scale 3");
				// At scale 3 this window is only 160 GUI px tall: the searched card can sit below
				// the fold, so the panel opens through the same hook a gear click ends in
				// (openSettings) instead of raw coordinates.
				int fpsAt3Card = fpsAt3;
				context.runOnClient(mc -> menu(mc).openSettings(fpsAt3Card));
				context.waitTicks(3);
				check(context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()), "the settings panel should open at GUI scale 3");
				context.takeScreenshot("imperium-menu-settings-scale3");
				context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				context.waitTicks(3);
				context.runOnClient(mc -> menu(mc).setSearchQuery(""));
				context.waitTicks(2);
			});
			check(layoutProblems.isEmpty(), "v3 menu layout problems (#57): " + layoutProblems);

			// Issue #44 wider bands: >=520px content renders 3 columns, 300-519px renders 2.
			// Drive Screen.resize directly (a real window resize drops the player out of the
			// world here), then restore the harness size.
			int[] scale2Size = context.computeOnClient(mc -> new int[]{mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});
			context.runOnClient(mc -> menu(mc).resize(800, scale2Size[1]));
			context.waitTicks(3);
			int[] wideGrid = context.computeOnClient(mc -> {
				var m = menu(mc);
				return new int[]{m.gridColumns(), m.contentWidthPx(), m.cardLeftPx(0), m.cardLeftPx(1), m.cardLeftPx(2)};
			});
			check(wideGrid[1] >= 520, "wide content width should be >= 520px, got " + wideGrid[1]);
			check(wideGrid[0] == 3, "wide grid should render 3 columns, got " + wideGrid[0]);
			check(wideGrid[2] < wideGrid[3] && wideGrid[3] < wideGrid[4],
				"3-column grid should step card x across columns, got " + java.util.Arrays.toString(wideGrid));
			context.runOnClient(mc -> menu(mc).resize(600, scale2Size[1]));
			context.waitTicks(3);
			int[] midGrid = context.computeOnClient(mc -> {
				var m = menu(mc);
				return new int[]{m.gridColumns(), m.contentWidthPx(), m.cardLeftPx(0), m.cardLeftPx(1), m.cardLeftPx(2)};
			});
			check(midGrid[1] >= 300 && midGrid[1] < 520, "resized content width should be in the 300-519px band, got " + midGrid[1]);
			check(midGrid[0] == 2, "mid-width grid should render 2 columns, got " + midGrid[0]);
			check(midGrid[2] < midGrid[3] && midGrid[2] == midGrid[4],
				"2-column grid should wrap the third card to the first column x, got " + java.util.Arrays.toString(midGrid));
			context.runOnClient(mc -> menu(mc).resize(scale2Size[0], scale2Size[1]));
			context.waitTicks(3);

			// Blur off: the same frame falls back to the plain surface dim over the sharp world.
			context.runOnClient(mc -> mc.options.menuBackgroundBlurriness().set(0));
			context.waitTicks(5);
			context.takeScreenshot("imperium-menu-blur-off");
			context.runOnClient(mc -> mc.options.menuBackgroundBlurriness().set(5));
			context.waitTicks(3);

			// Selecting a sidebar category moves the sliding pill.
			clickGui(context, context.computeOnClient(mc -> menu(mc).categoryCenter(MenuCategory.RENDER)));
			context.waitTicks(3);
			context.takeScreenshot("imperium-menu-category");

			// The category segments filter the same way.
			clickGui(context, context.computeOnClient(mc -> menu(mc).segmentCenter(MenuCategory.CHAT)));
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).visibleEntries().stream()
				.allMatch(e -> e.category() == MenuCategory.CHAT)), "the CHAT segment should filter to chat modules");

			// The FPS card lives in the HUD category, so return to ALL before searching.
			clickGui(context, context.computeOnClient(mc -> menu(mc).categoryCenter(MenuCategory.ALL)));
			context.waitTicks(3);

			context.getInput().typeChars("fps");
			context.waitTicks(3);
			int fpsIndex = context.computeOnClient(mc -> indexOf(menu(mc), "fps"));
			check(fpsIndex >= 0, "searching \"fps\" should show the FPS HUD card");
			context.takeScreenshot("imperium-menu-search");

			// The run directory keeps config between runs, so pin the starting state.
			context.runOnClient(mc -> fpsHud().setEnabled(false));
			boolean before = context.computeOnClient(mc -> menu(mc).visibleEntries().get(fpsIndex).enabled());
			check(!before, "FPS HUD should start disabled");
			clickGui(context, context.computeOnClient(mc -> menu(mc).cardBodyCenter(fpsIndex)));
			context.waitTicks(3);
			boolean after = context.computeOnClient(mc -> menu(mc).visibleEntries().get(fpsIndex).enabled());
			check(after, "clicking the disabled FPS card should enable it");
			context.takeScreenshot("imperium-menu-toggled");

			// The power glyph toggles like the card body.
			clickGui(context, context.computeOnClient(mc -> menu(mc).cardPowerCenter(fpsIndex)));
			context.waitTicks(3);
			check(!context.computeOnClient(mc -> menu(mc).visibleEntries().get(fpsIndex).enabled()),
				"the power glyph should toggle the module off again");

			// Pinning sorts the card first and shows the pin tag; unpinning restores the order.
			clickGui(context, context.computeOnClient(mc -> menu(mc).cardPinCenter(fpsIndex)));
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).visibleEntries().get(0).name().toLowerCase().contains("fps")),
				"pinning the FPS card should sort it first");
			context.takeScreenshot("imperium-menu-pinned");
			clickGui(context, context.computeOnClient(mc -> {
				int idx = indexOfAny(menu(mc), "fps");
				return menu(mc).cardPinCenter(idx);
			}));
			context.waitTicks(3);
			// Clear the search so the whole grid is back before asserting the sort order.
			context.runOnClient(mc -> menu(mc).setSearchQuery(""));
			context.waitTicks(2);
			int fpsFull = context.computeOnClient(mc -> indexOf(menu(mc), "fps"));
			check(fpsFull > 0, "unpinning should restore the alphabetical order");

			keyboardNavigation(context);

			// CARVED and CLASSIC are the fallback themes; prove they still render and return.
			// A theme switch mid-session does not re-init the screen, so relayout to rebuild
			// the legacy footer's themed buttons before photographing them.
			setTheme(context, MenuTheme.CARVED);
			context.runOnClient(mc -> menu(mc).resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
			context.waitTicks(3);
			context.takeScreenshot("imperium-menu-carved");
			setTheme(context, MenuTheme.CLASSIC);
			context.runOnClient(mc -> menu(mc).resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
			context.waitTicks(3);
			context.takeScreenshot("imperium-menu-classic");
			setTheme(context, MenuTheme.IMPERIUM);
			context.runOnClient(mc -> menu(mc).resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
			context.waitTicks(3);

			// All Settings belongs inside this shell too: it opens the general options page
			// inline (the page the old AxolotlClient screen used to host), with no preview.
			context.runOnClient(mc -> menu(mc).openGeneralSettings());
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()),
				"All Settings should open the general options page inside the menu");
			check(context.computeOnClient(mc -> "general".equals(menu(mc).settingsEntryId())),
				"All Settings should open the general entry, got " + context.computeOnClient(mc -> menu(mc).settingsEntryId()));
			check(context.computeOnClient(mc -> menu(mc).settingsPreviewHudId() == null),
				"the general options page has no HUD live preview");
			context.takeScreenshot("imperium-menu-general-settings");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(3);
			check(!context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()), "ESC should close the general settings page");

			// The gear now opens the module's settings INLINE over the card grid, not a new screen.
			// Re-search so the FPS card is the (visible) first card before clicking its gear.
			context.runOnClient(mc -> menu(mc).setSearchQuery("fps"));
			context.waitTicks(2);
			int fpsCard = context.computeOnClient(mc -> indexOfAny(menu(mc), "fps"));
			check(fpsCard >= 0, "searching \"fps\" should show the FPS card again");
			clickGui(context, context.computeOnClient(mc -> menu(mc).cardGearCenter(fpsCard)));
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()), "the gear click should open the inline settings panel");
			int[] fpsPanel = context.computeOnClient(mc -> {
				var m = menu(mc);
				return new int[]{m.settingsRowCount(), m.settingsWidgetCount()};
			});
			check(fpsPanel[0] > 0, "the FPS settings panel should list options, got " + fpsPanel[0]);
			check(fpsPanel[1] == fpsPanel[0], "every settings row should be a live widget, got " + fpsPanel[1] + "/" + fpsPanel[0]);
			check(context.computeOnClient(mc -> menu(mc).settingsRowHeight()) >= 20,
				"v3 settings rows must be >= 20 GUI px, got " + context.computeOnClient(mc -> menu(mc).settingsRowHeight()));
			context.takeScreenshot("imperium-menu-fps-settings");

			// HUD modules get a sticky live preview at the top of their settings page: the
			// element rendered with the current settings (here the FPS counter itself).
			String preview = context.computeOnClient(mc -> menu(mc).settingsPreviewHudId());
			check(preview != null && preview.endsWith("fpshud"),
				"the FPS settings page should show its live preview, got " + preview);
			context.takeScreenshot("imperium-menu-fps-preview");

			// The first Escape closes the panel; the menu stays open and the grid still toggles.
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(3);
			check(!context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()), "ESC should close the settings panel, not the menu");
			check(context.computeOnClient(mc -> mc.gui.screen() instanceof ImperiumMenuScreen), "the menu should survive ESC closing the panel");
			context.runOnClient(mc -> fpsHud().setEnabled(false));
			clickGui(context, context.computeOnClient(mc -> menu(mc).cardBodyCenter(fpsCard)));
			context.waitTicks(3);
			check(context.computeOnClient(mc -> {
				int idx = indexOfAny(menu(mc), "fps");
				return idx >= 0 && menu(mc).visibleEntries().get(idx).enabled();
			}), "clicking the FPS card should still toggle it after the panel closed");

			// A long option list scrolls inside the panel and survives a window resize.
			context.runOnClient(mc -> menu(mc).setSearchQuery("minimap"));
			context.waitTicks(2);
			int miniIndex = context.computeOnClient(mc -> indexOfAny(menu(mc), "minimap"));
			check(miniIndex >= 0, "searching \"minimap\" should show the minimap card");
			context.runOnClient(mc -> menu(mc).openSettings(miniIndex));
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).settingsRowCount()) >= 12, "the minimap settings should be a long list");
			context.takeScreenshot("imperium-menu-settings-minimap");
			// CLASSIC keeps its own flat panel styling for the settings overlay.
			setTheme(context, MenuTheme.CLASSIC);
			context.waitTicks(2);
			context.takeScreenshot("imperium-menu-settings-classic");
			setTheme(context, MenuTheme.IMPERIUM);
			context.waitTicks(2);
			int[] band = context.computeOnClient(mc -> menu(mc).settingsScrollCenter());
			context.getInput().setCursorPos(band[0] * guiScale, band[1] * guiScale);
			context.getInput().scroll(0, -8);
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).settingsScrollAmount()) > 0, "the wheel should scroll the settings rows");
			context.takeScreenshot("imperium-menu-settings-scrolled");
			// Drive Screen.resize directly: the harness's real window resize drops the player out
			// of the world in this environment, and the panel rebuild is the behavior under test.
			int[] guiSize = context.computeOnClient(mc -> new int[]{mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});
			context.runOnClient(mc -> menu(mc).resize(guiSize[0] + 60, guiSize[1] + 40));
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()), "resizing the window should keep the settings panel open");
			check(context.computeOnClient(mc -> menu(mc).settingsRowCount()) >= 12, "the resized panel should keep its option rows");
			check(context.computeOnClient(mc -> menu(mc).settingsWidgetCount()) >= 12, "the resized panel should rebuild its widgets as live children");
			context.runOnClient(mc -> menu(mc).resize(guiSize[0], guiSize[1]));
			context.waitTicks(3);

			// Clicking a sidebar category closes the panel and shows that category's grid.
			clickGui(context, context.computeOnClient(mc -> menu(mc).categoryCenter(MenuCategory.ALL)));
			context.waitTicks(3);
			check(!context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()), "clicking a sidebar category should close the settings panel");
			context.runOnClient(mc -> menu(mc).setSearchQuery(""));
			context.waitTicks(2);
			check(context.computeOnClient(mc -> menu(mc).visibleEntries().size()) > 20, "the full module grid should be back after closing the panel");

			// Escape closes the PANEL first; only a second Escape closes the whole menu.
			context.runOnClient(mc -> menu(mc).openSettings(0));
			context.waitTicks(2);
			check(context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()), "openSettings should reopen the panel");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(2);
			check(!context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()), "the first ESC should close the panel");
			check(context.computeOnClient(mc -> mc.gui.screen() instanceof ImperiumMenuScreen), "the first ESC should leave the menu open");
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(2);
			check(context.computeOnClient(mc -> !(mc.gui.screen() instanceof ImperiumMenuScreen)), "a second ESC should close the menu");

			context.setScreen(() -> null);
			context.waitTicks(5);
			context.takeScreenshot("imperium-ingame-after-toggle");

			// 26.3 numbers mouse buttons SDL-style (left = 1); a left drag must move the element, not open its settings.
			context.runOnClient(mc -> {
				fpsHud().setEnabled(true);
				fpsHud().onBoundsUpdate();
			});
			// The v2 editor (theme Imperium, pinned above) wraps the same drag machinery; the
			// drag must keep working through the new layer.
			context.setScreen(() -> new ImperiumHudEditScreen());
			context.waitTicks(5);
			context.takeScreenshot("imperium-hud-editor");
			int[] start = context.computeOnClient(mc -> {
				var bounds = fpsHud().getTrueBounds();
				return new int[]{bounds.x() + bounds.width() / 2, bounds.y() + bounds.height() / 2};
			});
			double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
			context.getInput().setCursorPos(start[0] * scale, start[1] * scale);
			// The editor picks move/resize from the hovered element while rendering, so let a frame see the hover first.
			context.waitTicks(2);
			context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(2);
			context.getInput().setCursorPos((start[0] + 40) * scale, (start[1] + 30) * scale);
			context.waitTicks(2);
			context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(3);
			check(context.computeOnClient(mc -> mc.gui.screen() instanceof HudEditScreen), "left-dragging a HUD element should not leave the HUD editor");
			int movedX = context.computeOnClient(mc -> fpsHud().getTrueBounds().x() + fpsHud().getTrueBounds().width() / 2);
			check(Math.abs(movedX - start[0]) >= 20, "dragging the FPS HUD should move it (from x=" + start[0] + " to " + movedX + ")");
			context.takeScreenshot("imperium-hud-editor-dragged");
		}
	}

	/**
	 * Issue #86: the in-game menu's Store pill opens the central store URL through the
	 * URL-opener seam. The recorder stands in for the browser; nothing is purchased.
	 */
	private void keyboardNavigation(ClientGameTestContext context) {
		// Reset to a known state: menu open, ALL category, no search, top of list.
		context.runOnClient(mc -> {
			var m = menu(mc);
			m.setSearchQuery("");
			m.clearGridScrollForTest();
			m.setCategoryForTest(MenuCategory.ALL);
			m.clearKeyboardFocusForTest();
		});
		context.waitTicks(3);

		// Focus movement: Down moves sidebar focus, Right moves card focus.
		int navBefore = context.computeOnClient(mc -> menu(mc).focusedSidebarIndex());
		check(navBefore == -1, "keyboard cursor should start cleared, got nav=" + navBefore);
		context.getInput().pressKey(InputConstants.KEY_DOWN);
		context.waitTicks(2);
		int navAfterDown = context.computeOnClient(mc -> menu(mc).focusedSidebarIndex());
		check(navAfterDown >= 0, "Down should move sidebar focus, got " + navAfterDown);

		context.getInput().pressKey(InputConstants.KEY_RIGHT);
		context.waitTicks(2);
		int cardAfterRight = context.computeOnClient(mc -> menu(mc).focusedCardIndex());
		check(cardAfterRight >= 0, "Right should move card focus into the grid, got " + cardAfterRight);

		// Space toggles the focused card's module.
		boolean enabledBefore = context.computeOnClient(mc -> menu(mc).visibleEntries().get(menu(mc).focusedCardIndex()).enabled());
		boolean blocked = context.computeOnClient(mc -> menu(mc).isCardBlocked(menu(mc).focusedCardIndex()));
		check(!blocked, "keyboard nav test expects a non-blocked focused card");
		context.getInput().pressKey(InputConstants.KEY_SPACE);
		context.waitTicks(2);
		boolean enabledAfter = context.computeOnClient(mc -> menu(mc).visibleEntries().get(menu(mc).focusedCardIndex()).enabled());
		check(enabledAfter != enabledBefore, "Space should toggle the focused card's module");
		// Toggle back to leave state stable.
		context.getInput().pressKey(InputConstants.KEY_SPACE);
		context.waitTicks(2);
		boolean enabledRestored = context.computeOnClient(mc -> menu(mc).visibleEntries().get(menu(mc).focusedCardIndex()).enabled());
		check(enabledRestored == enabledBefore, "second Space should restore the focused card's module state");

		// Enter opens the focused card's settings page.
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		check(context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()),
			"Enter should open the focused card's settings page");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		check(!context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()),
			"Escape should close the settings page after keyboard activation");

		// Focused card stays visible when the list scrolls (issue #150).
		context.runOnClient(mc -> {
			var m = menu(mc);
			m.setSearchQuery("");
			m.clearGridScrollForTest();
			m.setCategoryForTest(MenuCategory.ALL);
			m.clearKeyboardFocusForTest();
		});
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.KEY_RIGHT); // enter grid
		context.waitTicks(1);
		for (int i = 0; i < 40; i++) {
			context.getInput().pressKey(InputConstants.KEY_DOWN);
		}
		context.waitTicks(3);
		int focused = context.computeOnClient(mc -> menu(mc).focusedCardIndex());
		check(focused > 0, "repeated Down should move card focus down, got " + focused);
		int[] focusPos = context.computeOnClient(mc -> {
			var m = menu(mc);
			int idx = m.focusedCardIndex();
			int[] center = m.cardBodyCenter(idx);
			int[] band = m.contentBand();
			return new int[]{center[1], band[0], band[1], idx};
		});
		check(focusPos[0] >= focusPos[1] && focusPos[0] < focusPos[2],
			"focused card must remain visible in the content band, y=" + focusPos[0]
				+ " band=[" + focusPos[1] + "," + focusPos[2] + "] index=" + focusPos[3]);

		// Filtering clamps focus to the filtered list and keeps it visible.
		context.runOnClient(mc -> menu(mc).setSearchQuery("fps"));
		context.waitTicks(3);
		int clampedFocus = context.computeOnClient(mc -> menu(mc).focusedCardIndex());
		int visibleCount = context.computeOnClient(mc -> menu(mc).visibleEntries().size());
		check(clampedFocus < visibleCount, "filtered list should clamp focused card index, focus=" + clampedFocus + " visible=" + visibleCount);
		if (clampedFocus >= 0) {
			int[] clampedPos = context.computeOnClient(mc -> {
				var m = menu(mc);
				int[] center = m.cardBodyCenter(m.focusedCardIndex());
				int[] band = m.contentBand();
				return new int[]{center[1], band[0], band[1]};
			});
			check(clampedPos[0] >= clampedPos[1] && clampedPos[0] < clampedPos[2],
				"clamped focused card must remain visible after filtering");
		}

		// Keyboard navigation works at GUI scales 1-4 (issue #150).
		for (int scale : new int[]{1, 2, 3, 4}) {
			final int s = scale;
			withGuiScale(context, s, () -> {
				context.runOnClient(mc -> {
					var m = menu(mc);
					m.setSearchQuery("");
					m.clearGridScrollForTest();
					m.setCategoryForTest(MenuCategory.ALL);
					m.clearKeyboardFocusForTest();
				});
				context.waitTicks(2);
				context.getInput().pressKey(InputConstants.KEY_DOWN);
				context.waitTicks(2);
				int nav = context.computeOnClient(mc -> menu(mc).focusedSidebarIndex());
				check(nav >= 0, "Down should move sidebar focus at GUI scale " + s + ", got " + nav);
				context.getInput().pressKey(InputConstants.KEY_RIGHT);
				context.waitTicks(2);
				int card = context.computeOnClient(mc -> menu(mc).focusedCardIndex());
				check(card >= 0, "Right should move card focus at GUI scale " + s + ", got " + card);
			});
		}
		// Restore default scale layout (withGuiScale restores, but be explicit).
		context.runOnClient(mc -> {
			if (mc.gui.screen() instanceof ImperiumMenuScreen m) {
				m.resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
			}
		});
		context.waitTicks(2);

		// Mouse movement clears the keyboard cursor.
		context.runOnClient(mc -> {
			var m = menu(mc);
			m.setSearchQuery("");
			m.clearGridScrollForTest();
			m.clearKeyboardFocusForTest();
		});
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.KEY_DOWN);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> menu(mc).focusedSidebarIndex()) >= 0,
			"Down should set nav focus before mouse-move check");
		context.runOnClient(mc -> {
			if (mc.gui.screen() instanceof ImperiumMenuScreen m) {
				m.mouseMoved(10, 10);
			}
		});
		context.waitTicks(2);
		check(context.computeOnClient(mc -> menu(mc).focusedSidebarIndex()) == -1,
			"mouse movement should clear the keyboard cursor");

		// Legacy themes keep/gain the same navigation (issue #150).
		for (MenuTheme theme : new MenuTheme[]{MenuTheme.CARVED, MenuTheme.CLASSIC}) {
			final MenuTheme t = theme;
			setTheme(context, t);
			context.runOnClient(mc -> {
				if (mc.gui.screen() instanceof ImperiumMenuScreen m) {
					m.resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
					m.setSearchQuery("");
					m.clearGridScrollForTest();
					m.setCategoryForTest(MenuCategory.ALL);
					m.clearKeyboardFocusForTest();
				}
			});
			context.waitTicks(2);
			context.getInput().pressKey(InputConstants.KEY_DOWN);
			context.waitTicks(2);
			int nav = context.computeOnClient(mc -> menu(mc).focusedSidebarIndex());
			check(nav >= 0, "Down should move sidebar focus in legacy theme " + t + ", got " + nav);
			context.getInput().pressKey(InputConstants.KEY_RIGHT);
			context.waitTicks(2);
			int card = context.computeOnClient(mc -> menu(mc).focusedCardIndex());
			check(card >= 0, "Right should move card focus in legacy theme " + t + ", got " + card);
		}
		setTheme(context, MenuTheme.IMPERIUM);

		// Restore clean state for following tests.
		context.runOnClient(mc -> {
			if (mc.gui.screen() instanceof ImperiumMenuScreen m) {
				m.setSearchQuery("");
				m.clearGridScrollForTest();
				m.setCategoryForTest(MenuCategory.ALL);
				m.clearKeyboardFocusForTest();
				m.resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
			}
		});
		context.waitTicks(2);
	}

	private void storePillOpensTheStore(ClientGameTestContext context) {
		AtomicReference<URI> opened = new AtomicReference<>();
		Function2<net.minecraft.client.gui.screens.Screen, URI, Unit> original = UrlOpener.getOpener();
		UrlOpener.setOpener((screen, uri) -> {
			opened.set(uri);
			return Unit.INSTANCE;
		});
		try {
			clickGui(context, context.computeOnClient(mc -> menu(mc).storePillCenter()));
			context.waitTicks(3);
			check(URI.create(StoreLinks.BASE_URL).equals(opened.get()),
				"the Store pill must open " + StoreLinks.BASE_URL + ", got " + opened.get());
		} finally {
			UrlOpener.setOpener(original);
		}
	}

	/**
	 * Issue #87: the menu's Account entry opens the read-only account view, and the view's
	 * state mapping renders success, error and empty without network (the API is injected).
	 */
	private void accountPillOpensTheAccountScreen(ClientGameTestContext context) {
		clickGui(context, context.computeOnClient(mc -> menu(mc).accountPillCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof AccountScreen,
			"the Account pill must open AccountScreen, got " + context.computeOnClient(mc -> mc.gui.screen()));
		context.takeScreenshot("imperium-account-offline");

		ClientApi.CosmeticsSnapshot cosmetics = new ClientApi.CosmeticsSnapshot(
			List.of("hat_crown", "hat_halo", "trail_flame", "kill_boom", "mystery"),
			"trail_flame", "hat_crown", "kill_boom", null);
		ClientApi.BalancesSnapshot balances = new ClientApi.BalancesSnapshot(1234.5, 20.0, 0.0, 3.25);
		context.setScreen(() -> new AccountScreen(null, new FakeAccountOverviewApi(
			new ClientApi.FetchResult.Ok<>(cosmetics), new ClientApi.FetchResult.Ok<>(balances))));
		context.waitForScreen(AccountScreen.class);
		context.waitTicks(5);
		check("ready".equals(context.computeOnClient(mc -> account(mc).cosmeticsStateName())),
			"successful cosmetics must map to the ready state");
		check("ready".equals(context.computeOnClient(mc -> account(mc).balancesStateName())),
			"successful balances must map to the ready state");
		check(context.computeOnClient(mc -> account(mc).cosmeticsGroupCount()) == 4,
			"the seeded cosmetics must render 4 groups (hat, trail, kill, other), got "
				+ context.computeOnClient(mc -> account(mc).cosmeticsGroupCount()));
		check(context.computeOnClient(mc -> account(mc).balanceRowCount()) == 4,
			"all four wallets must render, got " + context.computeOnClient(mc -> account(mc).balanceRowCount()));
		context.takeScreenshot("imperium-account-overview");

		withGuiScale(context, 3, () -> {
			context.waitTicks(3);
			context.takeScreenshot("imperium-account-overview-scale3");
		});

		context.setScreen(() -> new AccountScreen(null, new FakeAccountOverviewApi(
			new ClientApi.FetchResult.HttpError(503), ClientApi.FetchResult.NetworkError.INSTANCE)));
		context.waitForScreen(AccountScreen.class);
		context.waitTicks(5);
		check(context.computeOnClient(mc -> account(mc).cosmeticsStateName()).startsWith("unavailable:"),
			"an HTTP error must render an unavailable state, not a crash");
		check(context.computeOnClient(mc -> account(mc).balancesStateName()).startsWith("unavailable:"),
			"a network error must render an unavailable state, not a crash");
		context.takeScreenshot("imperium-account-error");

		context.setScreen(() -> new AccountScreen(null, new FakeAccountOverviewApi(
			new ClientApi.FetchResult.Ok<>(new ClientApi.CosmeticsSnapshot(List.of(), null, null, null, null)),
			new ClientApi.FetchResult.Ok<>(new ClientApi.BalancesSnapshot(0.0, 0.0, 0.0, 0.0)))));
		context.waitForScreen(AccountScreen.class);
		context.waitTicks(5);
		check("empty".equals(context.computeOnClient(mc -> account(mc).cosmeticsStateName())),
			"no owned cosmetics must map to the empty state");
		check(context.computeOnClient(mc -> account(mc).balanceRowCount()) == 4,
			"zero balances must still render all four wallets");
		context.takeScreenshot("imperium-account-empty");

		// Back to the menu for the rest of the suite.
		context.setScreen(() -> new ImperiumMenuScreen(null));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);
	}

	private static AccountScreen account(Minecraft mc) {
		if (mc.gui.screen() instanceof AccountScreen screen) {
			return screen;
		}
		throw new AssertionError("expected AccountScreen, got " + mc.gui.screen());
	}

	/**
	 * Issue #160: the Cosmetics footer entry opens the read-only Cosmetics page in place inside
	 * the Imperium shell (v3 full/compact pills and the legacy button). The injected
	 * AccountOverviewApi proves the ready/offline/network/server/malformed/empty states, the
	 * active marker and the four equipped slots without network, and balances are never fetched.
	 */
	private void cosmeticsSectionInShell(ClientGameTestContext context) {
		ClientApi.CosmeticsSnapshot seeded = new ClientApi.CosmeticsSnapshot(
			List.of("hat_crown", "hat_halo", "trail_flame", "kill_boom", "mystery"),
			"trail_flame", "hat_crown", "kill_boom", null);
		FakeAccountOverviewApi api = new FakeAccountOverviewApi(
			new ClientApi.FetchResult.Ok<>(seeded), ClientApi.FetchResult.NetworkError.INSTANCE);
		context.setScreen(() -> new ImperiumMenuScreen(null, api));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);

		// v3 footer: the Cosmetics pill centre hits its own pill and opens the page in place.
		int[] cosmeticsPill = context.computeOnClient(mc -> menu(mc).cosmeticsPillCenter());
		int[] profilesPill = context.computeOnClient(mc -> menu(mc).profilesPillCenter());
		check(cosmeticsPill[0] != profilesPill[0] || cosmeticsPill[1] != profilesPill[1],
			"the Cosmetics pill must have its own centre, separate from Profiles");
		clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPillCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"the Cosmetics pill must stay inside the Imperium shell");
		check(context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"the Cosmetics pill must open the in-shell Cosmetics page");
		check(!context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()),
			"the Cosmetics page must not open the settings panel");
		check(!context.computeOnClient(mc -> menu(mc).isProfilesPageOpen()),
			"the Cosmetics page must not open the Profiles page");
		check("ready".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
			"seeded cosmetics must map to the ready state, got " + context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName()));
		check(context.computeOnClient(mc -> menu(mc).cosmeticsEquippedRowCount()) == 4,
			"all four equipped slots must render, got " + context.computeOnClient(mc -> menu(mc).cosmeticsEquippedRowCount()));
		check(context.computeOnClient(mc -> menu(mc).cosmeticsOwnedGroupCount()) == 4,
			"owned cosmetics must group by slot (hat/trail/kill/other), got "
				+ context.computeOnClient(mc -> menu(mc).cosmeticsOwnedGroupCount()));
		check(List.of("hat_crown", "trail_flame", "kill_boom").equals(
			context.computeOnClient(mc -> menu(mc).cosmeticsActiveIds())),
			"the active marker must follow the summary's active ids, got "
				+ context.computeOnClient(mc -> menu(mc).cosmeticsActiveIds()));
		check(api.cosmeticsCalls >= 1, "opening the Cosmetics page must load from the injected AccountOverviewApi");
		check(api.balancesCalls == 0, "the Cosmetics page must never fetch balances, got " + api.balancesCalls);

		boolean contentOk = context.computeOnClient(mc -> {
			List<String> texts = menu(mc).cosmeticsPageTexts();
			String blob = String.join("\n", texts);
			return texts.contains(Component.translatable("imperium.account.cosmetics.equipped").getString())
				&& texts.contains(Component.translatable("imperium.account.cosmetics.owned").getString())
				&& blob.contains("Hat Crown") && blob.contains("Hat Halo")
				&& blob.contains("Trail Flame") && blob.contains("Kill Boom") && blob.contains("Mystery")
				&& blob.contains(Component.translatable("imperium.account.cosmetics.active").getString())
				&& blob.contains(Component.translatable("imperium.account.cosmetics.none").getString())
				&& !blob.contains("hat_crown") && !blob.contains("trail_flame");
		});
		check(contentOk, "the Cosmetics page must show four slots (None when unset), pretty ids, groups, counts and the active marker");
		int[] band = context.computeOnClient(mc -> menu(mc).cosmeticsPageBand());
		check(band[1] > band[0], "the Cosmetics page scroll band must be non-empty, got [" + band[0] + "," + band[1] + ")");
		context.takeScreenshot("imperium-menu-cosmetics");

		// Refresh re-loads through the injected API, delivered on the client thread.
		int callsBeforeRefresh = api.cosmeticsCalls;
		clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPageRefreshCenter()));
		context.waitTicks(5);
		check(api.cosmeticsCalls == callsBeforeRefresh + 1,
			"Refresh must re-load through the injected AccountOverviewApi, got " + callsBeforeRefresh + " -> " + api.cosmeticsCalls);
		check("ready".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
			"Refresh must land back on the ready state after the client-thread completion");

		// Back pill returns to the module grid.
		clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPageBackCenter()));
		context.waitTicks(3);
		check(!context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"the Back pill must close the Cosmetics page");
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"Back must return to the module grid on the same ImperiumMenuScreen");
		check(context.computeOnClient(mc -> menu(mc).visibleEntries().size()) > 0,
			"the module grid must be visible again after closing the Cosmetics page");

		// Reopen, then the first Escape closes only the page (not the menu).
		clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPillCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()), "the Cosmetics pill must reopen the page");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"the first Escape must keep the Imperium menu open");
		check(!context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"the first Escape must close the Cosmetics page");

		// Reopen, then a sidebar category click returns to the grid.
		clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPillCenter()));
		context.waitTicks(5);
		clickGui(context, context.computeOnClient(mc -> menu(mc).categoryCenter(MenuCategory.RENDER)));
		context.waitTicks(3);
		check(!context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"a sidebar category click must close the Cosmetics page");
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"a sidebar category click must stay on the Imperium menu grid");

		// Footer pill centres hit their own targets: Profiles opens Profiles, not Cosmetics.
		clickGui(context, context.computeOnClient(mc -> menu(mc).profilesPillCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> menu(mc).isProfilesPageOpen())
			&& !context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"the Profiles pill centre must open Profiles, not Cosmetics");
		clickGui(context, context.computeOnClient(mc -> menu(mc).backPillCenter()));
		context.waitTicks(3);
		check(!context.computeOnClient(mc -> menu(mc).isProfilesPageOpen()),
			"Back must close Profiles before the scale passes");

		// GUI scale 3: compact footer pills and the narrow layout screenshot.
		withGuiScale(context, 3, () -> {
			context.waitTicks(3);
			clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPillCenter()));
			context.waitTicks(5);
			check(context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
				"the compact Cosmetics pill centre must open the page at GUI scale 3");
			check("ready".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
				"the compact Cosmetics page must still be ready at GUI scale 3");
			int[] compactBand = context.computeOnClient(mc -> menu(mc).cosmeticsPageBand());
			check(compactBand[1] > compactBand[0],
				"the compact Cosmetics page band must be non-empty, got [" + compactBand[0] + "," + compactBand[1] + ")");
			context.takeScreenshot("imperium-menu-cosmetics-scale3");
			clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPageBackCenter()));
			context.waitTicks(3);
			check(!context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
				"the compact Back pill must close the Cosmetics page");
		});

		// GUI scale 1: the taller window uses the full footer pills instead of the compact strip.
		withGuiScale(context, 1, () -> {
			context.waitTicks(3);
			clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPillCenter()));
			context.waitTicks(5);
			check(context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
				"the full-footer Cosmetics pill centre must open the page at GUI scale 1");
			check("ready".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
				"the full-footer Cosmetics page must be ready at GUI scale 1");
			context.takeScreenshot("imperium-menu-cosmetics-full-footer");
			clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPageBackCenter()));
			context.waitTicks(3);
			check(!context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
				"the full-footer Back pill must close the Cosmetics page");
		});

		// Not signed in (offline): the dedicated Cosmetics prompt, never a balances fetch.
		FakeAccountOverviewApi offline = new FakeAccountOverviewApi(
			ClientApi.FetchResult.AuthUnavailable.INSTANCE,
			new ClientApi.FetchResult.Ok<>(new ClientApi.BalancesSnapshot(1, 2, 3, 4)));
		openCosmeticsWith(context, offline);
		check("unavailable:OFFLINE".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
			"not signed in must map to unavailable:OFFLINE, got " + context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName()));
		check(context.computeOnClient(mc -> cosmeticsMessageShown(mc, "imperium.cosmetics.error.offline")),
			"not signed in must show the honest offline Cosmetics prompt");
		check(offline.balancesCalls == 0, "the offline Cosmetics page must not fetch balances");
		context.takeScreenshot("imperium-menu-cosmetics-offline");

		// Unreachable network.
		FakeAccountOverviewApi network = new FakeAccountOverviewApi(
			ClientApi.FetchResult.NetworkError.INSTANCE, ClientApi.FetchResult.NetworkError.INSTANCE);
		openCosmeticsWith(context, network);
		check("unavailable:NETWORK".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
			"an unreachable network must map to unavailable:NETWORK, got " + context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName()));
		check(context.computeOnClient(mc -> cosmeticsMessageShown(mc, "imperium.account.error.network")),
			"an unreachable network must show the network error message");
		check(network.balancesCalls == 0, "the network-error Cosmetics page must not fetch balances");

		// Server error (HTTP 503).
		FakeAccountOverviewApi server = new FakeAccountOverviewApi(
			new ClientApi.FetchResult.HttpError(503), new ClientApi.FetchResult.HttpError(503));
		openCosmeticsWith(context, server);
		check("unavailable:SERVER".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
			"an HTTP error must map to unavailable:SERVER, got " + context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName()));
		check(context.computeOnClient(mc -> cosmeticsMessageShown(mc, "imperium.account.error.server")),
			"an HTTP error must show the server error message");
		context.takeScreenshot("imperium-menu-cosmetics-server-error");

		// Malformed payload.
		FakeAccountOverviewApi malformed = new FakeAccountOverviewApi(
			ClientApi.FetchResult.Malformed.INSTANCE, ClientApi.FetchResult.Malformed.INSTANCE);
		openCosmeticsWith(context, malformed);
		check("unavailable:MALFORMED".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
			"a malformed payload must map to unavailable:MALFORMED, got " + context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName()));
		check(context.computeOnClient(mc -> cosmeticsMessageShown(mc, "imperium.account.error.malformed")),
			"a malformed payload must show the malformed error message");

		// Exceptional future: honest server message, never an exception.
		FakeAccountOverviewApi exceptional = new FakeAccountOverviewApi(
			new ClientApi.FetchResult.Ok<>(seeded), new ClientApi.FetchResult.Ok<>(new ClientApi.BalancesSnapshot(0, 0, 0, 0)), true);
		openCosmeticsWith(context, exceptional);
		check("unavailable:SERVER".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
			"an exceptional future must map to unavailable:SERVER, got " + context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName()));
		check(context.computeOnClient(mc -> cosmeticsMessageShown(mc, "imperium.account.error.server")),
			"an exceptional future must show the server error message");

		// Empty: no owned cosmetics shows the existing empty message.
		FakeAccountOverviewApi empty = new FakeAccountOverviewApi(
			new ClientApi.FetchResult.Ok<>(new ClientApi.CosmeticsSnapshot(List.of(), null, null, null, null)),
			new ClientApi.FetchResult.Ok<>(new ClientApi.BalancesSnapshot(0, 0, 0, 0)));
		openCosmeticsWith(context, empty);
		check("empty".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
			"no owned cosmetics must map to empty, got " + context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName()));
		check(context.computeOnClient(mc -> cosmeticsMessageShown(mc, "imperium.account.cosmetics.empty")),
			"the empty state must show the existing empty cosmetics message");
		context.takeScreenshot("imperium-menu-cosmetics-empty");

		// Legacy theme: the footer Cosmetics button opens the page in place; Back and Escape close it.
		setTheme(context, MenuTheme.CARVED);
		FakeAccountOverviewApi legacyApi = new FakeAccountOverviewApi(
			new ClientApi.FetchResult.Ok<>(seeded), ClientApi.FetchResult.NetworkError.INSTANCE);
		context.setScreen(() -> new ImperiumMenuScreen(null, legacyApi));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);
		clickGui(context, context.computeOnClient(mc -> menu(mc).legacyCosmeticsButtonCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"the legacy Cosmetics button must stay inside the Imperium shell");
		check(context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"the legacy Cosmetics button must open the in-shell Cosmetics page");
		check("ready".equals(context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName())),
			"the legacy Cosmetics page must be ready, got " + context.computeOnClient(mc -> menu(mc).cosmeticsPageStateName()));
		check(context.computeOnClient(mc -> menu(mc).cosmeticsEquippedRowCount()) == 4,
			"the legacy Cosmetics page must render the four equipped slots");
		context.takeScreenshot("imperium-menu-cosmetics-legacy");
		clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPageBackCenter()));
		context.waitTicks(3);
		check(!context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"the legacy Back button must close the Cosmetics page");
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"the legacy Back button must return to the module grid");

		clickGui(context, context.computeOnClient(mc -> menu(mc).legacyCosmeticsButtonCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()), "the legacy button must reopen the page");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"the legacy first Escape must keep the menu open");
		check(!context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"the legacy first Escape must close the Cosmetics page");

		// Restore v3 theme and a fresh menu for the remaining tests in the suite.
		setTheme(context, MenuTheme.IMPERIUM);
		context.setScreen(() -> new ImperiumMenuScreen(null));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);
	}

	private static void openCosmeticsWith(ClientGameTestContext context, FakeAccountOverviewApi fake) {
		context.setScreen(() -> new ImperiumMenuScreen(null, fake));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(3);
		clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPillCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"the Cosmetics pill must open the page for the state under test");
	}

	private static boolean cosmeticsMessageShown(Minecraft mc, String key) {
		String expected = Component.translatable(key).getString();
		for (String text : menu(mc).cosmeticsPageTexts()) {
			if (text.contains(expected)) return true;
		}
		return false;
	}

	/**
	 * Issue #145: the Profiles footer pill opens the profiles page in place inside the
	 * Imperium shell (v3 and legacy), back returns to the module grid, and the page lists
	 * profiles with the active marker and mutates only through Profiles.getInstance().
	 */
	private void profilesPageInPlace(ClientGameTestContext context) {
		Profiles profiles = Profiles.getInstance();
		String originalName = profiles.getCurrent() != null ? profiles.getCurrent().name() : null;
		int originalCount = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());

		// v3: footer pill opens the Profiles page in place (no screen change).
		clickGui(context, context.computeOnClient(mc -> menu(mc).profilesPillCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"Profiles pill must stay inside the Imperium shell");
		check(context.computeOnClient(mc -> menu(mc).isProfilesPageOpen()),
			"Profiles pill must open the in-shell profiles page");
		check(!context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()),
			"profiles page must not open the settings panel");
		check(context.computeOnClient(mc -> menu(mc).profileRowCountForTest()) >= 1,
			"profiles page must list at least the current profile");
		// the active profile is marked
		boolean anyCurrent = context.computeOnClient(mc -> {
			ImperiumMenuScreen m = menu(mc);
			for (int i = 0; i < m.profileRowCountForTest(); i++) {
				if (m.isProfileCurrentForTest(i)) return true;
			}
			return false;
		});
		check(anyCurrent, "the active profile must be marked on the profiles page");
		context.takeScreenshot("imperium-menu-profiles");

		// Back returns to the module grid.
		clickGui(context, context.computeOnClient(mc -> menu(mc).backPillCenter()));
		context.waitTicks(3);
		check(!context.computeOnClient(mc -> menu(mc).isProfilesPageOpen()),
			"back must close the profiles page");
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"back must return to the Imperium module grid (same shell)");

		// Operations mutate only Profiles.getInstance().
		clickGui(context, context.computeOnClient(mc -> menu(mc).profilesPillCenter()));
		context.waitTicks(5);
		int before = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());

		// New profile
		clickGui(context, context.computeOnClient(mc -> menu(mc).profilesFooterActionCenterForTest("new")));
		context.waitTicks(5);
		int afterNew = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());
		check(afterNew == before + 1, "new profile must add one profile, got " + before + " -> " + afterNew);

		// Duplicate the last (newly created) profile
		int newIndex = afterNew - 1;
		clickGui(context, context.computeOnClient(mc -> menu(mc).profileActionCenterForTest(newIndex, "duplicate")));
		context.waitTicks(5);
		int afterDup = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());
		check(afterDup == afterNew + 1, "duplicate must add one profile, got " + afterNew + " -> " + afterDup);

		// Switch to the duplicated profile
		int dupIndex = afterDup - 1;
		clickGui(context, context.computeOnClient(mc -> menu(mc).profileActionCenterForTest(dupIndex, "switch")));
		context.waitTicks(5);
		final int dupIndexFinal = dupIndex;
		check(context.computeOnClient(mc -> menu(mc).isProfileCurrentForTest(dupIndexFinal)),
			"switch must mark the selected profile active");

		// Delete with confirmation: switch back to original first, then delete the non-current dup.
		final String originalNameFinal = originalName;
		int origIndex = context.computeOnClient(mc -> {
			ImperiumMenuScreen m = menu(mc);
			for (int i = 0; i < m.profileRowCountForTest(); i++) {
				if (originalNameFinal != null && originalNameFinal.equals(m.profileNameForTest(i))) return i;
			}
			return 0;
		});
		final int origIndexFinal = origIndex;
		clickGui(context, context.computeOnClient(mc -> menu(mc).profileActionCenterForTest(origIndexFinal, "switch")));
		context.waitTicks(5);
		int deleteIndex = context.computeOnClient(mc -> {
			ImperiumMenuScreen m = menu(mc);
			for (int i = m.profileRowCountForTest() - 1; i >= 0; i--) {
				if (!m.isProfileCurrentForTest(i)) return i;
			}
			return -1;
		});
		check(deleteIndex >= 0, "there must be a non-current profile to delete");
		final int deleteIndexFinal = deleteIndex;
		clickGui(context, context.computeOnClient(mc -> menu(mc).profileActionCenterForTest(deleteIndexFinal, "delete")));
		context.waitTicks(3);
		check(context.computeOnClient(mc -> menu(mc).hasPendingDeleteForTest()),
			"delete must ask for confirmation first");
		int countBeforeConfirm = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());
		clickGui(context, context.computeOnClient(mc -> menu(mc).profileActionCenterForTest(deleteIndexFinal, "delete_confirm")));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> menu(mc).profileRowCountForTest()) == countBeforeConfirm - 1,
			"confirmed delete must remove the profile");
		check(!context.computeOnClient(mc -> menu(mc).hasPendingDeleteForTest()),
			"confirmation state must clear after delete");

		// clean up remaining created profile(s)
		while (context.computeOnClient(mc -> menu(mc).profileRowCountForTest()) > before) {
			int idx = context.computeOnClient(mc -> {
				ImperiumMenuScreen m = menu(mc);
				for (int i = m.profileRowCountForTest() - 1; i >= 0; i--) {
					if (!m.isProfileCurrentForTest(i)) return i;
				}
				return -1;
			});
			if (idx < 0) break;
			final int di = idx;
			clickGui(context, context.computeOnClient(mc -> menu(mc).profileActionCenterForTest(di, "delete")));
			context.waitTicks(2);
			clickGui(context, context.computeOnClient(mc -> menu(mc).profileActionCenterForTest(di, "delete_confirm")));
			context.waitTicks(3);
		}
		check(context.computeOnClient(mc -> menu(mc).profileRowCountForTest()) == before,
			"profiles count must be restored after cleanup");

		// Legacy layout: footer Profiles button opens in place.
		setTheme(context, MenuTheme.CARVED);
		context.setScreen(() -> new ImperiumMenuScreen(null));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);
		int[] legacyProfilesPos = context.computeOnClient(mc -> {
			ImperiumMenuScreen m = menu(mc);
			for (var child : m.children()) {
				if (child instanceof net.minecraft.client.gui.components.AbstractWidget w
						&& w.getMessage().getString().equals(Component.translatable("imperium.menu.profiles").getString())) {
					return new int[] { w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2 };
				}
			}
			return null;
		});
		check(legacyProfilesPos != null, "legacy Profiles footer button not found");
		clickGui(context, legacyProfilesPos);
		context.waitTicks(3);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"legacy Profiles button must stay inside the Imperium shell");
		check(context.computeOnClient(mc -> menu(mc).isProfilesPageOpen()),
			"legacy Profiles button must open the in-shell profiles page");
		// Back returns to the module grid.
		clickGui(context, context.computeOnClient(mc -> menu(mc).backPillCenter()));
		context.waitTicks(3);
		check(!context.computeOnClient(mc -> menu(mc).isProfilesPageOpen()),
			"back must close the legacy profiles page");

		// Restore v3 theme and menu for remaining tests.
		setTheme(context, MenuTheme.IMPERIUM);
		context.setScreen(() -> new ImperiumMenuScreen(null));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);

		check(profiles.getCurrent() != null && (originalName == null || originalName.equals(profiles.getCurrent().name())),
			"current profile must remain " + originalName);
	}

	/**
	 * The v3 title shell: constructing a vanilla TitleScreen must swap in the Imperium layout
	 * (TitleScreenMixin), and the live player-count parser handles real and broken payloads.
	 */
	private void titleShellScreenshot(ClientGameTestContext context) {
		try {
			context.setScreen(() -> new TitleScreen());
			context.waitTicks(5);
			check(context.computeOnClient(mc -> mc.gui.screen() instanceof ImperiumTitleScreen),
				"a vanilla TitleScreen should be swapped for the Imperium title shell");
			context.waitTicks(10);
			context.takeScreenshot("imperium-title");
			String parsed = ImperiumTitleScreen.parsePlayerCount("{\"players\":{\"online\":12,\"max\":50}}");
			check("12 / 50".equals(parsed), "the status parser should read players.online/max, got " + parsed);
			check(ImperiumTitleScreen.parsePlayerCount("<html>offline</html>") == null,
				"the status parser should fail gracefully on a non-JSON body");
			titleButtonsAndAccountPill(context);
			// GUI scale 3 (the gametest window is only ~160 GUI px tall there, so this also
			// pins the small-height fit): same order, stack above the footer, and the
			// Singleplayer button still opens the world list.
			withGuiScale(context, 3, () -> {
				context.waitTicks(5);
				checkTitleGeometry(context, "GUI scale 3");
				context.takeScreenshot("imperium-title-column-scale3");
				clickGui(context, context.computeOnClient(mc -> requireTitle(mc).singleplayerCenter()));
				context.waitTicks(5);
				check(context.computeOnClient(mc -> mc.gui.screen()) instanceof SelectWorldScreen,
					"Singleplayer at GUI scale 3 must open SelectWorldScreen, got "
						+ context.computeOnClient(mc -> mc.gui.screen()));
				context.setScreen(ImperiumTitleScreen::new);
				context.waitForScreen(ImperiumTitleScreen.class);
				context.waitTicks(5);
			});

			// The shell must also hold together at GUI scale 3 (the spec's second scale).
			withGuiScale(context, 3, () -> {
				context.waitTicks(5);
				context.takeScreenshot("imperium-title-scale3");
			});

			// The client-settings circle opens the general options page INSIDE the menu
			// shell (the requestGeneralSettings hook), never the old standalone screen.
			context.runOnClient(mc -> mc.gui.setScreen(ImperiumMenuScreen.requestGeneralSettings(new TitleScreen())));
			context.waitForScreen(ImperiumMenuScreen.class);
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()),
				"the title client circle should open the menu with the general settings page showing");
			check(context.computeOnClient(mc -> "general".equals(menu(mc).settingsEntryId())),
				"the title client circle should open the general entry, got "
					+ context.computeOnClient(mc -> menu(mc).settingsEntryId()));
			context.takeScreenshot("imperium-title-client-settings");
		} finally {
			context.setScreen(() -> null);
			context.waitTicks(2);
		}
	}

	/**
	 * Issue #59: the centre column carries Play Romanica, Singleplayer, Multiplayer, then
	 * Options/Quit (mockup 04 order); Singleplayer/Multiplayer open the vanilla lists with the
	 * title as parent; the account pill reads the account type, and clicking it still opens
	 * account switching. Before this change none of these buttons/hooks existed.
	 */
	private void titleButtonsAndAccountPill(ClientGameTestContext context) {
		checkTitleGeometry(context, "GUI scale 2");
		context.waitTicks(5);
		context.takeScreenshot("imperium-title-column");

		clickGui(context, context.computeOnClient(mc -> requireTitle(mc).singleplayerCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof SelectWorldScreen,
			"clicking Singleplayer must open SelectWorldScreen, got "
				+ context.computeOnClient(mc -> mc.gui.screen()));
		resetToTitle(context);

		clickGui(context, context.computeOnClient(mc -> requireTitle(mc).multiplayerCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof JoinMultiplayerScreen,
			"clicking Multiplayer must open JoinMultiplayerScreen, got "
				+ context.computeOnClient(mc -> mc.gui.screen()));
		resetToTitle(context);

		clickGui(context, context.computeOnClient(mc -> requireTitle(mc).accountCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof AccountsScreen,
			"clicking the account pill must still open account switching, got "
				+ context.computeOnClient(mc -> mc.gui.screen()));
		resetToTitle(context);
	}

	private static void resetToTitle(ClientGameTestContext context) {
		context.setScreen(ImperiumTitleScreen::new);
		context.waitForScreen(ImperiumTitleScreen.class);
		context.waitTicks(5);
	}

	/** Column order + footer clearance + account-type subtitle, at the current GUI scale. */
	private static void checkTitleGeometry(ClientGameTestContext context, String where) {
		int playY = context.computeOnClient(mc -> requireTitle(mc).playCenter()[1]);
		int singleY = context.computeOnClient(mc -> requireTitle(mc).singleplayerCenter()[1]);
		int multiY = context.computeOnClient(mc -> requireTitle(mc).multiplayerCenter()[1]);
		int optionsY = context.computeOnClient(mc -> requireTitle(mc).optionsCenter()[1]);
		check(playY < singleY && singleY < multiY && multiY < optionsY,
			where + ": centre column must read Play, Singleplayer, Multiplayer, Options (got playY="
				+ playY + ", singleY=" + singleY + ", multiY=" + multiY + ", optionsY=" + optionsY + ")");
		int bottom = context.computeOnClient(mc -> requireTitle(mc).titleStackBottom());
		int guiHeight = context.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight());
		// ImperiumTitleScreen FOOTER_H = 14: the stack must end above the footer/'What's new' line.
		check(bottom <= guiHeight - 14,
			where + ": title stack bottom " + bottom + " must clear the footer (height " + guiHeight + ")");

		String expectedType = context.computeOnClient(mc -> {
			var current = Auth.getInstance().getCurrent();
			return current == null || current.isOffline() ? "Offline" : "Microsoft";
		});
		String subtitle = context.computeOnClient(mc -> requireTitle(mc).accountSubtitleText());
		check(expectedType.equals(subtitle),
			where + ": account pill must show the account type '" + expectedType + "', got '" + subtitle + "'");
		String switchText = context.computeOnClient(
			mc -> Component.translatable("imperium.title.switch_account").getString());
		check(!switchText.equals(subtitle),
			where + ": account pill must not fall back to the static switch-account string");
	}

	private static ImperiumTitleScreen requireTitle(Minecraft mc) {
		if (mc.gui.screen() instanceof ImperiumTitleScreen title) {
			return title;
		}
		throw new AssertionError("expected ImperiumTitleScreen, got " + mc.gui.screen());
	}

	/**
	 * With no world open, an ungranted gated module is server-blocked: the card renders the
	 * blocked state (red tint, block glyph, reason line) and cannot be toggled.
	 */
	private void blockedCardOnTitleScreen(ClientGameTestContext context) {
		try {
			ImperiumClientSession.getInstance().reset();
			context.setScreen(() -> new ImperiumMenuScreen(null));
			context.waitForScreen(ImperiumMenuScreen.class);
			context.waitTicks(5);
			context.runOnClient(mc -> menu(mc).setSearchQuery("autofish"));
			context.waitTicks(3);
			int fishIndex = context.computeOnClient(mc -> indexOfAny(menu(mc), "autofish"));
			check(fishIndex >= 0, "searching \"autofish\" should show the auto-fish card");
			check(context.computeOnClient(mc -> menu(mc).isCardBlocked(fishIndex)),
				"the auto-fish card should render blocked without a server grant");
			check(!context.computeOnClient(mc -> menu(mc).visibleEntries().get(fishIndex).enabled()),
				"a blocked module must not read as enabled");
			clickGui(context, context.computeOnClient(mc -> menu(mc).cardBodyCenter(fishIndex)));
			context.waitTicks(3);
			check(!context.computeOnClient(mc -> menu(mc).visibleEntries().get(fishIndex).enabled()),
				"clicking a blocked card must not enable the module");
			context.takeScreenshot("imperium-menu-blocked");
		} finally {
			context.setScreen(() -> null);
			context.waitTicks(2);
			ImperiumClientSession.getInstance().reset();
		}
	}

	/**
	 * QoL cards (auto_eat here) ship enabled-by-default: with no features packet at all the
	 * card must NOT render server-blocked and must toggle; only an explicit server deny
	 * blocks it, and a disconnect reset restores it.
	 */
	private void qoLCardBlockedOnlyOnDeny(ClientGameTestContext context) {
		boolean wasEnabled = false;
		try {
			ImperiumClientSession.getInstance().reset();
			context.setScreen(() -> new ImperiumMenuScreen(null));
			context.waitForScreen(ImperiumMenuScreen.class);
			context.waitTicks(5);
			context.runOnClient(mc -> menu(mc).setSearchQuery("autoeat"));
			context.waitTicks(3);
			int eatIndex = context.computeOnClient(mc -> indexOfAny(menu(mc), "autoeat"));
			check(eatIndex >= 0, "searching \"autoeat\" should show the auto-eat card");
			wasEnabled = context.computeOnClient(mc -> menu(mc).visibleEntries().get(eatIndex).enabled());
			check(!context.computeOnClient(mc -> menu(mc).isCardBlocked(eatIndex)),
				"a QoL card must not render blocked without any server allow packet");
			clickGui(context, context.computeOnClient(mc -> menu(mc).cardBodyCenter(eatIndex)));
			context.waitTicks(3);
			boolean afterClick = context.computeOnClient(mc -> menu(mc).visibleEntries().get(eatIndex).enabled());
			check(afterClick != wasEnabled, "a QoL card must be toggleable with no allow packet");

			ImperiumClientSession.getInstance().applyFeatures("{\"version\":2,\"allow\":[],\"deny\":[\"auto_eat\"]}");
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).isCardBlocked(eatIndex)),
				"a QoL card must render blocked after an explicit server deny");
			context.takeScreenshot("imperium-menu-qol-blocked");

			ImperiumClientSession.getInstance().reset();
			context.waitTicks(3);
			check(!context.computeOnClient(mc -> menu(mc).isCardBlocked(eatIndex)),
				"a QoL card must be restored after disconnect");
		} finally {
			boolean restoreTo = wasEnabled;
			context.runOnClient(mc -> io.github.axolotlclient.modules.autoutils.AutoEat.getInstance().enabled.set(restoreTo));
			context.setScreen(() -> null);
			context.waitTicks(2);
			ImperiumClientSession.getInstance().reset();
		}
	}

	/**
	 * Issue #43: searching a term that occurs only in a setting's translated label lists
	 * the owning module's card with a setting tag, a blocked module keeps showing the
	 * blocked reason instead, and opening the settings scrolls the first matching row
	 * into view.
	 */
	private void settingSearchOnTitleScreen(ClientGameTestContext context) {
		try {
			ImperiumClientSession.getInstance().reset();
			context.setScreen(() -> new ImperiumMenuScreen(null));
			context.waitForScreen(ImperiumMenuScreen.class);
			context.waitTicks(5);

			// "duration color" occurs only in the Boosts HUD's Duration Color settings
			// (never in its name or id), so the card is hidden unless settings match.
			context.runOnClient(mc -> menu(mc).setSearchQuery("duration color"));
			context.waitTicks(3);
			int boostsIndex = context.computeOnClient(mc -> indexOfId(menu(mc), "hud/imperiumclient:boostshud"));
			check(boostsIndex >= 0, "searching a Boosts setting label (\"duration color\") should show the Boosts HUD card");
			String boostsTag = context.computeOnClient(mc -> menu(mc).cardTagText(boostsIndex));
			check(boostsTag != null && boostsTag.contains("Duration Color"),
				"the Boosts card should carry a setting tag naming Duration Color, got " + boostsTag);
			context.takeScreenshot("imperium-menu-setting-search-scale2");

			// Issue #97: at GUI scale 3 the card is only 105px wide, so the tag gets its own
			// full-width line and drops the "Setting: " prefix instead of truncating to it.
			withGuiScale(context, 3, () -> {
				context.runOnClient(mc -> menu(mc).setSearchQuery("duration color"));
				context.waitTicks(3);
				int narrowIndex = context.computeOnClient(mc -> indexOfId(menu(mc), "hud/imperiumclient:boostshud"));
				check(narrowIndex >= 0, "the Boosts card should stay listed at GUI scale 3");
				String narrowTag = context.computeOnClient(mc -> menu(mc).cardTagText(narrowIndex));
				check(narrowTag != null && narrowTag.contains("Duration Color"),
					"at GUI scale 3 the tag must keep the full setting name, got " + narrowTag);
				int[] tagBounds = context.computeOnClient(mc -> menu(mc).cardTagBounds(narrowIndex));
				check(tagBounds != null, "the matched card should draw a tag at GUI scale 3");
				int cardLeft = context.computeOnClient(mc -> menu(mc).cardLeftPx(narrowIndex));
				int cardW = context.computeOnClient(mc -> menu(mc).cardWidthPx());
				check(tagBounds[0] >= cardLeft && tagBounds[0] + tagBounds[2] <= cardLeft + cardW,
					"the tag must stay inside its card: tag " + java.util.Arrays.toString(tagBounds)
						+ " vs card [" + cardLeft + "," + (cardLeft + cardW) + "]");
				context.takeScreenshot("imperium-menu-setting-search-scale3");
			});

			// Same shape, but AutoFish is server-blocked without a grant: the blocked
			// reason wins over the setting tag.
			context.runOnClient(mc -> menu(mc).setSearchQuery("recast delay"));
			context.waitTicks(3);
			int fishIndex = context.computeOnClient(mc -> indexOfId(menu(mc), "autofish"));
			check(fishIndex >= 0, "searching an AutoFish setting label (\"recast delay\") should show the auto-fish card");
			check(context.computeOnClient(mc -> menu(mc).isCardBlocked(fishIndex)),
				"the auto-fish card should render blocked without a server grant");
			String fishTag = context.computeOnClient(mc -> menu(mc).cardTagText(fishIndex));
			check(fishTag != null && !fishTag.contains("Recast"),
				"a blocked card should show the blocked reason, not the setting tag, got " + fishTag);

			// The Minimap's North Indicator row sits below the fold; opening its settings
			// with the query active must scroll it into view under the halo.
			context.runOnClient(mc -> menu(mc).setSearchQuery("north indicator"));
			context.waitTicks(3);
			int miniIndex = context.computeOnClient(mc -> indexOfId(menu(mc), "hud/imperiumclient:minimaphud"));
			check(miniIndex >= 0, "searching a Minimap setting label (\"north indicator\") should show the minimap card");
			context.runOnClient(mc -> menu(mc).openSettings(miniIndex));
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()), "the minimap settings panel should open");
			check(context.computeOnClient(mc -> menu(mc).settingsScrollAmount()) > 0,
				"opening settings for a setting-hit card should scroll to the matching row");
			int[] band = context.computeOnClient(mc -> menu(mc).settingsBand());
			int bandH = band[1] - band[0];
			check(bandH > 0, "the settings row band should be positive, got " + bandH);
			int hitY = context.computeOnClient(mc -> menu(mc).firstSearchHitRowY());
			check(SettingsBand.inView(hitY, bandH),
				"the first matching row should be inside the settings band [0," + bandH + "), got y=" + hitY);
			context.takeScreenshot("imperium-menu-setting-hit");
			context.runOnClient(mc -> menu(mc).closeSettingsPanel());
			context.runOnClient(mc -> menu(mc).setSearchQuery(""));
			context.waitTicks(2);
		} finally {
			context.setScreen(() -> null);
			context.waitTicks(2);
			ImperiumClientSession.getInstance().reset();
		}
	}

	/**
	 * The "UI font: Imperium / Minecraft" option (#15.9): Barlow is the default; switching to
	 * Minecraft must re-measure labels with the vanilla font (and back), live, with the menu
	 * already open. The run directory keeps config between runs, so pin both ends explicitly.
	 */
	private void uiFontSwitch(ClientGameTestContext context) {
		String probe = "Romanica Client Settings and Modules";
		context.runOnClient(mc -> AxolotlClient.config().menuUiFont.set(UiFont.IMPERIUM));
		int barlow = context.computeOnClient(mc -> ImperiumFonts.width(mc.font, probe, ImperiumFonts.BARLOW));
		int plainExpected = context.computeOnClient(mc -> mc.font.width(probe));
		context.runOnClient(mc -> AxolotlClient.config().menuUiFont.set(UiFont.MINECRAFT));
		int plain = context.computeOnClient(mc -> ImperiumFonts.width(mc.font, probe, ImperiumFonts.BARLOW));
		check(plain == plainExpected,
			"with UI font = Minecraft, labels should measure with the vanilla font: " + plain + " != " + plainExpected);
		check(plain != barlow, "Barlow and Minecraft metrics for the probe should differ (both " + plain + ")");
		// A real scale/font change relayouts through Screen.resize; do the same before shooting.
		context.runOnClient(mc -> menu(mc).resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
		context.waitTicks(3);
		context.takeScreenshot("imperium-menu-minecraft-font");
		context.runOnClient(mc -> {
			AxolotlClient.config().menuUiFont.set(UiFont.IMPERIUM);
			menu(mc).resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
		});
		context.waitTicks(2);
	}

	/** Issue #172: hover/pressed/disabled/focused and card states are pairwise distinct on the real palette. */
	private static void buttonAndCardStatesDistinct() {
		ButtonVisualState.Palette palette = new ButtonVisualState.Palette(
			ImperiumTheme.LAYER,
			ImperiumTheme.PRIMARY_HOVER,
			ImperiumTheme.PANEL_RAISED,
			ImperiumTheme.COMPONENT,
			ImperiumTheme.ACCENT_SOFT,
			ImperiumTheme.ACCENT_HOT,
			ImperiumTheme.TEXT,
			ImperiumTheme.TEXT_SECONDARY,
			ImperiumTheme.TEXT_DISABLED
		);
		ButtonVisualState focused = ButtonVisualState.Companion.of(palette, true, false, false, false, 0f);
		ButtonVisualState hovered = ButtonVisualState.Companion.of(palette, false, true, false, false, 1f);
		ButtonVisualState pressed = ButtonVisualState.Companion.of(palette, false, false, true, false, 0f);
		ButtonVisualState disabled = ButtonVisualState.Companion.of(palette, false, false, false, true, 0f);
		ButtonVisualState[] states = new ButtonVisualState[]{focused, hovered, pressed, disabled};
		String[] names = new String[]{"focused", "hovered", "pressed", "disabled"};
		for (int i = 0; i < states.length; i++) {
			for (int j = i + 1; j < states.length; j++) {
				check(!states[i].equals(states[j]), names[i] + " and " + names[j] + " render the same ButtonVisualState");
			}
		}
		// Card states: distinct body + border tokens.
		check(ImperiumTheme.CARD_BG != ImperiumTheme.CARD_ON_BG, "card default/on body tokens must differ");
		check(ImperiumTheme.CARD_BG != ImperiumTheme.CARD_BLOCKED_BG, "card default/blocked body tokens must differ");
		check(ImperiumTheme.CARD_ON_BG != ImperiumTheme.CARD_BLOCKED_BG, "card on/blocked body tokens must differ");
		check(ImperiumTheme.CARD_BORDER != ImperiumTheme.CARD_ON_BORDER, "card default/on border tokens must differ");
		check(ImperiumTheme.CARD_BORDER != ImperiumTheme.CARD_BLOCKED_BORDER, "card default/blocked border tokens must differ");
		check(ImperiumTheme.CARD_ON_BORDER != ImperiumTheme.CARD_BLOCKED_BORDER, "card on/blocked border tokens must differ");
	}

	/** WCAG contrast of [fg] (alpha-blended) over the token's two main panels, floored by [floor]. */
	private static void contrastCheck(String name, int fg, double floor) {
		for (int bg : new int[]{ImperiumTheme.PANEL_BASE, ImperiumTheme.PANEL_RAISED}) {
			double ratio = contrastRatio(fg, bg);
			check(ratio >= floor, name + " contrast " + String.format("%.2f", ratio)
				+ " is below the #" + floor + " floor on panel " + Integer.toHexString(bg));
		}
	}

	private static double contrastRatio(int fgArgb, int bgRgb) {
		double alpha = ((fgArgb >>> 24) & 0xFF) / 255.0;
		int r = (int) Math.round(((fgArgb >>> 16) & 0xFF) * alpha + ((bgRgb >>> 16) & 0xFF) * (1 - alpha));
		int g = (int) Math.round(((fgArgb >>> 8) & 0xFF) * alpha + ((bgRgb >>> 8) & 0xFF) * (1 - alpha));
		int b = (int) Math.round((fgArgb & 0xFF) * alpha + (bgRgb & 0xFF) * (1 - alpha));
		double fgLum = luminance(r, g, b);
		double bgLum = luminance((bgRgb >>> 16) & 0xFF, (bgRgb >>> 8) & 0xFF, bgRgb & 0xFF);
		return (Math.max(fgLum, bgLum) + 0.05) / (Math.min(fgLum, bgLum) + 0.05);
	}

	private static double luminance(int r, int g, int b) {
		return 0.2126 * linearized(r) + 0.7152 * linearized(g) + 0.0722 * linearized(b);
	}

	private static double linearized(int channel) {
		double c = channel / 255.0;
		return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
	}

	private static void setTheme(ClientGameTestContext context, MenuTheme theme) {
		context.runOnClient(mc -> AxolotlClient.config().menuTheme.set(theme));
	}

	private static HudEntry fpsHud() {
		return HudManager.getInstance().getEntries().stream()
			.filter(e -> e.getId().toString().endsWith("fpshud"))
			.findFirst().orElseThrow(() -> new AssertionError("FPS HUD not registered"));
	}

	private static ImperiumMenuScreen menu(Minecraft mc) {
		if (mc.gui.screen() instanceof ImperiumMenuScreen screen) return screen;
		throw new AssertionError("expected ImperiumMenuScreen, got " + mc.gui.screen());
	}

	private static int indexOf(ImperiumMenuScreen screen, String query) {
		var entries = screen.visibleEntries();
		for (int i = 0; i < entries.size(); i++) {
			MenuEntry e = entries.get(i);
			if (e.category().name().equals("HUD") && e.name().toLowerCase().contains(query)) return i;
		}
		return -1;
	}

	private static int indexOfId(ImperiumMenuScreen screen, String id) {
		var entries = screen.visibleEntries();
		for (int i = 0; i < entries.size(); i++) {
			if (entries.get(i).id().equals(id)) return i;
		}
		return -1;
	}

	// Like indexOf, but matches the id too and ignores the category (the minimap lives in RENDER).
	private static int indexOfAny(ImperiumMenuScreen screen, String query) {
		var entries = screen.visibleEntries();
		for (int i = 0; i < entries.size(); i++) {
			MenuEntry e = entries.get(i);
			if (e.name().toLowerCase().contains(query) || e.id().toLowerCase().contains(query)) return i;
		}
		return -1;
	}

	// TestInput positions the cursor in window pixels; menu layout is in GUI-scaled units.
	private static void clickGui(ClientGameTestContext context, int[] guiPos) {
		double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.getInput().setCursorPos(guiPos[0] * scale, guiPos[1] * scale);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	/**
	 * Runs [body] with the window at a different GUI scale, then restores the original. The real
	 * window resize drops the player out of the world here, so the open screen is relaid out via
	 * [net.minecraft.client.gui.screens.Screen.resize] instead (the same route a real scale change
	 * takes through Minecraft.resizeDisplay).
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

	/**
	 * #57: the v3 header must not run under the enabled badge or the search pill, and nothing
	 * may draw left of the content column. Also proves the title/description truncate on a
	 * word boundary instead of mid-word.
	 */
	private static List<String> headerProblems(ImperiumMenuScreen menu, String where) {
		List<String> problems = new ArrayList<>();
		int left = menu.cardLeftPx(0);
		int contentW = menu.contentWidthPx();
		int headerW = menu.headerWidthPx();
		if (headerW <= 0) problems.add(where + ": header width " + headerW + " must stay positive");
		int[] search = menu.searchPillBounds();
		if (search != null) {
			if (search[0] < left) {
				problems.add(where + ": search pill starts at x=" + search[0] + ", left of the content column " + left);
			}
			if (search[0] + search[2] > left + contentW) {
				problems.add(where + ": search pill ends at x=" + (search[0] + search[2]) + ", past the content column end " + (left + contentW));
			}
		}
		int[] badge = menu.enabledBadgeBounds();
		if (badge != null) {
			int titleEnd = left + menu.headerTitleWidth();
			if (badge[0] < left) problems.add(where + ": enabled badge starts at x=" + badge[0] + ", left of the content column " + left);
			if (badge[0] < titleEnd + 4) problems.add(where + ": enabled badge at x=" + badge[0] + " overlaps the title ending at " + titleEnd);
			if (search != null && badge[0] + badge[2] > search[0]) problems.add(where + ": enabled badge overlaps the search pill");
		}
		wordBoundaryProblems(problems, where, "title",
			Component.translatable("imperium.menu.header.title").getString(), menu.headerTitleText());
		wordBoundaryProblems(problems, where, "description",
			Component.translatable("imperium.menu.header.description").getString(), menu.headerDescriptionText());
		return problems;
	}

	private static void wordBoundaryProblems(List<String> problems, String where, String what, String full, String shown) {
		if (shown.isEmpty()) {
			problems.add(where + ": " + what + " is empty");
			return;
		}
		if (!full.startsWith(shown)) {
			problems.add(where + ": " + what + " '" + shown + "' is not a prefix of '" + full + "'");
			return;
		}
		if (shown.length() < full.length() && full.charAt(shown.length()) != ' ') {
			problems.add(where + ": " + what + " was cut mid-word: '" + shown + "'");
		}
	}

	/**
	 * #57: at the 284x160 GUI frame (854x480 window at GUI scale 3) the wrapped chips used to
	 * exceed the frame, leaving contentH() negative and no card on screen.
	 */
	private static List<String> narrowLayoutProblems(ImperiumMenuScreen menu, String where) {
		List<String> problems = headerProblems(menu, where);
		int[] band = menu.contentBand();
		if (band[1] <= band[0]) problems.add(where + ": content band is empty [" + band[0] + "," + band[1] + ")");
		if (menu.segmentBandCount() > 2) problems.add(where + ": " + menu.segmentBandCount() + " segment chip bands exceed the 2-band cap");
		if (!menu.visibleEntries().isEmpty()) {
			int[] card = menu.cardBodyCenter(0);
			if (card[1] < band[0] || card[1] >= band[1]) {
				problems.add(where + ": first card center y=" + card[1] + " is outside the content band [" + band[0] + "," + band[1] + ")");
			}
			if (card[0] < menu.cardLeftPx(0) || card[0] >= menu.cardLeftPx(0) + menu.cardWidthPx()) {
				problems.add(where + ": first card center x=" + card[0] + " is outside its card");
			}
		}
		return problems;
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
