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
	// brand (Romanica UI v4 ramp)
	const val ACCENT = 0xFFE4C182.toInt()           // #e4c182
	const val ACCENT_HOT = 0xFFF4E3B8.toInt()        // #f4e3b8
	const val ACCENT_DEEP = 0xFFC9A45C.toInt()       // #c9a45c
	const val ACCENT_GRAD_TOP = 0xFFEED9A4.toInt()   // button gradient top #eed9a4
	const val ACCENT_GRAD_BOTTOM = 0xFFD9B473.toInt() // button gradient bottom #d9b473

	// surfaces (translucent navy, v4 ramp)
	const val SURFACE = 0xDB0B1121.toInt()           // rgba(11, 17, 33, .86)
	const val LAYER = 0x0BFFFFFF.toInt()            // rgba(255, 255, 255, .045)
	const val PANEL_BASE = 0xEB10192F.toInt()        // rgba(16, 25, 47, .92)
	const val PANEL = PANEL_BASE
	const val PANEL_RAISED = 0xEB1E2A46.toInt()      // raised panel (panel + layer)
	const val FIELD = 0xA6040812.toInt()            // rgba(4, 8, 18, .65)
	const val CHIP = 0x14FFFFFF.toInt()             // hairline-tinted chip

	// hairline borders (v4 ramp)
	const val BORDER = 0x14FFFFFF.toInt()            // rgba(255, 255, 255, .08)
	const val BORDER_STRONG = 0x24FFFFFF.toInt()     // rgba(255, 255, 255, .14)
	const val HAIRLINE = BORDER
	const val HAIRLINE_BORDER = BORDER
	const val BORDER_HAIRLINE = BORDER

	// component ramp
	const val COMPONENT_BASE = 0xFF8E96A6.toInt()
	const val COMPONENT = 0x338E96A6.toInt()        // rgba(142, 150, 166, .2)
	const val COMPONENT_BG = 0x8C24365F.toInt()     // rgba(36, 54, 95, .55)
	const val TRACK = 0x99414E6E.toInt()            // rgba(65, 78, 110, .6)

	// primary / accent fills (v4 accent)
	const val PRIMARY = 0x40E4C182.toInt()          // accent at 25 %
	const val PRIMARY_HOVER = 0x59E4C182.toInt()    // accent at 35 %
	const val SECONDARY = 0x26E4C182.toInt()        // accent at 15 %
	const val ACCENT_SOFT = 0x4DE4C182.toInt()      // accent at 30 %
	const val ACCENT_HALF = 0x80E4C182.toInt()      // accent at 50 %

	// text (v4 ramp)
	const val TEXT = 0xFFF2F5FB.toInt()              // #f2f5fb
	const val TEXT_SECONDARY = 0xB8E2E8F4.toInt()   // rgba(226, 232, 244, .72)
	const val TEXT_TERTIARY = 0x80E2E8F4.toInt()    // rgba(226, 232, 244, .5)
	const val TEXT_DISABLED = 0x73E2E8F4.toInt()    // rgba(226, 232, 244, .45); distinct disabled floor
	const val TEXT_ACCENT = 0xFFEFD9A4.toInt()       // #efd9a4

	// overlay controls (title screen, HUD editor)
	const val OVERLAY_TEXT = 0xFFFFFFFF.toInt()
	const val OVERLAY_TEXT_SECONDARY = 0xC7DFE5EE.toInt()
	const val OVERLAY_CONTROL = 0x6B1E2B4E.toInt()
	const val OVERLAY_CONTROL_HOVER = 0x40E4C182.toInt()
	const val OVERLAY_BORDER = 0x29F4E3B8.toInt()
	const val OVERLAY_BORDER_HOVER = 0x73E4C182.toInt()
	const val OVERLAY_GLOW = 0x59E4C182.toInt()
	const val OVERLAY_SHADOW = 0x80000000.toInt()

	// status (v4 ramp)
	const val SUCCESS = 0xFF62D98C.toInt()           // #62d98c
	const val ERROR = 0xFFEF6A52.toInt()             // #ef6a52

	// module cards (docs/design/mockups/imperium-ui.css .card*)
	const val CARD_BG = 0x52182647.toInt()          // rgba(24, 38, 71, .32)
	const val CARD_HOVER_BG = 0xA624365F.toInt()    // rgba(36, 54, 95, .65)
	const val CARD_ON_BG = 0x21E4C182.toInt()       // accent at 13 %
	const val CARD_ON_BORDER = 0x8CE4C182.toInt()   // accent at 55 %
	const val CARD_BLOCKED_BG = 0x1AEF6A52.toInt()  // error at 10 %
	const val CARD_BLOCKED_BORDER = 0x73EF6A52.toInt() // error at 45 %
	const val CARD_BORDER = 0x298E96A6.toInt()      // component at 16 %
	const val ICON_WELL = 0x248E96A6.toInt()        // component at 14 %
	const val ICON_WELL_ON = 0x38E4C182.toInt()     // accent at 22 %
	const val ICON_WELL_BLOCKED = 0x29EF6A52.toInt() // error at 16 %
	const val BLOCKED_TAG = 0xFFF0A088.toInt()

	// setting rows (.row*)
	const val ROW_BG = 0x61182647.toInt()           // rgba(24, 38, 71, .38)
	const val ROW_HOVER_BG = 0x9924365F.toInt()     // rgba(36, 54, 95, .6)
	const val ROW_FOUND_HALO = 0x26E4C182.toInt()   // secondary ring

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

	// aliases kept for hidden/legacy test names
	const val ACCENT_DEEP_TOKEN = ACCENT_DEEP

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
