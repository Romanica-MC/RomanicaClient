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
 * Pure geometry for the "Add your own mods" banner at the top of the Mods grid (issue #234).
 *
 * At wide widths the title/guide column sits on the left and the Open mods folder button plus
 * problem count stack on the right. At narrow widths the controls move below the text so the
 * single-line guide and the button are never clipped (GUI scales 2-4, including the small
 * 854x480 gametest window). The screen measures the text and feeds the widths in, so this
 * object stays free of Minecraft types and can be unit tested.
 */
class ModsBannerLayout private constructor(
	@JvmField val x: Int,
	@JvmField val y: Int,
	@JvmField val width: Int,
	@JvmField val height: Int,
	@JvmField val titleX: Int,
	@JvmField val titleY: Int,
	@JvmField val titleMaxWidth: Int,
	@JvmField val guideX: Int,
	@JvmField val guideY: Int,
	@JvmField val guideMaxWidth: Int,
	@JvmField val buttonX: Int,
	@JvmField val buttonY: Int,
	@JvmField val buttonW: Int,
	@JvmField val buttonH: Int,
	@JvmField val problemX: Int,
	@JvmField val problemY: Int,
	@JvmField val problemMaxWidth: Int,
	@JvmField val stacked: Boolean,
) {
	val bottom: Int
		get() = y + height

	/** First card row, just below the banner with one [CARD_GAP] between them. */
	val cardStartY: Int
		get() = bottom + CARD_GAP

	fun boundsAt(scroll: Int): IntArray = intArrayOf(x, y - scroll, width, height)

	fun buttonBoundsAt(scroll: Int): IntArray = intArrayOf(buttonX, buttonY - scroll, buttonW, buttonH)

	/**
	 * Scrollable content height: from the banner top to the lowest card, or the banner alone
	 * when the mod list is empty. The banner is part of the scrollable grid, so its height is
	 * always included.
	 */
	fun contentHeight(lastCardBottom: Int?): Int {
		val lowest = max(bottom, lastCardBottom ?: bottom)
		return max(0, lowest - y)
	}

	fun maxScroll(lastCardBottom: Int?, viewportHeight: Int): Double =
		max(0.0, contentHeight(lastCardBottom) - viewportHeight.toDouble())

	companion object {
		const val PAD_X = 12
		const val PAD_Y = 8
		const val LINE_H = 12
		const val TEXT_GAP = 4
		const val BUTTON_H = 18
		const val COLUMN_GAP = 12
		const val ROW_GAP = 8
		const val COUNT_GAP = 2
		const val CARD_GAP = 8
		const val MIN_SIDE_TEXT_W = 140

		/**
		 * Lay out the banner at ([x], [y]) with the grid width [width]. [buttonW] is the
		 * measured button width including its inner padding; [countW] is the measured problem
		 * count text width.
		 */
		@JvmStatic
		fun compute(x: Int, y: Int, width: Int, buttonW: Int, countW: Int): ModsBannerLayout {
			val safeWidth = max(1, width)
			val innerW = max(0, safeWidth - PAD_X * 2)
			val fittedButtonW = max(1, minOf(buttonW, max(1, innerW)))
			val fittedCountW = minOf(countW, innerW)
			val rightW = max(fittedButtonW, fittedCountW)
			val sideBySide = innerW > 0 && innerW - COLUMN_GAP - rightW >= MIN_SIDE_TEXT_W

			if (sideBySide) {
				val leftW = innerW - COLUMN_GAP - rightW
				val textH = LINE_H * 2 + TEXT_GAP
				val rightH = BUTTON_H + COUNT_GAP + LINE_H
				val contentH = max(textH, rightH)
				val height = PAD_Y * 2 + contentH
				val titleX = x + PAD_X
				val titleY = y + PAD_Y
				val guideX = titleX
				val guideY = titleY + LINE_H + TEXT_GAP
				val rightX = x + safeWidth - PAD_X - rightW
				val rightY = y + PAD_Y + (contentH - rightH) / 2
				val bx = rightX + rightW - fittedButtonW
				val problemY = rightY + BUTTON_H + COUNT_GAP
				return ModsBannerLayout(
					x, y, safeWidth, height,
					titleX, titleY, leftW,
					guideX, guideY, leftW,
					bx, rightY, fittedButtonW, BUTTON_H,
					rightX, problemY, rightW,
					stacked = false,
				)
			}

			val titleX = x + PAD_X
			val titleY = y + PAD_Y
			val guideX = titleX
			val guideY = titleY + LINE_H + TEXT_GAP
			val rowY = guideY + LINE_H + ROW_GAP
			val bx = x + PAD_X
			val countFitsBeside = fittedButtonW + ROW_GAP + fittedCountW <= innerW
			if (countFitsBeside) {
				val height = PAD_Y * 2 + LINE_H * 2 + TEXT_GAP + ROW_GAP + BUTTON_H
				val problemX = bx + fittedButtonW + ROW_GAP
				val problemY = rowY + (BUTTON_H - LINE_H) / 2
				val problemMaxWidth = max(0, innerW - fittedButtonW - ROW_GAP)
				return ModsBannerLayout(
					x, y, safeWidth, height,
					titleX, titleY, innerW,
					guideX, guideY, innerW,
					bx, rowY, fittedButtonW, BUTTON_H,
					problemX, problemY, problemMaxWidth,
					stacked = true,
				)
			}

			val height = PAD_Y * 2 + LINE_H * 2 + TEXT_GAP + ROW_GAP + BUTTON_H + COUNT_GAP + LINE_H
			val problemY = rowY + BUTTON_H + COUNT_GAP
			return ModsBannerLayout(
				x, y, safeWidth, height,
				titleX, titleY, innerW,
				guideX, guideY, innerW,
				bx, rowY, fittedButtonW, BUTTON_H,
				bx, problemY, innerW,
				stacked = true,
			)
		}
	}
}
