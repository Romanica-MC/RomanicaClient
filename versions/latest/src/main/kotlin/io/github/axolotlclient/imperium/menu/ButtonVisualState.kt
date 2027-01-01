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
 * Pure visual-state rule for [ImperiumButton] (spec #23 states, issue #112/#117): one button
 * frame's fill, border, keyboard-focus ring width and text colour.
 *
 * Kept free of Minecraft types so the state precedence is unit-testable without launching the
 * game. The caller supplies a [Palette] so [io.github.axolotlclient.imperium.theme.ImperiumTheme]
 * stays the single colour source; nothing here duplicates a theme token.
 */
data class ButtonVisualState(
	val fill: Int,
	val border: Int,
	val ringWidth: Int,
	val text: Int,
) {
	/** The button colours, one entry per state the rule can pick. */
	data class Palette(
		val fill: Int,
		val fillHover: Int,
		val fillPressed: Int,
		val border: Int,
		val borderHover: Int,
		val borderFocus: Int,
		val text: Int,
		val textSecondary: Int,
		val textDisabled: Int,
	)

	companion object {
		/** Width of the keyboard-focus ring drawn outside the button bounds (#112). */
		const val FOCUS_RING_WIDTH = 2

		/**
		 * Resolves the style for one frame. Precedence is disabled, focus, press, hover: a
		 * focused button keeps its ring while the mouse hovers or the key is held, and a
		 * disabled one never looks interactive.
		 *
		 * [hoverT] is the 0..1 hover fade; it is clamped, and ignored whenever focus or press
		 * already decided the style. The default is the fully hovered style when [hovered].
		 */
		@JvmStatic
		fun of(
			palette: Palette,
			focused: Boolean = false,
			hovered: Boolean = false,
			pressed: Boolean = false,
			disabled: Boolean = false,
			hoverT: Float = if (hovered) 1f else 0f,
		): ButtonVisualState {
			if (disabled) {
				return ButtonVisualState(palette.fill, palette.border, 0, palette.textDisabled)
			}
			if (focused) {
				return ButtonVisualState(palette.fill, palette.borderFocus, FOCUS_RING_WIDTH, palette.text)
			}
			if (pressed) {
				return ButtonVisualState(palette.fillPressed, palette.borderFocus, 0, palette.text)
			}
			val t = hoverT.coerceIn(0f, 1f)
			return ButtonVisualState(
				fill = lerpArgb(palette.fill, palette.fillHover, t),
				border = lerpArgb(palette.border, palette.borderHover, t),
				ringWidth = 0,
				text = if (t > 0.5f) palette.text else palette.textSecondary,
			)
		}

		/** Channel-wise ARGB interpolation; the endpoints return exactly [from] / [to]. */
		private fun lerpArgb(from: Int, to: Int, t: Float): Int {
			if (t <= 0f) return from
			if (t >= 1f) return to
			fun channel(shift: Int): Int {
				val a = (from ushr shift) and 0xFF
				val b = (to ushr shift) and 0xFF
				return (a + (b - a) * t).toInt()
			}
			return (channel(24) shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
		}
	}
}
