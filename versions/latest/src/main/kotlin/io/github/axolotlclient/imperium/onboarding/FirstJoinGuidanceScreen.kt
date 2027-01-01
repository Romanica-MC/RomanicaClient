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

package io.github.axolotlclient.imperium.onboarding

import kotlin.math.max
import kotlin.math.min

import com.mojang.blaze3d.platform.InputConstants
import io.github.axolotlclient.imperium.emotes.EmoteWheel
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.util.FormattedCharSequence
import net.minecraft.util.Mth

/**
 * The first-join guidance overlay (issue #85): a one-time, dismissible panel over the dimmed world
 * with the live key hints and a short "what to do next" card. Opened by [FirstJoinGuidance] once per
 * player+server on the Romanica network; dismissing it (the pill, Esc or Enter) marks that pair seen.
 *
 * <p>All text comes from lang keys; the key names are read from the player's live key mappings, so
 * remapped keys are shown correctly. The layout is measured once per [init]/[resize] and scrolls
 * when the window is too short for everything (rows outside the band are culled before drawing),
 * with the dismiss pill pinned at the bottom so it is reachable at every GUI scale.</p>
 */
class FirstJoinGuidanceScreen(private val parent: Screen?) :
	Screen(Component.translatable(TITLE_KEY)) {

	private var rows: List<Row> = emptyList()
	private var hints: List<HintCell> = emptyList()
	private var nextStepTexts: List<String> = emptyList()

	private var contentHeight = 0
	private var panelX = 0
	private var panelY = 0
	private var panelW = 0
	private var panelH = 0
	private var titleY = 0
	private var contentX = 0
	private var contentTop = 0
	private var contentBottom = 0
	private var pillX = 0
	private var pillY = 0
	private var pillW = 0
	private var maxScroll = 0.0
	private var scroll = 0.0
	private var titleText = ""
	private var pillText = ""

	override fun init() {
		buildLayout()
	}

	override fun resize(width: Int, height: Int) {
		super.resize(width, height)
		buildLayout()
	}

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)

		// dimmed world, then the shell's translucent panel with a bronze hairline
		Theme.roundRect(graphics, 0, 0, width, height, Theme.OVERLAY_SHADOW, 0f)
		Theme.roundRect(graphics, panelX, panelY, panelW, panelH, Theme.SURFACE, PANEL_RADIUS)
		Theme.roundOutline(graphics, panelX, panelY, panelW, panelH, Theme.OVERLAY_BORDER, PANEL_RADIUS)

		graphics.text(
			font, ImperiumFonts.semibold(titleText),
			panelX + (panelW - ImperiumFonts.width(font, titleText, ImperiumFonts.BARLOW_SEMIBOLD)) / 2,
			titleY, Theme.OVERLAY_TEXT, false
		)
		graphics.enableScissor(panelX, contentTop, panelX + panelW, contentBottom)
		val offset = scroll.toInt()
		var y = contentTop - offset
		for (row in rows) {
			if (y + row.height > contentTop && y < contentBottom) {
				row.draw(graphics, contentX, y)
			}
			y += row.height
		}
		graphics.disableScissor()

		drawScrollbar(graphics)

		val hovered = hit(pillX, pillY, pillW, PILL_H, mouseX, mouseY)
		Theme.roundRect(
			graphics, pillX, pillY, pillW, PILL_H,
			if (hovered) Theme.OVERLAY_CONTROL_HOVER else Theme.OVERLAY_CONTROL, PILL_H / 2f
		)
		Theme.roundOutline(graphics, pillX, pillY, pillW, PILL_H, Theme.OVERLAY_BORDER, PILL_H / 2f)
		graphics.text(
			font, ImperiumFonts.semibold(pillText),
			pillX + (pillW - ImperiumFonts.width(font, pillText, ImperiumFonts.BARLOW_SEMIBOLD)) / 2,
			pillY + (PILL_H - FONT_H) / 2, Theme.OVERLAY_TEXT, false
		)
	}

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		val mx = event.x().toInt()
		val my = event.y().toInt()
		if (hit(pillX, pillY, pillW, PILL_H, mx, my)) {
			onClose()
			return true
		}
		return super.mouseClicked(event, doubleClick)
	}

	override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
		if (maxScroll <= 0.0) {
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
		}
		scroll = Mth.clamp(scroll - scrollY * SCROLL_STEP, 0.0, maxScroll)
		return true
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		// Esc and Enter both dismiss: the overlay is read-only, so there is nothing to cancel.
		if (event.isEscape || event.isConfirmation) {
			onClose()
			return true
		}
		return super.keyPressed(event)
	}

	override fun onClose() {
		FirstJoinGuidance.markCurrentSeen()
		minecraft!!.gui.setScreen(parent)
	}

	override fun isPauseScreen(): Boolean = false

	// ── layout (measured once per init/resize; the render path only draws) ─────────────────

	private fun buildLayout() {
		panelW = min(PANEL_MAX_W, width - 2 * SCREEN_INSET)
		val innerW = panelW - 2 * PAD

		hints = collectHints()
		nextStepTexts = NEXT_STEP_KEYS.map { tr(it) }
		val built = ArrayList<Row>()
		for (line in wrap(tr(SUBTITLE_KEY), innerW)) {
			built.add(TextRow(line))
		}
		built.add(SectionRow(tr(CONTROLS_KEY)))
		val columns = if (innerW >= TWO_COLUMN_MIN_W) 2 else 1
		val cellW = if (columns == 2) (innerW - COLUMN_GAP) / 2 else innerW
		var i = 0
		while (i < hints.size) {
			built.add(HintRow(hints[i], if (columns == 2) hints.getOrNull(i + 1) else null, cellW))
			i += columns
		}
		built.add(GapRow(GAP))
		built.add(SectionRow(tr(NEXT_KEY)))
		for (text in nextStepTexts) {
			for (line in wrap(text, innerW)) {
				built.add(TextRow(line))
			}
		}
		rows = built
		contentHeight = rows.sumOf { it.height }

		val desiredH = PAD + FONT_H + 4 + contentHeight + 6 + PILL_H + PAD
		panelH = min(desiredH, height - 2 * SCREEN_INSET)
		panelX = (width - panelW) / 2
		panelY = (height - panelH) / 2
		titleY = panelY + PAD
		contentX = panelX + PAD
		contentTop = titleY + FONT_H + 4
		pillY = panelY + panelH - PAD - PILL_H
		contentBottom = pillY - 6
		maxScroll = max(0.0, (contentHeight - (contentBottom - contentTop)).toDouble())
		scroll = Mth.clamp(scroll, 0.0, maxScroll)

		val pillText = Component.translatable(GOT_IT_KEY).string
		pillW = ImperiumFonts.width(font, pillText, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		pillX = (width - pillW) / 2
		this.titleText = title.string
		this.pillText = pillText
	}

	/**
	 * The hints in display order, each label from a lang key and each key name from the live
	 * mapping, so a remapped jump key reads correctly. A mapping the instance lacks is skipped
	 * rather than shown as a wrong key.
	 */
	private fun collectHints(): List<HintCell> {
		val mc = Minecraft.getInstance() ?: return emptyList()
		val options = mc.options
		val out = ArrayList<HintCell>()
		out.add(HintCell(tr(HINT_MOVE_KEY), keys(options.keyUp, options.keyLeft, options.keyDown, options.keyRight)))
		out.add(HintCell(tr(HINT_JUMP_KEY), keys(options.keyJump)))
		out.add(HintCell(tr(HINT_SNEAK_KEY), keys(options.keyShift)))
		out.add(HintCell(tr(HINT_SPRINT_KEY), keys(options.keySprint)))
		out.add(HintCell(tr(HINT_CHAT_KEY), keys(options.keyChat)))
		out.add(HintCell(tr(HINT_COMMANDS_KEY), keys(options.keyCommand)))
		out.add(HintCell(tr(HINT_INVENTORY_KEY), keys(options.keyInventory)))
		out.add(HintCell(tr(HINT_DROP_KEY), keys(options.keyDrop)))
		out.add(HintCell(tr(HINT_EMOTES_KEY), keys(EmoteWheel.OPEN_WHEEL)))
		mappingNamed(MENU_KEYBIND)?.let { out.add(HintCell(tr(HINT_MENU_KEY), keys(it))) }
		out.add(HintCell(tr(HINT_PAUSE_KEY), inputName(InputConstants.KEY_ESCAPE)))
		return out
	}

	private fun keys(vararg mappings: KeyMapping): String =
		mappings.joinToString(" ") { it.translatedKeyMessage.string }

	private fun mappingNamed(name: String): KeyMapping? =
		Minecraft.getInstance()?.options?.keyMappings?.firstOrNull { it.name == name }

	private fun inputName(keyCode: Int): String =
		InputConstants.Type.KEYBOARD.getOrCreate(keyCode).displayName.string

	private fun wrap(text: String, maxWidth: Int): List<FormattedCharSequence> =
		if (text.isBlank()) emptyList() else font.split(FormattedText.of(text), max(40, maxWidth))

	private fun drawScrollbar(graphics: GuiGraphicsExtractor) {
		if (maxScroll <= 0.0) {
			return
		}
		val track = contentBottom - contentTop
		val thumbH = max(16, (track * track / (track + contentHeight)).toInt())
		val thumbY = contentTop + ((track - thumbH) * (scroll / maxScroll)).toInt()
		Theme.roundRect(graphics, panelX + panelW - 4, thumbY, 2, thumbH, Theme.OVERLAY_TEXT_SECONDARY, 1f)
	}

	private fun hit(x: Int, y: Int, w: Int, h: Int, mx: Int, my: Int): Boolean =
		mx >= x && mx < x + w && my >= y && my < y + h

	private fun tr(key: String): String = Component.translatable(key).string

	// ── rows ───────────────────────────────────────────────────────────────────────────────

	private interface Row {
		val height: Int
		fun draw(graphics: GuiGraphicsExtractor, x: Int, y: Int)
	}

	/** A hint: label on the left, the bound key(s) in a chip on the right. */
	private inner class HintRow(val left: HintCell, val right: HintCell?, val cellW: Int) : Row {
		override val height: Int = 12

		// measured once at layout, never per frame: truncation is a font loop
		private val leftLabel = fitted(left)
		private val rightLabel = right?.let { fitted(it) }

		private fun fitted(hint: HintCell): String =
			ImperiumFonts.truncate(font, hint.label, cellW - (font.width(hint.keys) + 6) - 4)

		override fun draw(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
			drawHint(graphics, left, leftLabel, x, y)
			if (right != null && rightLabel != null) {
				drawHint(graphics, right, rightLabel, x + cellW + COLUMN_GAP, y)
			}
		}

		private fun drawHint(graphics: GuiGraphicsExtractor, hint: HintCell, label: String, x: Int, y: Int) {
			val chipW = font.width(hint.keys) + 6
			graphics.text(font, ImperiumFonts.label(label), x, y + 2, Theme.OVERLAY_TEXT_SECONDARY, false)
			val chipX = x + cellW - chipW
			Theme.roundRect(graphics, chipX, y + 1, chipW, 10, Theme.OVERLAY_CONTROL, 3f)
			graphics.text(font, hint.keys, chipX + 3, y + 2, Theme.OVERLAY_TEXT, false)
		}
	}

	private inner class SectionRow(private val text: String) : Row {
		override val height: Int = 13

		override fun draw(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
			graphics.text(font, ImperiumFonts.semibold(text), x, y + 3, Theme.TEXT_ACCENT, false)
		}
	}

	private inner class TextRow(private val line: FormattedCharSequence) : Row {
		override val height: Int = FONT_H

		override fun draw(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
			graphics.text(font, line, x, y, Theme.OVERLAY_TEXT_SECONDARY)
		}
	}

	private class GapRow(override val height: Int) : Row {
		override fun draw(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
		}
	}

	private class HintCell(val label: String, val keys: String)

	// ── gametest accessors (plain-public like ChangelogScreen's; they read the live layout) ──

	fun hintCount(): Int = hints.size

	fun hintKeys(): List<String> = hints.map { it.keys }

	fun nextStepTexts(): List<String> = nextStepTexts

	fun panelBounds(): IntArray = intArrayOf(panelX, panelY, panelW, panelH)

	fun pillBounds(): IntArray = intArrayOf(pillX, pillY, pillW, PILL_H)

	fun maxScrollAmount(): Double = maxScroll

	fun scrollAmount(): Double = scroll

	fun scrolledToEndForTest() {
		scroll = maxScroll
	}

	companion object {

		const val TITLE_KEY = "imperiumclient.firstjoin.title"
		const val SUBTITLE_KEY = "imperiumclient.firstjoin.subtitle"
		const val CONTROLS_KEY = "imperiumclient.firstjoin.controls"
		const val NEXT_KEY = "imperiumclient.firstjoin.next"
		const val GOT_IT_KEY = "imperiumclient.firstjoin.got_it"

		const val HINT_MOVE_KEY = "imperiumclient.firstjoin.hint.move"
		const val HINT_JUMP_KEY = "imperiumclient.firstjoin.hint.jump"
		const val HINT_SNEAK_KEY = "imperiumclient.firstjoin.hint.sneak"
		const val HINT_SPRINT_KEY = "imperiumclient.firstjoin.hint.sprint"
		const val HINT_CHAT_KEY = "imperiumclient.firstjoin.hint.chat"
		const val HINT_COMMANDS_KEY = "imperiumclient.firstjoin.hint.commands"
		const val HINT_INVENTORY_KEY = "imperiumclient.firstjoin.hint.inventory"
		const val HINT_DROP_KEY = "imperiumclient.firstjoin.hint.drop"
		const val HINT_EMOTES_KEY = "imperiumclient.firstjoin.hint.emotes"
		const val HINT_MENU_KEY = "imperiumclient.firstjoin.hint.menu"
		const val HINT_PAUSE_KEY = "imperiumclient.firstjoin.hint.pause"

		const val NEXT_RANK_KEY = "imperiumclient.firstjoin.next.rank"
		const val NEXT_MILESTONE_KEY = "imperiumclient.firstjoin.next.milestone"
		const val NEXT_STORE_KEY = "imperiumclient.firstjoin.next.store"

		val NEXT_STEP_KEYS = listOf(NEXT_RANK_KEY, NEXT_MILESTONE_KEY, NEXT_STORE_KEY)

		/** The client menu keybind's name, looked up in the live mapping list. */
		private const val MENU_KEYBIND = "key.openHud"

		private const val FONT_H = 9
		private const val PAD = 8
		private const val GAP = 3
		private const val COLUMN_GAP = 8
		private const val PILL_H = 14
		private const val SCREEN_INSET = 4
		private const val PANEL_MAX_W = 380
		private const val TWO_COLUMN_MIN_W = 240
		private const val PANEL_RADIUS = 8f
		private const val SCROLL_STEP = 24.0
	}
}
