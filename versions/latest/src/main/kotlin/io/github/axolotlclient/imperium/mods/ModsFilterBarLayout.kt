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

import kotlin.math.max

/**
 * Pure geometry for the fixed Mods search + filter chip bar (issue #232).
 *
 * The search pill spans the full bar width on the first row; the chips flow left-to-right
 * below it and wrap onto further rows at narrow widths (GUI scales 2-4). The screen measures
 * each chip label + count and feeds the widths in, so this stays free of Minecraft types and
 * unit testable.
 */
class ModsFilterBarLayout private constructor(
	@JvmField val x: Int,
	@JvmField val y: Int,
	@JvmField val width: Int,
	@JvmField val height: Int,
	@JvmField val searchBounds: IntArray,
	private val chipBounds: Array<IntArray>,
) {
	val bottom: Int
		get() = y + height

	fun chipBoundsAt(index: Int): IntArray =
		if (index in chipBounds.indices) chipBounds[index] else IntArray(0)

	companion object {
		const val SEARCH_H = 18
		const val CHIP_H = 16
		const val ROW_GAP = 4
		const val CHIP_GAP = 4

		@JvmStatic
		fun compute(x: Int, y: Int, width: Int, chipWidths: IntArray): ModsFilterBarLayout {
			val safeWidth = max(1, width)
			val search = intArrayOf(x, y, safeWidth, SEARCH_H)
			val bounds = Array(chipWidths.size) { IntArray(4) }
			var rowY = y + SEARCH_H + ROW_GAP
			var cx = x
			for (i in chipWidths.indices) {
				val w = chipWidths[i].coerceIn(1, safeWidth)
				if (cx > x && cx + w > x + safeWidth) {
					cx = x
					rowY += CHIP_H + ROW_GAP
				}
				bounds[i] = intArrayOf(cx, rowY, w, CHIP_H)
				cx += w + CHIP_GAP
			}
			val height = if (chipWidths.isEmpty()) SEARCH_H else rowY + CHIP_H - y
			return ModsFilterBarLayout(x, y, safeWidth, height, search, bounds)
		}
	}
}
