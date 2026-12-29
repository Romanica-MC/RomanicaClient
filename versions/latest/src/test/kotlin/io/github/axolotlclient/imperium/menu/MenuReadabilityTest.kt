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
 */

package io.github.axolotlclient.imperium.menu

import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Issue #172: readability guarantees for the v3 menu.
 */
class MenuReadabilityTest {

	@Test
	fun v3SettingsRowsAreAtLeast20GuiPxAtScale2() {
		assertTrue(V3SettingsLayout.ROW_H >= 20, "v3 settings rows must be >= 20 GUI px, got ${V3SettingsLayout.ROW_H}")
	}

	@Test
	fun sectionHeadingsResolveThroughBarlowSemibold() {
		assertEquals(ImperiumFonts.BARLOW_SEMIBOLD, V3SettingsLayout.SECTION_HEADING_FONT)
	}

	@Test
	fun cardStatesUseDistinctBodyAndBorderTokens() {
		val bodies = listOf(ImperiumTheme.CARD_BG, ImperiumTheme.CARD_ON_BG, ImperiumTheme.CARD_BLOCKED_BG,
			ImperiumTheme.CARD_HOVER_BG)
		val borders = listOf(ImperiumTheme.CARD_BORDER, ImperiumTheme.CARD_ON_BORDER, ImperiumTheme.CARD_BLOCKED_BORDER)
		for (i in bodies.indices) {
			for (j in i + 1 until bodies.size) {
				assertNotEquals(bodies[i], bodies[j], "card body tokens must be distinct")
			}
		}
		for (i in borders.indices) {
			for (j in i + 1 until borders.size) {
				assertNotEquals(borders[i], borders[j], "card border tokens must be distinct")
			}
		}
	}

	@Test
	fun buttonStatesAreDistinctOnImperiumPalette() {
		val palette = ButtonVisualState.Palette(
			fill = ImperiumTheme.LAYER,
			fillHover = ImperiumTheme.PRIMARY_HOVER,
			fillPressed = ImperiumTheme.PANEL_RAISED,
			border = ImperiumTheme.COMPONENT,
			borderHover = ImperiumTheme.ACCENT_SOFT,
			borderFocus = ImperiumTheme.ACCENT_HOT,
			text = ImperiumTheme.TEXT,
			textSecondary = ImperiumTheme.TEXT_SECONDARY,
			textDisabled = ImperiumTheme.TEXT_DISABLED,
		)
		val states = listOf(
			ButtonVisualState.of(palette, focused = true),
			ButtonVisualState.of(palette, hovered = true),
			ButtonVisualState.of(palette, pressed = true),
			ButtonVisualState.of(palette, disabled = true),
		)
		for (i in states.indices) {
			for (j in i + 1 until states.size) {
				assertNotEquals(states[i], states[j], "button states must be distinct on the Imperium palette")
			}
		}
	}
}
