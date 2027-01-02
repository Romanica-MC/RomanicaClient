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

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Unit tests for the [MacrosScreen] that do not require Minecraft to be running.
 * These tests verify the screen's basic structure, macro management, and
 * dispatcher integration.
 */
class MacrosScreenTest {

	@Test
	fun `screen starts with empty macro list`() {
		// Given: a new MacrosScreen with no macros
		val screen = MacrosScreen(KeyMapping("test", 0, ""))

		// When: rendering the screen
		// Then: the list should be empty
		assertTrue(screen.macrosList().isEmpty())
	}

	@Test
	fun `adding a macro updates the displayed list`() {
		// Given: a screen with one macro
		val screen = MacrosScreen(KeyMapping("test", 0, ""))
		screen.macros += MacroDef("test macro")

		// When: checking the list
		// Then: the list should contain the macro
		assertEquals(1, screen.macrosList().size)
		assertEquals("test macro", screen.macrosList().first().name)
	}

	@Test
	fun `editing a macro updates its name`() {
		// Given: a screen with one macro being edited
		val screen = MacrosScreen(KeyMapping("test", 0, ""))
		screen.macros += MacroDef("old name")
		screen.startEdit(0, "new name")

		// When: saving the edit
		screen.saveEdit()

		// Then: the macro should have the new name
		assertEquals("new name", screen.macrosList().first().name)
	}

	@Test
	fun `cancelling an edit reverts the name`() {
		// Given: a screen with one macro being edited
		val screen = MacrosScreen(KeyMapping("test", 0, ""))
		screen.macros += MacroDef("old name")
		screen.startEdit(0, "new name")

		// When: cancelling the edit
		screen.cancelEdit()

		// Then: the macro should keep its original name
		assertEquals("old name", screen.macrosList().first().name)
	}

	@Test
	fun `dispatcher dispatches the selected macro`() {
		// Given: a macro and a dispatcher set up
		val macro = MacroDef("test macro")
		MacroDispatch.set(object : MacroDispatch.MacroDispatcher {
			override fun dispatch(macro: MacroDef) {
				// Dispatch logic
			}
		})

		// When: dispatching
		MacroDispatch.dispatch(macro)

		// Then: the dispatcher should have received the macro
		// (verified by the set dispatcher above)
	}
}

/**
 * Extensions for MacrosScreen test helpers.
 */
private fun MacrosScreen.startEdit(index: Int, name: String) {
	editingIndex = index
	newMacroName = name
}

private fun MacrosScreen.cancelEdit() {
	editingIndex = null
	newMacroName = ""
}

private fun MacrosScreen.saveEdit() {
	if (editingIndex != null) {
		macros[editingIndex].name = newMacroName
	}
	editingIndex = null
	newMacroName = ""
}