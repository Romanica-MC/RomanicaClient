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
 */

package io.github.axolotlclient.imperium.macros

import kotlin.math.max
import kotlin.math.min

import com.mojang.blaze3d.platform.InputConstants
import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import org.jetbrains.annotations.VisibleForTesting

/**
 * Imperium-themed Macros screen (issue #137): lists macro slots with keybind, action,
 * per-macro enabled toggle, and delete controls. Opens from the menu shell.
 */
class MacrosScreen @JvmOverloads constructor(private val parent: Screen?) :
	Screen(Component.translatable("imperium.macros.title")) {

	private data class Row(
		val slot: Int,
		val actionBox: EditBox,
		var keybindBounds: IntArray = IntArray(4),
		var toggleBounds: IntArray = IntArray(4),
		var deleteBounds: IntArray = IntArray(4),
		var rowBounds: IntArray = IntArray(4),
	)

	private val rows = ArrayList<Row>()
	private var scroll = 0.0
	private var titleText = ""
	private var backLabel = ""
	private var addLabel = ""
	private var emptyText = ""
	private var keybindLabel = ""
	private var actionLabel = ""
	private var listeningLabel = ""
	private var backBounds = IntArray(4)
	private var addBounds = IntArray(4)

	/** Slot index currently waiting for a key press, or -1. */
	private var listeningSlot: Int = -1

	private val macros: Macros
		get() = Macros.getInstance()

	override fun init() {
		super.init()
		macros.migrateDefinedSlots()
		titleText = title.string
		backLabel = Component.translatable("imperium.macros.back").string
		addLabel = Component.translatable("imperium.macros.add").string
		emptyText = Component.translatable("imperium.macros.empty").string
		keybindLabel = Component.translatable("imperium.macros.keybind").string
		actionLabel = Component.translatable("imperium.macros.action").string
		listeningLabel = Component.translatable("imperium.macros.listening").string

		val backW = ImperiumFonts.width(font, backLabel, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		backBounds = intArrayOf(INSET, HEADER_H / 2 - 9, backW, 18)
		val addW = ImperiumFonts.width(font, addLabel, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		addBounds = intArrayOf(width - INSET - addW, HEADER_H / 2 - 9, addW, 18)

		rebuildRows()
		layoutRows()
		clampScroll()
	}

	override fun resize(width: Int, height: Int) {
		// persist current action text before widgets are discarded
		syncActionsToOptions()
		super.resize(width, height)
		clampScroll()
	}

	private fun rebuildRows() {
		for (row in rows) removeWidget(row.actionBox)
		rows.clear()
		for (slot in macros.presentSlots()) {
			val box = EditBox(font, 0, 0, 100, 16, Component.translatable("imperium.macros.action"))
			box.setMaxLength(256)
			box.setBordered(false)
			box.setTextColor(Theme.OVERLAY_TEXT)
			box.value = macros.actionOption(slot).get() ?: ""
			box.setResponder { value: String -> macros.actionOption(slot).set(value) }
			rows.add(Row(slot, box))
			addRenderableWidget(box)
		}
	}

	private fun layoutRows() {
		val listLeft = INSET
		val listRight = width - INSET
		val listW = max(120, listRight - listLeft)
		var y = HEADER_H + 28 - scroll.toInt()

		for (row in rows) {
			val rowH = ROW_H
			row.rowBounds = intArrayOf(listLeft, y, listW, rowH)

			val deleteW = 44
			val toggleW = 46
			val keyW = min(90, max(54, listW / 4))
			val gap = 4
			val actionX = listLeft + keyW + gap
			val actionW = max(40, listW - keyW - gap - toggleW - gap - deleteW - gap)
			val toggleX = actionX + actionW + gap
			val deleteX = toggleX + toggleW + gap

			row.keybindBounds = intArrayOf(listLeft, y + 6, keyW, 20)
			row.toggleBounds = intArrayOf(toggleX, y + 6, toggleW, 20)
			row.deleteBounds = intArrayOf(deleteX, y + 6, min(deleteW, listRight - deleteX), 20)

			row.actionBox.setX(actionX + 4)
			row.actionBox.setY(y + 9)
			row.actionBox.width = max(20, actionW - 8)
			row.actionBox.height = 14
			row.actionBox.visible = row.rowBounds[1] + rowH > HEADER_H + 20 && row.rowBounds[1] < height - FOOTER_H

			y += rowH
		}
	}

	private fun clampScroll() {
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	private fun maxScroll(): Double {
		val contentH = rows.size * ROW_H
		val viewH = max(0, height - HEADER_H - FOOTER_H - 28)
		return max(0, contentH - viewH).toDouble()
	}

	private fun syncActionsToOptions() {
		for (row in rows) {
			macros.actionOption(row.slot).set(row.actionBox.value)
		}
	}

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		layoutRows()
		super.extractRenderState(graphics, mouseX, mouseY, delta)

		Theme.roundRect(graphics, 0, 0, width, height, Theme.OVERLAY_SHADOW, 0f)

		graphics.text(
			font, ImperiumFonts.semibold(titleText),
			width / 2 - ImperiumFonts.width(font, titleText, ImperiumFonts.BARLOW_SEMIBOLD) / 2,
			HEADER_H / 2 - 5, Theme.OVERLAY_TEXT, false,
		)

		drawPill(graphics, backBounds, backLabel, mouseX, mouseY, false)
		val addEnabled = macros.presentSlots().size < Macros.SLOT_COUNT
		drawPill(graphics, addBounds, addLabel, mouseX, mouseY, !addEnabled)

		// Column labels
		val labelsY = HEADER_H + 6
		graphics.text(font, keybindLabel, INSET + 2, labelsY, Theme.TEXT_SECONDARY, false)
		val firstActionX = if (rows.isEmpty()) INSET + 70 else rows[0].actionBox.x - 2
		graphics.text(font, actionLabel, firstActionX, labelsY, Theme.TEXT_SECONDARY, false)

		val top = HEADER_H + 20
		val bottom = height - FOOTER_H
		graphics.enableScissor(0, top, width, bottom)

		if (rows.isEmpty()) {
			val ew = ImperiumFonts.width(font, emptyText, ImperiumFonts.BARLOW)
			graphics.text(font, emptyText, width / 2 - ew / 2, top + 24, Theme.TEXT_SECONDARY, false)
		}

		for (row in rows) {
			if (row.rowBounds[1] + row.rowBounds[3] < top || row.rowBounds[1] > bottom) continue
			drawRow(graphics, row, mouseX, mouseY)
		}

		graphics.disableScissor()
	}

	private fun drawRow(graphics: GuiGraphicsExtractor, row: Row, mouseX: Int, mouseY: Int) {
		val rb = row.rowBounds
		val hover = mouseX >= rb[0] && mouseX < rb[0] + rb[2] && mouseY >= rb[1] && mouseY < rb[1] + rb[3]
		Theme.roundRect(graphics, rb[0], rb[1], rb[2], rb[3], if (hover) Theme.ROW_HOVER_BG else Theme.ROW_BG, 6f)

		// Keybind button
		val listening = listeningSlot == row.slot
		val keyText = if (listening) listeningLabel else macros.keyLabel(row.slot)
		drawControl(graphics, row.keybindBounds, keyText, mouseX, mouseY, listening, false)

		// Action box background
		val ab = row.actionBox
		Theme.roundRect(graphics, ab.x - 3, ab.y - 3, ab.width + 6, ab.height + 6, Theme.FIELD, 4f)

		// Enabled toggle
		val enabled = macros.enabledOption(row.slot).get()
		val toggleText = if (enabled) Component.translatable("imperium.macros.enabled_on").string else Component.translatable("imperium.macros.enabled_off").string
		drawControl(graphics, row.toggleBounds, toggleText, mouseX, mouseY, enabled, false)

		// Delete
		val delText = Component.translatable("imperium.macros.delete").string
		drawControl(graphics, row.deleteBounds, delText, mouseX, mouseY, false, true)
	}

	private fun drawPill(graphics: GuiGraphicsExtractor, b: IntArray, label: String, mouseX: Int, mouseY: Int, disabled: Boolean) {
		val hover = !disabled && mouseX >= b[0] && mouseX < b[0] + b[2] && mouseY >= b[1] && mouseY < b[1] + b[3]
		val bg = when {
			disabled -> Theme.FIELD
			hover -> Theme.PRIMARY_HOVER
			else -> Theme.LAYER
		}
		Theme.roundRect(graphics, b[0], b[1], b[2], b[3], bg, 9f)
		val color = if (disabled) Theme.TEXT_SECONDARY else if (hover) Theme.TEXT_ACCENT else Theme.OVERLAY_TEXT
		val tw = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD)
		graphics.text(font, ImperiumFonts.semibold(label), b[0] + (b[2] - tw) / 2, b[1] + (b[3] - 8) / 2, color, false)
	}

	private fun drawControl(
		graphics: GuiGraphicsExtractor, b: IntArray, label: String,
		mouseX: Int, mouseY: Int, active: Boolean, danger: Boolean
	) {
		val hover = mouseX >= b[0] && mouseX < b[0] + b[2] && mouseY >= b[1] && mouseY < b[1] + b[3]
		val bg = when {
			active -> Theme.PRIMARY
			hover && danger -> Theme.withAlpha(Theme.ERROR, 0.35f)
			hover -> Theme.PRIMARY_HOVER
			else -> Theme.LAYER
		}
		Theme.roundRect(graphics, b[0], b[1], b[2], b[3], bg, 6f)
		val color = when {
			active -> Theme.TEXT_ACCENT
			danger && hover -> Theme.BLOCKED_TAG
			else -> Theme.OVERLAY_TEXT
		}
		val maxW = max(0, b[2] - 8)
		var trimmed = label
		if (ImperiumFonts.width(font, trimmed) > maxW) {
			while (trimmed.isNotEmpty() && ImperiumFonts.width(font, "$trimmed..") > maxW) {
				trimmed = trimmed.dropLast(1)
			}
			trimmed = if (trimmed.isEmpty()) "" else "$trimmed.."
		}
		val tw = ImperiumFonts.width(font, trimmed)
		graphics.text(font, trimmed, b[0] + (b[2] - tw) / 2, b[1] + (b[3] - 8) / 2, color, false)
	}

	override fun mouseClicked(event: MouseButtonEvent, doubled: Boolean): Boolean {
		val mx = event.x().toInt()
		val my = event.y().toInt()

		if (contains(backBounds, mx, my)) {
			saveAndClose()
			return true
		}
		if (contains(addBounds, mx, my)) {
			if (macros.presentSlots().size < Macros.SLOT_COUNT) {
				addMacro()
			}
			return true
		}

		// If listening and user clicks, cancel listening (don't bind mouse by default)
		if (listeningSlot >= 0) {
			listeningSlot = -1
			return true
		}

		for (row in rows) {
			if (contains(row.keybindBounds, mx, my)) {
				listeningSlot = row.slot
				this.isFocused = false
				row.actionBox.isFocused = false
				return true
			}
			if (contains(row.toggleBounds, mx, my)) {
				val opt = macros.enabledOption(row.slot)
				opt.set(!opt.get())
				AxolotlClientCommon.getInstance().saveConfig()
				return true
			}
			if (contains(row.deleteBounds, mx, my)) {
				deleteMacro(row.slot)
				return true
			}
		}

		return super.mouseClicked(event, doubled)
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		if (listeningSlot >= 0) {
			if (event.key() == InputConstants.KEY_ESCAPE) {
				macros.unbindKey(listeningSlot)
				listeningSlot = -1
				AxolotlClientCommon.getInstance().saveConfig()
				return true
			}
			macros.setBoundKey(listeningSlot, InputConstants.getKey(event))
			listeningSlot = -1
			AxolotlClientCommon.getInstance().saveConfig()
			return true
		}
		if (event.key() == InputConstants.KEY_ESCAPE) {
			saveAndClose()
			return true
		}
		return super.keyPressed(event)
	}

	override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontalAmount: Double, verticalAmount: Double): Boolean {
		scroll -= verticalAmount * 10.0
		clampScroll()
		layoutRows()
		return true
	}

	override fun onClose() {
		saveAndClose()
	}

	private fun saveAndClose() {
		syncActionsToOptions()
		AxolotlClientCommon.getInstance().saveConfig()
		minecraft!!.gui.setScreen(parent)
	}

	private fun contains(bounds: IntArray, x: Int, y: Int): Boolean =
		x >= bounds[0] && x < bounds[0] + bounds[2] && y >= bounds[1] && y < bounds[1] + bounds[3]

	@VisibleForTesting
	fun rowCount(): Int = rows.size

	@VisibleForTesting
	fun isEmptyStateShown(): Boolean = rows.isEmpty()

	@VisibleForTesting
	fun addMacro(): Int {
		syncActionsToOptions()
		val slot = macros.addSlot()
		if (slot >= 0) {
			rebuildRows()
			layoutRows()
			clampScroll()
			AxolotlClientCommon.getInstance().saveConfig()
		}
		return slot
	}

	@VisibleForTesting
	fun deleteMacro(slot: Int) {
		syncActionsToOptions()
		macros.deleteSlot(slot)
		if (listeningSlot == slot) listeningSlot = -1
		rebuildRows()
		layoutRows()
		clampScroll()
		AxolotlClientCommon.getInstance().saveConfig()
	}

	@VisibleForTesting
	fun rowSlot(index: Int): Int = rows[index].slot

	@VisibleForTesting
	fun actionValue(index: Int): String = rows[index].actionBox.value

	@VisibleForTesting
	fun setActionValue(index: Int, value: String) {
		rows[index].actionBox.value = value
		macros.actionOption(rows[index].slot).set(value)
	}

	@VisibleForTesting
	fun addBounds(): IntArray = addBounds.copyOf()

	@VisibleForTesting
	fun backBounds(): IntArray = backBounds.copyOf()

	@VisibleForTesting
	fun keybindBounds(index: Int): IntArray = rows[index].keybindBounds.copyOf()

	@VisibleForTesting
	fun toggleBounds(index: Int): IntArray = rows[index].toggleBounds.copyOf()

	@VisibleForTesting
	fun deleteBounds(index: Int): IntArray = rows[index].deleteBounds.copyOf()

	companion object {
		private const val HEADER_H = 28
		private const val FOOTER_H = 10
		private const val INSET = 10
		private const val ROW_H = 34
	}
}
