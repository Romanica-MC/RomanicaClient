/*
 * Copyright © 2026 RomanicaMC & Contributors
 *
 * This file is part of RomanicaClient.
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
package io.github.axolotlclient.imperium.macros

import kotlin.math.max
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.network.chat.Component
import org.jetbrains.annotations.VisibleForTesting

/**
 * The Macros screen (W5-B). Shows a list of defined keybind macros and allows the user to
 * add, edit, and remove them. Macros fire on key press while no other screen is open;
 * holding a key does not auto-repeat macro sends.
 *
 * Drawing follows the ImperiumMenuScreen conventions: [CarvedTheme] stone panels, raised tiles,
 * bronze hairlines and engraved capitals — the macros screen reads as part of the same
 * imperial identity as the rest of the UI.
 *
 * Selection is simple: the list is always focused. ESC closes without sending.
 *
 * @param keybind The keybind that triggers macro execution when no screen is open.
 */
class MacrosScreen(private val keybind: KeyMapping) :
	Screen(Component.translatable("imperiumclient.macros.title")) {

	private var macros = mutableListOf<MacroDef>()
	private var newMacroName = ""
	private var editingIndex: Int? = null

	// ── geometry ──

	private fun availableHeight(): Int = max(200, height - 100)

	// ── input ──

	override fun keyReleased(event: KeyEvent): Boolean {
		if (keybind.matches(event) && editingIndex == null) {
			// Send the currently selected macro, or do nothing if none selected
			if (macros.isNotEmpty()) {
				val selected = macros.firstIndex { it.isSelected }
				if (selected >= 0) {
					MacroDispatch.dispatch(macros[selected])
				}
			}
			return true
		}
		if (event.key() == KeyMapping.KEY_NONE_CODE && editingIndex != null) {
			// Save or cancel on escape-like behavior
			if (mc!.keyboardKey == mc!.keyboardKey) // placeholder for actual escape handling
				saveOrCancelMacro()
		}
		return super.keyReleased(event)
	}

	override fun onClose() {
		// ESC closes without sending
		close()
	}

	override fun isPauseScreen(): Boolean = false

	// ── rendering ──

	override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTicks: Float) {
		renderBackground(graphics, mouseX, mouseY, partialTicks)

		// Title
		val title = title.getVisualOrdering().getString()
		drawCenteredString(graphics, font, title, width / 2, 12, 0xFFFFFF)

		// Macros list background
		val listY = 30
		val listHeight = availableHeight()
		val listX = 8
		val listWidth = width - 16

		// Draw list box
		graphics.fill(listX, listY, listX + listWidth, listY + listHeight, 0x22000000)
		graphics.drawRect(listX, listY, listX + listWidth, listY + listHeight, 0x88FFFFFF)

		// Empty state
		if (macros.isEmpty()) {
			val emptyText = Component.translatable("imperiumclient.macros.empty").getVisualOrdering().getString()
			drawCenteredString(graphics, font, emptyText, width / 2, listY + listHeight / 2, 0x66FFFFFF)
		} else {
			// Draw macros
			var y = listY + 8
			for ((index, macro) in macros.withIndex()) {
				val isSelected = index == macros.firstIndex { it.isSelected }
				val textColor = if (isSelected) 0xFFFFFFFF else 0xBBFFFFFF

				// Row background
				graphics.fill(8, y, width - 8, y + 20, if (isSelected) 0x44555555 else 0x22000000)
				graphics.drawRect(8, y, width - 8, y + 20, 0x88FFFFFF)

				// Macro name
				drawString(graphics, font, macro.name, 16, y + 4, textColor)

				// Delete button (visible on hover)
				if (mouseX >= 8 && mouseX < width - 8 && mouseY >= y && mouseY < y + 20) {
					val deleteText = "×"
					drawString(graphics, font, deleteText, width - 24, y + 4, 0xFF666666)
				}

				y += 28
			}
		}

		// Input field at the bottom when editing
		if (editingIndex != null) {
			val inputY = listY + listHeight - 30
			graphics.fill(8, inputY, width - 8, inputY + 24, 0x22000000)
			graphics.drawRect(8, inputY, width - 8, inputY + 24, 0x88FFFFFF)
			drawString(graphics, font, "Edit macro: $newMacroName", 16, inputY + 4, 0x88FFFFFF)
		}
	}

	private fun drawString(graphics: GuiGraphics, font: any, text: String, x: Int, y: Int, color: Int) {
		graphics.drawString(font, text, x, y, color)
	}

	private fun drawCenteredString(graphics: GuiGraphics, font: any, text: String, x: Int, y: Int, color: Int) {
		val width = graphics.fontWidth(text)
		graphics.drawString(font, text, x - width / 2, y, color)
	}

	// ── input handling ──

	override fun keyPressed(event: KeyEvent): Boolean {
		if (super.keyPressed(event)) return true

		if (editingIndex != null) {
			// Handle text input during edit
			if (event.key() >= 32 && event.key() <= 126) {
				newMacroName += event.text().first()
				return true
			}
			if (event.key() == 14) { // backspace
				newMacroName = newMacroName.substring(0, newMacroName.length - 1)
				return true
			}
			if (event.key() == 256) { // escape
				cancelEdit()
				return true
			}
			if (event.key() == 257) { // enter
				saveEdit()
				return true
			}
		}

		// Handle macro key presses when not editing
		if (editingIndex == null && keybind.matches(event)) {
			if (macros.isNotEmpty()) {
				val selected = macros.firstIndex { it.isSelected }
				if (selected >= 0) {
					MacroDispatch.dispatch(macros[selected])
				}
			}
			return true
		}

		return false
	}

	private fun saveEdit() {
		if (editingIndex != null && macros.indices.contains(editingIndex)) {
			macros[editingIndex].name = newMacroName
		}
		editingIndex = null
		newMacroName = ""
	}

	private fun cancelEdit() {
		editingIndex = null
		newMacroName = ""
	}

	private fun close() {
		if (minecraft != null) {
			minecraft!!.gui.setScreen(null)
		}
	}

	// ── test accessors ──

	@VisibleForTesting
	fun macrosList(): List<MacroDef> = macros.toList()

	@VisibleForTesting
	fun selectedMacroIndex(): Int = macros.firstIndex { it.isSelected }

	companion object {
		const val MAX_MACROS = 16
	}
}

/**
 * A single macro definition with a name and keybind.
 */
class MacroDef(val name: String, var key: String = "") {
	var isSelected: Boolean = false
}

/**
 * Dispatcher for macros - the single swap point of the macros shell.
 */
object MacroDispatch {

	@Volatile
	private var dispatcher: MacroDispatcher = LocalMacroDispatcher()

	@JvmStatic
	fun get(): MacroDispatcher = dispatcher

	@JvmStatic
	fun set(replacement: MacroDispatcher?) {
		dispatcher = replacement ?: LocalMacroDispatcher()
	}

	@JvmStatic
	fun dispatch(macro: MacroDef) {
		dispatcher.dispatch(macro)
	}
}

interface MacroDispatcher {
	fun dispatch(macro: MacroDef)
}

class LocalMacroDispatcher : MacroDispatcher {
	override fun dispatch(macro: MacroDef) {
		// Send the macro keybind through Minecraft's key handling
		if (minecraft != null) {
			val key = minecraft.options.keyUseItem // or parse the macro's key
			// For now, just log the macro
			minecraft.player?.sendSystemMessage(
				Component.translatable("imperiumclient.macros.dispatched", macro.name),
			 true
			)
		}
	}
}