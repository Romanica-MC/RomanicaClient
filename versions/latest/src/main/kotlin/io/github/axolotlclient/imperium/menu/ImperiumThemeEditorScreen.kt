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

import io.github.axolotlclient.imperium.theme.ThemeManager
import io.github.axolotlclient.imperium.theme.ThemeTokens
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth

/**
 * The token editor for one theme: every design token as a row with its current colour,
 * a swatch, and a click-through to the colour picker; plus Reset-to-defaults (issue #176).
 */
class ImperiumThemeEditorScreen(private val parent: Screen?, private val themeId: String) :
	Screen(Component.translatable("imperium.theme.edit_title")) {

	private var scroll = 0.0
	private var rowBounds: List<IntArray> = emptyList()
	private var backBounds = intArrayOf(0, 0, 0, 0)
	private var resetBounds = intArrayOf(0, 0, 0, 0)

	override fun init() {
		rebuild()
	}

	private fun rebuild() {
		val rows = ArrayList<IntArray>()
		var y = HEADER_H + GAP
		for (token in ThemeTokens.IDS) {
			rows.add(intArrayOf(INSET, y, width - INSET * 2, ROW_H))
			y += ROW_H + GAP
		}
		rowBounds = rows
		backBounds = intArrayOf(INSET, height - PILL_H - INSET, pillWidth(Component.translatable("gui.back").string), PILL_H)
		resetBounds = intArrayOf(width - pillWidth(Component.translatable("imperium.theme.reset").string) - INSET,
			height - PILL_H - INSET, pillWidth(Component.translatable("imperium.theme.reset").string), PILL_H)
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	private fun pillWidth(label: String): Int = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD) + 16

	private fun contentHeight(): Int = HEADER_H + GAP + rowBounds.size * (ROW_H + GAP)

	private fun maxScroll(): Double = (contentHeight() - (height - FOOTER_H)).coerceAtLeast(0).toDouble()

	private fun theme(): io.github.axolotlclient.imperium.theme.ThemeDefinition =
		ThemeManager.get(themeId) ?: ThemeManager.active()

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)
		Theme.roundRect(graphics, 0, 0, width, height, Theme.SURFACE, 0f)

		graphics.text(
			font, ImperiumFonts.semibold(title.string),
			width / 2 - ImperiumFonts.width(font, title.string, ImperiumFonts.BARLOW_SEMIBOLD) / 2,
			HEADER_H / 2 - 5, Theme.TEXT, false
		)

		val t = theme()
		val top = HEADER_H + GAP
		val bottom = height - FOOTER_H
		graphics.enableScissor(0, top, width, bottom)
		for (i in rowBounds.indices) {
			val bounds = rowBounds[i]
			val y = bounds[1] - scroll.toInt()
			if (y + bounds[3] < top || y > bottom) continue
			val token = ThemeTokens.IDS[i]
			val hovered = hit(bounds, mouseX, y)
			Theme.roundRect(graphics, bounds[0], y, bounds[2], bounds[3], if (hovered) Theme.ROW_HOVER_BG else Theme.ROW_BG, 7f)
			Theme.roundOutline(graphics, bounds[0], y, bounds[2], bounds[3], if (hovered) Theme.BORDER_STRONG else Theme.BORDER, 7f)
			graphics.text(
				font, ImperiumFonts.label(token), bounds[0] + 8, y + (ROW_H - font.lineHeight + 1) / 2,
				Theme.TEXT_SECONDARY, false
			)
			val hex = ThemeTokens.formatColor(t.value(token))
			val hexW = ImperiumFonts.width(font, hex)
			val swatchX = bounds[0] + bounds[2] - 8 - 14 - 6 - hexW
			Theme.roundRect(graphics, swatchX - 16, y + (ROW_H - 14) / 2, 14, 14, t.value(token), 3f)
			Theme.roundOutline(graphics, swatchX - 16, y + (ROW_H - 14) / 2, 14, 14, Theme.COMPONENT, 3f)
			graphics.text(font, ImperiumFonts.label(hex), swatchX, y + (ROW_H - font.lineHeight + 1) / 2, Theme.TEXT, false)
		}
		graphics.disableScissor()

		drawPill(graphics, resetBounds, Component.translatable("imperium.theme.reset").string, mouseX, mouseY)
		drawPill(graphics, backBounds, Component.translatable("gui.back").string, mouseX, mouseY)
	}

	private fun drawPill(graphics: GuiGraphicsExtractor, bounds: IntArray, label: String, mouseX: Int, mouseY: Int) {
		val hovered = hit(bounds, mouseX, mouseY)
		Theme.roundRect(graphics, bounds[0], bounds[1] + 1, bounds[2], bounds[3], Theme.withAlpha(Theme.OVERLAY_SHADOW, 0.3f), 6f)
		Theme.roundRect(
			graphics, bounds[0], bounds[1], bounds[2], bounds[3],
			if (hovered) Theme.OVERLAY_CONTROL_HOVER else Theme.OVERLAY_CONTROL, 6f
		)
		Theme.roundOutline(graphics, bounds[0], bounds[1], bounds[2], bounds[3], Theme.OVERLAY_BORDER, 6f)
		graphics.text(font, ImperiumFonts.semibold(label), bounds[0] + 8, bounds[1] + 5, Theme.OVERLAY_TEXT, false)
	}

	override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
		scroll = Mth.clamp(scroll - scrollY * SCROLL_STEP, 0.0, maxScroll())
		return true
	}

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		val mx = event.x().toInt()
		val my = event.y().toInt()
		for (i in rowBounds.indices) {
			val bounds = rowBounds[i]
			val y = bounds[1] - scroll.toInt()
			if (hit(bounds, mx, y)) {
				minecraft.gui.setScreen(ImperiumColorPickerScreen(this, themeId, ThemeTokens.IDS[i], theme().value(ThemeTokens.IDS[i])))
				return true
			}
		}
		if (hit(resetBounds, mx, my)) {
			ThemeManager.reset(themeId)
			rebuild()
			return true
		}
		if (hit(backBounds, mx, my)) {
			onClose()
			return true
		}
		return super.mouseClicked(event, doubleClick)
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		if (event.isEscape) {
			onClose()
			return true
		}
		return super.keyPressed(event)
	}

	override fun onClose() {
		minecraft.gui.setScreen(parent)
	}

	override fun isPauseScreen(): Boolean = false

	private fun hit(bounds: IntArray, mx: Int, my: Int): Boolean =
		mx >= bounds[0] && mx < bounds[0] + bounds[2] && my >= bounds[1] && my < bounds[1] + bounds[3]

	companion object {
		private const val INSET = 10
		private const val HEADER_H = 28
		private const val FOOTER_H = 30
		private const val GAP = 6
		private const val ROW_H = 20
		private const val PILL_H = 18
		private const val SCROLL_STEP = 60.0
	}
}
