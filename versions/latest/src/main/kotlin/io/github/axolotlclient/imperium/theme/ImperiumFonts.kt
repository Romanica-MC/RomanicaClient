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

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientConfigCommon.UiFont
import io.github.axolotlclient.bridge.events.Events
import net.minecraft.client.gui.Font
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FontDescription
import net.minecraft.resources.Identifier
import java.util.concurrent.ConcurrentHashMap

/**
 * The UI font (docs/design/README.md, "Type and icons"): Barlow (OFL) for client-drawn UI labels,
 * shipped as TTF font providers under `assets/imperiumclient/font/` with the vanilla font as the
 * fallback provider, so any glyph Barlow lacks (translations, symbols) renders normally.
 *
 * Text is drawn by styling a component with the font id ([net.minecraft.network.chat.Style.withFont]);
 * the game's font renderer resolves the id per glyph, so plain `Font.width(String)` does NOT see
 * Barlow metrics - always measure through [width]/[truncate] here. The "UI font" option
 * (menu.ui_font) switches every label to the vanilla Minecraft font instead, read per call so
 * already-open screens switch live; the wordmark's tracked caps stay Minecraft either way.
 *
 * HUD text, keybind chips and in-world numbers stay on the Minecraft font (spec); the wordmark
 * keeps its tracked-caps treatment.
 */
object ImperiumFonts {
	/** Barlow Regular: body labels (nav items, card names, setting rows, descriptions). */
	@JvmField
	val BARLOW: Identifier = Identifier.fromNamespaceAndPath("imperiumclient", "barlow")

	/** Barlow SemiBold: headings, chips and button labels. */
	@JvmField
	val BARLOW_SEMIBOLD: Identifier = Identifier.fromNamespaceAndPath("imperiumclient", "barlow_semibold")

	/**
	 * The "UI font: Minecraft" option read, as a lambda seam: unit tests substitute it so
	 * the font rule needs no config instance.
	 */
	var uiFontProbe: () -> Boolean = { AxolotlClient.config().menuUiFont.get() == UiFont.MINECRAFT }

	/** True while the "UI font: Minecraft" option is selected; read per call so open screens switch live. */
	@JvmStatic
	fun useMinecraftFont(): Boolean = uiFontProbe()

	// Menu screens re-measure and re-wrap the same labels every frame. The components and
	// widths depend only on (font, text, UI-font mode), so keep bounded caches and drop them
	// when a resource reload can change font metrics.
	private const val CACHE_LIMIT = 4096
	private val labelCache = ConcurrentHashMap<String, Component>()
	private val widthCache = ConcurrentHashMap<String, Int>()
	private val truncateCache = ConcurrentHashMap<String, String>()
	private val truncateWordsCache = ConcurrentHashMap<String, String>()

	@JvmStatic
	var labelRebuildCount: Int = 0
		private set

	@JvmStatic
	var widthRebuildCount: Int = 0
		private set

	@JvmStatic
	var truncateRebuildCount: Int = 0
		private set

	@JvmStatic
	var truncateWordsRebuildCount: Int = 0
		private set

	@JvmStatic
	val rebuildCount: Int
		get() = labelRebuildCount + widthRebuildCount + truncateRebuildCount + truncateWordsRebuildCount

	init {
		try {
			Events.END_RESOURCE_RELOAD.register(Runnable { clearCaches() })
		} catch (_: Throwable) {
		}
	}

	private fun modePrefix(): String = if (useMinecraftFont()) "m" else "b"

	private fun labelKey(text: String, font: Identifier): String =
		modePrefix() + "|" + font + "|" + text

	private fun fontKey(font: Font): String = System.identityHashCode(font).toString()

	@JvmStatic
	fun clearCaches() {
		labelCache.clear()
		widthCache.clear()
		truncateCache.clear()
		truncateWordsCache.clear()
		labelRebuildCount = 0
		widthRebuildCount = 0
		truncateRebuildCount = 0
		truncateWordsRebuildCount = 0
	}

	@JvmStatic
	fun reset() = clearCaches()

	@JvmStatic
	fun clearCache() = clearCaches()

	@JvmStatic
	@JvmOverloads
	fun label(text: String, font: Identifier = BARLOW): Component {
		if (labelCache.size > CACHE_LIMIT) labelCache.clear()
		val key = labelKey(text, font)
		return labelCache.getOrPut(key) {
			labelRebuildCount++
			if (useMinecraftFont()) {
				Component.literal(text)
			} else {
				Component.literal(text).withStyle { style -> style.withFont(FontDescription.Resource(font)) }
			}
		}
	}

	@JvmStatic
	fun semibold(text: String): Component = label(text, BARLOW_SEMIBOLD)

	/** Width of [text] in the given font's metrics (not the default font's). */
	@JvmStatic
	@JvmOverloads
	fun width(font: Font, text: String, fontId: Identifier = BARLOW): Int {
		if (widthCache.size > CACHE_LIMIT) widthCache.clear()
		val key = fontKey(font) + "|" + labelKey(text, fontId)
		return widthCache.getOrPut(key) {
			widthRebuildCount++
			font.width(label(text, fontId))
		}
	}

	/**
	 * The longest prefix of [text] that fits [maxWidth] in the given font, cut at a word
	 * boundary: unlike [truncate] a squeezed label never ends mid-word (#57). Returns ""
	 * when not even the first word fits.
	 */
	@JvmStatic
	@JvmOverloads
	fun truncateWords(font: Font, text: String, maxWidth: Int, fontId: Identifier = BARLOW): String {
		if (maxWidth <= 0) return ""
		if (truncateWordsCache.size > CACHE_LIMIT) truncateWordsCache.clear()
		val key = "w|" + fontKey(font) + "|" + labelKey(text, fontId) + "|" + maxWidth
		return truncateWordsCache.getOrPut(key) {
			truncateWordsRebuildCount++
			if (width(font, text, fontId) <= maxWidth) return@getOrPut text
			var end = text.length
			while (end > 0) {
				val space = text.lastIndexOf(' ', end - 1)
				if (space <= 0) return@getOrPut ""
				end = space
				val candidate = text.substring(0, end)
				if (width(font, candidate, fontId) <= maxWidth) return@getOrPut candidate
			}
			""
		}
	}

	/**
	 * The longest prefix of [text] that fits [maxWidth] in the given font. `Font.plainSubstrByWidth`
	 * slices by the default font's metrics, which drifts on wider UI glyphs, so slice here.
	 */
	@JvmStatic
	@JvmOverloads
	fun truncate(font: Font, text: String, maxWidth: Int, fontId: Identifier = BARLOW): String {
		if (maxWidth <= 0) return ""
		if (truncateCache.size > CACHE_LIMIT) truncateCache.clear()
		val key = "t|" + fontKey(font) + "|" + labelKey(text, fontId) + "|" + maxWidth
		return truncateCache.getOrPut(key) {
			truncateRebuildCount++
			if (width(font, text, fontId) <= maxWidth) return@getOrPut text
			var fit = text
			while (fit.isNotEmpty() && width(font, fit, fontId) > maxWidth) {
				fit = fit.dropLast(1)
			}
			fit
		}
	}
}