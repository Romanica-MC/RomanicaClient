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

import kotlin.math.min

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Issue #114: the title screen's backdrop is generated in code (no panorama asset may be
 * copied, and the repo only ships the emblem), so its geometry and blending are pinned here:
 * the sky bands tile the whole frame, the glow and vignette stay inside it, and the button
 * scrim is centred on the column without ever reaching the footer.
 */
class TitleBackdropTest {

	// GUI frame sizes from 854x480 at scale 3 up to 1440p at scale 1.
	private val frameSizes = listOf(
		120 to 100, 284 to 160, 427 to 240, 854 to 480, 1280 to 720, 1920 to 1080, 2560 to 1440
	)

	private fun red(c: Int) = (c ushr 16) and 0xFF
	private fun blue(c: Int) = c and 0xFF
	private fun alpha(c: Int) = c ushr 24

	@Test
	fun bandsCoverTheWholeScreenWithoutGaps() {
		for (h in listOf(1, 2, 5, 17, 160, 240, 480, 1080, 1440)) {
			var y = 0
			for (band in TitleBackdrop.bands(h)) {
				assertEquals(y, band.y, "height $h: bands must be contiguous")
				assertTrue(band.height > 0, "height $h: empty band at $y")
				y += band.height
			}
			assertEquals(h, y, "height $h: bands must reach the bottom edge")
		}
	}

	@Test
	fun bandEdgesShareTheirColour() {
		val bands = TitleBackdrop.bands(1080)
		assertTrue(bands.size > 1)
		for (i in 0 until bands.size - 1) {
			assertEquals(
				bands[i].bottom, bands[i + 1].top,
				"seam at y=${bands[i].y + bands[i].height} would show a colour step"
			)
		}
	}

	@Test
	fun gradientHitsThePaletteEnds() {
		assertEquals(TitleBackdrop.colorAt(0f), TitleBackdrop.colorAt(-1f))
		assertEquals(TitleBackdrop.colorAt(1f), TitleBackdrop.colorAt(2f))
		assertEquals(0xFF, alpha(TitleBackdrop.colorAt(0.5f)), "the sky must be fully opaque")
	}

	@Test
	fun skyStaysNavyAndTheGlowIsGold() {
		for (t in listOf(0f, 0.2f, 0.5f, 0.8f, 1f)) {
			val c = TitleBackdrop.colorAt(t)
			assertTrue(blue(c) > red(c), "sky stop $t must stay navy (blue over red), got ${Integer.toHexString(c)}")
		}
		assertTrue(red(TitleBackdrop.GOLD) > blue(TitleBackdrop.GOLD), "the brand accent is gold")
		val glow = TitleBackdrop.gold(0x20)
		assertEquals(0x20, alpha(glow))
		assertEquals(TitleBackdrop.GOLD and 0xFFFFFF, glow and 0xFFFFFF)
	}

	@Test
	fun blendKeepsTheEndpointsExactly() {
		val a = 0x10203040
		val b = 0xE0D0C0B0.toInt()
		assertEquals(a, TitleBackdrop.blend(a, b, 0f))
		assertEquals(b, TitleBackdrop.blend(a, b, 1f))
		// halfway is per-channel, alpha included
		assertEquals(0x78, alpha(TitleBackdrop.blend(a, b, 0.5f)))
	}

	@Test
	fun glowsStayInsideTheScreen() {
		for ((w, h) in frameSizes) {
			for (pill in TitleBackdrop.glows(w, h)) {
				assertTrue(pill.x >= 0 && pill.y >= 0, "${w}x$h: negative glow origin")
				assertTrue(pill.w > 0 && pill.h > 0, "${w}x$h: empty glow")
				assertTrue(pill.x + pill.w <= w, "${w}x$h: glow overflows horizontally")
				assertTrue(pill.y + pill.h <= h, "${w}x$h: glow overflows vertically")
			}
		}
	}

	@Test
	fun horizonGlowFadesInAndOut() {
		val glows = TitleBackdrop.glows(1920, 1080)
		assertEquals(4, glows.size)
		assertEquals(1920, glows[0].w, "the horizon glow spans the full width")
		// the fade-in ends exactly where the fade-out starts, so there is no seam
		assertEquals(glows[0].bottomLeft, glows[1].topLeft)
		assertEquals(glows[0].bottomRight, glows[1].topRight)
		assertEquals(glows[2].bottomLeft, glows[3].topLeft)
		// fully transparent at the outer edges, warm in the middle
		assertEquals(0, alpha(glows[0].topLeft))
		assertEquals(0, alpha(glows[1].bottomLeft))
		assertTrue(alpha(glows[0].bottomLeft) > 0)
		assertTrue(alpha(glows[2].bottomLeft) > alpha(glows[0].bottomLeft))
	}

