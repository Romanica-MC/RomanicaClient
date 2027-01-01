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

import kotlin.math.max
import kotlin.math.min

/**
 * Pure geometry and colour math for the title screen backdrop (issue #114): a full-bleed
 * navy-gold sky, a warm horizon glow, an edge vignette and the navy scrim behind the button
 * column. The title screen only turns these numbers into draw calls; no Minecraft types are
 * used here, so the layout and blending are unit-testable without launching the game
 * ([TitleBackdropTest]).
 *
 * The Romanica key art (issue #174, [TitleArt]) draws over this generated sky when it loads;
 * the generated sky remains as the fallback. The cover-crop math ([coverCrop]) keeps the art
 * filling the window without stretching or letterboxing. No asset from another client is
 * used. The generated frame is computed once per window size and cached ([Frame]).
 */
object TitleBackdrop {

	/** One stop of the vertical sky gradient: [at] is 0 at the top edge, 1 at the bottom. */
	data class Stop(val at: Float, val argb: Int)

	/** A horizontal band painted with a vertical gradient. */
	data class Band(val y: Int, val height: Int, val top: Int, val bottom: Int)

	/** A rectangle painted with a four-corner gradient (TL, BL, BR, TR), like a fill operation. */
	data class Quad(
		val x: Int, val y: Int, val w: Int, val h: Int,
		val topLeft: Int, val bottomLeft: Int, val bottomRight: Int, val topRight: Int
	)

	/** A plain rectangle, used for the button-column scrim. */
	data class Rect(val x: Int, val y: Int, val w: Int, val h: Int)

	/** Everything painted before the title widgets; depends only on the window size. */
	data class Frame(val bands: List<Band>, val glows: List<Quad>, val vignette: List<Quad>)

	// ── palette ──────────────────────────────────────────────────────────────────────────────

	/** The brand gold (same value as the theme accent). */
	const val GOLD = 0xFFCCAF83.toInt()

	// Sky stops: near-black navy at the edges, a lifted navy around the emblem, a warm
	// slate at the horizon, then back down toward the footer.
	private val STOPS = listOf(
		Stop(0.00f, 0xFF05090F.toInt()),
		Stop(0.30f, 0xFF0A1730.toInt()),
		Stop(0.52f, 0xFF12284A.toInt()),
		Stop(0.66f, 0xFF1B2A43.toInt()),
		Stop(0.84f, 0xFF0A1628.toInt()),
		Stop(1.00f, 0xFF04070E.toInt())
	)

	/** Horizontal padding around the button column for its scrim. */
	const val COLUMN_PAD_X = 12

	/** Vertical padding above/below the button column for its scrim. */
	const val COLUMN_PAD_Y = 10

	// button-column scrim: the theme field navy #0B1526, 50 % at the top and 72 % at the bottom
	const val PANEL_TOP = 0x800B1526.toInt()
	const val PANEL_BOTTOM = 0xB80B1526.toInt()
	const val PANEL_RADIUS = 11f

	// ── colour math ─────────────────────────────────────────────────────────────────────────

	/** [GOLD] with the given alpha, for the glow layers. */
	fun gold(alpha: Int): Int = ((alpha and 0xFF) shl 24) or (GOLD and 0xFFFFFF)

