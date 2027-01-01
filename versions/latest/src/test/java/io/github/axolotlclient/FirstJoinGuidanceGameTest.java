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

import io.github.axolotlclient.imperium.onboarding.FirstJoinGuidance;
import io.github.axolotlclient.imperium.onboarding.FirstJoinGuidanceScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * The first-join guidance overlay (issue #85) in a real client: it opens once per player+server
 * on the Romanica network, shows the live key hints and the next-step card, fits the window at
 * GUI scales 2 and 3, and a dismissal persists the exact pair so the next join stays quiet.
 *
 * <p>The harness only has a singleplayer world, which the guidance deliberately never qualifies
 * for, so the test drives the same open path through {@link FirstJoinGuidance#hostOverrideForTest}
 * and {@link FirstJoinGuidance#begin()} instead of faking a server connection.</p>
 */
public class FirstJoinGuidanceGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // headless "ci" subset: this suite is render-heavy, see ImperiumGametestSubsets
		GametestBookkeeping.executed(getClass().getSimpleName());

		try (var world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			// The run directory keeps config between runs: start from a clean, enabled state.
			context.runOnClient(mc -> {
				FirstJoinGuidance.seen.set("");
				FirstJoinGuidance.enabled.set(true);
				FirstJoinGuidance.hostOverrideForTest = "play.romanica.net";
			});

			opensOnceAndRenders(context);
			fitsTheWindowAtScaleThree(context);
			pillDismissalPersistsThePair(context);
			showAgainReopensAndEnterDismisses(context);
			escapeDismissalAndNoSecondShow(context);
		} finally {
			context.setScreen(() -> null);
			context.waitTicks(2);
			context.runOnClient(mc -> {
				FirstJoinGuidance.resetForTest();
				FirstJoinGuidance.seen.set("");
			});
		}
	}

	/** After the join delay the overlay is up, with the hints and the card content. */
	private void opensOnceAndRenders(ClientGameTestContext context) {
		context.runOnClient(mc -> FirstJoinGuidance.begin());
		context.waitTicks(45);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof FirstJoinGuidanceScreen),
			"the guidance should open ~40 ticks after join, got " + context.computeOnClient(mc -> String.valueOf(mc.gui.screen())));

		context.waitTicks(5);
		int hints = context.computeOnClient(mc -> screen(mc).hintCount());
		check(hints == 11, "all eleven hints should be listed from live mappings, got " + hints);
		List<String> keys = context.computeOnClient(mc -> screen(mc).hintKeys());
		check(!keys.isEmpty() && keys.get(0).contains("W"),
			"the move hint should show the bound forward key, got " + keys);
		for (String keyList : keys) {
			check(!keyList.isEmpty(), "every hint should carry a bound key, got " + keys);
		}

		List<String> next = context.computeOnClient(mc -> screen(mc).nextStepTexts());
		check(next.size() == 3, "the next-step card should have three lines, got " + next);
		check(next.contains(Component.translatable(FirstJoinGuidanceScreen.NEXT_RANK_KEY).getString()),
			"the card should show the rank/perks line: " + next);
		check(next.contains(Component.translatable(FirstJoinGuidanceScreen.NEXT_MILESTONE_KEY).getString()),
			"the card should show the rank 5 milestone: " + next);
		check(next.contains(Component.translatable(FirstJoinGuidanceScreen.NEXT_STORE_KEY).getString()),
			"the card should show the store line: " + next);
		// the facts the issue asks for are actually in the shipped English copy
		String rankLine = Component.translatable(FirstJoinGuidanceScreen.NEXT_RANK_KEY).getString();
		check(rankLine.contains("/rank info") && rankLine.contains("/rank benefits"),
			"the rank line should name /rank info and /rank benefits, got " + rankLine);
		check(Component.translatable(FirstJoinGuidanceScreen.NEXT_MILESTONE_KEY).getString().contains("5"),
			"the milestone line should name rank 5");
		check(Component.translatable(FirstJoinGuidanceScreen.NEXT_STORE_KEY).getString().contains("romanica.net/store"),
			"the store line should name romanica.net/store");

		int[] panel = context.computeOnClient(mc -> screen(mc).panelBounds());
		int[] gui = context.computeOnClient(mc -> new int[]{mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});
		assertInside(panel, gui, "scale 2 panel");
		check(context.computeOnClient(mc -> screen(mc).maxScrollAmount()) == 0.0,
			"everything should fit at GUI scale 2 (the 854x480 harness is 427x240 GUI px)");

		context.takeScreenshot("first-join-guidance-scale2");
	}

	/** GUI scale 3 is the tightest real case: the panel and the pinned pill stay inside the window. */
	private void fitsTheWindowAtScaleThree(ClientGameTestContext context) {
		withGuiScale(context, 3, () -> {
			int[] panel = context.computeOnClient(mc -> screen(mc).panelBounds());
			int[] pill = context.computeOnClient(mc -> screen(mc).pillBounds());
			int[] gui = context.computeOnClient(mc -> new int[]{mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()});
			assertInside(panel, gui, "scale 3 panel");
			assertInside(pill, gui, "scale 3 pill");
			check(pill[1] >= panel[1] && pill[1] + pill[3] <= panel[1] + panel[3],
				"the pill should sit inside the panel: pill=" + java.util.Arrays.toString(pill)
					+ " panel=" + java.util.Arrays.toString(panel));

			// The content band must be a real band and scrolling must reach the card at the end.
			check(context.computeOnClient(mc -> screen(mc).maxScrollAmount()) > 0.0,
				"the content should be scrollable at scale 3 (284x160 GUI px)");
			context.runOnClient(mc -> screen(mc).scrolledToEndForTest());
			context.waitTicks(2);
			context.takeScreenshot("first-join-guidance-scale3-scrolled");
		});
	}

	/** The pill click runs the real input path and persists exactly this player+server pair. */
	private void pillDismissalPersistsThePair(ClientGameTestContext context) {
		int[] pill = context.computeOnClient(mc -> screen(mc).pillBounds());
		clickGui(context, new int[]{pill[0] + pill[2] / 2, pill[1] + pill[3] / 2});
		context.waitTicks(3);
		check(context.computeOnClient(mc -> mc.gui.screen() == null), "the pill should dismiss the overlay");
		String key = context.computeOnClient(mc -> FirstJoinGuidance.currentKey());
		check(key != null && key.endsWith("|play.romanica.net"), "the pair key should carry the server, got " + key);
		check(context.computeOnClient(mc -> FirstJoinGuidance.seen.get()).contains(key),
			"dismissing should persist " + key + ", got " + context.computeOnClient(mc -> FirstJoinGuidance.seen.get()));
	}

	/** "Show it again" forgets the pair and reopens; Enter dismisses and marks it again. */
	private void showAgainReopensAndEnterDismisses(ClientGameTestContext context) {
		String key = context.computeOnClient(mc -> FirstJoinGuidance.currentKey());
		context.runOnClient(mc -> FirstJoinGuidance.showAgain());
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof FirstJoinGuidanceScreen),
			"Show it again should reopen the overlay in game");
		check(!context.computeOnClient(mc -> FirstJoinGuidance.seen.get()).contains(key),
			"Show it again should forget " + key);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		check(context.computeOnClient(mc -> mc.gui.screen() == null), "Enter should dismiss the overlay");
		check(context.computeOnClient(mc -> FirstJoinGuidance.seen.get()).contains(key),
			"Enter dismissal should persist " + key);
	}

	/** Esc dismisses too, and a marked pair never shows a second time. */
	private void escapeDismissalAndNoSecondShow(ClientGameTestContext context) {
		context.runOnClient(mc -> FirstJoinGuidance.seen.set(""));
		context.runOnClient(mc -> FirstJoinGuidance.begin());
		context.waitTicks(45);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof FirstJoinGuidanceScreen),
			"the guidance should open again after its seen mark is cleared");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		check(context.computeOnClient(mc -> mc.gui.screen() == null), "Esc should dismiss the overlay");
		String key = context.computeOnClient(mc -> FirstJoinGuidance.currentKey());
		check(context.computeOnClient(mc -> FirstJoinGuidance.seen.get()).contains(key),
			"Esc dismissal should persist " + key);

		context.runOnClient(mc -> FirstJoinGuidance.begin());
		context.waitTicks(45);
		check(context.computeOnClient(mc -> mc.gui.screen() == null),
			"an already-seen pair must never show the overlay again");
	}

	private static FirstJoinGuidanceScreen screen(Minecraft mc) {
		return (FirstJoinGuidanceScreen) mc.gui.screen();
	}

	private static void assertInside(int[] bounds, int[] window, String what) {
		check(bounds[0] >= 0 && bounds[1] >= 0,
			what + " starts off-screen: " + java.util.Arrays.toString(bounds) + " in " + java.util.Arrays.toString(window));
		check(bounds[0] + bounds[2] <= window[0] && bounds[1] + bounds[3] <= window[1],
			what + " overflows the window: " + java.util.Arrays.toString(bounds) + " in " + java.util.Arrays.toString(window));
	}

	// TestInput positions the cursor in window pixels; the layout is in GUI-scaled units.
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
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
