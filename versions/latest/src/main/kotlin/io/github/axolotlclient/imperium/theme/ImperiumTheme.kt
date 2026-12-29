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

import io.github.axolotlclient.bridge.render.AxoRenderContext
import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.Identifier

/**
 * The Romanica theme (UI v4): every colour token from `docs/design/mockups/romanica/romanica-ui.css`,
 * as ARGB ints ready for `fill`. The spec's measurements are CSS pixels in a 1920x1080 mockup,
 * which equals GUI pixels at 1080p / GUI scale 2 — so every size in the v3 shell is the CSS
 * value halved, and item icons land on their native 16px sprite size.
 *
 * CARVED and CLASSIC remain selectable fallbacks; this object only serves the IMPERIUM theme.
 * Sizes live next to their components (see ImperiumMenuScreen); only colours and the small
 * pixel-glyph set (the spec's Material Symbols shapes, hand-drawn because no icon font may
 * ship) live here.
 */
object ImperiumTheme {
	// brand (Romanica UI v4 ramp). Token-sourced (ThemeTokens.DEFAULTS is the single
	// source of truth) so a theme switch recolours the shell without a restart (#176).
	@JvmField
	var ACCENT: Int = 0
	@JvmField
	var ACCENT_HOT: Int = 0
	@JvmField
	var ACCENT_DEEP: Int = 0
	@JvmField
	var ACCENT_GRAD_TOP: Int = 0
	@JvmField
	var ACCENT_GRAD_BOTTOM: Int = 0

	// surfaces (translucent navy, v4 ramp)
	@JvmField
	var SURFACE: Int = 0
	@JvmField
	var LAYER: Int = 0
	@JvmField
	var PANEL_BASE: Int = 0
	@JvmField
	var PANEL: Int = 0
	@JvmField
	var PANEL_RAISED: Int = 0
	@JvmField
	var FIELD: Int = 0
	@JvmField
	var CHIP: Int = 0

	// hairline borders (v4 ramp)
	@JvmField
	var BORDER: Int = 0
	@JvmField
	var BORDER_STRONG: Int = 0
	@JvmField
	var HAIRLINE: Int = 0
	@JvmField
	var HAIRLINE_BORDER: Int = 0
	@JvmField
	var BORDER_HAIRLINE: Int = 0

	// component ramp
	@JvmField
	var COMPONENT_BASE: Int = 0
	@JvmField
	var COMPONENT: Int = 0
	@JvmField
	var COMPONENT_BG: Int = 0
	@JvmField
	var TRACK: Int = 0

	// primary / accent fills
	@JvmField
	var PRIMARY: Int = 0
	@JvmField
	var PRIMARY_HOVER: Int = 0
	@JvmField
	var SECONDARY: Int = 0
	@JvmField
	var ACCENT_SOFT: Int = 0
	@JvmField
	var ACCENT_HALF: Int = 0

	// text
	@JvmField
	var TEXT: Int = 0
	@JvmField
	var TEXT_SECONDARY: Int = 0
	@JvmField
	var TEXT_TERTIARY: Int = 0
	@JvmField
	var TEXT_DISABLED: Int = 0
	@JvmField
	var TEXT_ACCENT: Int = 0

	// overlay controls (title screen, HUD editor)
	@JvmField
	var OVERLAY_TEXT: Int = 0
	@JvmField
	var OVERLAY_TEXT_SECONDARY: Int = 0
	@JvmField
	var OVERLAY_CONTROL: Int = 0
	@JvmField
	var OVERLAY_CONTROL_HOVER: Int = 0
	@JvmField
	var OVERLAY_BORDER: Int = 0
	@JvmField
	var OVERLAY_BORDER_HOVER: Int = 0
	@JvmField
	var OVERLAY_GLOW: Int = 0
	@JvmField
	var OVERLAY_SHADOW: Int = 0

	// status
	@JvmField
	var SUCCESS: Int = 0
	@JvmField
	var ERROR: Int = 0

	// module cards (docs/design/mockups/imperium-ui.css .card*)
	@JvmField
	var CARD_BG: Int = 0
	@JvmField
	var CARD_HOVER_BG: Int = 0
	@JvmField
	var CARD_ON_BG: Int = 0
	@JvmField
	var CARD_ON_BORDER: Int = 0
	@JvmField
	var CARD_BLOCKED_BG: Int = 0
	@JvmField
	var CARD_BLOCKED_BORDER: Int = 0
	@JvmField
	var CARD_BORDER: Int = 0
	@JvmField
	var ICON_WELL: Int = 0
	@JvmField
	var ICON_WELL_ON: Int = 0
	@JvmField
	var ICON_WELL_BLOCKED: Int = 0
	@JvmField
	var BLOCKED_TAG: Int = 0

