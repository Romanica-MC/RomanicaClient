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

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Issue #95: the menu gametest bounded the first search-hit row with `y >= 0` only, so a
 * row rendered below the visible settings band still passed. The band's height is the
 * first off-screen value: the old assertion accepted it, [SettingsBand.inView] rejects it.
 */
class SettingsBandTest {

	@Test
	fun rowsInsideTheBandAreInView() {
		assertTrue(SettingsBand.inView(0, 77))
		assertTrue(SettingsBand.inView(76, 77))
	}

	@Test
	fun rowAtTheBandBottomIsOffScreen() {
		// Deliberate off-screen value: the bottom edge is the first pixel not drawn, and
		// `y >= 0` alone would still call it in view.
		assertFalse(SettingsBand.inView(77, 77))
	}

	@Test
	fun rowsOutsideTheBandAreOffScreen() {
		assertFalse(SettingsBand.inView(-1, 77)) // scrolled past above the band
		assertFalse(SettingsBand.inView(78, 77))
		assertFalse(SettingsBand.inView(770, 77)) // far below the band
	}

	@Test
	fun noHitSentinelIsOffScreen() {
		// firstSearchHitRowY() returns -1 when the query matches no row.
		assertFalse(SettingsBand.inView(-1, 77))
	}
}
