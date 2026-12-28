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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen;
import io.github.axolotlclient.imperium.menu.MenuCategory;
import io.github.axolotlclient.imperium.menu.MenuEntry;
import io.github.axolotlclient.imperium.textures.HighDetailTextures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * The "High-detail textures" toggle (issue #28): the pack-selection math (EFFECTS above
 * BASE, off removes it, everything else preserved), the launcher preference file
 * ({@code <gameDir>/romanica/high-detail-textures.json}), the config key being off by
 * default and surviving a save/reload round trip, and the Romanica menu card. No real
 * EFFECTS pack exists in the gametest run directory, so the live resource reload itself
 * is owner-PC verification (docs/high-detail-textures.md) — here the selection math and
 * the preference writes are what get pinned.
 */
public class HighDetailTexturesGameTest implements FabricClientGameTest {

	private static final String BASE = "file/Romanica_TexturePack_v2.0.9_26.2_BASE.zip";
	private static final String EFFECTS = "file/Romanica_TexturePack_v2.0.9_26.2_EFFECTS.zip";

	@Override
	public void runTest(ClientGameTestContext context) {
		GametestBookkeeping.executed(getClass().getSimpleName());

		packMatching();
		selectionMath();
		preferenceFileRoundTrip();

		// Fresh installs start off: the declared default is false, so a missing stored
		// value (new player) reads as off.
		check(!context.computeOnClient(mc -> AxolotlClient.config().highDetailTexturesEnabled.getDefault()),
			"high_detail_textures.enabled must default to false (fresh installs start off)");

		try {
			toggleWritesPreferenceAndSurvivesReload(context);
			if (!ImperiumGametestSubsets.ci()) {
				menuCard(context);
			}
		} finally {
			// Leave the run directory as found: off, saved, preference file matching.
			context.runOnClient(mc -> {
				AxolotlClient.config().highDetailTexturesEnabled.set(false);
				AxolotlClientCommon.getInstance().saveConfig();
			});
			context.waitTicks(3);
		}
	}