	// setting rows (.row*)
	@JvmField
	var ROW_BG: Int = 0
	@JvmField
	var ROW_HOVER_BG: Int = 0
	@JvmField
	var ROW_FOUND_HALO: Int = 0

	// alias kept for hidden/legacy test names
	@JvmField
	var ACCENT_DEEP_TOKEN: Int = 0

	init {
		applyTokens(ThemeTokens.DEFAULTS)
	}

	/** Apply a theme's token map onto this object's fields. */
	@JvmStatic
	fun applyTokens(tokens: Map<String, Int>) {
		fun t(key: String, fallback: Int): Int = tokens.getOrElse(key) { fallback }
		ACCENT = t("imp-accent", ACCENT)
		ACCENT_HOT = t("imp-accent-hot", ACCENT_HOT)
		SURFACE = t("color-surface", SURFACE)
		LAYER = t("color-layer", LAYER)
		PANEL_BASE = t("color-panel-base", PANEL_BASE)
		PANEL_RAISED = t("color-panel-raised-base", PANEL_RAISED)
		FIELD = t("color-field-base", FIELD)
		CHIP = t("color-chip-base", CHIP)
		COMPONENT_BASE = t("color-component-base", COMPONENT_BASE)
		COMPONENT = t("color-component", COMPONENT)
		COMPONENT_BG = t("color-component-bg", COMPONENT_BG)
		TRACK = t("color-track", TRACK)
		PRIMARY = t("color-primary", PRIMARY)
		PRIMARY_HOVER = t("color-primary-hover", PRIMARY_HOVER)
		SECONDARY = t("color-secondary", SECONDARY)
		ACCENT_SOFT = t("color-accent-soft", ACCENT_SOFT)
		ACCENT_HALF = t("color-accent-half", ACCENT_HALF)
		TEXT = t("color-text", TEXT)
		TEXT_SECONDARY = t("color-text-secondary", TEXT_SECONDARY)
		TEXT_TERTIARY = t("color-text-tertiary", TEXT_TERTIARY)
		TEXT_DISABLED = t("color-text-disabled", TEXT_DISABLED)
		TEXT_ACCENT = t("color-text-accent", TEXT_ACCENT)
		OVERLAY_TEXT = t("color-overlay-text", OVERLAY_TEXT)
		OVERLAY_TEXT_SECONDARY = t("color-overlay-text-secondary", OVERLAY_TEXT_SECONDARY)
		OVERLAY_CONTROL = t("color-overlay-control", OVERLAY_CONTROL)
		OVERLAY_CONTROL_HOVER = t("color-overlay-control-hover", OVERLAY_CONTROL_HOVER)
		OVERLAY_BORDER = t("color-overlay-border", OVERLAY_BORDER)
		OVERLAY_BORDER_HOVER = t("color-overlay-border-hover", OVERLAY_BORDER_HOVER)
		OVERLAY_GLOW = t("color-overlay-glow", OVERLAY_GLOW)
		OVERLAY_SHADOW = t("color-overlay-shadow", OVERLAY_SHADOW)
		SUCCESS = t("color-success", SUCCESS)
		ERROR = t("color-error", ERROR)
		CARD_BG = t("card-bg", CARD_BG)
		CARD_HOVER_BG = t("card-hover-bg", CARD_HOVER_BG)
		CARD_ON_BG = t("card-on-bg", CARD_ON_BG)
		CARD_ON_BORDER = t("card-on-border", CARD_ON_BORDER)
		CARD_BLOCKED_BG = t("card-blocked-bg", CARD_BLOCKED_BG)
		CARD_BLOCKED_BORDER = t("card-blocked-border", CARD_BLOCKED_BORDER)
		CARD_BORDER = t("card-border", CARD_BORDER)
		ICON_WELL = t("icon-well", ICON_WELL)
		ICON_WELL_ON = t("icon-well-on", ICON_WELL_ON)
		ICON_WELL_BLOCKED = t("icon-well-blocked", ICON_WELL_BLOCKED)
		BLOCKED_TAG = t("blocked-tag", BLOCKED_TAG)
		ROW_BG = t("row-bg", ROW_BG)
		ROW_HOVER_BG = t("row-hover-bg", ROW_HOVER_BG)
		ROW_FOUND_HALO = t("row-found-halo", ROW_FOUND_HALO)
		ACCENT_DEEP = t("imp-accent-deep", ACCENT_DEEP)
		ACCENT_GRAD_TOP = t("imp-accent-grad-top", ACCENT_GRAD_TOP)
		ACCENT_GRAD_BOTTOM = t("imp-accent-grad-bottom", ACCENT_GRAD_BOTTOM)
		PANEL = PANEL_BASE
		BORDER = t("color-border", BORDER)
		BORDER_STRONG = t("color-border-strong", BORDER_STRONG)
		HAIRLINE = BORDER
		HAIRLINE_BORDER = BORDER
		BORDER_HAIRLINE = BORDER
		ACCENT_DEEP_TOKEN = ACCENT_DEEP
	}

