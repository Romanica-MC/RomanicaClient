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

package io.github.axolotlclient.imperium.mods

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ModsBannerLayoutTest {

	@Test
	fun wideBannerKeepsTextLeftAndControlsRight() {
		val layout = ModsBannerLayout.compute(12, 48, 520, 104, 48)
		assertFalse(layout.stacked)
		assertEquals(12, layout.x)
		assertEquals(48, layout.y)
		assertEquals(520, layout.width)
		assertEquals(ModsBannerLayout.PAD_Y * 2 + ModsBannerLayout.BUTTON_H + ModsBannerLayout.COUNT_GAP + ModsBannerLayout.LINE_H, layout.height)
		assertEquals(24, layout.titleX)
		assertEquals(56, layout.titleY)
		assertEquals(24, layout.guideX)
		assertEquals(72, layout.guideY)
		assertEquals(520 - 24 - ModsBannerLayout.COLUMN_GAP - 104, layout.guideMaxWidth)
		assertEquals(416, layout.buttonX)
		assertEquals(56, layout.buttonY)
		assertEquals(416, layout.problemX)
		assertEquals(76, layout.problemY)
		assertTrue(layout.problemY >= layout.buttonY + layout.buttonH)
		assertEquals(layout.y + layout.height, layout.bottom)
		assertEquals(layout.bottom + ModsBannerLayout.CARD_GAP, layout.cardStartY)
		assertChildrenInside(layout)
	}

	@Test
	fun narrowBannerStacksControlsBelowText() {
		// 854x480 at GUI scale 2 gives a 427px GUI frame, so cardW = 395.
		val scale2 = ModsBannerLayout.compute(16, 48, 395, 104, 48)
		assertFalse(scale2.stacked)
		assertChildrenInside(scale2)

		// 854x480 at GUI scale 3 gives 284px, so cardW = 252.
		val scale3 = ModsBannerLayout.compute(16, 48, 252, 104, 48)
		assertTrue(scale3.stacked)
		assertTrue(scale3.height > scale2.height)
		assertTrue(scale3.buttonY >= scale3.guideY + ModsBannerLayout.LINE_H)
		assertChildrenInside(scale3)

		// The normal 1080p scale-3 window gives 640px; capped cardW is 520 and stays side by side.
		val wide = ModsBannerLayout.compute(60, 48, 520, 104, 48)
		assertFalse(wide.stacked)
		assertChildrenInside(wide)
	}

	@Test
	fun veryNarrowBannerPutsProblemCountBelowButton() {
		val tiny = ModsBannerLayout.compute(8, 48, 180, 104, 48)
		assertTrue(tiny.stacked)
		assertTrue(tiny.problemY >= tiny.buttonY + tiny.buttonH)
		assertTrue(tiny.height > ModsBannerLayout.PAD_Y * 2 + ModsBannerLayout.LINE_H * 2 + ModsBannerLayout.BUTTON_H)
		assertChildrenInside(tiny)
	}

	@Test
	fun contentHeightAndMaxScrollIncludeTheBanner() {
		val layout = ModsBannerLayout.compute(12, 48, 520, 104, 48)
		assertEquals(layout.height, layout.contentHeight(null))
		assertEquals(0.0, layout.maxScroll(null, layout.height), 0.0)
		assertTrue(layout.maxScroll(null, layout.height - 1) > 0.0)
		assertEquals(layout.cardStartY - layout.y, layout.contentHeight(layout.cardStartY))
		val lastCardBottom = 400
		assertEquals(lastCardBottom - layout.y, layout.contentHeight(lastCardBottom))
		assertEquals((lastCardBottom - layout.y - layout.height).toDouble(), layout.maxScroll(lastCardBottom, layout.height), 0.0)
	}

	@Test
	fun problemKeySelectsZeroSingularAndPlural() {
		assertEquals(ModsBannerText.PROBLEMS_NONE, ModsBannerText.problemKey(-1))
		assertEquals(ModsBannerText.PROBLEMS_NONE, ModsBannerText.problemKey(0))
		assertEquals(ModsBannerText.PROBLEMS_ONE, ModsBannerText.problemKey(1))
		assertEquals(ModsBannerText.PROBLEMS_MANY, ModsBannerText.problemKey(2))
		assertEquals(ModsBannerText.PROBLEMS_MANY, ModsBannerText.problemKey(9))
	}

	private fun assertChildrenInside(layout: ModsBannerLayout) {
		val right = layout.x + layout.width
		val bottom = layout.bottom
		assertTrue(layout.titleX >= layout.x, "title starts inside")
		assertTrue(layout.titleMaxWidth > 0, "title has room")
		assertTrue(layout.titleX + layout.titleMaxWidth <= right, "title width fits")
		assertTrue(layout.guideX >= layout.x, "guide starts inside")
		assertTrue(layout.guideMaxWidth > 0, "guide has room")
		assertTrue(layout.guideX + layout.guideMaxWidth <= right, "guide stays inside")
		assertTrue(layout.buttonX >= layout.x && layout.buttonX + layout.buttonW <= right, "button inside horizontally")
		assertTrue(layout.buttonY >= layout.y && layout.buttonY + layout.buttonH <= bottom, "button inside vertically")
		assertTrue(layout.problemX >= layout.x && layout.problemX + layout.problemMaxWidth <= right, "problem text stays inside")
		assertTrue(layout.problemY >= layout.y && layout.problemY + ModsBannerLayout.LINE_H <= bottom, "problem line inside")
	}
}
