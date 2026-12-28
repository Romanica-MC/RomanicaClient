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
 * Contrast audit for the Imperium text ramp (issues #113/#172, part of #23 readability).
 *
 * Every text token is alpha-composited over each surface it is actually drawn on
 * (the text colour's own alpha is NOT ignored) and checked against the WCAG
 * thresholds: body text (TEXT, TEXT_SECONDARY, TEXT_ACCENT, BLOCKED_TAG) >= 4.5:1,
 * secondary text (TEXT_TERTIARY, TEXT_DISABLED) >= 3:1.
 *
 * The surfaces include the flat tokens AND the composite surfaces the shell really
 * draws on: card bodies over the screen surface, setting rows over a card, the
 * sidebar layer over the surface, and card hover over the card. This pins the
 * "no grey text on tinted navy" rule: a token change that drops contrast on any
 * composite fails the test.
 */
class ContrastTest {

	@TestFactory
	fun textTokensMeetContrastOnAllDrawnSurfaces(): List<DynamicTest> {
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
		val surfaces = listOf(
			"PANEL_BASE" to ImperiumTheme.PANEL_BASE,
			"PANEL_RAISED" to ImperiumTheme.PANEL_RAISED,
			"FIELD" to ImperiumTheme.FIELD,
			"SURFACE" to ImperiumTheme.SURFACE,
			"CHIP" to ImperiumTheme.CHIP,
		) + drawnSurfaces()

		val tests = mutableListOf<DynamicTest>()
		for ((name, color) in body) {
			for ((surfaceName, surface) in surfaces) {
				tests += DynamicTest.dynamicTest("$name on $surfaceName >= 4.5") {
					val ratio = contrastRatio(color, surface)
					assertTrue(
						ratio >= 4.5,
						"$name contrast ${"%.2f".format(ratio)} < 4.5 on $surfaceName"
					)
				}
			}
		}
		for ((name, color) in secondary) {
			for ((surfaceName, surface) in surfaces) {
				tests += DynamicTest.dynamicTest("$name on $surfaceName >= 3.0") {
					val ratio = contrastRatio(color, surface)
					assertTrue(
						ratio >= 3.0,
						"$name contrast ${"%.2f".format(ratio)} < 3.0 on $surfaceName"
					)
				}
			}
		}
		return tests
	}

	/**
	 * The composite surfaces the shell actually draws on: card bodies over the screen
	 * surface, setting rows over a card, the sidebar layer over the surface, and card
	 * hover over the card. Derived with [composite], the shared alpha-blending helper.
	 */
	private fun drawnSurfaces(): List<Pair<String, Int>> {
		val card = composite(ImperiumTheme.CARD_BG, ImperiumTheme.SURFACE)
		return listOf(
			"CARD" to card,
			"ROW" to composite(ImperiumTheme.ROW_BG, card),
			"SIDEBAR" to composite(ImperiumTheme.LAYER, ImperiumTheme.SURFACE),
			"CARD_HOVER" to composite(ImperiumTheme.CARD_HOVER_BG, card),
		)
	}

	/** Alpha-blends [top] over [base], keeping the base opaque. */
	private fun composite(top: Int, base: Int): Int {
		val alpha = ((top ushr 24) and 0xFF) / 255.0
		val r = Math.round(((top ushr 16) and 0xFF) * alpha + ((base ushr 16) and 0xFF) * (1 - alpha))
		val g = Math.round(((top ushr 8) and 0xFF) * alpha + ((base ushr 8) and 0xFF) * (1 - alpha))
		val b = Math.round((top and 0xFF) * alpha + (base and 0xFF) * (1 - alpha))
		return 0xFF000000.toInt() or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
	}

	companion object {
		/** Relative luminance of an sRGB channel triple (WCAG 2.1). */
		private fun relativeLuminance(r: Int, g: Int, b: Int): Double {
			fun channel(c: Int): Double {
				val v = c / 255.0
				return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
			}
			return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
		}

		/**
		 * WCAG contrast ratio of [fgArgb] (alpha-blended, alpha NOT ignored) over
		 * [bgArgb] (treated as the opaque surface colour).
		 */
		private fun contrastRatio(fgArgb: Int, bgArgb: Int): Double {
			val alpha = ((fgArgb ushr 24) and 0xFF) / 255.0
			val r = Math.round(((fgArgb ushr 16) and 0xFF) * alpha + ((bgArgb ushr 16) and 0xFF) * (1 - alpha)).toInt()
			val g = Math.round(((fgArgb ushr 8) and 0xFF) * alpha + ((bgArgb ushr 8) and 0xFF) * (1 - alpha)).toInt()
			val b = Math.round((fgArgb and 0xFF) * alpha + (bgArgb and 0xFF) * (1 - alpha)).toInt()
			val fgLum = relativeLuminance(r, g, b)
			val bgLum = relativeLuminance((bgArgb ushr 16) and 0xFF, (bgArgb ushr 8) and 0xFF, bgArgb and 0xFF)
			return (Math.max(fgLum, bgLum) + 0.05) / (Math.min(fgLum, bgLum) + 0.05)
		}
	}
}