	// radii (v4 ramp), in GUI pixels at the mockup's CSS pixel scale
	const val R_CONTROL = 12
	const val R_CARD = 16
	const val R_PANEL = 22
	const val RADIUS_CONTROL = R_CONTROL
	const val RADIUS_CARD = R_CARD
	const val RADIUS_PANEL = R_PANEL
	const val CONTROL_RADIUS = R_CONTROL
	const val CARD_RADIUS = R_CARD
	const val PANEL_RADIUS_TOKEN = R_PANEL
	const val PANEL_RADIUS = R_PANEL
	const val PANEL_RADIUS_F = 22f
	const val R_CONTROL_F = 12f
	const val R_CARD_F = 16f
	const val R_PANEL_F = 22f

	/** The IMC emblem shipped as the mod icon, drawn scaled for the sidebar and title screen. */
	val EMBLEM: Identifier = Identifier.fromNamespaceAndPath("imperiumclient", "icon.png")

	// ── drawing helpers ─────────────────────────────────────────────────────────────────────

	/** Fills a rounded rectangle with smooth corners (bridge renderer, not fill-built). */
	@JvmStatic
	fun roundRect(graphics: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int, color: Int, radius: Float) {
		(graphics as AxoRenderContext).`br$fillRectRound`(x, y, width, height, color, radius)
	}

	/** Outlines a rounded rectangle with a 1px smooth stroke. */
	@JvmStatic
	fun roundOutline(graphics: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int, color: Int, radius: Float) {
		(graphics as AxoRenderContext).`br$outlineRectRound`(x, y, width, height, color, radius)
	}

	/** Fills a rounded rectangle with a four-corner colour gradient (bridge renderer). */
	@JvmStatic
	fun roundGradient(
		graphics: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int,
		topLeft: Int, bottomLeft: Int, bottomRight: Int, topRight: Int, radius: Float
	) {
		(graphics as AxoRenderContext).`br$fillRectRoundGradient`(
			x, y, width, height, topLeft, bottomLeft, bottomRight, topRight, radius
		)
	}

	/**
	 * Uppercase text with one pixel of letter tracking — the stand-in for the Cinzel wordmark:
	 * the Minecraft font in small caps reads closest to the mockup's serif capitals without
	 * shipping a new TTF (see the spec's font provisioning note).
	 */
	@JvmStatic
	fun trackedCaps(
		graphics: GuiGraphicsExtractor, font: Font, text: String, x: Int, y: Int, color: Int,
		tracking: Int = 1, shadow: Boolean = false
	) {
		val caps = text.uppercase()
		var cx = x
		for (i in caps.indices) {
			val c = caps[i].toString()
			if (c != " ") {
				graphics.text(font, c, cx, y, color, shadow)
			}
			cx += font.width(c) + tracking
		}
	}

	/** Width of [trackedCaps] output, for centring and right-alignment. */
	@JvmStatic
	fun trackedWidth(font: Font, text: String, tracking: Int = 1): Int {
		val caps = text.uppercase()
		var w = 0
		for (i in caps.indices) {
			w += font.width(caps[i].toString()) + tracking
		}
		return maxOf(0, w - tracking)
	}

	// ── pixel glyphs ────────────────────────────────────────────────────────────────────────

