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

package io.github.axolotlclient.imperium.hud

import com.mojang.blaze3d.platform.InputConstants
import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientConfig.api.AxolotlClientConfig
import io.github.axolotlclient.AxolotlClientConfigCommon
import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import io.github.axolotlclient.modules.hud.HudEditScreen
import io.github.axolotlclient.modules.ModuleErrorGuard
import io.github.axolotlclient.modules.hud.HudManager
import io.github.axolotlclient.modules.hud.HudManagerCommon
import io.github.axolotlclient.modules.hud.gui.component.HudEntry
import io.github.axolotlclient.modules.hud.gui.layout.AnchorPoint
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import org.jetbrains.annotations.VisibleForTesting
import java.util.Locale
import kotlin.math.max
import kotlin.math.round

/**
 * The HUD editor v2 layer (docs/design/README.md, "HUD editor"): the Imperium-theme skin over
 * the existing editor, not a fork of the HUD framework. Dragging, corner-resizing, snapping and
 * magnet links still run entirely in [HudEditScreen]; this class adds the spec's editor chrome:
 *
 *  - a snap hint pill at the top centre while dragging ("x 128 · y 64", or the snapped edge
 *    name once a guide takes over),
 *  - snap guide lines in `--imp-accent-hot` for the frames a snap is active,
 *  - selection styling: a 2px bronze outline with 10px square handles on the corners/edges,
 *  - a right-click context menu (Settings / Reset / Hide / 3x3 anchor picker),
 *  - keyboard nudging (arrows, Shift x10), bounded undo/redo (Ctrl+Z / Ctrl+Y), Delete hides,
 *  - the bottom-left toolbar (Snapping, Undo, Redo, Modules, Done) and the circular help
 *    button with a key/description panel, all in theme materials rather than vanilla buttons.
 *
 * CARVED and CLASSIC keep the original editor (vanilla buttons, blue snap lines) as the
 * documented fallback; the v2 layer deactivates with the theme.
 */
class ImperiumHudEditScreen : HudEditScreen {

	constructor() : super()

	constructor(parent: Screen?) : super(parent)

	private var selected: HudEntry? = null
	private var hoverChromeEntry: HudEntry? = null
	private var helpOpen = false
	private var pickerOpen = false
	private var contextMenu: HudEditorContextMenu? = null
	private val history = HudEditorHistory()

	// Drag bookkeeping: the snapshot taken when a drag starts, committed to history on release.
	private var dragEntry: HudEntry? = null
	private var dragBefore: HudEditorHistory.Snapshot? = null

	override fun init() {
		super.init()
		if (v2()) {
			// A window resize invalidates the menu's cached coordinates.
			contextMenu = null
			pickerOpen = false
		}
	}

	/** The v2 chrome rides on the Imperium theme; the fallback themes keep the base editor. */
	private fun v2(): Boolean =
		AxolotlClient.config().menuTheme.get() == AxolotlClientConfigCommon.MenuTheme.IMPERIUM

	// ── base editor hooks ─────────────────────────────────────────────────────────────────────

	override fun addControlButtons() {
		// The toolbar replaces the vanilla buttons; fallback themes keep them.
		if (!v2()) {
			super.addControlButtons()
		}
	}

	override fun renderWidgetFocusOutline(): Boolean = !v2()

	override fun renderSnapGuides(graphics: GuiGraphicsExtractor) {
		if (!v2()) {
			super.renderSnapGuides(graphics)
			return
		}
		val helper = snap ?: return
		val entry = current ?: return
		helper.current = entry.getTrueBounds()
		// The spec's guide lines: full-height/width 1px rules in accent-hot, only for the
		// frames a snap is actually holding the element.
		helper.getRawXSnap().ifPresent { x -> graphics.fill(x, 0, x + 1, height, Theme.ACCENT_HOT) }
		helper.getRawYSnap().ifPresent { y -> graphics.fill(0, y, width, y + 1, Theme.ACCENT_HOT) }
	}

	override fun onClose() {
		if (!v2()) {
			super.onClose()
			return
		}
		minecraft!!.gui.setScreen(parent)
	}

