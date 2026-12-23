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
 * Pure v3 card tag layout (issue #97): the matched-setting tag shares the card's
 * bottom line with the power/pin/settings glyphs, so a narrow card leaves it almost
 * no width and the setting name is lost exactly when the player searched for it.
 * Below [TAG_ROW_MAX_CARD_W] the tag gets its own full-width line under the card's
 * top section, and [fitTag] falls back to the bare setting name when the
 * "Setting: " prefix would crowd it out. Kept free of Minecraft types so the
 * widths are unit-testable without launching the game; widths are GUI pixels.
 */
object CardTagLayout {

	/** Left inset of the inline tag: card padding, the icon well and its gap. */
	const val TAG_INSET = 8 + 23 + 5

	/** Width of one action glyph slot. */
	const val GLYPH_SLOT = 15

	/** Right side reserved for the three action glyphs plus the gap before them. */
	const val ACTIONS_W = 3 * GLYPH_SLOT + 4

	/** Right card padding. */
	const val RIGHT_PAD = 8

	/**
	 * Card width below which the inline tag slot (cardW - 85) is too narrow to name
	 * a setting, so the tag moves to its own line. At 854x480 / GUI scale 2 the card
	 * is 248px (inline); at GUI scale 3 it is 105px (own line).
	 */
	const val TAG_ROW_MAX_CARD_W = 160

	/** True when the tag needs its own full-width line below the card's top section. */
	fun usesTagRow(cardW: Int): Boolean = cardW < TAG_ROW_MAX_CARD_W

	/** Width of the tag slot beside the action glyphs. */
	fun inlineTagWidth(cardW: Int): Int = cardW - TAG_INSET - ACTIONS_W - 4

	/** Width of the tag's own line, spanning the card between its paddings. */
	fun tagRowWidth(cardW: Int): Int = cardW - RIGHT_PAD * 2

	/** Width available to the tag on a card of [cardW]. */
	fun tagWidth(cardW: Int): Int = if (usesTagRow(cardW)) tagRowWidth(cardW) else inlineTagWidth(cardW)

	/**
	 * The tag text to draw for a matched setting: the prefixed form while it fits,
	 * otherwise the setting name alone, truncated only as a last resort.
	 */
	fun fitTag(prefix: String, label: String, maxWidth: Int, width: (String) -> Int): String {
		val full = prefix + label
		if (width(full) <= maxWidth) return full
		if (width(label) <= maxWidth) return label
		return truncate(label, maxWidth, width)
	}

	/** The longest prefix of [text] that fits [maxWidth] under [width]. */
	fun truncate(text: String, maxWidth: Int, width: (String) -> Int): String {
		if (maxWidth <= 0) return ""
		if (width(text) <= maxWidth) return text
		var fit = text
		while (fit.isNotEmpty() && width(fit) > maxWidth) {
			fit = fit.dropLast(1)
		}
		return fit
	}
}