	/**
	 * A hand-drawn pixel glyph: one GUI pixel per `#` cell, drawn in the given colour. The v3
	 * spec calls for Material Symbols Rounded icons; those cannot ship as a font or baked sprites
	 * here, so the ~20 shapes the shell needs are drawn as pixel patterns instead — the same
	 * nearest-neighbour look the mockup's 24px icons have at GUI scale 2.
	 */
	@JvmStatic
	fun drawGlyph(graphics: GuiGraphicsExtractor, glyph: Array<String>, x: Int, y: Int, color: Int) {
		val atlas = ensureBakedGlyphAtlas()
		val slot = glyphSlots[glyph]
		if (atlas != null && slot != null && slot.width > 0 && slot.height > 0) {
			graphics.blit(
				RenderPipelines.GUI_TEXTURED, atlas, x, y,
				slot.u.toFloat(), slot.v.toFloat(), slot.width, slot.height,
				GLYPH_ATLAS_W, GLYPH_ATLAS_H, color
			)
		} else {
			for (row in glyph.indices) {
				val line = glyph[row]
				for (col in line.indices) {
					if (line[col] == '#') {
						graphics.fill(x + col, y + row, x + col + 1, y + row + 1, color)
					}
				}
			}
		}
	}

	/** Glyph height in GUI pixels, for vertical centring. */
	@JvmStatic
	fun glyphHeight(glyph: Array<String>): Int = glyph.size

	// ── glyph atlas ────────────────────────────────────────────────────────────────────────

	/** Width/height of the baked glyph atlas. */
	private const val GLYPH_ATLAS_W = 16
	private const val GLYPH_ATLAS_H = 256

	private val GLYPH_ATLAS_ID = Identifier.fromNamespaceAndPath("imperiumclient", "imperium_glyphs")

	private data class GlyphSlot(val u: Int, val v: Int, val width: Int, val height: Int)

	/** Registered slot for each known glyph, populated by [ensureBakedGlyphAtlas]. */
	private val glyphSlots = mutableMapOf<Array<String>, GlyphSlot>()

	/** The baked atlas id, or null while unbuilt / after a failed bake. */
	private var glyphAtlas: Identifier? = null

	/** Bake-once latch. */
	private var glyphBakeAttempted = false

	/**
	 * Bakes every known glyph into a single 16x256 [DynamicTexture] on first use, recording each
	 * glyph's sub-rectangle in [glyphSlots]. Lit cells are baked white so a later blit can tint
	 * them with any colour; unlit cells stay transparent. Returns the atlas id, or null if the
	 * bake failed (callers fall back to per-pixel fills).
	 */
	private fun ensureBakedGlyphAtlas(): Identifier? {
		glyphAtlas?.let { return it }
		if (glyphBakeAttempted) return null
		glyphBakeAttempted = true
		val client = Minecraft.getInstance() ?: return null
		val image = NativeImage(GLYPH_ATLAS_W, GLYPH_ATLAS_H, false)
		for (py in 0 until GLYPH_ATLAS_H) {
			for (px in 0 until GLYPH_ATLAS_W) {
				image.setPixelABGR(px, py, 0)
			}
		}
		val glyphs = listOf(
			GLYPH_ALL, GLYPH_HUD, GLYPH_RENDER, GLYPH_CHAT, GLYPH_WORLD, GLYPH_UTILITY,
			GLYPH_AUTOMATION, GLYPH_SERVER, GLYPH_PERSON, GLYPH_POWER, GLYPH_PIN, GLYPH_BLOCK,
			GLYPH_SEARCH, GLYPH_BOLT, GLYPH_RESET, GLYPH_BACK, GLYPH_STORE, GLYPH_MENU,
			GLYPH_CHEVRON, GLYPH_SHIELD
		)
		var cursorY = 0
		for (g in glyphs) {
			if (g in glyphSlots) continue
			val w = g.maxOfOrNull { it.length } ?: 0
			val h = g.size
			if (w <= 0 || h <= 0) continue
			if (cursorY + h > GLYPH_ATLAS_H) continue
			for (row in g.indices) {
				val line = g[row]
				for (col in line.indices) {
					if (col < w && line.getOrNull(col) == '#') {
						image.setPixelABGR(col, cursorY + row, 0xFFFFFFFF.toInt())
					}
				}
			}
			glyphSlots[g] = GlyphSlot(0, cursorY, w, h)
			cursorY += h
		}
		val texture = DynamicTexture({ GLYPH_ATLAS_ID.toString() }, image)
		client.textureManager.register(GLYPH_ATLAS_ID, texture)
		glyphAtlas = GLYPH_ATLAS_ID
		return GLYPH_ATLAS_ID
	}

