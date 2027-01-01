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
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

/**
 * The themes screen: pick the active theme from Imperial/Dark/Light plus any custom
 * themes, create a new theme, open the token editor, or reset the selected theme to
 * its defaults (issue #176). Drawn with the same Imperium materials as the other
 * Imperium screens (AccountScreen's pattern): no vanilla widgets.
 */
class ImperiumThemesScreen(private val parent: Screen?) :
	Screen(Component.translatable("imperium.theme.title")) {

	private var rowBounds: List<IntArray> = emptyList()
	private var backBounds = intArrayOf(0, 0, 0, 0)
	private var newBounds = intArrayOf(0, 0, 0, 0)
	private var editBounds = intArrayOf(0, 0, 0, 0)
	private var resetBounds = intArrayOf(0, 0, 0, 0)

	override fun init() {
		rebuild()
	}

	private fun rebuild() {
		val rows = ArrayList<IntArray>()
		var y = HEADER_H + GAP
		for (theme in ThemeManager.themes()) {
			rows.add(intArrayOf(INSET, y, width - INSET * 2, ROW_H))
			y += ROW_H + GAP
		}
		rowBounds = rows
		backBounds = intArrayOf(INSET, height - PILL_H - INSET, pillWidth(Component.translatable("gui.back").string), PILL_H)
		newBounds = intArrayOf(INSET, height - PILL_H - INSET - PILL_H - GAP, pillWidth(Component.translatable("imperium.theme.new").string), PILL_H)
		editBounds = intArrayOf(INSET + PILL_W + GAP, height - PILL_H - INSET - PILL_H - GAP, pillWidth(Component.translatable("imperium.theme.edit").string), PILL_H)
		resetBounds = intArrayOf(INSET + (PILL_W + GAP) * 2, height - PILL_H - INSET - PILL_H - GAP, pillWidth(Component.translatable("imperium.theme.reset").string), PILL_H)
	}

	private fun pillWidth(label: String): Int = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD) + 16

	private fun themes(): List<io.github.axolotlclient.imperium.theme.ThemeDefinition> = ThemeManager.themes()

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)
		Theme.roundRect(graphics, 0, 0, width, height, Theme.SURFACE, 0f)

		graphics.text(
			font, ImperiumFonts.semibold(title.string),
			width / 2 - ImperiumFonts.width(font, title.string, ImperiumFonts.BARLOW_SEMIBOLD) / 2,
			HEADER_H / 2 - 5, Theme.TEXT, false
		)

		val items = themes()
		for (i in rowBounds.indices) {
			val bounds = rowBounds[i]
			if (i >= items.size) continue
			val theme = items[i]
			val active = theme.id == ThemeManager.activeId
			val hovered = hit(bounds, mouseX, mouseY)
			Theme.roundRect(graphics, bounds[0], bounds[1] + 1, bounds[2], bounds[3], Theme.withAlpha(Theme.OVERLAY_SHADOW, 0.35f), 8f)
			Theme.roundRect(graphics, bounds[0], bounds[1], bounds[2], bounds[3], if (active) Theme.CARD_ON_BG else if (hovered) Theme.CARD_HOVER_BG else Theme.CARD_BG, 8f)
			Theme.roundOutline(graphics, bounds[0], bounds[1], bounds[2], bounds[3], if (active) Theme.CARD_ON_BORDER else if (hovered) Theme.BORDER_STRONG else Theme.BORDER, 8f)
			graphics.text(
				font, ImperiumFonts.semibold(theme.name), bounds[0] + 8, bounds[1] + (ROW_H - font.lineHeight + 1) / 2,
				if (active || hovered) Theme.TEXT else Theme.TEXT_SECONDARY, false
			)
			if (active) {
				graphics.text(
					font, ImperiumFonts.label(Component.translatable("imperium.theme.active").string),
					bounds[0] + bounds[2] - 8 - ImperiumFonts.width(font, Component.translatable("imperium.theme.active").string),
					bounds[1] + (ROW_H - font.lineHeight + 1) / 2, Theme.TEXT_ACCENT, false
				)
			}
		}

		drawPill(graphics, newBounds, Component.translatable("imperium.theme.new").string, mouseX, mouseY)
		drawPill(graphics, editBounds, Component.translatable("imperium.theme.edit").string, mouseX, mouseY)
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

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		val mx = event.x().toInt()
		val my = event.y().toInt()
		val items = themes()
		for (i in rowBounds.indices) {
			if (i < items.size && hit(rowBounds[i], mx, my)) {
				ThemeManager.select(items[i].id)
				rebuild()
				return true
			}
		}
		if (hit(newBounds, mx, my)) {
			val created = ThemeManager.createTheme("Custom")
			ThemeManager.select(created.id)
			minecraft.gui.setScreen(ImperiumThemeEditorScreen(this, created.id))
			return true
		}
		if (hit(editBounds, mx, my)) {
			minecraft.gui.setScreen(ImperiumThemeEditorScreen(this, ThemeManager.activeId))
			return true
		}
		if (hit(resetBounds, mx, my)) {
			ThemeManager.reset(ThemeManager.activeId)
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
		private const val GAP = 6
		private const val ROW_H = 22
		private const val PILL_H = 18
		private const val PILL_W = 90
	}
}
