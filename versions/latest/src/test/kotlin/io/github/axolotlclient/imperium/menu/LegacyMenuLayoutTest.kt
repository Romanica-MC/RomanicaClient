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

import kotlin.math.min

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Issue #103: in the CLASSIC theme the Store button (second footer action row) sat inside the
 * card list viewport, and because widgets render before the card grid the cards painted over
 * it. The rule is vertical: every action row's band (row 0 footer through row 2, which holds
 * Cosmetics) must not intersect the viewport band.
 *
 * The gametest window is 854x480, so its GUI frame ranges from 854x480 at scale 1 down to
 * 284x160 at scale 3; 160 is the shortest frame the menu has to survive, and the sweep covers
 * everything up to a 1080p-scale frame.
 */
class LegacyMenuLayoutTest {

	private val frameHeights = 160..1080

	private fun panelH(frameH: Int): Int = min(frameH - 24, 340)

	@Test
	fun footerActionsNeverOverlapTheCardViewport() {
		for (frameH in frameHeights) {
			val panelH = panelH(frameH)
			val viewportTop = LegacyMenuLayout.contentTop()
			val viewportBottom = viewportTop + LegacyMenuLayout.contentHeight(panelH)
			for (row in 0..LegacyMenuLayout.ACTION_ROWS_ABOVE) {
				val top = LegacyMenuLayout.actionY(panelH, row)
				val bottom = top + LegacyMenuLayout.BUTTON_H
				assertFalse(
					top < viewportBottom && viewportTop < bottom,
					"frame ${frameH}px (panel ${panelH}px): action row $row [$top,$bottom) " +
						"intersects the card viewport [$viewportTop,$viewportBottom)"
				)
			}
		}
	}

	@Test
	fun footerActionsStayInsideThePanel() {
		for (frameH in frameHeights) {
			val panelH = panelH(frameH)
			assertTrue(
				LegacyMenuLayout.contentHeight(panelH) > 0,
				"frame ${frameH}px (panel ${panelH}px): the card viewport must stay positive, " +
					"got ${LegacyMenuLayout.contentHeight(panelH)}"
			)
			for (row in 0..LegacyMenuLayout.ACTION_ROWS_ABOVE) {
				val top = LegacyMenuLayout.actionY(panelH, row)
				val bottom = top + LegacyMenuLayout.BUTTON_H
				assertTrue(top >= 0, "frame ${frameH}px: action row $row starts above the panel at $top")
				assertTrue(bottom <= panelH, "frame ${frameH}px: action row $row ends at $bottom, below the panel $panelH")
			}
		}
	}
}
