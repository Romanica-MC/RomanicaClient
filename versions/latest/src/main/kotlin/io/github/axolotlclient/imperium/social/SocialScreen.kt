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

package io.github.axolotlclient.imperium.social

import kotlin.math.max
import kotlin.math.min

import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import org.jetbrains.annotations.VisibleForTesting

/**
 * Social page in the Imperium shell. Shows an honest coming-soon state for friends and groups
 * until the Imperium social API exists. No network calls, no links to upstream or third-party
 * social servers.
 */
class SocialScreen(private val parent: Screen?) :
	Screen(Component.translatable("imperium.social.title")) {

	private var scroll = 0.0
	private var titleText = ""
	private var backLabel = ""
	private var backBounds = IntArray(4)

	override fun init() {
		super.init()
		titleText = title.string
		backLabel = Component.translatable("imperium.social.back").string
		val backW = ImperiumFonts.width(font, backLabel, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		backBounds = intArrayOf(INSET, HEADER_H / 2 - 9, backW, 18)
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	override fun resize(width: Int, height: Int) {
		super.resize(width, height)
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)

		Theme.roundRect(graphics, 0, 0, width, height, Theme.OVERLAY_SHADOW, 0f)

		graphics.text(
			font, ImperiumFonts.semibold(titleText),
			width / 2 - ImperiumFonts.width(font, titleText, ImperiumFonts.BARLOW_SEMIBOLD) / 2,
			HEADER_H / 2 - 5, Theme.OVERLAY_TEXT, false,
		)

		drawPill(graphics, backBounds, backLabel, mouseX, mouseY)

		val top = HEADER_H + 4
		val bottom = height - FOOTER_H
		graphics.enableScissor(0, top, width, bottom)
		val card = Card(
			Component.translatable("imperium.social.friends").string,
			listOf(
				Row(Component.translatable("imperium.social.friends.coming_soon").string, null, Theme.TEXT_SECONDARY),
				Row(Component.translatable("imperium.social.hint").string, null, Theme.TEXT_TERTIARY),
			),
			cardX(), top + CONTENT_GAP, cardW(),
		)
		drawCard(graphics, card, card.y - scroll.toInt())
		val card2 = Card(
			Component.translatable("imperium.social.groups").string,
			listOf(
				Row(Component.translatable("imperium.social.groups.coming_soon").string, null, Theme.TEXT_SECONDARY),
				Row(Component.translatable("imperium.social.hint").string, null, Theme.TEXT_TERTIARY),
			),
			cardX(), card.y + card.height + CARD_GAP, cardW(),
		)
		drawCard(graphics, card2, card2.y - scroll.toInt())
		graphics.disableScissor()
	}

	private fun drawPill(graphics: GuiGraphicsExtractor, bounds: IntArray, label: String, mouseX: Int, mouseY: Int) {
		val hovered = hit(bounds, mouseX, mouseY)
		Theme.roundRect(
			graphics, bounds[0], bounds[1], bounds[2], bounds[3],
			if (hovered) Theme.OVERLAY_CONTROL_HOVER else Theme.OVERLAY_CONTROL, 9f,
		)
		Theme.roundOutline(graphics, bounds[0], bounds[1], bounds[2], bounds[3], Theme.OVERLAY_BORDER, 9f)
		graphics.text(font, ImperiumFonts.semibold(label), bounds[0] + 8, bounds[1] + 5, Theme.OVERLAY_TEXT, false)
	}

	private fun drawCard(graphics: GuiGraphicsExtractor, card: Card, y: Int) {
		Theme.roundRect(graphics, card.x, y + 1, card.w, card.height, Theme.withAlpha(Theme.OVERLAY_SHADOW, 0.35f), 8f)
		Theme.roundRect(graphics, card.x, y, card.w, card.height, Theme.CARD_BG, 8f)
		Theme.roundOutline(graphics, card.x, y, card.w, card.height, Theme.BORDER, 8f)
		graphics.text(font, ImperiumFonts.semibold(card.title), card.x + 8, y + 7, Theme.OVERLAY_TEXT, false)

		var rowY = y + 7 + TITLE_H
		for (row in card.rows) {
			val x = card.x + 8 + row.indent
			graphics.text(
				font, ImperiumFonts.label(row.text),
				x, rowY, row.color, false,
			)
			rowY += LINE_H
		}
	}

	private fun cardX(): Int = width / 2 - cardW() / 2

	private fun cardW(): Int = min(440, width - INSET * 2 - 8)

	private fun contentHeight(): Int = 0

	private fun maxScroll(): Double = 0.0

	private fun hit(bounds: IntArray, x: Int, y: Int): Boolean =
		x >= bounds[0] && x < bounds[0] + bounds[2] && y >= bounds[1] && y < bounds[1] + bounds[3]

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		if (hit(backBounds, event.x().toInt(), event.y().toInt())) {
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
		minecraft!!.gui.setScreen(parent)
	}

	override fun isPauseScreen(): Boolean = false

	@VisibleForTesting
	fun backButtonBounds(): IntArray = backBounds.clone()

	@VisibleForTesting
	fun builtCards(): List<Card> = emptyList()

	data class Row(
		@JvmField val text: String,
		@JvmField val suffix: String?,
		@JvmField val color: Int,
		@JvmField val indent: Int = 0,
		@JvmField val semibold: Boolean = false,
	)

	class Card(
		@JvmField val title: String,
		@JvmField val rows: List<Row>,
		@JvmField val x: Int,
		@JvmField val y: Int,
		@JvmField val w: Int,
	) {
		@JvmField
		val height: Int = 7 + TITLE_H + max(1, rows.size) * LINE_H + 6
	}

	companion object {
		private const val HEADER_H = 36
		private const val FOOTER_H = 10
		private const val INSET = 12
		private const val CONTENT_GAP = 8
		private const val CARD_GAP = 8
		private const val TITLE_H = 14
		private const val LINE_H = 12
	}
}