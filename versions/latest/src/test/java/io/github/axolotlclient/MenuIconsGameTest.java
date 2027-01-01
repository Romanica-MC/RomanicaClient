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

import io.github.axolotlclient.imperium.menu.CarvedTheme;
import io.github.axolotlclient.imperium.menu.MenuEntries;
import io.github.axolotlclient.imperium.menu.MenuEntry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * #15.5's empty-icon rule, in the strong form: EVERY module the menu can list must resolve
 * its OWN vanilla item icon (the keyword mapping), not the per-category fallback. The
 * render-heavy menu suites assert the same over the visible grid but early-return in the
 * headless "ci" subset; icon resolution needs no rendering and no world, so this logic
 * suite runs in every subset and cannot be skipped green.
 */
public class MenuIconsGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		GametestBookkeeping.executed(getClass().getSimpleName());
		List<String> offenders = context.computeOnClient(mc -> {
			List<String> missing = new ArrayList<>();
			for (MenuEntry entry : MenuEntries.build()) {
				if (CarvedTheme.specificIconFor(entry) == null) {
					missing.add(entry.id());
				}
			}
			return missing;
		});
		check(offenders.isEmpty(), "every menu module needs its own item icon, missing: " + offenders);
		int total = context.computeOnClient(mc -> MenuEntries.build().size());
		check(total > 20, "the menu should list the client's modules, got " + total);
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
