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

package io.github.axolotlclient.imperium.menu

import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Issue #43: menu search must match setting names, not just the module name/id.
 * The query term "scrolling" appears only in a setting of this entry, never in
 * its module name ("Zoom Test") or id ("zoomtest").
 */
class MenuEntrySearchTest {

	private fun entry(): MenuEntry {
		val settings = OptionCategory.create("zoomtest")
		settings.add(BooleanOption("zoomtest.scrolling_label", false))
		return MenuEntry("zoomtest", "Zoom Test", MenuCategory.RENDER, settings, null, null)
	}

	@Test
	fun settingOnlyTermMatches() {
		assertTrue(entry().matches("scrolling"), "a query that appears only in a setting label should match the module")
	}

	@Test
	fun translatedLabelMatchesWhenRawKeyDoesNot() {
		// "scrolling behaviour" occurs only in the translated label the screen resolves
		// on the refilter path, never in the raw option name or the module name/id.
		val e = entry()
		assertFalse(e.matches("scrolling behaviour"))
		assertTrue(e.matches("scrolling behaviour", listOf("Scrolling behaviour")))
	}

	@Test
	fun settingHitLabelOnlyForSettingOnlyMatches() {
		val e = entry()
		assertEquals("Scrolling behaviour", e.settingMatchLabel("scrolling behaviour", listOf("Scrolling behaviour")))
		// A name/id match needs no setting tag.
		assertNull(e.settingMatchLabel("zoom", listOf("Scrolling behaviour")))
		// Blank query and non-matches have no hit label either.
		assertNull(e.settingMatchLabel("", listOf("Scrolling behaviour")))
		assertNull(e.settingMatchLabel("absent", listOf("Scrolling behaviour")))
	}

	@Test
	fun closestSettingLabelWinsOverEarlierContainingMatch() {
		val settings = OptionCategory.create("boostshud")
		settings.add(BooleanOption("boosts.override_color", false))
		settings.add(BooleanOption("boosts.duration_color", false))
		val e = MenuEntry("boostshud", "Boosts HUD", MenuCategory.RENDER, settings, null, null)
		assertEquals(
			"Duration Color",
			e.settingMatchLabel("duration color", listOf("Override Duration Color", "Duration Color"))
		)
	}

	@Test
	fun nameIdAndBlankBehaviourUnchanged() {
		val e = entry()
		assertTrue(e.matches(""))
		assertTrue(e.matches("  "))
		assertTrue(e.matches("zoom"))
		assertTrue(e.matches("ZOOMTEST"))
		assertFalse(e.matches("nonexistentterm"))
	}
}