	@Test
	fun vignetteOnlyTouchesTheEdges() {
		for ((w, h) in frameSizes) {
			val depth = TitleBackdrop.vignetteDepth(w, h)
			assertTrue(depth > 0 && depth <= min(w, h) / 2, "${w}x$h: depth $depth")
			val quads = TitleBackdrop.vignette(w, h)
			assertEquals(4, quads.size)
			for (q in quads) {
				assertTrue(q.x >= 0 && q.y >= 0, "${w}x$h: negative vignette origin")
				assertTrue(q.x + q.w <= w && q.y + q.h <= h, "${w}x$h: vignette leaves the screen")
			}
			val cx = w / 2
			val cy = h / 2
			assertFalse(
				quads.any { cx >= it.x && cx < it.x + it.w && cy >= it.y && cy < it.y + it.h },
				"${w}x$h: the vignette must not dim the centre"
			)
		}
	}

	@Test
	fun columnPanelIsCentredAndCoversTheColumn() {
		for ((w, h) in frameSizes) {
			val columnW = min(200, w)
			val columnX = (w - columnW) / 2
			val top = h / 3
			val bottom = h * 2 / 3
			val footer = h - 14
			val panel = TitleBackdrop.columnPanel(w, h, top, bottom, columnW, footer)
			assertEquals((w - panel.w) / 2, panel.x, "${w}x$h: scrim must be centred")
			assertTrue(panel.x <= columnX && panel.x + panel.w >= columnX + columnW, "${w}x$h: scrim misses the column")
			assertTrue(panel.y <= top, "${w}x$h: scrim starts below the column")
			assertTrue(panel.y + panel.h >= min(bottom, footer), "${w}x$h: scrim ends above the column")
			assertTrue(panel.x >= 0 && panel.x + panel.w <= w, "${w}x$h: scrim overflows horizontally")
			assertTrue(panel.y >= 0 && panel.y + panel.h <= footer, "${w}x$h: scrim reaches the footer")
		}
	}

	@Test
	fun columnPanelCollapsesInsteadOfOverflowingOnTinyFrames() {
		val panel = TitleBackdrop.columnPanel(80, 40, 30, 38, 200, 26)
		assertTrue(panel.w <= 80)
		assertTrue(panel.y + panel.h <= 26)
		assertTrue(panel.h >= 0)
	}

	@Test
	fun frameIsStableForTheSameSize() {
		assertEquals(TitleBackdrop.frame(854, 480), TitleBackdrop.frame(854, 480))
	}

	// ── key art cover crop (issue #174) ───────────────────────────────────────────────────

	private val artW = 1600
	private val artH = 901

	/** The cover source is the band above the art's baked-in wordmark. */
	private val bandH = (artH * TitleBackdrop.ART_USABLE_BOTTOM).toInt()

	@Test
	fun coverCropNeverStretchesOrOverflows() {
		for ((w, h) in frameSizes) {
			val crop = TitleBackdrop.coverCrop(w, h, artW, artH)
			assertTrue(crop != null, "${w}x$h: crop must exist")
			crop!!
			// the crop must cover the window: its aspect ratio equals the window's
			val cropRatio = crop.w.toFloat() / crop.h
			val windowRatio = w.toFloat() / h
			assertEquals(windowRatio, cropRatio, 0.03f, "${w}x$h: crop aspect must match the window (no stretch)")
			assertTrue(crop.x >= 0 && crop.y >= 0, "${w}x$h: negative crop origin")
			assertTrue(crop.w in 1..artW && crop.h in 1..bandH, "${w}x$h: crop leaves the usable band")
		}
	}

	@Test
	fun coverCropSamplesOnlyTheBandAboveTheBakedWordmark() {
		// every window is narrower than the usable band (3:1), so the band's full height is
		// used and the width crops, centred on the fortress and eagle
		for ((w, h) in frameSizes) {
			val crop = TitleBackdrop.coverCrop(w, h, artW, artH)!!
			assertEquals(bandH, crop.h, "${w}x$h: the band's full height must be used")
			assertEquals(0, crop.y, "the band starts at the art's top")
			assertEquals((artW - crop.w) / 2.0, crop.x.toDouble(), 1.0, "${w}x$h: horizontal overflow is centred")
		}
	}

	@Test
	fun coverCropRejectsDegenerateInputs() {
		assertTrue(TitleBackdrop.coverCrop(0, 100, artW, artH) == null)
		assertTrue(TitleBackdrop.coverCrop(100, 0, artW, artH) == null)
		assertTrue(TitleBackdrop.coverCrop(100, 100, 0, artH) == null)
		assertTrue(TitleBackdrop.coverCrop(100, 100, artW, 0) == null)
	}
}