	/** Per-channel ARGB blend; [t] is clamped to 0..1 by the endpoint checks. */
	fun blend(from: Int, to: Int, t: Float): Int {
		if (t <= 0f) return from
		if (t >= 1f) return to
		fun channel(shift: Int): Int {
			val a = (from ushr shift) and 0xFF
			val b = (to ushr shift) and 0xFF
			return ((a + (b - a) * t).toInt()) and 0xFF
		}
		return (channel(24) shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
	}

	/** The sky colour at [t] (0 = top, 1 = bottom), clamped to the palette's ends. */
	fun colorAt(t: Float): Int {
		val v = t.coerceIn(0f, 1f)
		if (v <= STOPS.first().at) return STOPS.first().argb
		for (i in 0 until STOPS.size - 1) {
			val a = STOPS[i]
			val b = STOPS[i + 1]
			if (v <= b.at) {
				val span = b.at - a.at
				return blend(a.argb, b.argb, if (span <= 0f) 1f else (v - a.at) / span)
			}
		}
		return STOPS.last().argb
	}

	// ── sky ─────────────────────────────────────────────────────────────────────────────────

	/**
	 * The sky split into horizontal bands. Band edges share the sampled colour, so the
	 * seams are invisible and a handful of bands is enough; [maxBand] caps a band's height
	 * (0 picks a resolution-independent default of roughly 24 bands).
	 */
	fun bands(height: Int, maxBand: Int = 0): List<Band> {
		if (height <= 0) return emptyList()
		val cap = if (maxBand > 0) maxBand else max(8, height / 24)
		val count = max(1, (height + cap - 1) / cap)
		val out = ArrayList<Band>(count)
		for (i in 0 until count) {
			val y0 = i * height / count
			val y1 = (i + 1) * height / count
			if (y1 <= y0) continue
			out += Band(y0, y1 - y0, colorAt(y0.toFloat() / height), colorAt(y1.toFloat() / height))
		}
		return out
	}

	/** Soft gold horizon glow: a warm band that fades in above the centre and out below it. */
	fun glows(width: Int, height: Int): List<Quad> {
		if (width <= 0 || height <= 0) return emptyList()
		val clear = gold(0)
		val outer = gold(0x0E)
		val core = gold(0x10)
		return listOf(
			Quad(0, (height * 0.38f).toInt(), width, (height * 0.17f).toInt(), clear, outer, outer, clear),
			Quad(0, (height * 0.55f).toInt(), width, (height * 0.17f).toInt(), outer, clear, clear, outer),
			Quad(0, (height * 0.46f).toInt(), width, (height * 0.08f).toInt(), clear, core, core, clear),
			Quad(0, (height * 0.54f).toInt(), width, (height * 0.10f).toInt(), core, clear, clear, core)
		)
	}

	// ── vignette ────────────────────────────────────────────────────────────────────────────

	/** How far the edge vignette reaches in from each border. */
	fun vignetteDepth(width: Int, height: Int): Int {
		if (width <= 0 || height <= 0) return 0
		val short = min(width, height)
		return (short * 0.22f).toInt().coerceIn(1, max(1, short / 2))
	}

	/** Four edge gradients (top, bottom, left, right) that darken the frame's corners. */
	fun vignette(width: Int, height: Int): List<Quad> {
		if (width <= 0 || height <= 0) return emptyList()
		val d = vignetteDepth(width, height)
		val side = 0x5902050B
		val top = 0x6602050B
		val bottom = 0x8C02050B.toInt()
		val clear = 0x0002050B
		return listOf(
			Quad(0, 0, width, d, top, clear, clear, top),
			Quad(0, height - d, width, d, clear, bottom, bottom, clear),
			Quad(0, 0, d, height, side, side, clear, clear),
			Quad(width - d, 0, d, height, clear, clear, side, side)
		)
	}

	// ── button column ───────────────────────────────────────────────────────────────────────

	/**
	 * The navy scrim behind the button column: centred on the screen, [COLUMN_PAD_X] wider
	 * than the column, [COLUMN_PAD_Y] above and below it, and never crossing [bottomLimit]
	 * (the footer line) or the screen edges.
	 */
	fun columnPanel(
		screenWidth: Int, screenHeight: Int, columnTop: Int, columnBottom: Int,
		columnWidth: Int, bottomLimit: Int = screenHeight
	): Rect {
		if (screenWidth <= 0 || screenHeight <= 0) return Rect(0, 0, 0, 0)
		val w = min(screenWidth, max(0, columnWidth) + COLUMN_PAD_X * 2)
		val x = (screenWidth - w) / 2
		val limit = bottomLimit.coerceIn(0, screenHeight)
		val top = (columnTop - COLUMN_PAD_Y).coerceIn(0, limit)
		val bottom = (columnBottom + COLUMN_PAD_Y).coerceIn(top, limit)
		return Rect(x, top, w, bottom - top)
	}

	// ── key art (issue #174) ───────────────────────────────────────────────────────────────

	/**
	 * The art's own baked-in wordmark and its busy foreground clutter (helmet, scrolls,
	 * shield) sit below this fraction of its height; the cover crop only samples the
	 * sky-and-fortress band above it, so the title screen's own crisp wordmark stays the
	 * only one on screen.
	 */
	const val ART_USABLE_BOTTOM = 0.58f

	/**
	 * The source-rectangle crop that fills a [width]×[height] window with the key art
	 * ([artWidth]×[artHeight]) the way CSS `object-fit: cover` does: scale to cover, never
	 * stretch, and crop the overflow — but only from the usable band above the art's baked-in
	 * wordmark, centred in both axes. Returns null when a dimension is not positive, or a
	 * degenerate window would sample below one source pixel.
	 */
	fun coverCrop(width: Int, height: Int, artWidth: Int, artHeight: Int): Rect? {
		if (width <= 0 || height <= 0 || artWidth <= 0 || artHeight <= 0) return null
		val bandH = max(1, (artHeight * ART_USABLE_BOTTOM).toInt())
		val scale = max(width.toDouble() / artWidth, height.toDouble() / bandH)
		var cropW = width / scale
		var cropH = height / scale
		if (cropW < 1.0 || cropH < 1.0) return null
		// rounding must never push the crop outside the band
		cropW = cropW.coerceAtMost(artWidth.toDouble())
		cropH = cropH.coerceAtMost(bandH.toDouble())
		// Integral source coordinates, rounded: the art is photographic, a half-pixel sample
		// would blur it, and truncation would drift the centre by a pixel.
		val w0 = Math.round(cropW).toInt().coerceIn(1, artWidth)
		val h0 = Math.round(cropH).toInt().coerceIn(1, bandH)
		val x0 = Math.round((artWidth - w0) / 2.0).toInt().coerceIn(0, artWidth - w0)
		val y0 = Math.round((bandH - h0) / 2.0).toInt().coerceIn(0, bandH - h0)
		return Rect(x0, y0, w0, h0)
	}

	// ── frame ──────────────────────────────────────────────────────────────────────────────

	/** The full static backdrop for a window; the title screen caches it per size. */
	fun frame(width: Int, height: Int): Frame =
		Frame(bands(height), glows(width, height), vignette(width, height))
}
