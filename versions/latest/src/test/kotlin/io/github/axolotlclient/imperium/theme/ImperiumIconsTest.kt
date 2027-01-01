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

package io.github.axolotlclient.imperium.theme

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Pins the v4 rounded-stroke vector icon painter contract (issue #238): 24 px
 * design grid, 1.8 px stroke, and one icon for every former GLYPH_* meaning so
 * the pixel patterns can be deleted without losing coverage.
 */
class ImperiumIconsTest {

	@Test
	fun designConstantsMatchSpec() {
		assertEquals(24, ImperiumIcons.SIZE)
		assertEquals(1.8f, ImperiumIcons.STROKE)
	}

	@Test
	fun displaySizeIsHalvedGuiConvention() {
		assertEquals(12, ImperiumIcons.DISPLAY_SIZE)
		assertTrue(ImperiumIcons.iconSize() == ImperiumIcons.DISPLAY_SIZE)
	}

	@Test
	fun coversEveryFormerGlyphMeaning() {
		val names = ImperiumIcons.Icon.entries.map { it.name }.toSet()
		val expected = setOf(
			"ALL", "HUD", "RENDER", "CHAT", "WORLD", "UTILITY", "AUTOMATION",
			"SERVER", "PERSON", "POWER", "PIN", "BLOCK", "SEARCH", "BOLT",
			"RESET", "BACK", "STORE", "MENU", "CHEVRON", "SHIELD", "COSMETICS"
		)
		assertEquals(expected, names)
	}
}
