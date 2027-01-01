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

package io.github.axolotlclient.imperium.account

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
 * The account view behind the menu's Account entry: the player's owned cosmetics (grouped by
 * slot) and wallet balances, fetched from api.romanica.net when the screen opens and again from
 * the Refresh pill. Read-only by design: there is no purchase, grant or store control here.
 *
 * <p>Offline, not signed in, unreachable API and malformed responses are ordinary states with
 * their own message; the screen never throws out of a fetch. The API is injected so the gametest
 * renders deterministic data without network. Wrapped rows are measured when the state changes
 * or the window resizes, never per frame.</p>
 */
class AccountScreen @JvmOverloads constructor(
	private val parent: Screen?,
	private val api: AccountOverviewApi = LiveAccountOverviewApi,
) : Screen(Component.translatable("imperium.account.title")) {

	private var state = AccountOverviewState()

	/** Drops completions from a refresh the player superseded. */
	private var generation = 0

	private var cards: List<Card> = emptyList()
	private var scroll = 0.0

	private var titleText = ""
	private var backLabel = ""
	private var refreshLabel = ""
	private var backBounds = IntArray(4)
	private var refreshBounds = IntArray(4)

	override fun init() {
		super.init()
		refresh()
	}

	override fun resize(width: Int, height: Int) {
		super.resize(width, height)
		rebuild()
	}

	// ── data ────────────────────────────────────────────────────────────────────────────────

	private fun refresh() {
		val current = ++generation
		state = AccountOverviewState()
		rebuild()
		val future = try {
			AccountOverviewLoader.load(api)
		} catch (ignored: Exception) {
			java.util.concurrent.CompletableFuture.completedFuture(
				AccountOverviewState(
					SectionState.Unavailable(UnavailableReason.SERVER),
					SectionState.Unavailable(UnavailableReason.SERVER),
				)
			)
		}
		future.whenComplete { loaded, error ->
			val next = loaded ?: AccountOverviewState(
				SectionState.Unavailable(UnavailableReason.SERVER),
				SectionState.Unavailable(UnavailableReason.SERVER),
			)
			val client = minecraft
			if (client == null) {
				if (current == generation) {
					state = next
					rebuild()
				}
				return@whenComplete
			}
			client.execute {
				// A newer refresh owns the screen now; this answer is stale.
				if (current == generation) {
					state = next
					rebuild()
				}
			}
		}
	}

	// ── layout (measured once per state change/resize; render only draws) ───────────────────

	private fun rebuild() {
		titleText = title.string
		backLabel = Component.translatable("imperium.account.back").string
		refreshLabel = Component.translatable("imperium.account.refresh").string
		val backW = ImperiumFonts.width(font, backLabel, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		val refreshW = ImperiumFonts.width(font, refreshLabel, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		backBounds = intArrayOf(INSET, HEADER_H / 2 - 9, backW, 18)
		refreshBounds = intArrayOf(width - refreshW - INSET, HEADER_H / 2 - 9, refreshW, 18)

		var y = HEADER_H + 4 + CONTENT_GAP
		val built = ArrayList<Card>(2)
		val balancesCard = balancesCard()
		balancesCard.x = cardX()
		balancesCard.y = y
		balancesCard.w = cardW()
		built.add(balancesCard)
		y += balancesCard.height + CARD_GAP
		val cosmeticsCard = cosmeticsCard()
		cosmeticsCard.x = cardX()
		cosmeticsCard.y = y
		cosmeticsCard.w = cardW()
		built.add(cosmeticsCard)
		cards = built
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	private fun balancesCard(): Card {
		val rows = ArrayList<Row>()
		when (val balances = state.balances) {
			SectionState.Loading -> addMessage(rows, Component.translatable("imperium.account.loading").string, Theme.TEXT_SECONDARY)
			SectionState.Empty -> addMessage(rows, Component.translatable("imperium.account.balances.empty").string, Theme.TEXT_SECONDARY)
			is SectionState.Unavailable -> addMessage(rows, unavailableText(balances.reason), unavailableColor(balances.reason))
			is SectionState.Ready -> {
				for (row in balances.value.rows()) {
					rows.add(Row(Component.translatable(row.key).string, row.text, Theme.OVERLAY_TEXT))
				}
			}
		}
		return Card(Component.translatable("imperium.account.balances").string, rows)
	}

	private fun cosmeticsCard(): Card {
		val rows = ArrayList<Row>()
		when (val cosmetics = state.cosmetics) {
			SectionState.Loading -> addMessage(rows, Component.translatable("imperium.account.loading").string, Theme.TEXT_SECONDARY)
			SectionState.Empty -> addMessage(rows, Component.translatable("imperium.account.cosmetics.empty").string, Theme.TEXT_SECONDARY)
			is SectionState.Unavailable -> addMessage(rows, unavailableText(cosmetics.reason), unavailableColor(cosmetics.reason))
			is SectionState.Ready -> {
				val summary = cosmetics.value
				rows.add(Row(Component.translatable("imperium.account.cosmetics.equipped").string, null, Theme.TEXT_ACCENT, semibold = true))
				for (equipped in summary.equipped) {
					val slot = Component.translatable(equipped.kind.translationKey()).string
					val value = equipped.id?.let { CosmeticsSummary.prettyId(it) }
						?: Component.translatable("imperium.account.cosmetics.none").string
					rows.add(Row(slot, value, if (equipped.id == null) Theme.TEXT_TERTIARY else Theme.OVERLAY_TEXT))
				}
				rows.add(Row(Component.translatable("imperium.account.cosmetics.owned").string, null, Theme.TEXT_ACCENT, semibold = true))
				for (group in summary.groups) {
					rows.add(
						Row(
							Component.translatable(group.kind.translationKey()).string,
							group.ids.size.toString(),
							Theme.OVERLAY_TEXT,
							semibold = true,
						)
					)
					for (id in group.ids) {
						val active = id == group.activeId
						rows.add(
							Row(
								"- " + CosmeticsSummary.prettyId(id),
								if (active) Component.translatable("imperium.account.cosmetics.active").string else null,
								if (active) Theme.TEXT_ACCENT else Theme.TEXT_SECONDARY,
								indent = INDENT,
							)
						)
					}
				}
			}
		}
		return Card(Component.translatable("imperium.account.cosmetics").string, rows)
	}

	private fun addMessage(rows: MutableList<Row>, message: String, color: Int) {
		for (line in wrap(message, cardW() - 16)) {
			rows.add(Row(line, null, color))
		}
	}

	/** Word wrap with the UI font's metrics, at build time only. */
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

	private fun unavailableText(reason: UnavailableReason): String = Component.translatable(
		when (reason) {
			UnavailableReason.OFFLINE -> "imperium.account.error.offline"
			UnavailableReason.NETWORK -> "imperium.account.error.network"
			UnavailableReason.SERVER -> "imperium.account.error.server"
			UnavailableReason.MALFORMED -> "imperium.account.error.malformed"
		}
	).string

	private fun unavailableColor(reason: UnavailableReason): Int =
		if (reason == UnavailableReason.OFFLINE) Theme.TEXT_SECONDARY else Theme.BLOCKED_TAG

	// ── rendering ───────────────────────────────────────────────────────────────────────────

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)

		Theme.roundRect(graphics, 0, 0, width, height, Theme.OVERLAY_SHADOW, 0f)

		graphics.text(
			font, ImperiumFonts.semibold(titleText),
			width / 2 - ImperiumFonts.width(font, titleText, ImperiumFonts.BARLOW_SEMIBOLD) / 2,
			HEADER_H / 2 - 5, Theme.OVERLAY_TEXT, false,
		)

		drawPill(graphics, backBounds, backLabel, mouseX, mouseY)
		drawPill(graphics, refreshBounds, refreshLabel, mouseX, mouseY)

		val top = HEADER_H + 4
		val bottom = height - FOOTER_H
		graphics.enableScissor(0, top, width, bottom)
		for (card in cards) {
			val y = card.y - scroll.toInt()
			if (y + card.height < top || y > bottom) {
				continue // culled before any drawing work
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
		val mx = event.x().toInt()
		val my = event.y().toInt()
		if (hit(backBounds, mx, my)) {
			onClose()
			return true
		}
		if (hit(refreshBounds, mx, my)) {
			refresh()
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
		minecraft?.gui?.setScreen(parent)
	}

	override fun isPauseScreen(): Boolean = false

	// ── gametest accessors (plain-public like the other Imperium screens') ─────────────────

	@VisibleForTesting
	fun cosmeticsStateName(): String = stateName(state.cosmetics)

	@VisibleForTesting
	fun balancesStateName(): String = stateName(state.balances)

	@VisibleForTesting
	fun cosmeticsGroupCount(): Int = (state.cosmetics as? SectionState.Ready)?.value?.groups?.size ?: 0

	@VisibleForTesting
	fun balanceRowCount(): Int = (state.balances as? SectionState.Ready)?.value?.rows()?.size ?: 0

	@VisibleForTesting
	fun refreshPillCenter(): IntArray =
		intArrayOf(refreshBounds[0] + refreshBounds[2] / 2, refreshBounds[1] + refreshBounds[3] / 2)

	@VisibleForTesting
	fun backPillCenter(): IntArray =
		intArrayOf(backBounds[0] + backBounds[2] / 2, backBounds[1] + backBounds[3] / 2)

	@VisibleForTesting
	fun maxScrollForTest(): Double = maxScroll()

	@VisibleForTesting
	fun scrollToEndForTest() {
		scroll = maxScroll()
	}

	@VisibleForTesting
	fun cardCount(): Int = cards.size

	private fun stateName(section: SectionState<*>): String = when (section) {
		SectionState.Loading -> "loading"
		is SectionState.Ready -> "ready"
		SectionState.Empty -> "empty"
		is SectionState.Unavailable -> "unavailable:" + section.reason.name
	}

	// ── small holders ──────────────────────────────────────────────────────────────────────

	private class Row(
		val text: String,
		val suffix: String?,
		val color: Int,
		val semibold: Boolean = false,
		val indent: Int = 0,
	)

	private class Card(val title: String, val rows: List<Row>) {
		var x = 0
		var y = 0
		var w = 0
		val height: Int = 7 + TITLE_H + rows.size * LINE_H + 7
	}

	companion object {
		private const val INSET = 10
		private const val HEADER_H = 28
		private const val FOOTER_H = 14
		private const val CONTENT_GAP = 6
		private const val CARD_GAP = 8
		private const val TITLE_H = 12
		private const val LINE_H = 10
		private const val INDENT = 6
		private const val SCROLL_STEP = 80.0
	}
}
