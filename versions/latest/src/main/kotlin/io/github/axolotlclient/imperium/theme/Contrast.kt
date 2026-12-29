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

/**
 * Shared alpha-compositing + WCAG contrast helpers for the Imperium token ramp
 * (issue #172 / #23 readability). The single source for "does this text token
 * stay legible on this surface" so unit tests and gametests cannot drift apart.
 *
 * Pure arithmetic over ARGB ints; no Minecraft types beyond the colour values.
 */
object Contrast {
	/** Alpha-blends [fgArgb] over [bgArgb], returning an opaque (alpha 255) ARGB int. */
	@JvmStatic
	fun composite(fgArgb: Int, bgArgb: Int): Int {
		val alpha = ((fgArgb ushr 24) and 0xFF) / 255.0
		val r = Math.round(((fgArgb ushr 16) and 0xFF) * alpha + ((bgArgb ushr 16) and 0xFF) * (1 - alpha)).toInt()
		val g = Math.round(((fgArgb ushr 8) and 0xFF) * alpha + ((bgArgb ushr 8) and 0xFF) * (1 - alpha)).toInt()
		val b = Math.round((fgArgb and 0xFF) * alpha + (bgArgb and 0xFF) * (1 - alpha)).toInt()
		return 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
	}

	/** Relative luminance of an sRGB channel triple (WCAG 2.1). */
	@JvmStatic
	fun relativeLuminance(r: Int, g: Int, b: Int): Double {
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
	@JvmStatic
	fun contrastRatio(fgArgb: Int, bgArgb: Int): Double {
		val alpha = ((fgArgb ushr 24) and 0xFF) / 255.0
		val r = Math.round(((fgArgb ushr 16) and 0xFF) * alpha + ((bgArgb ushr 16) and 0xFF) * (1 - alpha)).toInt()
		val g = Math.round(((fgArgb ushr 8) and 0xFF) * alpha + ((bgArgb ushr 8) and 0xFF) * (1 - alpha)).toInt()
		val b = Math.round((fgArgb and 0xFF) * alpha + (bgArgb and 0xFF) * (1 - alpha)).toInt()
		val fgLum = relativeLuminance(r, g, b)
		val bgLum = relativeLuminance((bgArgb ushr 16) and 0xFF, (bgArgb ushr 8) and 0xFF, bgArgb and 0xFF)
		return (Math.max(fgLum, bgLum) + 0.05) / (Math.min(fgLum, bgLum) + 0.05)
	}
}
