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

package io.github.axolotlclient.imperium.legion

import kotlin.math.max
import kotlin.math.min

import io.github.axolotlclient.imperium.LegionStateRegistry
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
 * Legion page in the Imperium shell. Reads only [LegionStateRegistry] and reflects pushes
 * while open (the registry is read every frame). Shows an honest empty state when no legion
 * state is known.
 */
class LegionScreen(private val parent: Screen?) :
	Screen(Component.translatable("imperium.legion.title")) {

	private var scroll = 0.0
	private var titleText = ""
	private var backLabel = ""
	private var backBounds = IntArray(4)

	// Measured per frame from the live registry snapshot (cheap: a few strings/lines).
	private var cards: List<Card> = emptyList()

	override fun init() {
		super.init()
		titleText = title.string
		backLabel = Component.translatable("imperium.legion.back").string
		val backW = ImperiumFonts.width(font, backLabel, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		backBounds = intArrayOf(INSET, HEADER_H / 2 - 9, backW, 18)
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	override fun resize(width: Int, height: Int) {
		super.resize(width, height)
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	// ── rendering ───────────────────────────────────────────────────────────────────────────

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)

		// Read the registry every frame so channel pushes are reflected while the page is open.
		rebuildFromRegistry()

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
		for (card in cards) {
			val y = card.y - scroll.toInt()
			if (y + card.height < top || y > bottom) {
				continue
			}
			drawCard(graphics, card, y)
		}
		graphics.disableScissor()
		drawScrollbar(graphics, top, bottom)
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
			val suffix = row.suffix
			val suffixW = if (suffix == null) 0 else ImperiumFonts.width(font, suffix)
			val suffixGap = if (suffix == null) 0 else 6
			val maxLeft = card.w - 16 - row.indent - suffixW - suffixGap
			val fontId = if (row.semibold) ImperiumFonts.BARLOW_SEMIBOLD else ImperiumFonts.BARLOW
			val left = ImperiumFonts.truncate(font, row.text, maxLeft, fontId)
			graphics.text(
				font,
				if (row.semibold) ImperiumFonts.semibold(left) else ImperiumFonts.label(left),
				x, rowY, row.color, false,
			)
			if (suffix != null) {
				graphics.text(
					font, ImperiumFonts.label(suffix),
					card.x + card.w - 8 - suffixW, rowY, row.color, false,
				)
			}
			rowY += LINE_H
		}
	}

	private fun drawScrollbar(graphics: GuiGraphicsExtractor, top: Int, bottom: Int) {
		val max = maxScroll()
		if (max <= 0.0) {
			return
		}
		val track = bottom - top
		val thumbH = max(24, (track * track / (track + contentHeight())).toInt())
		val thumbY = top + ((track - thumbH) * (scroll / max)).toInt()
		Theme.roundRect(graphics, width - 4, thumbY, 3, thumbH, Theme.OVERLAY_TEXT_SECONDARY, 1.5f)
	}

	// ── data (registry only) ────────────────────────────────────────────────────────────────

	private fun rebuildFromRegistry() {
		val state = LegionStateRegistry.get()
		val memberNames = LegionStateRegistry.members()
		val built = ArrayList<Card>(2)
		var y = HEADER_H + 4 + CONTENT_GAP

		if (state == null) {
			val rows = ArrayList<Row>(2)
			addMessage(rows, Component.translatable("imperium.legion.empty").string, Theme.TEXT_SECONDARY)
			addMessage(rows, Component.translatable("imperium.legion.empty_hint").string, Theme.TEXT_TERTIARY)
			val card = Card(Component.translatable("imperium.legion.status").string, rows, cardX(), y, cardW())
			built.add(card)
		} else {
			val infoRows = ArrayList<Row>(4)
			infoRows.add(row("imperium.legion.name", state.name(), Theme.OVERLAY_TEXT))
			infoRows.add(row("imperium.legion.level", state.level().toString(), Theme.OVERLAY_TEXT))
			infoRows.add(
				row(
					"imperium.legion.members",
					Component.translatable("imperium.legion.members.value", state.onlineMembers(), state.totalMembers()).string,
					Theme.OVERLAY_TEXT
				)
			)
			infoRows.add(row("imperium.legion.power", formatPower(state.power()), Theme.OVERLAY_TEXT))
			val info = Card(Component.translatable("imperium.legion.status").string, infoRows, cardX(), y, cardW())
			built.add(info)
			y += info.height + CARD_GAP

			val memberRows = ArrayList<Row>(max(1, memberNames.size))
			if (memberNames.isEmpty()) {
				addMessage(memberRows, Component.translatable("imperium.legion.members.unknown").string, Theme.TEXT_SECONDARY)
			} else {
				for (name in memberNames) {
					memberRows.add(Row(name, null, Theme.OVERLAY_TEXT))
				}
			}
			val membersCard = Card(
				Component.translatable("imperium.legion.members.list", memberNames.size).string,
				memberRows, cardX(), y, cardW()
			)
			built.add(membersCard)
		}

		cards = built
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	private fun row(key: String, value: String, color: Int): Row =
		Row(Component.translatable(key).string, value, color)

	private fun addMessage(rows: MutableList<Row>, message: String, color: Int) {
		for (line in wrap(message, cardW() - 16)) {
			rows.add(Row(line, null, color))
		}
	}

	/** Word wrap with the UI font's metrics. */
	private fun wrap(text: String, maxWidth: Int): List<String> {
		val out = ArrayList<String>()
		var remaining = text.trim()
		while (remaining.isNotEmpty()) {
			val fit = ImperiumFonts.truncateWords(font, remaining, maxWidth)
			if (fit.isEmpty()) {
				out.add(ImperiumFonts.truncate(font, remaining, maxWidth))
				break
			}
			out.add(fit)
			remaining = remaining.substring(fit.length).trimStart()
		}
		return out
	}

	// ── geometry ────────────────────────────────────────────────────────────────────────────

	private fun cardX(): Int = width / 2 - cardW() / 2

	private fun cardW(): Int = min(440, width - INSET * 2 - 8)

	private fun contentHeight(): Int {
		if (cards.isEmpty()) {
			return 0
		}
		val first = HEADER_H + 4 + CONTENT_GAP
		return cards.last().y + cards.last().height - first
	}

	private fun maxScroll(): Double =
		max(0.0, contentHeight() - (height - HEADER_H - 4 - FOOTER_H).toDouble())

	private fun hit(bounds: IntArray, x: Int, y: Int): Boolean =
		x >= bounds[0] && x < bounds[0] + bounds[2] && y >= bounds[1] && y < bounds[1] + bounds[3]

	// ── input ──────────────────────────────────────────────────────────────────────────────

	override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
		scroll = Mth.clamp(scroll - scrollY * SCROLL_STEP, 0.0, maxScroll())
		return true
	}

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
	fun liveState(): LegionStateRegistry.LegionState? = LegionStateRegistry.get()

	@VisibleForTesting
	fun liveMembers(): List<String> = LegionStateRegistry.members()

	@VisibleForTesting
	fun builtCards(): List<Card> = cards

	@VisibleForTesting
	fun backButtonBounds(): IntArray = backBounds.clone()

	@VisibleForTesting
	fun refreshLayoutForTest() {
		rebuildFromRegistry()
	}

	// ── model ───────────────────────────────────────────────────────────────────────────────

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
		private const val SCROLL_STEP = 24.0

		@JvmStatic
		fun formatPower(power: Long): String {
			if (power < 1000) {
				return power.toString()
			}
			if (power < 1_000_000) {
				val v = power / 1000.0
				return String.format(java.util.Locale.ROOT, if (v >= 100) "%.0fk" else "%.1fk", v)
			}
			val v = power / 1_000_000.0
			return String.format(java.util.Locale.ROOT, if (v >= 100) "%.0fm" else "%.1fm", v)
		}
	}
}
