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

/**
 * The colour picker for one token: preset swatches drawn with the theme's own
 * materials, the current value, and Apply/Cancel (issue #176).
 */
class ImperiumColorPickerScreen(
	private val parent: Screen?,
	private val themeId: String,
	private val token: String,
	private val initialValue: Int
) : Screen(Component.translatable("imperium.theme.pick_color")) {

	private var swatchBounds: List<IntArray> = emptyList()
	private var backBounds = intArrayOf(0, 0, 0, 0)
	private var applyBounds = intArrayOf(0, 0, 0, 0)
	private var picked: Int = initialValue

	override fun init() {
		rebuild()
	}

	private fun rebuild() {
		val swatches = ArrayList<IntArray>()
		var x = width / 2 - SWATCH_COLS * (SWATCH + GAP) / 2
		var y = HEADER_H + GAP * 4
		for (c in PRESETS) {
			swatches.add(intArrayOf(x, y, SWATCH, SWATCH, c))
			x += SWATCH + GAP
			if (x + SWATCH > width - INSET) {
				x = width / 2 - SWATCH_COLS * (SWATCH + GAP) / 2
				y += SWATCH + GAP
			}
		}
		swatchBounds = swatches
		backBounds = intArrayOf(width / 2 - PILL_W - GAP, height - PILL_H - INSET, PILL_W, PILL_H)
		applyBounds = intArrayOf(width / 2 + GAP, height - PILL_H - INSET, PILL_W, PILL_H)
	}

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)
		Theme.roundRect(graphics, 0, 0, width, height, Theme.SURFACE, 0f)

		val title = title.string + " " + token
		graphics.text(
			font, ImperiumFonts.semibold(title),
			width / 2 - ImperiumFonts.width(font, title, ImperiumFonts.BARLOW_SEMIBOLD) / 2,
			HEADER_H / 2 - 5, Theme.TEXT, false
		)

		for (bounds in swatchBounds) {
			val colour = bounds[4]
			val hovered = hit(bounds, mouseX, mouseY)
			Theme.roundRect(graphics, bounds[0], bounds[1], bounds[2], bounds[3], colour, 4f)
			Theme.roundOutline(
				graphics, bounds[0], bounds[1], bounds[2], bounds[3],
				if (hovered || colour == picked) Theme.TEXT_ACCENT else Theme.BORDER, 4f
			)
		}

		val hex = ThemeTokens.formatColor(picked)
		graphics.text(
			font, ImperiumFonts.label(hex),
			width / 2 - ImperiumFonts.width(font, hex) / 2,
			height - PILL_H - INSET - 14, Theme.TEXT_SECONDARY, false
		)

		drawPill(graphics, backBounds, Component.translatable("gui.cancel").string, mouseX, mouseY)
		drawPill(graphics, applyBounds, Component.translatable("gui.done").string, mouseX, mouseY)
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
		for (bounds in swatchBounds) {
			if (hit(bounds, mx, my)) {
				picked = bounds[4]
				return true
			}
		}
		if (hit(applyBounds, mx, my)) {
			ThemeManager.setToken(token, picked)
			onClose()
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
		private const val SWATCH = 18
		private const val SWATCH_COLS = 6
		private const val PILL_H = 18
		private const val PILL_W = 90

		// The Romanica UI v4 token ramp, so swatches only suggest palette tokens.
		private val PRESETS = listOf(
			"imp-accent", "imp-accent-hot", "imp-accent-deep", "imp-accent-grad-top",
			"color-text", "color-success", "color-error", "color-component-base",
			"color-component-bg", "color-surface", "color-panel-raised-base", "color-field-base"
		).map { ThemeTokens.DEFAULTS.getValue(it) }
	}
}