	// ── rendering ─────────────────────────────────────────────────────────────────────────────

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)
		if (!v2()) return
		drawHover(graphics, mouseX, mouseY)
		drawSelection(graphics, mouseX, mouseY)
		drawTopHint(graphics)
		drawSnapHint(graphics)
		drawToolbar(graphics, mouseX, mouseY)
		drawHelp(graphics, mouseX, mouseY)
		contextMenu?.render(graphics, font, mouseX, mouseY)
		drawPicker(graphics, mouseX, mouseY)
	}

	/**
	 * Hover affordance for unselected entries (mockup 03): a 1px bronze outline and a name tag
	 * above the element. The selected entry keeps the 2px outline and resize handles instead.
	 */
	private fun drawHover(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		hoverChromeEntry = null
		if (isModificationActive()) return
		val entry = HudManagerCommon.getInstance()!!.getEntryXY(mouseX, mouseY).orElse(null) ?: return
		if (!entry.isEnabled() || entry === selected) return
		val b = entry.getTrueBounds()
		val x0 = b.x() - 1
		val y0 = b.y() - 1
		val x1 = b.xEnd() + 1
		val y1 = b.yEnd() + 1
		graphics.fill(x0, y0, x1, y0 + 1, Theme.ACCENT)
		graphics.fill(x0, y1 - 1, x1, y1, Theme.ACCENT)
		graphics.fill(x0, y0, x0 + 1, y1, Theme.ACCENT)
		graphics.fill(x1 - 1, y0, x1, y1, Theme.ACCENT)

		val label = entry.getName()
		val tagW = font.width(label) + TAG_PAD * 2
		val tagH = font.lineHeight + TAG_PAD_Y * 2
		val tagX = (b.x() + b.width() / 2 - tagW / 2).coerceIn(0, (width - tagW).coerceAtLeast(0))
		// Above the element, or below it when the element touches the top edge.
		val above = b.y() - tagH - TAG_GAP
		val tagY = if (above >= 0) above else b.yEnd() + TAG_GAP
		Theme.roundRect(graphics, tagX, tagY, tagW, tagH, Theme.OVERLAY_CONTROL, tagH / 2f)
		Theme.roundOutline(graphics, tagX, tagY, tagW, tagH, Theme.OVERLAY_BORDER, tagH / 2f)
		graphics.text(font, label, tagX + TAG_PAD, tagY + TAG_PAD_Y, Theme.OVERLAY_TEXT, false)
		hoverChromeEntry = entry
	}

	/** 2px bronze outline plus 10px square handles on the corners and edge midpoints. */
	private fun drawSelection(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val entry = selected ?: return
		if (!entry.isEnabled()) return
		val b = entry.getTrueBounds()
		val pad = 4
		val x0 = b.x() - pad
		val y0 = b.y() - pad
		val w = b.width() + pad * 2
		val h = b.height() + pad * 2
		val r = 14f
		// Soft glow behind the frame.
		Theme.roundRect(graphics, x0 - 4, y0 - 4, w + 8, h + 8, Theme.OVERLAY_GLOW, r + 4f)
		// Rounded gold frame.
		Theme.roundOutline(graphics, x0, y0, w, h, Theme.ACCENT, r)
		Theme.roundOutline(graphics, x0 + 1, y0 + 1, w - 2, h - 2, Theme.ACCENT_HOT, r - 1f)
		val midX = b.x() + b.width() / 2
		val midY = b.y() + b.height() / 2
		drawHandle(graphics, b.x(), b.y(), mouseX, mouseY)
		drawHandle(graphics, midX, b.y(), mouseX, mouseY)
		drawHandle(graphics, b.xEnd(), b.y(), mouseX, mouseY)
		drawHandle(graphics, b.x(), midY, mouseX, mouseY)
		drawHandle(graphics, b.xEnd(), midY, mouseX, mouseY)
		drawHandle(graphics, b.x(), b.yEnd(), mouseX, mouseY)
		drawHandle(graphics, midX, b.yEnd(), mouseX, mouseY)
		drawHandle(graphics, b.xEnd(), b.yEnd(), mouseX, mouseY)
	}

	/** A 10px square handle: accent-hot core with a dark 1px rim so it reads on any element. */
	private fun drawHandle(graphics: GuiGraphicsExtractor, cx: Int, cy: Int, mouseX: Int, mouseY: Int) {
		val x = cx - HANDLE / 2
		val y = cy - HANDLE / 2
		val r = HANDLE / 2f
		Theme.roundRect(graphics, x, y, HANDLE, HANDLE, Theme.FIELD, r)
		val hovered = mouseX >= x - 1 && mouseX < x + HANDLE + 1 && mouseY >= y - 1 && mouseY < y + HANDLE + 1
		Theme.roundRect(graphics, x + 1, y + 1, HANDLE - 2, HANDLE - 2, if (hovered) Theme.TEXT else Theme.ACCENT_HOT, r - 1f)
		Theme.roundOutline(graphics, x, y, HANDLE, HANDLE, Theme.ACCENT, r)
	}

	/** Top hint pill: "Drag to move · Right-click for options · Scroll to scale". */
	private fun drawTopHint(graphics: GuiGraphicsExtractor) {
		val text = "Drag to move \u00b7 Right-click for options \u00b7 Scroll to scale"
		val w = font.width(text) + PILL_PAD * 2
		val x = width / 2 - w / 2
		val y = 26
		val h = 24
		Theme.roundRect(graphics, x, y, w, h, Theme.OVERLAY_CONTROL, h / 2f)
		Theme.roundOutline(graphics, x, y, w, h, Theme.OVERLAY_BORDER, h / 2f)
		graphics.text(font, text, x + PILL_PAD, y + (h - font.lineHeight + 1) / 2, Theme.OVERLAY_TEXT, false)
	}

	/** The snap hint pill at the top centre while dragging. */
	private fun drawSnapHint(graphics: GuiGraphicsExtractor) {
		val entry = current ?: return
		if (!mouseDown) return
		val bounds = entry.getTrueBounds()
		val helper = snap
		val xName: String
		val yName: String
		if (helper != null) {
			helper.current = bounds
			xName = helper.getRawXSnap().map { value -> snapName(value, true) }.orElse(bounds.x().toString())
			yName = helper.getRawYSnap().map { value -> snapName(value, false) }.orElse(bounds.y().toString())
		} else {
			xName = bounds.x().toString()
			yName = bounds.y().toString()
		}
		val text = "x $xName $MIDDLE_DOT y $yName"
		val w = font.width(text) + PILL_PAD * 2
		val x = width / 2 - w / 2
		Theme.roundRect(graphics, x, PILL_Y, w, PILL_H, Theme.OVERLAY_CONTROL, PILL_H / 2f)
		Theme.roundOutline(graphics, x, PILL_Y, w, PILL_H, Theme.OVERLAY_BORDER, PILL_H / 2f)
		graphics.text(
			font, text, x + PILL_PAD, PILL_Y + (PILL_H - font.lineHeight + 1) / 2, Theme.OVERLAY_TEXT, false
		)
	}

	/** "centre" when the snap line is the screen centre, "edge" for element edges. */
	private fun snapName(value: Int, horizontal: Boolean): String {
		val centre = if (horizontal) width / 2 else height / 2
		return if (value == centre) {
			Component.translatable("imperium.hud_editor.snap.centre").string
		} else {
			Component.translatable("imperium.hud_editor.snap.edge").string
		}
	}

	// ── toolbar ───────────────────────────────────────────────────────────────────────────────

	private enum class ChipId { ADD, SNAPPING, RESET, DONE }

	private enum class ScaleAction { MINUS, PLUS }

	private class Chip(val id: ChipId, val label: String, val x: Int, val y: Int, val w: Int, val enabled: Boolean)

	private class Stepper(val minusX: Int, val valueX: Int, val plusX: Int, val y: Int)

	private class PickerRow(val entry: HudEntry, val y: Int)

	private class PickerLayout(
		val x: Int, val y: Int, val w: Int, val h: Int,
		val customY: Int, val rows: List<PickerRow>, val emptyY: Int
	)

	private val chipY: Int get() = height - TOOLBAR_MARGIN - CHIP_H

	private fun chips(): List<Chip> {
		var x = TOOLBAR_MARGIN
		fun next(id: ChipId, label: String, enabled: Boolean = true, dot: Boolean = false): Chip {
			val w = CHIP_PAD * 2 + (if (dot) STATE_DOT + STATE_DOT_GAP else 0) + font.width(label)
			val chip = Chip(id, label, x, chipY, w, enabled)
			x += w + CHIP_GAP
			return chip
		}
		val addLabel = "Add element"
		val snapLabel = Component.translatable("hud.snapping").string
		val resetLabel = Component.translatable("imperium.hud_editor.toolbar.reset").string
		val doneLabel = Component.translatable("imperium.hud_editor.toolbar.done").string
		val chips = mutableListOf<Chip>()
		chips += next(ChipId.ADD, addLabel)
		x += stepperWidth() + CHIP_GAP
		chips += next(ChipId.SNAPPING, snapLabel, dot = true)
		chips += next(ChipId.RESET, resetLabel)
		chips += next(ChipId.DONE, doneLabel)
		return chips
	}

	private fun drawToolbar(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val snappingOn = HudManagerCommon.getInstance()!!!!.isSnappingEnabled()
		val chipList = chips()
		for (chip in chipList) {
			val hovered = chip.enabled && mouseX >= chip.x && mouseX < chip.x + chip.w &&
				mouseY >= chip.y && mouseY < chip.y + CHIP_H
			Theme.roundRect(
				graphics, chip.x, chip.y, chip.w, CHIP_H,
				if (hovered) Theme.OVERLAY_CONTROL_HOVER else Theme.OVERLAY_CONTROL, CHIP_H / 2f
			)
			Theme.roundOutline(
				graphics, chip.x, chip.y, chip.w, CHIP_H,
				if (hovered) Theme.OVERLAY_BORDER_HOVER else Theme.OVERLAY_BORDER, CHIP_H / 2f
			)
			var tx = chip.x + CHIP_PAD
			if (chip.id == ChipId.SNAPPING) {
				graphics.fill(
					tx, chip.y + (CHIP_H - STATE_DOT) / 2, tx + STATE_DOT, chip.y + (CHIP_H + STATE_DOT) / 2,
					if (snappingOn) Theme.ACCENT_HOT else Theme.TEXT_DISABLED
				)
				tx += STATE_DOT + STATE_DOT_GAP
			}
			graphics.text(
				font, chip.label, tx, chip.y + (CHIP_H - font.lineHeight + 1) / 2,
				if (chip.enabled) Theme.OVERLAY_TEXT else Theme.TEXT_DISABLED, false
			)
		}
		// Scale stepper.
		val stepper = stepper()
		val stepperEnabled = stepperEnabled()
		val mx = mouseX.toDouble()
		val my = mouseY.toDouble()
		val minusHovered = stepperEnabled && over(mx, my, stepper.minusX, stepper.y, STEPPER_BTN, CHIP_H)
		val plusHovered = stepperEnabled && over(mx, my, stepper.plusX, stepper.y, STEPPER_BTN, CHIP_H)
		drawStepperButton(graphics, stepper.minusX, stepper.y, "\u2212", stepperEnabled, minusHovered)
		graphics.text(
			font, scaleLabel(), stepper.valueX, stepper.y + (CHIP_H - font.lineHeight + 1) / 2,
			if (selected != null) Theme.OVERLAY_TEXT else Theme.TEXT_DISABLED, false
		)
		drawStepperButton(graphics, stepper.plusX, stepper.y, "+", stepperEnabled, plusHovered)
	}

	private fun stepperWidth(): Int = STEPPER_BTN * 2 + STEPPER_GAP + STEPPER_VALUE_W

	private fun stepper(): Stepper {
		val add = chips().first { it.id == ChipId.ADD }
		val x = add.x + add.w + CHIP_GAP
		return Stepper(x, x + STEPPER_BTN + STEPPER_GAP, x + STEPPER_BTN * 2 + STEPPER_GAP + STEPPER_VALUE_W, chipY)
	}

	private fun stepperEnabled(): Boolean = selected?.supportsScaling() == true

	private fun drawStepperButton(
		graphics: GuiGraphicsExtractor, x: Int, y: Int, glyph: String, enabled: Boolean, hovered: Boolean
	) {
		Theme.roundRect(
			graphics, x, y, STEPPER_BTN, CHIP_H,
			if (hovered) Theme.OVERLAY_CONTROL_HOVER else Theme.OVERLAY_CONTROL, 8f
		)
		graphics.text(
			font, glyph, x + (STEPPER_BTN - font.width(glyph)) / 2,
			y + (CHIP_H - font.lineHeight + 1) / 2,
			if (enabled) Theme.OVERLAY_TEXT else Theme.TEXT_DISABLED, false
		)
	}

	private fun scaleLabel(): String = formatScale(selected?.getScale() ?: 1f)

	private fun formatScale(scale: Float): String = String.format(Locale.ROOT, "%.1f\u00d7", scale)

	private fun over(mx: Double, my: Double, x: Int, y: Int, w: Int, h: Int): Boolean =
		mx >= x && mx < x + w && my >= y && my < y + h

	private fun stepperHit(mx: Double, my: Double): ScaleAction? {
		if (!stepperEnabled()) return null
		val stepper = stepper()
		if (over(mx, my, stepper.minusX, stepper.y, STEPPER_BTN, CHIP_H)) return ScaleAction.MINUS
		if (over(mx, my, stepper.plusX, stepper.y, STEPPER_BTN, CHIP_H)) return ScaleAction.PLUS
		return null
	}

	private fun toolbarHit(mx: Double, my: Double): ChipId? {
		for (chip in chips()) {
			if (mx >= chip.x && mx < chip.x + chip.w && my >= chip.y && my < chip.y + CHIP_H) {
				return chip.id
			}
		}
		return null
	}

	private fun handleChip(id: ChipId) {
		when (id) {
			ChipId.ADD -> {
				helpOpen = false
				contextMenu = null
				pickerOpen = true
			}
			ChipId.SNAPPING -> HudManagerCommon.getInstance()!!.toggleSnapping()
			ChipId.RESET -> selected?.let { resetEntry(it) }
			ChipId.DONE -> onClose()
		}
	}

	// ── add element picker ───────────────────────────────────────────────────────────────────

	private fun pickerEntries(): List<HudEntry> =
		HudManagerCommon.getInstance()!!.getEntries()
			.filter { !it.isEnabled() && it.movable() }
			.sortedBy { it.getName() }

	private fun pickerLayout(): PickerLayout {
		val entries = pickerEntries()
		val rowStep = PICKER_ROW_H + PICKER_ROW_GAP
		val fixed = PICKER_PAD * 2 + PICKER_TITLE_H + PICKER_ROW_H + PICKER_SECTION_GAP + PICKER_SECTION_H
		val maxRows = ((height - 70 - fixed) / rowStep).coerceAtLeast(0)
		val shown = entries.take(maxRows)
		val rowCount = maxOf(shown.size, 1)
		val h = fixed + rowCount * rowStep - PICKER_ROW_GAP
		val x = (width - PICKER_W) / 2
		val y = ((height - h) / 2).coerceAtLeast(32)
		val customY = y + PICKER_PAD + PICKER_TITLE_H
		var rowY = customY + PICKER_ROW_H + PICKER_SECTION_GAP + PICKER_SECTION_H
		val rows = shown.map { entry ->
			val row = PickerRow(entry, rowY)
			rowY += rowStep
			row
		}
		return PickerLayout(x, y, PICKER_W, h, customY, rows, rowY)
	}

	private fun pickerRowX(layout: PickerLayout): Int = layout.x + PICKER_PAD

	private fun pickerRowW(layout: PickerLayout): Int = layout.w - PICKER_PAD * 2

	private fun drawPicker(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		if (!pickerOpen) return
		val layout = pickerLayout()
		val mx = mouseX.toDouble()
		val my = mouseY.toDouble()
		val rowX = pickerRowX(layout)
		val rowW = pickerRowW(layout)
		Theme.roundRect(graphics, layout.x, layout.y, layout.w, layout.h, Theme.PANEL_BASE, PICKER_R)
		Theme.roundOutline(graphics, layout.x, layout.y, layout.w, layout.h, Theme.OVERLAY_BORDER, PICKER_R)
		graphics.text(
			font, tr("imperium.hud_editor.picker.title"),
			layout.x + PICKER_PAD, layout.y + PICKER_PAD, Theme.TEXT_ACCENT, false
		)
		drawPickerRow(
			graphics, rowX, layout.customY, rowW, tr("imperium.hud_editor.picker.custom"),
			over(mx, my, rowX, layout.customY, rowW, PICKER_ROW_H)
		)
		val sectionY = layout.customY + PICKER_ROW_H + PICKER_SECTION_GAP
		graphics.text(
			font, tr("imperium.hud_editor.picker.hidden"), rowX, sectionY, Theme.TEXT_SECONDARY, false
		)
		if (layout.rows.isEmpty()) {
			graphics.text(
				font, tr("imperium.hud_editor.picker.empty"), rowX, layout.emptyY, Theme.TEXT_DISABLED, false
			)
		}
		for (row in layout.rows) {
			drawPickerRow(
				graphics, rowX, row.y, rowW, row.entry.getName(),
				over(mx, my, rowX, row.y, rowW, PICKER_ROW_H)
			)
		}
	}

	private fun drawPickerRow(
		graphics: GuiGraphicsExtractor, x: Int, y: Int, w: Int, label: String, hovered: Boolean
	) {
		Theme.roundRect(
			graphics, x, y, w, PICKER_ROW_H,
			if (hovered) Theme.OVERLAY_CONTROL_HOVER else Theme.OVERLAY_CONTROL, 6f
		)
		Theme.roundOutline(
			graphics, x, y, w, PICKER_ROW_H,
			if (hovered) Theme.OVERLAY_BORDER_HOVER else Theme.OVERLAY_BORDER, 6f
		)
		graphics.text(
			font, font.plainSubstrByWidth(label, w - PICKER_ROW_PAD * 2),
			x + PICKER_ROW_PAD, y + (PICKER_ROW_H - font.lineHeight + 1) / 2, Theme.OVERLAY_TEXT, false
		)
	}

	private fun handlePickerClick(mx: Double, my: Double) {
		val layout = pickerLayout()
		val rowX = pickerRowX(layout)
		val rowW = pickerRowW(layout)
		val customRow = over(mx, my, rowX, layout.customY, rowW, PICKER_ROW_H)
		val row = layout.rows.firstOrNull { over(mx, my, rowX, it.y, rowW, PICKER_ROW_H) }
		pickerOpen = false
		if (customRow) {
			selected = HudManagerCommon.getInstance()!!.addCustomEntry()
		} else if (row != null) {
			showEntry(row.entry)
		}
	}

	private fun showEntry(entry: HudEntry) {
		if (!entry.isEnabled()) {
			val before = HudEditorHistory.Snapshot.capture(entry)
			entry.setEnabled(true)
			entry.onBoundsUpdate()
			history.push(entry, before, HudEditorHistory.Snapshot.capture(entry), HudEditorHistory.Kind.SHOW)
			saveEntry(entry)
		}
		selected = entry
	}

	// ── help ──────────────────────────────────────────────────────────────────────────────────

	private fun helpX(): Int = width - HELP_MARGIN - HELP_SIZE
	private fun helpY(): Int = height - HELP_MARGIN - HELP_SIZE

	private fun overHelpButton(mx: Double, my: Double): Boolean =
		mx >= helpX() && mx < helpX() + HELP_SIZE && my >= helpY() && my < helpY() + HELP_SIZE

	private data class HelpRow(val key: String, val label: String)

	private fun helpRows(): List<HelpRow> = listOf(
		HelpRow(tr("imperium.hud_editor.help.nudge.key"), tr("imperium.hud_editor.help.nudge")),
		HelpRow(tr("imperium.hud_editor.help.nudge_big.key"), tr("imperium.hud_editor.help.nudge_big")),
		HelpRow(tr("imperium.hud_editor.help.alt.key"), tr("imperium.hud_editor.help.alt")),
		HelpRow(tr("imperium.hud_editor.help.undo.key"), tr("imperium.hud_editor.help.undo")),
		HelpRow(tr("imperium.hud_editor.help.redo.key"), tr("imperium.hud_editor.help.redo")),
		HelpRow(tr("imperium.hud_editor.help.hide.key"), tr("imperium.hud_editor.help.hide")),
		HelpRow(tr("imperium.hud_editor.help.menu.key"), tr("imperium.hud_editor.help.menu")),
		HelpRow(tr("imperium.hud_editor.help.help.key"), tr("imperium.hud_editor.help.help"))
	)

	private fun tr(key: String): String = Component.translatable(key).string

	private fun drawHelp(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val hovered = overHelpButton(mouseX.toDouble(), mouseY.toDouble())
		Theme.roundRect(
			graphics, helpX(), helpY(), HELP_SIZE, HELP_SIZE,
			if (hovered || helpOpen) Theme.OVERLAY_CONTROL_HOVER else Theme.OVERLAY_CONTROL, HELP_SIZE / 2f
		)
		Theme.roundOutline(
			graphics, helpX(), helpY(), HELP_SIZE, HELP_SIZE,
			if (hovered || helpOpen) Theme.OVERLAY_BORDER_HOVER else Theme.OVERLAY_BORDER, HELP_SIZE / 2f
		)
		graphics.text(
			font, "?", helpX() + (HELP_SIZE - font.width("?")) / 2,
			helpY() + (HELP_SIZE - font.lineHeight) / 2, Theme.TEXT_ACCENT, false
		)
		if (!helpOpen) return

		val rows = helpRows()
		val keyW = rows.maxOf { font.width(it.key) + KEY_CHIP_PAD * 2 }.coerceAtLeast(MIN_KEY_CHIP_W)
		val panelW = (rows.maxOf { keyW + HELP_GAP + font.width(it.label) } + HELP_PAD * 2).coerceAtLeast(HELP_MIN_W)
		val rowH = KEY_CHIP_H + 4
		val panelH = HELP_PAD * 2 + HELP_TITLE_H + rows.size * rowH
		val px = width - HELP_MARGIN - panelW
		val py = helpY() - HELP_PANEL_GAP - panelH
		Theme.roundRect(graphics, px, py, panelW, panelH, Theme.PANEL_BASE, HELP_R)
		Theme.roundOutline(graphics, px, py, panelW, panelH, Theme.OVERLAY_BORDER, HELP_R)
		graphics.text(
			font, tr("imperium.hud_editor.help.title"), px + HELP_PAD, py + HELP_PAD, Theme.TEXT_ACCENT, false
		)
		var y = py + HELP_PAD + HELP_TITLE_H
		for (row in rows) {
			// The key chip: Minecraft font in a small rounded chip.
			Theme.roundRect(graphics, px + HELP_PAD, y, keyW, KEY_CHIP_H, Theme.CHIP, KEY_CHIP_H / 2f)
			Theme.roundOutline(graphics, px + HELP_PAD, y, keyW, KEY_CHIP_H, Theme.COMPONENT, KEY_CHIP_H / 2f)
			graphics.text(
				font, row.key, px + HELP_PAD + (keyW - font.width(row.key)) / 2,
				y + (KEY_CHIP_H - font.lineHeight + 1) / 2, Theme.TEXT, false
			)
			graphics.text(
				font, row.label, px + HELP_PAD + keyW + HELP_GAP,
				y + (KEY_CHIP_H - font.lineHeight + 1) / 2, Theme.TEXT_SECONDARY, false
			)
			y += rowH
		}
	}

	// ── input ─────────────────────────────────────────────────────────────────────────────────

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		if (!v2()) return super.mouseClicked(event, doubleClick)
		val mx = event.x()
		val my = event.y()
		if (pickerOpen) {
			handlePickerClick(mx, my)
			return true
		}
		contextMenu?.let { menu ->
			when (val action = menu.hit(mx, my)) {
				HudEditorContextMenu.Action.Settings -> openSettingsFor(menu.entry)
				HudEditorContextMenu.Action.Reset -> resetEntry(menu.entry)
				HudEditorContextMenu.Action.Hide -> hideEntry(menu.entry)
				is HudEditorContextMenu.Action.Anchor -> applyAnchor(menu.entry, action.anchor)
				null -> closeContextMenu()
			}
			return true
		}
		if (overHelpButton(mx, my)) {
			helpOpen = !helpOpen
			return true
		}
		// A left click dismisses the help panel first; right-clicks pass through so the
		// context menu stays reachable while the shortcuts are showing.
		if (helpOpen && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			helpOpen = false
			return true
		}
		toolbarHit(mx, my)?.let { id ->
			handleChip(id)
			return true
		}
		stepperHit(mx, my)?.let { action ->
			stepScale(if (action == ScaleAction.MINUS) -SCALE_STEP else SCALE_STEP)
			return true
		}
		val under = HudManagerCommon.getInstance()!!.getEntryXY(mx.toInt(), my.toInt()).orElse(null)
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			if (under != null) {
				selected = under
				contextMenu = HudEditorContextMenu(under, mx.toInt(), my.toInt(), width, height, font)
			} else {
				selected = null
			}
			return true
		}
		selected = under
		dragEntry = under
		dragBefore = under?.let { HudEditorHistory.Snapshot.capture(it) }
		return super.mouseClicked(event, doubleClick)
	}

	override fun mouseReleased(event: MouseButtonEvent): Boolean {
		val entry = dragEntry
		val before = dragBefore
		val handled = super.mouseReleased(event)
		if (entry != null && before != null) {
			val after = HudEditorHistory.Snapshot.capture(entry)
			if (after != before) {
				history.push(entry, before, after, HudEditorHistory.Kind.DRAG)
			}
		}
		dragEntry = null
		dragBefore = null
		return handled
	}

	override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
		if (!v2()) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
		if (pickerOpen) return true
		if (selected == null || scrollY == 0.0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
		stepScale(if (scrollY > 0) SCALE_STEP else -SCALE_STEP)
		return true
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		if (!v2()) return super.keyPressed(event)
		if (pickerOpen) {
			if (event.isEscape) pickerOpen = false
			return true
		}
		if (contextMenu != null) {
			if (event.isEscape) closeContextMenu()
			return true
		}
		if (event.isEscape) {
			if (helpOpen) {
				helpOpen = false
				return true
			}
			if (selected != null && !isModificationActive()) {
				selected = null
				return true
			}
		}
		if (ctrlDown(event)) {
			if (!shiftDown(event) && event.key() == InputConstants.KEY_Z) {
				undo()
				return true
			}
			if (event.key() == InputConstants.KEY_Y || (shiftDown(event) && event.key() == InputConstants.KEY_Z)) {
				redo()
				return true
			}
		}
		// H toggles the help panel even mid-drag, so the shortcuts stay reachable while the
		// mouse is busy moving an element.
		if (event.key() == InputConstants.KEY_H && !ctrlDown(event) && !event.hasAltDown()) {
			helpOpen = !helpOpen
			return true
		}
		if (selected != null && !isModificationActive()) {
			val entry = selected!!
			val step = if (shiftDown(event)) NUDGE_BIG else NUDGE
			when (event.key()) {
				InputConstants.KEY_DELETE -> {
					hideEntry(entry)
					return true
				}
				InputConstants.KEY_UP -> {
					nudge(entry, 0, -step)
					return true
				}
				InputConstants.KEY_DOWN -> {
					nudge(entry, 0, step)
					return true
				}
				InputConstants.KEY_LEFT -> {
					nudge(entry, -step, 0)
					return true
				}
				InputConstants.KEY_RIGHT -> {
					nudge(entry, step, 0)
					return true
				}
			}
		}
		return super.keyPressed(event)
	}

	// ── editor actions ────────────────────────────────────────────────────────────────────────

	/**
	 * Modifier checks accept both sources: real key events carry modifier bits, while injected
	 * test input (and some synthetic paths) leaves them at 0 with only the global key state set.
	 */
	private fun ctrlDown(event: KeyEvent): Boolean =
		event.hasControlDown() || minecraft?.hasControlDown() == true

	private fun shiftDown(event: KeyEvent): Boolean =
		event.hasShiftDown() || minecraft?.hasShiftDown() == true

	/** Moves the element by whole pixels; consecutive nudges coalesce into one undo step. */
	private fun nudge(entry: HudEntry, dx: Int, dy: Int) {
		val before = HudEditorHistory.Snapshot.capture(entry)
		val bounds = entry.getTrueBounds()
		entry.setPos(bounds.x() + dx + entry.offsetTrueWidth(), bounds.y() + dy + entry.offsetTrueHeight())
		history.push(entry, before, HudEditorHistory.Snapshot.capture(entry), HudEditorHistory.Kind.NUDGE)
		if (entry.tickable()) {
			ModuleErrorGuard.run(entry, entry.javaClass.simpleName, "tick") { entry.tick() }
		}
		saveEntry(entry)
	}

	/** Scales the selected element by [delta] in 0.1 steps with drag-resize's 0.1 minimum clamp. */
	private fun stepScale(delta: Float) {
		val entry = selected ?: return
		if (!entry.supportsScaling()) return
		val before = HudEditorHistory.Snapshot.capture(entry)
		val stepped = round((entry.getScale() + delta) * 10f) / 10f
		entry.setScale(max(0.1f, stepped))
		entry.onBoundsUpdate()
		history.push(entry, before, HudEditorHistory.Snapshot.capture(entry), HudEditorHistory.Kind.SCALE)
		saveEntry(entry)
	}

	private fun undo() {
		val edit = history.popForUndo() ?: return
		applySnapshot(edit.entry, edit.before)
	}

	private fun redo() {
		val edit = history.popForRedo() ?: return
		applySnapshot(edit.entry, edit.after)
	}

	/** Restores a recorded snapshot: anchor first (its listener shifts the raw position), then placement. */
	private fun applySnapshot(entry: HudEntry, snapshot: HudEditorHistory.Snapshot) {
		val anchor = HudEditorAnchors.current(entry)
		if (anchor != null && snapshot.anchor != null && anchor != snapshot.anchor) {
			HudEditorAnchors.apply(entry, snapshot.anchor)
		}
		entry.setPos(snapshot.x + entry.offsetTrueWidth(), snapshot.y + entry.offsetTrueHeight())
		entry.setScale(snapshot.scale)
		if (entry.isEnabled() != snapshot.enabled) {
			entry.setEnabled(snapshot.enabled)
		}
		entry.onBoundsUpdate()
		if (!entry.isEnabled() && selected === entry) {
			selected = null
		}
		saveEntry(entry)
	}

	/** Disables the element (undoable; the delete key and the Hide action both land here). */
	private fun hideEntry(entry: HudEntry) {
		closeContextMenu()
		val before = HudEditorHistory.Snapshot.capture(entry)
		entry.setEnabled(false)
		history.push(entry, before, HudEditorHistory.Snapshot.capture(entry), HudEditorHistory.Kind.HIDE)
		if (selected === entry) {
			selected = null
		}
		saveEntry(entry)
	}

	/** Resets bounds to the element's configured defaults: position fraction, scale 1, no links. */
	private fun resetEntry(entry: HudEntry) {
		closeContextMenu()
		val before = HudEditorHistory.Snapshot.capture(entry)
		entry.clearBoundsDependencies()
		HudManagerCommon.getInstance()!!.saveHudDependencyLinks()
		entry.setScale(1f)
		// Default positions are fractions of the window; storing f * size puts the option back
		// to its factory value (setX/setY convert pixels to fractions).
		entry.setPos((entry.getDefaultX() * width).toInt(), (entry.getDefaultY() * height).toInt())
		history.push(entry, before, HudEditorHistory.Snapshot.capture(entry), HudEditorHistory.Kind.RESET)
		saveEntry(entry)
	}

	/** Applies a new anchor point; the option's listener keeps the element visually in place. */
	private fun applyAnchor(entry: HudEntry, anchor: AnchorPoint) {
		val before = HudEditorHistory.Snapshot.capture(entry)
		if (!HudEditorAnchors.apply(entry, anchor)) {
			return
		}
		entry.onBoundsUpdate()
		history.push(entry, before, HudEditorHistory.Snapshot.capture(entry), HudEditorHistory.Kind.ANCHOR)
		saveEntry(entry)
		// The menu stays open so the new anchor can be compared with its neighbours.
	}

	/** Settings opens the menu's inline settings page for the element (callback hook). */
	private fun openSettingsFor(entry: HudEntry) {
		closeContextMenu()
		minecraft!!.gui.setScreen(ImperiumMenuScreen.openWithHudSettings(this, entry))
	}

	private fun closeContextMenu() {
		contextMenu = null
	}

	private fun saveEntry(entry: HudEntry) {
		AxolotlClientConfig.getInstance().getConfigManager(entry.getCategory()).save()
	}

	// ── test hooks ────────────────────────────────────────────────────────────────────────────

	@VisibleForTesting
	fun selectedEntryId(): String? = selected?.getId()?.toString()

	@VisibleForTesting
	fun hoverChromeEntryId(): String? = hoverChromeEntry?.getId()?.toString()

	@VisibleForTesting
	fun isHelpOpen(): Boolean = helpOpen

	@VisibleForTesting
	fun isContextMenuOpen(): Boolean = contextMenu != null

	@VisibleForTesting
	fun contextMenuEntryId(): String? = contextMenu?.entry?.getId()?.toString()

	@VisibleForTesting
	fun undoDepth(): Int = history.undoDepth()

	@VisibleForTesting
	fun redoDepth(): Int = history.redoDepth()

	@VisibleForTesting
	fun helpButtonCenter(): IntArray = intArrayOf(helpX() + HELP_SIZE / 2, helpY() + HELP_SIZE / 2)

	@VisibleForTesting
	fun chipCenter(id: String): IntArray? {
		val chipId = when (id) {
			"add" -> ChipId.ADD
			"snapping" -> ChipId.SNAPPING
			"reset" -> ChipId.RESET
			"done" -> ChipId.DONE
			else -> return null
		}
		val chip = chips().firstOrNull { it.id == chipId } ?: return null
		return intArrayOf(chip.x + chip.w / 2, chip.y + CHIP_H / 2)
	}

	@VisibleForTesting
	fun contextMenuActionCenter(action: String): IntArray? {
		val menu = contextMenu ?: return null
		return when (action) {
			"settings" -> menu.actionCenter(HudEditorContextMenu.Action.Settings)
			"reset" -> menu.actionCenter(HudEditorContextMenu.Action.Reset)
			"hide" -> menu.actionCenter(HudEditorContextMenu.Action.Hide)
			else -> null
		}
	}

	@VisibleForTesting
	fun contextMenuAnchorCenter(anchor: AnchorPoint): IntArray? = contextMenu?.anchorCenter(anchor)

	@VisibleForTesting
	fun isPickerOpen(): Boolean = pickerOpen

	@VisibleForTesting
	fun pickerCustomRowCenter(): IntArray? {
		if (!pickerOpen) return null
		val layout = pickerLayout()
		return intArrayOf(layout.x + layout.w / 2, layout.customY + PICKER_ROW_H / 2)
	}

	@VisibleForTesting
	fun pickerRowIds(): List<String> = if (pickerOpen) pickerLayout().rows.map { it.entry.getId().toString() } else emptyList()

	@VisibleForTesting
	fun pickerEntryRowCenter(id: String): IntArray? {
		if (!pickerOpen) return null
		val layout = pickerLayout()
		val row = layout.rows.firstOrNull { it.entry.getId().toString() == id } ?: return null
		return intArrayOf(layout.x + layout.w / 2, row.y + PICKER_ROW_H / 2)
	}

	@VisibleForTesting
	fun stepperButtonCenter(button: String): IntArray? {
		val stepper = stepper()
		return when (button) {
			"minus" -> intArrayOf(stepper.minusX + STEPPER_BTN / 2, stepper.y + CHIP_H / 2)
			"plus" -> intArrayOf(stepper.plusX + STEPPER_BTN / 2, stepper.y + CHIP_H / 2)
			else -> null
		}
	}

	@VisibleForTesting
	fun displayedScale(): String = scaleLabel()

	@VisibleForTesting
	fun isStepperEnabled(): Boolean = stepperEnabled()

	companion object {
		private const val HANDLE = 10
		private const val TAG_PAD = 5
		private const val TAG_PAD_Y = 2
		private const val TAG_GAP = 3
		private const val PILL_H = 16
		private const val PILL_Y = 8
		private const val PILL_PAD = 9
		private const val MIDDLE_DOT = "·"

		private const val TOOLBAR_MARGIN = 8
		private const val CHIP_H = 16
		private const val CHIP_GAP = 4
		private const val CHIP_PAD = 8
		private const val STATE_DOT = 5
		private const val STATE_DOT_GAP = 4
		private const val STEPPER_BTN = 32
		private const val STEPPER_GAP = 4
		private const val STEPPER_VALUE_W = 44
		private const val SCALE_STEP = 0.1f

		private const val PICKER_W = 190
		private const val PICKER_PAD = 8
		private const val PICKER_TITLE_H = 16
		private const val PICKER_SECTION_H = 12
		private const val PICKER_SECTION_GAP = 6
		private const val PICKER_ROW_H = 16
		private const val PICKER_ROW_GAP = 2
		private const val PICKER_ROW_PAD = 5
		private const val PICKER_R = 10f

		private const val HELP_SIZE = 48
		private const val HELP_MARGIN = 8
		private const val HELP_PANEL_GAP = 6
		private const val HELP_PAD = 8
		private const val HELP_TITLE_H = 12
		private const val HELP_GAP = 6
		private const val HELP_MIN_W = 130
		private const val HELP_R = 10f
		private const val KEY_CHIP_H = 12
		private const val KEY_CHIP_PAD = 5
		private const val MIN_KEY_CHIP_W = 26

		private const val NUDGE = 1
		private const val NUDGE_BIG = 10
	}
}
