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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Spec #4 S2 grid rule (issue #44): the v3 grid crushed cards at narrow widths
 * because it only ever returned 2 or 3 columns. At the 854x480 gametest window
 * on GUI scale 3 (284px GUI frame) the content column is 105px, which must be 1.
 */
class MenuGridTest {

	@Test
	fun narrowContentDropsToOneColumn() {
		assertEquals(1, MenuGrid.v3Columns(105)) // 854x480 @ GUI scale 3
		assertEquals(1, MenuGrid.v3Columns(248)) // 854x480 @ GUI scale 2
		assertEquals(1, MenuGrid.v3Columns(299))
	}

	@Test
	fun midContentUsesTwoColumns() {
		assertEquals(2, MenuGrid.v3Columns(300))
		assertEquals(2, MenuGrid.v3Columns(400))
		assertEquals(2, MenuGrid.v3Columns(519))
	}

	@Test
	fun wideContentKeepsThreeColumns() {
		assertEquals(3, MenuGrid.v3Columns(520))
		assertEquals(3, MenuGrid.v3Columns(781)) // 1920x1080 @ GUI scale 2 (default)
	}
}