	/** Toggling on writes the launcher preference; the value survives a config reload. */
	private void toggleWritesPreferenceAndSurvivesReload(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			AxolotlClient.config().highDetailTexturesEnabled.set(true);
			AxolotlClientCommon.getInstance().saveConfig();
		});
		context.waitTicks(3); // let the tick drain run the (no-pack) apply
		check(Boolean.TRUE.equals(HighDetailTextures.readPreference(FabricLoader.getInstance().getGameDir())),
			"toggling on must write romanica/high-detail-textures.json with true for the launcher");

		// Flip the in-memory value off, then reload the saved config from disk: the
		// stored true must come back (the reload is what a restart does).
		context.runOnClient(mc -> AxolotlClient.config().highDetailTexturesEnabled.set(false));
		context.runOnClient(mc -> AxolotlClientCommon.getInstance().getConfigManager().load());
		check(context.computeOnClient(mc -> AxolotlClient.config().highDetailTexturesEnabled.get()),
			"the toggle must survive a config reload (saved value true reloads as true)");
	}

	/** The Romanica menu lists the toggle as a Render card that drives the same option. */
	private void menuCard(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			context.runOnClient(mc -> AxolotlClient.config().highDetailTexturesEnabled.set(false));
			context.getInput().pressKey(InputConstants.KEY_RSHIFT);
			context.waitForScreen(ImperiumMenuScreen.class);
			context.waitTicks(5);

			clickGui(context, context.computeOnClient(mc -> menu(mc).categoryCenter(MenuCategory.RENDER)));
			context.waitTicks(3);

			int index = context.computeOnClient(mc -> indexOf(menu(mc), "highDetailTextures"));
			check(index >= 0, "the Render category must list the High-Detail Textures card");
			MenuEntry entry = context.computeOnClient(mc -> menu(mc).visibleEntries().get(index));
			check(entry.category() == MenuCategory.RENDER, "the card must sit in the Render category");
			check(entry.name().toLowerCase().contains("high-detail"),
				"the card must be labelled High-Detail Textures, got " + entry.name());
			check(entry.hasToggle() && !entry.enabled(), "the card must start off (fresh default)");

			context.takeScreenshot("high-detail-textures-menu");

			context.computeOnClient(mc -> {
				menu(mc).visibleEntries().get(index).toggle();
				return null;
			});
			context.waitTicks(3);
			check(context.computeOnClient(mc -> AxolotlClient.config().highDetailTexturesEnabled.get()),
				"toggling the menu card must switch the config option on");
		}
	}

	// ── pure checks ───────────────────────────────────────────────────────────────────────

	private void packMatching() {
		check(HighDetailTextures.isEffectsPackId(EFFECTS), "the EFFECTS zip must match");
		check(HighDetailTextures.isEffectsPackId("file/pack_effects.zip"), "matching is case-insensitive");
		check(!HighDetailTextures.isEffectsPackId(BASE), "BASE must not read as EFFECTS");
		check(!HighDetailTextures.isEffectsPackId("vanilla"), "vanilla must not match");
		check(HighDetailTextures.isBasePackId(BASE), "the BASE zip must match");
		check(!HighDetailTextures.isBasePackId(EFFECTS), "EFFECTS must not read as BASE");
	}

	private void selectionMath() {
		List<String> available = List.of("vanilla", BASE, EFFECTS, "file/other.zip");

		// On: EFFECTS lands directly above BASE, everything else keeps its place.
		List<String> on = HighDetailTextures.computeSelected(List.of("vanilla", BASE, "file/other.zip"), available, true);
		check(on.equals(List.of("vanilla", BASE, EFFECTS, "file/other.zip")),
			"on must insert EFFECTS directly above BASE, got " + on);

		// On again (already selected): no duplicate, same place.
		List<String> onAgain = HighDetailTextures.computeSelected(on, available, true);
		check(onAgain.equals(on), "enabling twice must not duplicate EFFECTS, got " + onAgain);

		// On with no BASE selected: EFFECTS appended last.
		List<String> noBase = HighDetailTextures.computeSelected(List.of("vanilla"), available, true);
		check(noBase.equals(List.of("vanilla", EFFECTS)), "without BASE, EFFECTS appends last, got " + noBase);

		// Off: EFFECTS removed, the rest untouched.
		List<String> off = HighDetailTextures.computeSelected(on, available, false);
		check(off.equals(List.of("vanilla", BASE, "file/other.zip")), "off must remove EFFECTS only, got " + off);

		// On with no EFFECTS pack installed (launcher has not fetched it): no change.
		List<String> noPack = HighDetailTextures.computeSelected(
			List.of("vanilla", BASE), List.of("vanilla", BASE), true);
		check(noPack.equals(List.of("vanilla", BASE)), "without an EFFECTS pack available, selection is unchanged");

		// Off when EFFECTS is not selected: no change.
		List<String> offNoop = HighDetailTextures.computeSelected(List.of("vanilla", BASE), available, false);
		check(offNoop.equals(List.of("vanilla", BASE)), "off with EFFECTS unselected is a no-op");
	}

	private void preferenceFileRoundTrip() {
		try {
			Path dir = Files.createTempDirectory("high-detail-pref");
			check(HighDetailTextures.readPreference(dir) == null, "a missing preference file reads as null");

			HighDetailTextures.writePreference(dir, true);
			check(Boolean.TRUE.equals(HighDetailTextures.readPreference(dir)), "written true must read back true");
			String raw = Files.readString(HighDetailTextures.preferenceFile(dir));
			check(raw.contains("\"highDetailTextures\":true"), "the file shape is the documented contract, got " + raw);

			HighDetailTextures.writePreference(dir, false);
			check(Boolean.FALSE.equals(HighDetailTextures.readPreference(dir)), "written false must read back false");

			Files.writeString(HighDetailTextures.preferenceFile(dir), "not json");
			check(HighDetailTextures.readPreference(dir) == null, "garbage must read as null, never throw");

			Files.writeString(HighDetailTextures.preferenceFile(dir), "{\"other\":true}");
			check(HighDetailTextures.readPreference(dir) == null, "a foreign shape must read as null");
		} catch (java.io.IOException e) {
			throw new AssertionError("preference file check failed on IO", e);
		}
	}

	// ── harness helpers (same voice as ImperiumMenuGameTest) ─────────────────────────────

	private static ImperiumMenuScreen menu(Minecraft mc) {
		if (mc.gui.screen() instanceof ImperiumMenuScreen screen) {
			return screen;
		}
		throw new AssertionError("expected ImperiumMenuScreen, got " + mc.gui.screen());
	}

	private static int indexOf(ImperiumMenuScreen screen, String id) {
		for (int i = 0; i < screen.visibleEntries().size(); i++) {
			if (screen.visibleEntries().get(i).id().contains(id)) {
				return i;
			}
		}
		return -1;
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
