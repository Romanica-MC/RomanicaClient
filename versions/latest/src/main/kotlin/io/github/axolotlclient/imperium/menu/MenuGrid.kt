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

/**
 * Pure v3 card-grid column rule (spec #4 S2, issue #44): 3 columns at 520px content
 * width or more, 2 below that, 1 under 300px. Kept free of Minecraft types so the
 * breakpoints are unit-testable without launching the game. Widths are GUI pixels
 * (the same units [ImperiumMenuScreen] lays out in).
 */
object MenuGrid {
	const val THREE_COL_MIN_W = 520
	const val TWO_COL_MIN_W = 300

	/** v3 segment chips: more bands than this would push the card list out of the frame (#57). */
	const val SEGMENT_MAX_BANDS = 2

	fun v3Columns(contentW: Int): Int = when {
		contentW >= THREE_COL_MIN_W -> 3
		contentW >= TWO_COL_MIN_W -> 2
		else -> 1
	}

	/**
	 * Row index of each v3 segment chip when packed greedily into rows of at most
	 * [maxRowW] px with [gap] between chips (#57). The caller hides the chips when the
	 * row count exceeds [SEGMENT_MAX_BANDS]: the sidebar lists the same categories.
	 */
	fun v3SegmentRows(chipWidths: List<Int>, maxRowW: Int, gap: Int): IntArray {
		val rows = IntArray(chipWidths.size)
		var row = 0
		var rowW = 0
		for (i in chipWidths.indices) {
			val w = chipWidths[i]
			val needed = if (rowW == 0) w else rowW + gap + w
			if (rowW > 0 && needed > maxRowW) {
				row++
				rowW = w
			} else {
				rowW = needed
			}
			rows[i] = row
		}
		return rows
	}
}
