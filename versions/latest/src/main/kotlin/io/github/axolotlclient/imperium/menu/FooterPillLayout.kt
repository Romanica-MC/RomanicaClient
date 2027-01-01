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

import kotlin.math.max

/**
 * Pure geometry for the v3 sidebar footer pills. The screen renders, hover-tests and
 * click-tests the same rects this rule returns, so the footer cannot drift out of the
 * sidebar when an entry is added.
 *
 * Compact layout (short windows) wraps square icon-only pills into rows inside the
 * sidebar width; full layout (tall windows) stacks labelled pills in one column.
 * No Minecraft types, so both rules are unit-testable without launching the game.
 */
object FooterPillLayout {

	data class Rect(val x: Int, val y: Int, val w: Int, val h: Int) {
		fun centerX(): Int = x + w / 2
		fun centerY(): Int = y + h / 2
		fun contains(px: Int, py: Int): Boolean = px >= x && px < x + w && py >= y && py < y + h
	}

	/** Rect of every compact pill, wrapped across rows, bottom-aligned above [pad]. */
	@JvmStatic
	fun compactRects(count: Int, height: Int, width: Int, pad: Int, pill: Int, gap: Int): List<Rect> {
		if (count <= 0) return emptyList()
		val perRow = compactPerRow(width, pad, pill, gap)
		val rows = (count + perRow - 1) / perRow
		val blockH = rows * pill + (rows - 1) * gap
		val top = height - pad - blockH
		return List(count) { index ->
			val row = index / perRow
			val col = index % perRow
			Rect(pad + col * (pill + gap), top + row * (pill + gap), pill, pill)
		}
	}

	/** Total height the compact pill block occupies. */
	@JvmStatic
	fun compactHeight(count: Int, width: Int, pad: Int, pill: Int, gap: Int): Int {
		if (count <= 0) return 0
		val perRow = compactPerRow(width, pad, pill, gap)
		val rows = (count + perRow - 1) / perRow
		return rows * pill + (rows - 1) * gap
	}

	/** Rect of every full labelled pill, stacked top to bottom above [pad]. */
	@JvmStatic
	fun fullRects(count: Int, height: Int, pad: Int, pillW: Int, pillH: Int, gap: Int): List<Rect> {
		if (count <= 0) return emptyList()
		val top = height - pad - fullHeight(count, pillH, gap)
		return List(count) { index -> Rect(pad, top + index * (pillH + gap), pillW, pillH) }
	}

	/** Total height the full pill column occupies. */
	@JvmStatic
	fun fullHeight(count: Int, pillH: Int, gap: Int): Int =
		if (count <= 0) 0 else count * pillH + (count - 1) * gap

	private fun compactPerRow(width: Int, pad: Int, pill: Int, gap: Int): Int {
		val usable = max(0, width - pad * 2)
		return max(1, (usable + gap) / (pill + gap))
	}
}
