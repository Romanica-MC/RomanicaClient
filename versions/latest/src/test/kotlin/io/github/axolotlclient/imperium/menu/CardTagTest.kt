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
import org.junit.jupiter.api.Test

/**
 * Issue #93: the card tag precedence was blocked > pinned > setting, so searching
 * for a setting on a pinned module showed "Pin" instead of the setting that matched.
 * The pin marker is the card's pin glyph, not the tag line, so a search hit must name
 * the setting. The real tag text at a given card width is covered by
 * [CardTagLayoutTest]; drawing the tag on a real card is left to the menu gametest.
 */
class CardTagTest {

	@Test
	fun matchedSettingWinsOverPin() {
		assertEquals(
			CardTag.Kind.SETTING,
			CardTag.kind(blocked = false, matchedSettingLabel = "Duration Color", pinned = true)
		)
	}

	@Test
	fun blockedWinsOverEverything() {
		assertEquals(
			CardTag.Kind.BLOCKED,
			CardTag.kind(blocked = true, matchedSettingLabel = "Duration Color", pinned = true)
		)
		assertEquals(CardTag.Kind.BLOCKED, CardTag.kind(blocked = true, matchedSettingLabel = null, pinned = true))
	}

	@Test
	fun pinShowsWhenNothingMoreSpecificMatched() {
		assertEquals(CardTag.Kind.PIN, CardTag.kind(blocked = false, matchedSettingLabel = null, pinned = true))
	}

	@Test
	fun settingShowsWhenNotPinned() {
		assertEquals(
			CardTag.Kind.SETTING,
			CardTag.kind(blocked = false, matchedSettingLabel = "Recast Delay", pinned = false)
		)
	}

	@Test
	fun noTagWithoutBlockPinOrMatch() {
		assertEquals(CardTag.Kind.NONE, CardTag.kind(blocked = false, matchedSettingLabel = null, pinned = false))
	}
}
