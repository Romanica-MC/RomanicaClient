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
import io.github.axolotlclient.AxolotlClientCommon;
import io.github.axolotlclient.imperium.online.ClientApi;
import io.github.axolotlclient.imperium.theme.ImperiumFonts;
import io.github.axolotlclient.imperium.theme.ImperiumTheme;
import io.github.axolotlclient.imperium.hud.ImperiumHudEditScreen;
import io.github.axolotlclient.imperium.menu.ButtonVisualState;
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
import net.minecraft.client.gui.screens.options.OptionsScreen;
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

		// Issue #172: the state rules must resolve to pairwise-distinct visuals.
		buttonStateDistinctness();
		cardStateDistinctness();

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
			profilesPageInPlace(context);
			cosmeticsPageInPlace(context);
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
				// row is collapsed here), then back to ALL for the search that follows. RENDER is
				// inside the clipped nav band at scale 3; the 9-pill footer wraps to two rows.
				clickGui(context, context.computeOnClient(mc -> menu(mc).categoryCenter(MenuCategory.RENDER)));
				context.waitTicks(3);
				check(context.computeOnClient(mc -> menu(mc).visibleEntries().stream()
					.allMatch(e -> e.category() == MenuCategory.RENDER)), "the sidebar nav should filter at GUI scale 3");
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
		// #240: capture the re-skinned sidebar focus ring over the v4 nav pill.
		context.takeScreenshot("imperium-menu-sidebar-focus");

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
				if (s == 2 || s == 3) {
					context.takeScreenshot("imperium-menu-card-focus-scale" + s);
				}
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

		// Left from the first card column returns the keyboard cursor to the sidebar.
		context.runOnClient(mc -> {
			var m = menu(mc);
			m.setSearchQuery("");
			m.clearGridScrollForTest();
			m.setCategoryForTest(MenuCategory.ALL);
			m.clearKeyboardFocusForTest();
		});
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.KEY_RIGHT);
		context.waitTicks(1);
		context.getInput().pressKey(InputConstants.KEY_LEFT);
		context.waitTicks(1);
		context.getInput().pressKey(InputConstants.KEY_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> menu(mc).focusedCardIndex()) == -1,
			"Left from the first card column should leave the grid");
		check(context.computeOnClient(mc -> menu(mc).focusedSidebarIndex()) >= 0,
			"Left from the first card column should focus the sidebar");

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
	 * Issue #160: the Cosmetics footer pill opens the read-only Cosmetics page inside the
	 * Imperium shell, rendering the four equipped slots and owned groups from the injected
	 * AccountOverviewApi, with back/escape returning to the grid and honest error states.
	 */
	private void cosmeticsPageInPlace(ClientGameTestContext context) {
		ClientApi.CosmeticsSnapshot snapshot = new ClientApi.CosmeticsSnapshot(
			List.of("hat_crown", "hat_halo", "trail_flame", "kill_boom", "mystery"),
			"trail_flame", "hat_crown", "kill_boom", null);
		ClientApi.BalancesSnapshot balances = new ClientApi.BalancesSnapshot(1234.5, 20.0, 0.0, 3.25);
		context.setScreen(() -> new ImperiumMenuScreen(null, new FakeAccountOverviewApi(
			new ClientApi.FetchResult.Ok<>(snapshot), new ClientApi.FetchResult.Ok<>(balances))));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);

		// Footer geometry: every pill stays inside the sidebar at the default (compact) scale.
		assertFooterPillsContained(context, "scale 2 compact");

		clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPillCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"Cosmetics pill must stay inside the Imperium shell");
		check(context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"Cosmetics pill must open the in-shell Cosmetics page");
		check(!context.computeOnClient(mc -> menu(mc).isSettingsPanelOpen()),
			"the Cosmetics page must not open the settings panel");
		check(!context.computeOnClient(mc -> menu(mc).isProfilesPageOpen()),
			"the Cosmetics page must not open the profiles page");
		check("ready".equals(context.computeOnClient(mc -> menu(mc).cosmeticsStateName())),
			"successful cosmetics must map to the ready state, got "
				+ context.computeOnClient(mc -> menu(mc).cosmeticsStateName()));
		check(context.computeOnClient(mc -> menu(mc).cosmeticsEquippedRowCount()) == 4,
			"the Cosmetics page must render all four equipped slots, got "
				+ context.computeOnClient(mc -> menu(mc).cosmeticsEquippedRowCount()));
		check(context.computeOnClient(mc -> menu(mc).cosmeticsOwnedGroupCount()) == 4,
			"the seeded cosmetics must render 4 owned groups, got "
				+ context.computeOnClient(mc -> menu(mc).cosmeticsOwnedGroupCount()));
		check(context.computeOnClient(mc -> menu(mc).cosmeticsActiveMarkerCount()) == 3,
			"each active owned cosmetic must carry its marker, got "
				+ context.computeOnClient(mc -> menu(mc).cosmeticsActiveMarkerCount()));
		int[] band = context.computeOnClient(mc -> menu(mc).cosmeticsBand());
		check(band[1] > band[0],
			"the Cosmetics page row band must have positive height, got " + java.util.Arrays.toString(band));
		check(context.computeOnClient(mc -> menu(mc).cosmeticsLoadCount()) == 1,
			"opening the Cosmetics page must load once, got "
				+ context.computeOnClient(mc -> menu(mc).cosmeticsLoadCount()));
		context.takeScreenshot("imperium-menu-cosmetics");

		// Refresh calls the API again and returns to the ready state.
		clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsRefreshCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> menu(mc).cosmeticsLoadCount()) == 2,
			"the Refresh pill must trigger another load, got "
				+ context.computeOnClient(mc -> menu(mc).cosmeticsLoadCount()));
		check("ready".equals(context.computeOnClient(mc -> menu(mc).cosmeticsStateName())),
			"Refresh must end in the ready state");

		// Scale 3: the page and the wrapped footer survive the narrowest frame.
		withGuiScale(context, 3, () -> {
			context.waitTicks(5);
			assertFooterPillsContained(context, "scale 3 compact");
			context.takeScreenshot("imperium-menu-cosmetics-scale3");
		});

		// Back returns to the module grid on the same screen.
		clickGui(context, context.computeOnClient(mc -> menu(mc).backPillCenter()));
		context.waitTicks(3);
		check(!context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"Back must close the Cosmetics page");
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"Back must return to the Imperium module grid (same shell)");

		// First Escape closes the page; the menu stays open.
		clickGui(context, context.computeOnClient(mc -> menu(mc).cosmeticsPillCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()), "the Cosmetics page must reopen");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		check(!context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"the first ESC must close the Cosmetics page");
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"the first ESC must leave the shell open");

		// Honest states: not signed in, unreachable, server error, malformed and empty.
		checkCosmeticsState(context, ClientApi.FetchResult.AuthUnavailable.INSTANCE, "unavailable:OFFLINE",
			"imperium-menu-cosmetics-offline");
		checkCosmeticsState(context, ClientApi.FetchResult.NetworkError.INSTANCE, "unavailable:NETWORK", null);
		checkCosmeticsState(context, new ClientApi.FetchResult.HttpError(503), "unavailable:SERVER", null);
		checkCosmeticsState(context, ClientApi.FetchResult.Malformed.INSTANCE, "unavailable:MALFORMED", null);
		checkCosmeticsState(context,
			new ClientApi.FetchResult.Ok<>(new ClientApi.CosmeticsSnapshot(List.of(), null, null, null, null)),
			"empty", "imperium-menu-cosmetics-empty");

		// Full footer layout on a tall window: pills stay inside the sidebar.
		context.setScreen(() -> new ImperiumMenuScreen(null, new FakeAccountOverviewApi(
			new ClientApi.FetchResult.Ok<>(snapshot), new ClientApi.FetchResult.Ok<>(balances))));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);
		int[] gui = context.computeOnClient(mc -> new int[]{
			mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});
		context.runOnClient(mc -> menu(mc).resize(gui[0], 540));
		context.waitTicks(3);
		assertFooterPillsContained(context, "full layout");
		int[] firstPill = context.computeOnClient(mc -> menu(mc).footerPillBounds(0));
		check(firstPill != null && firstPill[3] == 16,
			"the full footer must use 16px labelled pills, got " + java.util.Arrays.toString(firstPill));
		context.runOnClient(mc -> menu(mc).resize(gui[0], gui[1]));
		context.waitTicks(3);

		// Legacy themes: the Cosmetics button opens the same in-shell page, back returns to the grid.
		setTheme(context, MenuTheme.CARVED);
		context.setScreen(() -> new ImperiumMenuScreen(null, new FakeAccountOverviewApi(
			new ClientApi.FetchResult.Ok<>(snapshot), new ClientApi.FetchResult.Ok<>(balances))));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);
		int[] legacyCosmeticsPos = context.computeOnClient(mc -> {
			ImperiumMenuScreen m = menu(mc);
			for (var child : m.children()) {
				if (child instanceof net.minecraft.client.gui.components.AbstractWidget w
						&& w.getMessage().getString().equals(Component.translatable("imperium.menu.cosmetics").getString())) {
					return new int[] { w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2 };
				}
			}
			return null;
		});
		check(legacyCosmeticsPos != null, "legacy Cosmetics footer button not found");
		clickGui(context, legacyCosmeticsPos);
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
			"legacy Cosmetics button must stay inside the Imperium shell");
		check(context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"legacy Cosmetics button must open the in-shell Cosmetics page");
		clickGui(context, context.computeOnClient(mc -> menu(mc).backPillCenter()));
		context.waitTicks(3);
		check(!context.computeOnClient(mc -> menu(mc).isCosmeticsPageOpen()),
			"back must close the legacy Cosmetics page");

		// Restore v3 theme and menu for the rest of the suite.
		setTheme(context, MenuTheme.IMPERIUM);
		context.setScreen(() -> new ImperiumMenuScreen(null));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(5);
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	private void checkCosmeticsState(ClientGameTestContext context, ClientApi.FetchResult cosmetics,
			String expectedState, String screenshot) {
		ClientApi.BalancesSnapshot balances = new ClientApi.BalancesSnapshot(0.0, 0.0, 0.0, 0.0);
		context.setScreen(() -> new ImperiumMenuScreen(null, new FakeAccountOverviewApi(
			cosmetics, new ClientApi.FetchResult.Ok<>(balances))));
		context.waitForScreen(ImperiumMenuScreen.class);
		context.waitTicks(3);
		context.runOnClient(mc -> menu(mc).openCosmeticsPage());
		context.waitTicks(5);
		String actual = context.computeOnClient(mc -> menu(mc).cosmeticsStateName());
		check(expectedState.equals(actual), "cosmetics state must be " + expectedState + ", got " + actual);
		if (screenshot != null) context.takeScreenshot(screenshot);
	}

	private static void assertFooterPillsContained(ClientGameTestContext context, String where) {
		int count = context.computeOnClient(mc -> menu(mc).footerPillCount());
		int sidebar = context.computeOnClient(mc -> menu(mc).sidebarWidthPx());
		int guiH = context.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight());
		for (int i = 0; i < count; i++) {
			final int index = i;
			int[] r = context.computeOnClient(mc -> menu(mc).footerPillBounds(index));
			check(r != null && r[2] > 0 && r[3] > 0, where + ": footer pill " + i + " must have bounds");
			check(r[0] >= 0 && r[0] + r[2] <= sidebar,
				where + ": footer pill " + i + " at " + java.util.Arrays.toString(r)
					+ " escapes the sidebar width " + sidebar);
			check(r[1] >= 0 && r[1] + r[3] <= guiH,
				where + ": footer pill " + i + " at " + java.util.Arrays.toString(r)
					+ " escapes the window height " + guiH);
		}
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
		clickProfileAction(context, newIndex, "duplicate");
		context.waitTicks(5);
		int afterDup = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());
		check(afterDup == afterNew + 1, "duplicate must add one profile, got " + afterNew + " -> " + afterDup);

		// Switch to the duplicated profile
		int dupIndex = afterDup - 1;
		clickProfileAction(context, dupIndex, "switch");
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
		clickProfileAction(context, origIndexFinal, "switch");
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
		clickProfileAction(context, deleteIndexFinal, "delete");
		context.waitTicks(3);
		check(context.computeOnClient(mc -> menu(mc).hasPendingDeleteForTest()),
			"delete must ask for confirmation first");
		int countBeforeConfirm = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());
		clickProfileAction(context, deleteIndexFinal, "delete_confirm");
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
			clickProfileAction(context, di, "delete");
			context.waitTicks(2);
			clickProfileAction(context, di, "delete_confirm");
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
	 * The v4 title shell: constructing a vanilla TitleScreen must swap in the Imperium layout
	 * (TitleScreenMixin), and the live player-count parser handles real and broken payloads.
	 */
	private void titleShellScreenshot(ClientGameTestContext context) {
		try {
			context.setScreen(() -> new TitleScreen());
			context.waitTicks(5);
			check(context.computeOnClient(mc -> mc.gui.screen() instanceof ImperiumTitleScreen),
				"a vanilla TitleScreen should be swapped for the Imperium title shell");
			context.waitTicks(10);
			// Issue #174: the key art must have loaded once and be registered under its id
			// (a load failure latches and the screen falls back to the generated sky).
			check(context.computeOnClient(mc -> io.github.axolotlclient.imperium.menu.TitleArt.isLoaded()),
				"the title key art should load on the first title frame");
			check(context.computeOnClient(mc -> io.github.axolotlclient.imperium.menu.TitleArt.texture())
					!= null,
				"the title key art texture id should be available after load");
			java.nio.file.Path titleShot = context.takeScreenshot("imperium-title");
			// Pixel proof the art is actually visible and not hidden under the generated sky:
			// this patch is sunlit sky in the art's upper-left band, left of the wordmark and
			// below the account pill, clear of every widget, the vignette and the button
			// scrim; the art is bright there (~196/255) while the generated fallback sky is
			// near-black (~28/255).
			try {
				double artLuminance = meanLuminance(titleShot, 130, 125, 160, 155);
				check(artLuminance > 90.0,
					"the key art should be visible behind the title UI, but the sample patch luminance is "
						+ String.format("%.1f", artLuminance) + " (the generated sky fallback would be ~28)");
			} catch (java.io.IOException e) {
				throw new AssertionError("could not read the title screenshot for the key-art check", e);
			}
			String parsed = ImperiumTitleScreen.parsePlayerCount("{\"players\":{\"online\":12,\"max\":50}}");
			check("12 / 50".equals(parsed), "the status parser should read players.online/max, got " + parsed);
			check(ImperiumTitleScreen.parsePlayerCount("<html>offline</html>") == null,
				"the status parser should fail gracefully on a non-JSON body");
			titleButtonsAndAccountPill(context);
			titleKeyboardFocusAndQuickCircles(context);
			// The vanilla-menu circle stays as the route to Singleplayer/Multiplayer: clicking
			// it must land on the real vanilla TitleScreen (not swapped back to the Imperium
			// shell, thanks to the one-shot showVanillaMenu flag).
			clickGui(context, context.computeOnClient(mc -> requireTitle(mc).vanillaCircleCenter()));
			context.waitTicks(5);
			check(context.computeOnClient(mc -> mc.gui.screen() instanceof TitleScreen
					&& !(mc.gui.screen() instanceof ImperiumTitleScreen)),
				"the vanilla-menu circle must open the vanilla TitleScreen, got "
					+ context.computeOnClient(mc -> mc.gui.screen()));
			resetToTitle(context);

			// GUI scale 3 (the gametest window is only ~160 GUI px tall there, so this also
			// pins the small-height fit): same order, stack above the footer.
			withGuiScale(context, 3, () -> {
				context.waitTicks(5);
				checkTitleGeometry(context, "GUI scale 3");
				context.takeScreenshot("imperium-title-column-scale3");
				context.setScreen(ImperiumTitleScreen::new);
				context.waitForScreen(ImperiumTitleScreen.class);
				context.waitTicks(5);
			});

			// The shell must also hold together at GUI scale 3 (the spec's second scale).
			withGuiScale(context, 3, () -> {
				context.waitTicks(5);
				context.takeScreenshot("imperium-title-scale3");
				// Issues #227/#228: the keyboard focus ring holds at the second spec scale.
				context.getInput().pressKey(InputConstants.KEY_TAB);
				context.waitTicks(2);
				check("account".equals(context.computeOnClient(mc -> requireTitle(mc).focusedControl())),
					"GUI scale 3: Tab must focus the account chip, got "
						+ context.computeOnClient(mc -> requireTitle(mc).focusedControl()));
				context.takeScreenshot("imperium-title-focus-scale3");
				resetToTitle(context);
			});

			// The footer strings (acceptance: version left, Mojang disclaimer centred) only fit
			// whole in a wide window, so assert them untruncated at GUI scale 1 (854 GUI px).
			withGuiScale(context, 1, () -> {
				context.waitTicks(5);
				String version = context.computeOnClient(mc -> requireTitle(mc).footerVersionText());
				check(version.equals("Romanica Client " + AxolotlClientCommon.VERSION),
					"the footer must show the client version, got '" + version + "'");
				String disclaimer = context.computeOnClient(mc -> requireTitle(mc).footerDisclaimerText());
				String expected = Component.translatable("imperium.title.disclaimer").getString();
				check(expected.equals(disclaimer),
					"the footer must carry the full Mojang disclaimer, got '" + disclaimer + "'");
				int centerX = context.computeOnClient(mc -> requireTitle(mc).footerDisclaimerCenterX());
				int guiWidth = context.computeOnClient(mc -> mc.getWindow().getGuiScaledWidth());
				// the disclaimer centres on the window when it fits (mockup footer is
				// space-between, so side labels can nudge it); 2% of the width is tight
				// enough to prove real centring, loose enough for the clamps that keep
				// it clear of the version and the site label
				check(Math.abs(centerX - guiWidth / 2) <= guiWidth / 50,
					"the disclaimer must sit centred in the footer (centre " + centerX + " of " + guiWidth + ")");
				context.takeScreenshot("imperium-title-footer-scale1");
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
	 * Issue #226: the v4 centre column carries Play, then an Options/Quit row (mockup
	 * 01-main-menu order); Options opens the vanilla options screen, the tagline reads the
	 * new lang key, the account pill reads the account type, and clicking it still opens
	 * account switching. Singleplayer/Multiplayer are no longer on the screen.
	 */
	private void titleButtonsAndAccountPill(ClientGameTestContext context) {
		checkTitleGeometry(context, "GUI scale 2");
		context.waitTicks(5);
		context.takeScreenshot("imperium-title-column");

		String tagline = context.computeOnClient(mc -> requireTitle(mc).taglineText());
		String expectedTagline = Component.translatable("imperium.title.tagline").getString();
		check(expectedTagline.equals(tagline),
			"the tagline must read the imperium.title.tagline key, got '" + tagline + "'");

		clickGui(context, context.computeOnClient(mc -> requireTitle(mc).optionsCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof OptionsScreen,
			"clicking Options must open OptionsScreen, got "
				+ context.computeOnClient(mc -> mc.gui.screen()));
		resetToTitle(context);

		clickGui(context, context.computeOnClient(mc -> requireTitle(mc).accountCenter()));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof AccountsScreen,
			"clicking the account pill must still open account switching, got "
				+ context.computeOnClient(mc -> mc.gui.screen()));
		resetToTitle(context);
	}

	/**
	 * Issues #227/#228: the account chip and the five round quick actions sit top-right,
	 * are in the keyboard order, draw the focus ring, and activate with Enter.
	 */
	private void titleKeyboardFocusAndQuickCircles(ClientGameTestContext context) {
		resetToTitle(context);

		List<String> order = context.computeOnClient(mc -> requireTitle(mc).focusOrder());
		List<String> expectedOrder = List.of("account", "circle0", "circle1", "circle2", "circle3", "circle4",
			"play", "options", "quit", "whatsnew");
		check(expectedOrder.equals(order),
			"the title keyboard order should be " + expectedOrder + ", got " + order);

		int circleCount = context.computeOnClient(mc -> requireTitle(mc).quickCircleCount());
		check(circleCount == 5, "the title must carry five quick circles, got " + circleCount);
		int diameter = context.computeOnClient(mc -> requireTitle(mc).quickCircleDiameter());
		check(diameter == 22,
			"quick circles must be 22 GUI px (the mockup's 44 px at the half-scale convention), got " + diameter);

		int guiWidth = context.computeOnClient(mc -> mc.getWindow().getGuiScaledWidth());
		int guiHeight = context.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight());
		int[][] centers = new int[circleCount][];
		for (int i = 0; i < circleCount; i++) {
			final int idx = i;
			centers[i] = context.computeOnClient(mc -> requireTitle(mc).quickCircleCenter(idx));
		}
		for (int i = 0; i < circleCount; i++) {
			int cx = centers[i][0];
			int cy = centers[i][1];
			check(cx > guiWidth / 2 && cy < guiHeight / 2,
				"quick circle " + i + " must sit in the top-right quadrant, got (" + cx + ", " + cy + ")");
			check(cx - diameter / 2 >= 0 && cx + diameter / 2 <= guiWidth
					&& cy - diameter / 2 >= 0 && cy + diameter / 2 <= guiHeight,
				"quick circle " + i + " must stay inside the window, got (" + cx + ", " + cy + ")");
			if (i > 0) {
				check(cx > centers[i - 1][0],
					"quick circles must read left to right in action order, circle " + i + " is at x=" + cx);
			}
		}

		// Issue #227: Tab from no focus lands on the account chip, Enter opens the switcher.
		check(context.computeOnClient(mc -> requireTitle(mc).focusedControl()) == null,
			"title focus must start cleared");
		context.getInput().pressKey(InputConstants.KEY_TAB);
		context.waitTicks(2);
		String accountFocus = context.computeOnClient(mc -> requireTitle(mc).focusedControl());
		check("account".equals(accountFocus),
			"Tab from no focus must focus the account chip, got " + accountFocus);
		context.takeScreenshot("imperium-title-focus-account");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof AccountsScreen,
			"Enter on the focused account chip must open account switching, got "
				+ context.computeOnClient(mc -> mc.gui.screen()));
		resetToTitle(context);

		// Shift+Tab from no focus wraps backwards to the last control, Tab comes back round.
		context.getInput().holdShift();
		context.getInput().pressKey(InputConstants.KEY_TAB);
		context.waitTicks(2);
		context.getInput().releaseShift();
		String wrapped = context.computeOnClient(mc -> requireTitle(mc).focusedControl());
		check("whatsnew".equals(wrapped),
			"Shift+Tab from no focus must wrap to the last control, got " + wrapped);
		context.getInput().pressKey(InputConstants.KEY_TAB);
		context.waitTicks(2);
		String wrappedForward = context.computeOnClient(mc -> requireTitle(mc).focusedControl());
		check("account".equals(wrappedForward),
			"Tab after the last control must wrap to the account chip, got " + wrappedForward);
		resetToTitle(context);

		// Issue #228: every quick circle takes keyboard focus; Enter on the vanilla-menu
		// circle (circle4, drawn rightmost) opens the real vanilla menu.
		int vanillaIndex = order.indexOf("circle4");
		for (int i = 0; i <= vanillaIndex; i++) {
			context.getInput().pressKey(InputConstants.KEY_TAB);
		}
		context.waitTicks(2);
		String circleFocus = context.computeOnClient(mc -> requireTitle(mc).focusedControl());
		check("circle4".equals(circleFocus),
			"Tab must reach the vanilla-menu circle, got " + circleFocus);
		context.takeScreenshot("imperium-title-focus-quick-circle");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof TitleScreen
				&& !(mc.gui.screen() instanceof ImperiumTitleScreen)),
			"Enter on the focused vanilla-menu circle must open the vanilla TitleScreen, got "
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
		int optionsY = context.computeOnClient(mc -> requireTitle(mc).optionsCenter()[1]);
		int quitY = context.computeOnClient(mc -> requireTitle(mc).quitCenter()[1]);
		check(playY < optionsY,
			where + ": centre column must read Play, then the Options/Quit row (got playY="
				+ playY + ", optionsY=" + optionsY + ")");
		check(optionsY == quitY,
			where + ": Options and Quit must share one row (optionsY=" + optionsY + ", quitY=" + quitY + ")");
		int bottom = context.computeOnClient(mc -> requireTitle(mc).titleStackBottom());
		int guiHeight = context.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight());
		int footerH = context.computeOnClient(mc -> requireTitle(mc).footerHeight());
		// the stack must end above the footer / What's new line, never over it
		check(bottom <= guiHeight - footerH,
			where + ": title stack bottom " + bottom + " must clear the footer (height " + guiHeight
				+ ", footer " + footerH + ")");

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
				check(narrowTag != null && !narrowTag.startsWith("Setting: "),
					"at GUI scale 3 the tag must drop the \"Setting: \" prefix, got " + narrowTag);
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
			ImperiumTheme.BORDER,
			ImperiumTheme.BORDER_STRONG,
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

	/** Mean perceived luminance (0-255) of a rectangle in a saved screenshot PNG. */
	private static double meanLuminance(java.nio.file.Path png, int x0, int y0, int x1, int y1)
			throws java.io.IOException {
		java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(png.toFile());
		if (img == null) {
			throw new AssertionError("screenshot could not be decoded: " + png);
		}
		double sum = 0;
		int n = 0;
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) {
				int c = img.getRGB(x, y);
				sum += 0.2126 * ((c >> 16) & 0xFF) + 0.7152 * ((c >> 8) & 0xFF) + 0.0722 * (c & 0xFF);
				n++;
			}
		}
		return sum / n;
	}

	/**
	 * Issue #172: with the real ImperiumTheme palette the button draws with, the default,
	 * hovered, pressed, disabled and focused states must be pairwise distinct, and only
	 * the focused one may draw the keyboard-focus ring.
	 */
	private static void buttonStateDistinctness() {
		ButtonVisualState.Palette palette = new ButtonVisualState.Palette(
			ImperiumTheme.LAYER,
			ImperiumTheme.PRIMARY_HOVER,
			ImperiumTheme.PANEL_RAISED,
			ImperiumTheme.BORDER,
			ImperiumTheme.BORDER_STRONG,
			ImperiumTheme.ACCENT_HOT,
			ImperiumTheme.TEXT,
			ImperiumTheme.TEXT_SECONDARY,
			ImperiumTheme.TEXT_DISABLED
		);
		ButtonVisualState defaultState = ButtonVisualState.of(palette, false, false, false, false, 0f);
		ButtonVisualState hoveredState = ButtonVisualState.of(palette, false, true, false, false, 1f);
		ButtonVisualState pressedState = ButtonVisualState.of(palette, false, false, true, false, 0f);
		ButtonVisualState disabledState = ButtonVisualState.of(palette, false, false, false, true, 0f);
		ButtonVisualState focusedState = ButtonVisualState.of(palette, true, false, false, false, 0f);
		checkDistinct(defaultState, hoveredState, "default and hovered");
		checkDistinct(defaultState, pressedState, "default and pressed");
		checkDistinct(defaultState, disabledState, "default and disabled");
		checkDistinct(defaultState, focusedState, "default and focused");
		checkDistinct(hoveredState, pressedState, "hovered and pressed");
		checkDistinct(hoveredState, disabledState, "hovered and disabled");
		checkDistinct(hoveredState, focusedState, "hovered and focused");
		checkDistinct(pressedState, disabledState, "pressed and disabled");
		checkDistinct(pressedState, focusedState, "pressed and focused");
		checkDistinct(disabledState, focusedState, "disabled and focused");
		check(focusedState.getRingWidth() == 2, "only the focused state draws the focus ring, ringWidth=" + focusedState.getRingWidth());
		check(defaultState.getRingWidth() == 0 && hoveredState.getRingWidth() == 0
			&& pressedState.getRingWidth() == 0 && disabledState.getRingWidth() == 0,
			"only the focused state draws the focus ring");
		check(disabledState.getText() == ImperiumTheme.TEXT_DISABLED,
			"disabled state must use the disabled text token");
	}

	/** Issue #172: default / enabled / blocked card bodies and borders must be pairwise distinct. */
	private static void cardStateDistinctness() {
		int[] bodies = {ImperiumTheme.CARD_BG, ImperiumTheme.CARD_ON_BG, ImperiumTheme.CARD_BLOCKED_BG};
		int[] borders = {ImperiumTheme.CARD_BORDER, ImperiumTheme.CARD_ON_BORDER, ImperiumTheme.CARD_BLOCKED_BORDER};
		for (int i = 0; i < bodies.length; i++) {
			for (int j = i + 1; j < bodies.length; j++) {
				check(bodies[i] != bodies[j],
					"card body tokens must be pairwise distinct: " + Integer.toHexString(bodies[i]) + " vs " + Integer.toHexString(bodies[j]));
			}
		}
		for (int i = 0; i < borders.length; i++) {
			for (int j = i + 1; j < borders.length; j++) {
				check(borders[i] != borders[j],
					"card border tokens must be pairwise distinct: " + Integer.toHexString(borders[i]) + " vs " + Integer.toHexString(borders[j]));
			}
		}
	}

	private static void checkDistinct(Object a, Object b, String what) {
		check(!a.equals(b), what + " must resolve to a distinct style");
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
	private static void clickProfileAction(ClientGameTestContext context, int profileIndex, String actionId) {
		context.runOnClient(mc -> menu(mc).scrollProfileRowIntoViewForTest(profileIndex));
		context.waitTicks(1);
		clickGui(context, context.computeOnClient(mc -> menu(mc).profileActionCenterForTest(profileIndex, actionId)));
	}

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