	// Sidebar and segment icons, one per menu category.
	val GLYPH_ALL = arrayOf(
		".##..##.",
		".##..##.",
		"........",
		".##..##.",
		".##..##."
	)
	val GLYPH_HUD = arrayOf(
		"########",
		"#......#",
		"#......#",
		"#......#",
		"########",
		"...##...",
		"...##..."
	)
	val GLYPH_RENDER = arrayOf(
		"..######..",
		".#......#.",
		"#...##...#",
		"#...##...#",
		".#......#.",
		"..######.."
	)
	val GLYPH_CHAT = arrayOf(
		"..######..",
		".#......#.",
		"#........#",
		"#........#",
		".#......#.",
		"..###.....",
		"..##......"
	)
	val GLYPH_WORLD = arrayOf(
		"...####...",
		"..##..##..",
		".#..##..#.",
		"#...##...#",
		"####..####",
		"#...##...#",
		".#..##..#.",
		"..##..##..",
		"...####..."
	)
	val GLYPH_UTILITY = arrayOf(
		"...##.....",
		"##########",
		"......##..",
		"##########",
		"..##......",
		"##########"
	)
	val GLYPH_AUTOMATION = arrayOf(
		"..#....#..",
		".########.",
		"..######..",
		".###..###.",
		"###....###",
		"###....###",
		".###..###.",
		"..######..",
		".########.",
		"..#....#.."
	)
	val GLYPH_SERVER = arrayOf(
		"##########",
		"#.##......",
		"##########",
		"..........",
		"##########",
		"#.##......",
		"##########"
	)
	val GLYPH_PERSON = arrayOf(
		"..##..",
		"..##..",
		".####.",
		"######",
		".####.",
		".####."
	)

	// Card action glyphs (power / pin / settings) and state marks.
	val GLYPH_POWER = arrayOf(
		"..##..##..",
		".#..##..#.",
		"#...##...#",
		"#...##...#",
		"#...##...#",
		"#...##...#",
		"#........#",
		"#........#",
		".#......#.",
		"..######.."
	)
	val GLYPH_PIN = arrayOf(
		".#####.",
		".#####.",
		"..###..",
		"...#...",
		"...#...",
		"...#..."
	)
	val GLYPH_GEAR = GLYPH_AUTOMATION
	val GLYPH_BLOCK = arrayOf(
		"..#####..",
		".#.....#.",
		"#.#.....#",
		"#..#....#",
		"#...#...#",
		"#....#..#",
		"#.....#.#",
		".#.....#.",
		"..#####.."
	)
	val GLYPH_SEARCH = arrayOf(
		".#####...",
		"#.....#..",
		"#.....#..",
		"#.....#..",
		".#####...",
		"......#..",
		".......#.",
		"........#",
		"........#"
	)
	val GLYPH_BOLT = arrayOf(
		"..###",
		".###.",
		"###..",
		"####.",
		"..##.",
		".##..",
		"##...",
		"#...."
	)
	val GLYPH_RESET = arrayOf(
		"..#####..",
		".#....###",
		"#.....###",
		"#.......#",
		"#.......#",
		"#.......#",
		"#.......#",
		".#.....#.",
		"..#####.."
	)
	val GLYPH_BACK = arrayOf(
		"....#....",
		"...##....",
		"..###....",
		".#####..#",
		"#########",
		".#####..#",
		"..###....",
		"...##....",
		"....#...."
	)
	val GLYPH_STORE = arrayOf(
		"..####..",
		".#....#.",
		"##....##",
		"#......#",
		"#..##..#",
		"#..##..#",
		"#......#",
		".######."
	)
	val GLYPH_MENU = arrayOf(
		"########",
		"########",
		"........",
		"########",
		"########",
		"........",
		"########",
		"########"
	)
	val GLYPH_CHEVRON = arrayOf(
		"#######.",
		".#####..",
		"..###...",
		"...#...."
	)
	val GLYPH_SHIELD = arrayOf(
		".######.",
		"#......#",
		"#..##..#",
		"#..##..#",
		"#......#",
		".#....#.",
		"..#..#..",
		"...##..."
	)
}
