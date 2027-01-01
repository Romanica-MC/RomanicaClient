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
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

/**
 * Issue #117: the pure button state rule must keep focus, hover, press and disabled visually
 * distinct, and focus must win over hover so the keyboard ring never disappears under the mouse.
 */
class ButtonVisualStateTest {

	private fun style(
		focused: Boolean = false,
		hovered: Boolean = false,
		pressed: Boolean = false,
		disabled: Boolean = false,
		hoverT: Float = if (hovered) 1f else 0f,
	): ButtonVisualState = ButtonVisualState.of(PALETTE, focused, hovered, pressed, disabled, hoverT)

	@Test
	fun statesArePairwiseDistinct() {
		val states = listOf(
			"focused" to style(focused = true),
			"hovered" to style(hovered = true),
			"pressed" to style(pressed = true),
			"disabled" to style(disabled = true),
		)
		for (i in states.indices) {
			for (j in i + 1 until states.size) {
				val (aName, a) = states[i]
				val (bName, b) = states[j]
				assertNotEquals(a, b, "$aName and $bName render the same style")
			}
		}
	}

	@Test
	fun focusWinsOverHoverAndPress() {
		val focused = style(focused = true)
		assertEquals(focused, style(focused = true, hovered = true))
		assertEquals(focused, style(focused = true, hovered = true, hoverT = 1f))
		assertEquals(focused, style(focused = true, pressed = true))
		assertEquals(focused, style(focused = true, pressed = true, hovered = true))
	}

	@Test
	fun disabledWinsOverEveryOtherFlag() {
		val disabled = style(disabled = true)
		assertEquals(disabled, style(disabled = true, focused = true))
		assertEquals(disabled, style(disabled = true, hovered = true))
		assertEquals(disabled, style(disabled = true, pressed = true))
		assertEquals(disabled, style(disabled = true, focused = true, hovered = true, pressed = true))
	}

	@Test
	fun onlyFocusDrawsTheRing() {
		assertEquals(2, ButtonVisualState.FOCUS_RING_WIDTH)
		assertEquals(ButtonVisualState.FOCUS_RING_WIDTH, style(focused = true).ringWidth)
		assertEquals(0, style().ringWidth)
		assertEquals(0, style(hovered = true).ringWidth)
		assertEquals(0, style(pressed = true).ringWidth)
		assertEquals(0, style(disabled = true).ringWidth)
	}

	@Test
	fun hoverInterpolatesBetweenItsEndpoints() {
		assertEquals(PALETTE.fill, style(hoverT = 0f).fill)
		assertEquals(PALETTE.fillHover, style(hovered = true).fill)
		assertEquals(PALETTE.border, style(hoverT = 0f).border)
		assertEquals(PALETTE.borderHover, style(hovered = true).border)

		assertEquals(PALETTE.textSecondary, style(hoverT = 0.4f).text)
		assertEquals(PALETTE.text, style(hoverT = 0.6f).text)

		// Out-of-range fades clamp instead of overshooting the palette.
		assertEquals(PALETTE.fillHover, style(hoverT = 2f).fill)
		assertEquals(PALETTE.fill, style(hoverT = -1f).fill)
	}

	companion object {
		private val PALETTE = ButtonVisualState.Palette(
			fill = 0xFF101010.toInt(),
			fillHover = 0xFF202020.toInt(),
			fillPressed = 0xFF303030.toInt(),
			border = 0xFF404040.toInt(),
			borderHover = 0xFF505050.toInt(),
			borderFocus = 0xFF606060.toInt(),
			text = 0xFF707070.toInt(),
			textSecondary = 0xFF808080.toInt(),
			textDisabled = 0xFF909090.toInt(),
		)
	}
}
