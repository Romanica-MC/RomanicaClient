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
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertTrue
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

	@Test
	fun segmentChipsPackIntoBands() {
		val widths = listOf(40, 50, 60, 30, 45)
		assertArrayEquals(intArrayOf(0, 0, 0, 0, 0), MenuGrid.v3SegmentRows(widths, 500, 2))
		assertArrayEquals(intArrayOf(0, 0, 1, 1, 2), MenuGrid.v3SegmentRows(widths, 100, 2))
	}

	@Test
	fun narrowFrameExceedsSegmentBandCap() {
		val chips = listOf(32, 38, 54, 40, 48, 50, 70, 50)
		// 854x480 at GUI scale 3: a 105px content column cannot hold the chips in two bands.
		val narrow = MenuGrid.v3SegmentRows(chips, 105, 2)
		assertTrue(narrow.max() + 1 > MenuGrid.SEGMENT_MAX_BANDS)
		// The same chips at GUI scale 2 (248px) stay within the cap, so the row is kept.
		val scale2 = MenuGrid.v3SegmentRows(chips, 248, 2)
		assertTrue(scale2.max() + 1 <= MenuGrid.SEGMENT_MAX_BANDS)
	}
}
