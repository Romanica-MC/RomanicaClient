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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Issue #97: on a narrow card the "Setting: …" tag truncated to just "Setting",
 * losing the matched setting name exactly when the player searched for it. The
 * real font is exercised by the menu gametest; here a 6px-per-character model
 * pins the layout decision.
 */
class CardTagLayoutTest {

	private fun width(text: String): Int = text.length * 6

	@Test
	fun narrowCardReservesRoomForTheMatchedSettingName() {
		// 854x480 window at GUI scale 3: content column 105px, one card per row.
		val cardW = 105
		val slot = CardTagLayout.tagWidth(cardW)
		assertTrue(
			width("Duration Color") <= slot,
			"the matched setting name must fit the tag slot: needs ${width("Duration Color")}px, slot is ${slot}px"
		)
	}

	@Test
	fun tagRowOnlyWhenTheInlineSlotIsTooNarrow() {
		assertTrue(CardTagLayout.usesTagRow(105)) // 854x480 @ GUI scale 3
		assertTrue(CardTagLayout.usesTagRow(159))
		assertFalse(CardTagLayout.usesTagRow(160))
		assertFalse(CardTagLayout.usesTagRow(248)) // 854x480 @ GUI scale 2
	}

	@Test
	fun tagRowSpansTheCardBetweenItsPaddings() {
		assertEquals(105 - CardTagLayout.RIGHT_PAD * 2, CardTagLayout.tagWidth(105))
		// The inline slot still stops before the action glyphs.
		assertEquals(
			248 - CardTagLayout.TAG_INSET - CardTagLayout.ACTIONS_W - 4,
			CardTagLayout.tagWidth(248)
		)
	}

	@Test
	fun narrowCardKeepsTheSettingNameWhenThePrefixDoesNotFit() {
		val shown = CardTagLayout.fitTag("Setting: ", "Duration Color", CardTagLayout.tagWidth(105), ::width)
		assertEquals("Duration Color", shown)
	}

	@Test
	fun wideCardKeepsThePrefix() {
		// 854x480 window at GUI scale 2: content column 248px.
		val shown = CardTagLayout.fitTag("Setting: ", "Duration Color", CardTagLayout.tagWidth(248), ::width)
		assertEquals("Setting: Duration Color", shown)
	}

	@Test
	fun truncationNeverExceedsTheSlot() {
		val shown = CardTagLayout.fitTag("Setting: ", "A very long setting name indeed", CardTagLayout.tagWidth(105), ::width)
		assertTrue(width(shown) <= CardTagLayout.tagWidth(105), "'$shown' overflows the tag slot")
	}
}
