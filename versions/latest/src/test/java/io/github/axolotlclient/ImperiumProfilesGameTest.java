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
import io.github.axolotlclient.config.profiles.Profiles;
import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/**
 * Issue #147: gametest coverage for opening Profiles, creating, switching, duplicating, and
 * deleting profiles, with screenshots at GUI scales 2 and 3.
 */
public class ImperiumProfilesGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return;
		GametestBookkeeping.executed(getClass().getSimpleName());

		setTheme(context, MenuTheme.IMPERIUM);

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			context.getInput().pressKey(InputConstants.KEY_RSHIFT);
			context.waitForScreen(ImperiumMenuScreen.class);
			context.waitTicks(5);

			Profiles profiles = Profiles.getInstance();
			String originalName = profiles.getCurrent() != null ? profiles.getCurrent().name() : null;
			int before = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());

			clickGui(context, context.computeOnClient(mc -> menu(mc).profilesPillCenter()));
			context.waitTicks(5);
			check(context.computeOnClient(mc -> mc.gui.screen()) instanceof ImperiumMenuScreen,
				"Profiles pill must stay inside the Imperium shell");
			check(context.computeOnClient(mc -> menu(mc).isProfilesPageOpen()),
				"Profiles pill must open the in-shell profiles page");
			check(context.computeOnClient(mc -> menu(mc).profileRowCountForTest()) >= 1,
				"profiles page must list at least the current profile");

			boolean anyCurrent = context.computeOnClient(mc -> {
				ImperiumMenuScreen m = menu(mc);
				for (int i = 0; i < m.profileRowCountForTest(); i++) {
					if (m.isProfileCurrentForTest(i)) return true;
				}
				return false;
			});
			check(anyCurrent, "the active profile must be marked on the profiles page");

			withGuiScale(context, 2, () -> {
				context.waitTicks(3);
				check(context.computeOnClient(mc -> menu(mc).isProfilesPageOpen()),
					"profiles page must remain open at GUI scale 2");
				context.takeScreenshot("imperium-menu-profiles");
			});
			withGuiScale(context, 3, () -> {
				context.waitTicks(3);
				check(context.computeOnClient(mc -> menu(mc).isProfilesPageOpen()),
					"profiles page must remain open at GUI scale 3");
				context.takeScreenshot("imperium-menu-profiles-scale3");
			});
			context.waitTicks(3);

			// Create a profile and assert it exists in Profiles.getInstance().
			clickGui(context, context.computeOnClient(mc -> menu(mc).profilesFooterActionCenterForTest("new")));
			context.waitTicks(5);
			int afterNew = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());
			check(afterNew == before + 1, "new profile must add one profile, got " + before + " -> " + afterNew);
			int newIndex = afterNew - 1;
			String createdName = context.computeOnClient(mc -> menu(mc).profileNameForTest(newIndex));
			final String createdNameFinal = createdName;
			boolean createdExists = context.computeOnClient(mc -> {
				final boolean[] found = {false};
				Profiles.getInstance().iterateAvailable(p -> {
					if (createdNameFinal != null && createdNameFinal.equals(p.name())) found[0] = true;
					return kotlin.Unit.INSTANCE;
				});
				return found[0];
			});
			check(createdExists, "created profile must exist in Profiles.getInstance(): " + createdName);

			// Switch to it and assert getCurrent().
			int switchIndex = context.computeOnClient(mc -> {
				ImperiumMenuScreen m = menu(mc);
				for (int i = 0; i < m.profileRowCountForTest(); i++) {
					if (createdNameFinal != null && createdNameFinal.equals(m.profileNameForTest(i))) return i;
				}
				return -1;
			});
			check(switchIndex >= 0, "created profile must be listed: " + createdNameFinal);
			final int switchIndexFinal = switchIndex;
			context.runOnClient(mc -> menu(mc).performProfileActionForTest(switchIndexFinal, "switch"));
			context.waitTicks(5);
			check(context.computeOnClient(mc -> menu(mc).isProfileCurrentForTest(switchIndexFinal)),
				"switch must mark the created profile active");
			check(context.computeOnClient(mc -> {
				Profiles.Profile current = Profiles.getInstance().getCurrent();
				return current != null && createdNameFinal != null && createdNameFinal.equals(current.name());
			}), "switch must make the created profile current in Profiles.getInstance()");

			// Duplicate the created (current) profile.
			context.runOnClient(mc -> menu(mc).performProfileActionForTest(switchIndexFinal, "duplicate"));
			context.waitTicks(5);
			int afterDup = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());
			check(afterDup == afterNew + 1, "duplicate must add one profile, got " + afterNew + " -> " + afterDup);
			int storedAfterDup = context.computeOnClient(mc -> {
				final int[] count = {0};
				Profiles.getInstance().iterateAvailable(p -> {
					count[0]++;
					return kotlin.Unit.INSTANCE;
				});
				return count[0];
			});
			check(storedAfterDup == afterDup,
				"duplicate must add the copy to Profiles.getInstance(), listed=" + afterDup + " stored=" + storedAfterDup);

			// Delete with confirmation: delete the non-current duplicate.
			int deleteIndex = context.computeOnClient(mc -> {
				ImperiumMenuScreen m = menu(mc);
				for (int i = m.profileRowCountForTest() - 1; i >= 0; i--) {
					if (!m.isProfileCurrentForTest(i)) return i;
				}
				return -1;
			});
			check(deleteIndex >= 0, "there must be a non-current profile to delete");
			final int deleteIndexFinal = deleteIndex;
			context.runOnClient(mc -> menu(mc).performProfileActionForTest(deleteIndexFinal, "delete"));
			context.waitTicks(3);
			check(context.computeOnClient(mc -> menu(mc).hasPendingDeleteForTest()),
				"delete must ask for confirmation first");
			int countBeforeConfirm = context.computeOnClient(mc -> menu(mc).profileRowCountForTest());
			context.runOnClient(mc -> menu(mc).performProfileActionForTest(deleteIndexFinal, "delete_confirm"));
			context.waitTicks(5);
			check(context.computeOnClient(mc -> menu(mc).profileRowCountForTest()) == countBeforeConfirm - 1,
				"confirmed delete must remove the profile");
			check(!context.computeOnClient(mc -> menu(mc).hasPendingDeleteForTest()),
				"confirmation state must clear after delete");

			// Restore the original profile as current, then clean up created profile(s).
			final String originalNameFinal = originalName;
			int origIndex = context.computeOnClient(mc -> {
				ImperiumMenuScreen m = menu(mc);
				for (int i = 0; i < m.profileRowCountForTest(); i++) {
					if (originalNameFinal != null && originalNameFinal.equals(m.profileNameForTest(i))) return i;
				}
				return 0;
			});
			final int origIndexFinal = origIndex;
			context.runOnClient(mc -> menu(mc).performProfileActionForTest(origIndexFinal, "switch"));
			context.waitTicks(5);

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
				context.runOnClient(mc -> menu(mc).performProfileActionForTest(di, "delete"));
				context.waitTicks(2);
				context.runOnClient(mc -> menu(mc).performProfileActionForTest(di, "delete_confirm"));
				context.waitTicks(3);
			}
			check(context.computeOnClient(mc -> menu(mc).profileRowCountForTest()) == before,
				"profiles count must be restored after cleanup");
			check(profiles.getCurrent() != null && (originalName == null || originalName.equals(profiles.getCurrent().name())),
				"current profile must remain " + originalName);
		}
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

	private static void setTheme(ClientGameTestContext context, MenuTheme theme) {
		context.runOnClient(mc -> AxolotlClient.config().menuTheme.set(theme));
	}

	private static ImperiumMenuScreen menu(Minecraft mc) {
		if (mc.gui.screen() instanceof ImperiumMenuScreen screen) return screen;
		throw new AssertionError("expected ImperiumMenuScreen, got " + mc.gui.screen());
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
