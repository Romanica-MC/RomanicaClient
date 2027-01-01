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

package io.github.axolotlclient.imperium.theme

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory

/**
 * Contrast audit for the Imperium text ramp (issue #113 / #172, part of #23 readability).
 *
 * Every text token is alpha-composited over each surface it is actually drawn on
 * (the text colour's own alpha is NOT ignored) and checked against the WCAG
 * thresholds: body text (TEXT, TEXT_SECONDARY, TEXT_ACCENT, BLOCKED_TAG) >= 4.5:1,
 * secondary text (TEXT_TERTIARY, TEXT_DISABLED) >= 3:1.
 *
 * Flat token surfaces AND the composite surfaces the shell actually paints (card
 * over the dimmed surface, row over card, the sidebar layer, the hovered card) are
 * both audited, so a token that only passes on a flat panel cannot slip through.
 */
class ContrastTest {

	@TestFactory
	fun textTokensMeetContrastOnAllSurfaces(): List<DynamicTest> {
		val body = listOf(
			"TEXT" to ImperiumTheme.TEXT,
			"TEXT_SECONDARY" to ImperiumTheme.TEXT_SECONDARY,
			"TEXT_ACCENT" to ImperiumTheme.TEXT_ACCENT,
			"BLOCKED_TAG" to ImperiumTheme.BLOCKED_TAG,
		)
		val secondary = listOf(
			"TEXT_TERTIARY" to ImperiumTheme.TEXT_TERTIARY,
			"TEXT_DISABLED" to ImperiumTheme.TEXT_DISABLED,
		)
		// Flat surfaces the tokens are drawn on directly.
		val flatSurfaces = listOf(
			"PANEL_BASE" to ImperiumTheme.PANEL_BASE,
			"PANEL_RAISED" to ImperiumTheme.PANEL_RAISED,
			"FIELD" to ImperiumTheme.FIELD,
			"SURFACE" to ImperiumTheme.SURFACE,
			"CARD_HOVER_BG" to ImperiumTheme.CARD_HOVER_BG,
		)
		// Composite surfaces actually painted: card over surface, row over card,
		// sidebar layer over surface, hovered card over surface, plus the v4 re-skin's
		// surfaces (translucent sidebar, active chip/nav accent tint, primary button fill).
		val cardOverSurface = Contrast.composite(ImperiumTheme.CARD_BG, ImperiumTheme.SURFACE)
		val rowOverCard = Contrast.composite(ImperiumTheme.ROW_BG, ImperiumTheme.CARD_BG)
		val rowOverSurface = Contrast.composite(ImperiumTheme.ROW_BG, ImperiumTheme.SURFACE)
		val rowHoverOverSurface = Contrast.composite(ImperiumTheme.ROW_HOVER_BG, ImperiumTheme.SURFACE)
		val sidebarOverSurface = Contrast.composite(ImperiumTheme.LAYER, ImperiumTheme.SURFACE)
		val fieldOverSurface = Contrast.composite(ImperiumTheme.FIELD, ImperiumTheme.SURFACE)
		val layerOverField = Contrast.composite(ImperiumTheme.LAYER, fieldOverSurface)
		val cardOnOverSurface = Contrast.composite(ImperiumTheme.CARD_ON_BG, ImperiumTheme.SURFACE)
		val cardOnOverField = Contrast.composite(ImperiumTheme.CARD_ON_BG, fieldOverSurface)
		val primaryOverSurface = Contrast.composite(ImperiumTheme.PRIMARY, ImperiumTheme.SURFACE)
		val chipOverSurface = Contrast.composite(ImperiumTheme.CHIP, ImperiumTheme.SURFACE)
		val cardHoverOverSurface = Contrast.composite(ImperiumTheme.CARD_HOVER_BG, ImperiumTheme.SURFACE)
		val composites = listOf(
			"CARD_OVER_SURFACE" to cardOverSurface,
			"ROW_OVER_CARD" to rowOverCard,
			"ROW_OVER_SURFACE" to rowOverSurface,
			"ROW_HOVER_OVER_SURFACE" to rowHoverOverSurface,
			"SIDEBAR_OVER_SURFACE" to sidebarOverSurface,
			"FIELD_OVER_SURFACE" to fieldOverSurface,
			"LAYER_OVER_FIELD" to layerOverField,
			"CARD_ON_OVER_SURFACE" to cardOnOverSurface,
			"CARD_ON_OVER_FIELD" to cardOnOverField,
			"PRIMARY_OVER_SURFACE" to primaryOverSurface,
			"CHIP_OVER_SURFACE" to chipOverSurface,
			"CARD_HOVER_OVER_SURFACE" to cardHoverOverSurface,
		)

		val tests = mutableListOf<DynamicTest>()
		for ((name, color) in body) {
			for ((surfaceName, surface) in flatSurfaces + composites) {
				tests += DynamicTest.dynamicTest("$name on $surfaceName >= 4.5") {
					val ratio = Contrast.contrastRatio(color, surface)
					assertTrue(
						ratio >= 4.5,
						"$name contrast ${"%.2f".format(ratio)} < 4.5 on $surfaceName"
					)
				}
			}
		}
		for ((name, color) in secondary) {
			for ((surfaceName, surface) in flatSurfaces + composites) {
				tests += DynamicTest.dynamicTest("$name on $surfaceName >= 3.0") {
					val ratio = Contrast.contrastRatio(color, surface)
					assertTrue(
						ratio >= 3.0,
						"$name contrast ${"%.2f".format(ratio)} < 3.0 on $surfaceName"
					)
				}
			}
		}
		return tests
	}
}
