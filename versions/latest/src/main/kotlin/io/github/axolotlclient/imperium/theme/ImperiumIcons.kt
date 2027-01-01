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

package io.github.axolotlclient.imperium.theme

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

import io.github.axolotlclient.bridge.render.AxoRenderContext
import net.minecraft.client.gui.GuiGraphicsExtractor

/**
 * Rounded-stroke vector icons for the Imperium shell (UI v4). Each icon is drawn on a 24 px
 * design grid with a 1.8 px stroke, round caps and round joins, using the renderer's segment
 * primitive (a rounded capsule) for lines and a poly-segment approximation for arcs. The design
 * constants follow the Material Symbols Rounded spec; [DISPLAY_SIZE] is the default GUI-pixel
 * size (the mockup's 24 CSS px halved, matching the rest of the shell's "CSS halved" rule).
 */
object ImperiumIcons {
	/** Canonical icon design grid (px). */
	const val SIZE = 24

	/** Canonical stroke width on the design grid (px). */
	const val STROKE = 1.8f

	/** Default on-screen icon size in GUI pixels (mockup 24 px halved). */
	const val DISPLAY_SIZE = 12

	/** Stroke width at [DISPLAY_SIZE], for callers that need it. */
	const val DISPLAY_STROKE = STROKE * DISPLAY_SIZE / SIZE

	enum class Icon {
		ALL,
		HUD,
		RENDER,
		CHAT,
		WORLD,
		UTILITY,
		AUTOMATION,
		SERVER,
		PERSON,
		POWER,
		PIN,
		BLOCK,
		SEARCH,
		BOLT,
		RESET,
		BACK,
		STORE,
		MENU,
		CHEVRON,
		SHIELD,
		COSMETICS,
	}

	/** On-screen size for an icon drawn at [size] (GUI pixels). */
	@JvmStatic
	fun iconSize(size: Int = DISPLAY_SIZE): Int = size

