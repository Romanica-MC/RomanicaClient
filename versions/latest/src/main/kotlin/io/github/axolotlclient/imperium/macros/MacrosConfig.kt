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

import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.StringOption

/**
 * Config surface of the macros system. One category, one master toggle and one keybind option.
 *
 * - `macros` — master toggle (named after the category so the menu's card picks it up as the switch).
 * - `macro.1` .. `macro.16` — the sixteen macro slots. Each value is a keybind string
 *   (e.g. "key.keyboard.foo") or empty for unused slots.
 */
object MacrosConfig {

	const val SLOT_COUNT = 16

	@JvmField
	val category = OptionCategory.create("macros")

	/** Named after the category: the menu's findToggle picks this up as the module switch. */
	@JvmField
	val macros = BooleanOption("macros", true)

	private val slots = buildSlots()

	private fun buildSlots(): List<StringOption> {
		val defaults = ArrayList<StringOption>(SLOT_COUNT)
		for (i in 0 until SLOT_COUNT) {
			defaults.add(StringOption("macro." + (i + 1), ""))
		}
		return defaults
	}

	init {
		category.add(macros)
		for (slot in slots) {
			category.add(slot)
		}
	}

	/** The raw slot values in order (slot 1 first). */
	@JvmStatic
	fun slotValues(): MutableList<String> {
		val values = ArrayList<String>(SLOT_COUNT)
		for (slot in slots) {
			values.add(slot.get())
		}
		return values
	}

	/** Writes slot `slot` (1-based); used by tests to pin deterministic state. */
	@JvmStatic
	fun setSlot(slot: Int, value: String) {
		slots[slot - 1].set(value)
	}
}