	/**
	 * Draw [icon] at the top-left ([x], [y]) in [color]. [size] is the icon's bounding box in
	 * GUI pixels (default [DISPLAY_SIZE]); the 24 px / 1.8 stroke design is scaled to it.
	 */
	@JvmStatic
	fun draw(
		graphics: GuiGraphicsExtractor,
		icon: Icon,
		x: Int,
		y: Int,
		color: Int,
		size: Int = DISPLAY_SIZE,
	) {
		val ctx = graphics as AxoRenderContext
		val s = size.toFloat() / SIZE.toFloat()
		val r = (STROKE * s) / 2f

		fun sx(v: Float): Int = x + (v * s).roundToInt()
		fun sy(v: Float): Int = y + (v * s).roundToInt()
		fun line(x0: Float, y0: Float, x1: Float, y1: Float) {
			ctx.`br$fillSegment`(sx(x0), sy(y0), sx(x1), sy(y1), color, r)
		}

		fun arc(cx: Float, cy: Float, radius: Float, startDeg: Float, sweepDeg: Float, segments: Int = arcSegments(radius, sweepDeg, s)) {
			if (segments <= 0) return
			val step = sweepDeg / segments
			var a = startDeg
			var px = cx + radius * cosDeg(a)
			var py = cy + radius * sinDeg(a)
			for (i in 1..segments) {
				a = startDeg + step * i
				val nx = cx + radius * cosDeg(a)
				val ny = cy + radius * sinDeg(a)
				line(px, py, nx, ny)
				px = nx
				py = ny
			}
		}

		fun circle(cx: Float, cy: Float, radius: Float) {
			arc(cx, cy, radius, 0f, 360f, arcSegments(radius, 360f, s).coerceAtLeast(20))
		}

		fun roundedRect(x0: Float, y0: Float, x1: Float, y1: Float, cr: Float) {
			val rr = cr.coerceAtMost(((x1 - x0) / 2f).coerceAtMost((y1 - y0) / 2f))
			line(x0 + rr, y0, x1 - rr, y0)
			line(x1, y0 + rr, x1, y1 - rr)
			line(x1 - rr, y1, x0 + rr, y1)
			line(x0, y1 - rr, x0, y0 + rr)
			arc(x1 - rr, y0 + rr, rr, -90f, 90f, 4)
			arc(x1 - rr, y1 - rr, rr, 0f, 90f, 4)
			arc(x0 + rr, y1 - rr, rr, 90f, 90f, 4)
			arc(x0 + rr, y0 + rr, rr, 180f, 90f, 4)
		}

		when (icon) {
			Icon.ALL -> {
				// 2x2 rounded squares (Material "extension" / grid)
				roundedRect(3f, 3f, 10.5f, 10.5f, 1.8f)
				roundedRect(13.5f, 3f, 21f, 10.5f, 1.8f)
				roundedRect(3f, 13.5f, 10.5f, 21f, 1.8f)
				roundedRect(13.5f, 13.5f, 21f, 21f, 1.8f)
			}

			Icon.HUD -> {
				// monitor (dashboard)
				roundedRect(3f, 4f, 21f, 16.5f, 2.2f)
				line(9.5f, 20f, 14.5f, 20f)
				line(12f, 16.5f, 12f, 20f)
			}

			Icon.RENDER -> {
				// eye
				arc(12f, 12f, 7.8f, 200f, 140f, 10)
				arc(12f, 12f, 7.8f, 20f, 140f, 10)
				circle(12f, 12f, 2.6f)
			}

			Icon.CHAT -> {
				// chat bubble with tail
				roundedRect(3f, 4f, 21f, 16.5f, 2.6f)
				line(7.5f, 16.5f, 6f, 20.5f)
				line(6f, 20.5f, 11f, 16.5f)
			}

			Icon.WORLD -> {
				// globe
				circle(12f, 12f, 8.5f)
				line(3.5f, 12f, 20.5f, 12f)
				line(12f, 3.5f, 12f, 20.5f)
				arc(12f, 12f, 8.5f, -90f, 180f, 10)
			}

			Icon.UTILITY -> {
				// sliders / tune
				line(4f, 7f, 20f, 7f)
				line(4f, 12f, 20f, 12f)
				line(4f, 17f, 20f, 17f)
				circle(8f, 7f, 1.8f)
				circle(15.5f, 12f, 1.8f)
				circle(10f, 17f, 1.8f)
			}

			Icon.AUTOMATION -> {
				// gear
				val cx = 12f
				val cy = 12f
				circle(cx, cy, 3.8f)
				circle(cx, cy, 7.2f)
				for (i in 0 until 6) {
					val a = i * 60f - 90f
					val ix = cx + 4.8f * cosDeg(a)
					val iy = cy + 4.8f * sinDeg(a)
					val ox = cx + 9.0f * cosDeg(a)
					val oy = cy + 9.0f * sinDeg(a)
					line(ix, iy, ox, oy)
				}
			}

			Icon.SERVER -> {
				// stacked server bars
				roundedRect(4f, 3.5f, 20f, 9.8f, 1.8f)
				roundedRect(4f, 12.8f, 20f, 19.1f, 1.8f)
				line(7f, 6.6f, 9.5f, 6.6f)
				line(7f, 15.9f, 9.5f, 15.9f)
			}

			Icon.PERSON -> {
				// person
				circle(12f, 7.5f, 3.2f)
				arc(12f, 22f, 7.0f, 200f, 140f, 10)
			}

			Icon.POWER -> {
				// power: broken circle + vertical line
				arc(12f, 12.5f, 7.0f, -60f, 300f, 16)
				line(12f, 3.5f, 12f, 11.5f)
			}

			Icon.PIN -> {
				// keep/pin
				roundedRect(7f, 4f, 17f, 8.5f, 1.4f)
				line(10f, 8.5f, 10f, 14.5f)
				line(14f, 8.5f, 14f, 14.5f)
				line(9f, 14.5f, 15f, 14.5f)
				line(12f, 14.5f, 12f, 20f)
			}

			Icon.BLOCK -> {
				// block: circle + slash
				circle(12f, 12f, 8.0f)
				line(6.8f, 17.2f, 17.2f, 6.8f)
			}

			Icon.SEARCH -> {
				// magnifier
				circle(10.5f, 10.5f, 5.8f)
				line(14.8f, 14.8f, 20.2f, 20.2f)
			}

			Icon.BOLT -> {
				// lightning bolt
				line(13.5f, 3f, 7.5f, 12.5f)
				line(7.5f, 12.5f, 11.5f, 12.5f)
				line(11.5f, 12.5f, 9.5f, 21f)
				line(9.5f, 21f, 16.5f, 10.5f)
				line(16.5f, 10.5f, 12.5f, 10.5f)
				line(12.5f, 10.5f, 13.5f, 3f)
			}

			Icon.RESET -> {
				// refresh arrow (circular)
				arc(12f, 12f, 7.0f, -50f, 280f, 14)
				line(16.8f, 6.0f, 16.8f, 2.8f)
				line(16.8f, 6.0f, 13.6f, 6.0f)
			}

			Icon.BACK -> {
				// arrow left
				line(19f, 12f, 6f, 12f)
				line(6f, 12f, 11f, 7f)
				line(6f, 12f, 11f, 17f)
			}

			Icon.STORE -> {
				// shopping bag
				roundedRect(5f, 8f, 19f, 20f, 2.0f)
				arc(12f, 8f, 3.5f, 180f, 180f, 8)
			}

			Icon.MENU -> {
				// hamburger
				line(4f, 7f, 20f, 7f)
				line(4f, 12f, 20f, 12f)
				line(4f, 17f, 20f, 17f)
			}

			Icon.CHEVRON -> {
				// chevron down
				line(6f, 9.5f, 12f, 15.5f)
				line(12f, 15.5f, 18f, 9.5f)
			}

			Icon.COSMETICS -> {
				// hanger: hook arc, neck and shoulder triangle
				arc(12f, 5.5f, 2.5f, 200f, 160f, 8)
				line(12f, 8f, 12f, 10f)
				line(12f, 10f, 3.5f, 16f)
				line(3.5f, 16f, 20.5f, 16f)
				line(20.5f, 16f, 12f, 10f)
				line(3.5f, 16f, 3.5f, 17.5f)
				line(20.5f, 16f, 20.5f, 17.5f)
				line(3.5f, 17.5f, 20.5f, 17.5f)
			}

			Icon.SHIELD -> {
				// shield outline
				line(5f, 5f, 12f, 3f)
				line(12f, 3f, 19f, 5f)
				line(19f, 5f, 19f, 11.5f)
				arc(12f, 11.5f, 7.0f, 0f, 180f, 10)
				line(5f, 11.5f, 5f, 5f)
			}
		}
	}

	private fun arcSegments(radius: Float, sweepDeg: Float, scale: Float): Int {
		// ~3px arc length per segment at screen scale, minimum 4
		val arcLen = (2f * PI.toFloat() * radius * (abs(sweepDeg) / 360f) * scale)
		return (arcLen / 3f).roundToInt().coerceIn(4, 48)
	}

	private fun cosDeg(deg: Float): Float = cos(deg * PI.toFloat() / 180f)
	private fun sinDeg(deg: Float): Float = sin(deg * PI.toFloat() / 180f)
}
