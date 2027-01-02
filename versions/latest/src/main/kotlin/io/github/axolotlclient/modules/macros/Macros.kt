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

package io.github.axolotlclient.modules.macros

import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory
import io.github.axolotlclient.bridge.key.AxoKeybinding
import io.github.axolotlclient.bridge.key.AxoKeys
import io.github.axolotlclient.config.profiles.ProfileAware
import io.github.axolotlclient.imperium.ServerGating
import io.github.axolotlclient.modules.AbstractModule
import io.github.axolotlclient.util.FeatureDisablerCommon
import io.github.axolotlclient.util.Util
import io.github.axolotlclient.util.options.ForceableBooleanOption
import java.nio.file.Path

/**
 * Keybind macros (issue #136 / #129): each macro binds a key to a chat message or `/command`.
 *
 * Macro definitions are persisted to a per-profile JSON file in the client config directory.
 * Enabled macros fire on key press while no screen is open. Consume-click keybinds prevent
 * auto-repeat while held, and a shared rate limiter blocks sends within 500 ms across all macros.
 */
class Macros : AbstractModule(), ProfileAware {
	@JvmField
	val enabled = ForceableBooleanOption("enabled", true)

	private val category = OptionCategory.create("macros")

	private val entries: MutableList<MacroEntry> = mutableListOf()
	private val keybindings: MutableMap<String, AxoKeybinding> = linkedMapOf()
	private val rateLimiter = MacroRateLimiter()

	override fun init() {
		category.add(enabled)
		AxolotlClientCommon.getInstance().getConfig().addCategory(category)
		FeatureDisablerCommon.registerDeniable(MODULE_ID, enabled)

		// Load persisted definitions and register keybinds during init so they exist before
		// MC finalizes keybind registration.
		load()
		for (entry in entries) {
			registerKeybinding(entry)
		}
	}

	override fun lateInit() {
		// Config/profile reload: re-read definitions from disk and register any new keybinds.
		// Keybinds for removed entries remain registered (MC cannot unregister them) but will
		// not fire because no matching entry exists.
		load()
		for (entry in entries) {
			registerKeybinding(entry)
		}
	}

	override fun saveConfig() {
		save()
	}

	override fun reloadConfig() {
		load()
		for (entry in entries) {
			registerKeybinding(entry)
		}
	}

	override fun tick() {
		// Re-evaluated every tick so a mid-session deny stops the very next keybind press.
		ServerGating.enforceQoL(enabled, MODULE_ID, LOCK_REASON_KEY)
	}

	fun getEntries(): List<MacroEntry> = entries.toList()

	fun getEntry(id: String): MacroEntry? = entries.firstOrNull { it.id == id }

	/** Adds a new macro, registers its keybind, persists, and returns it. */
	fun addMacro(action: String = "", enabled: Boolean = true): MacroEntry {
		val entry = MacroEntry(nextId(), action, enabled)
		entries.add(entry)
		registerKeybinding(entry)
		save()
		return entry
	}

	/** Removes a macro by id. The keybind remains registered but becomes inert. */
	fun removeMacro(id: String): Boolean {
		val removed = entries.removeIf { it.id == id }
		if (removed) {
			save()
		}
		return removed
	}

	/** Updates a macro's action/enabled state and persists. */
	fun updateMacro(id: String, action: String? = null, enabled: Boolean? = null): MacroEntry? {
		val entry = entries.firstOrNull { it.id == id } ?: return null
		if (action != null) entry.action = action
		if (enabled != null) entry.enabled = enabled
		save()
		return entry
	}

	/** Path to the per-profile macro definitions file. */
	fun storagePath(): Path = AxolotlClientCommon.resolveProfileConfigFile(MACROS_FILE_NAME)

	/** Loads macro definitions from disk, replacing the in-memory list. */
	fun load() {
		entries.clear()
		entries.addAll(MacroEntry.readFromFile(storagePath()))
	}

	/** Persists current macro definitions to disk. */
	fun save() {
		MacroEntry.writeToFile(storagePath(), entries)
	}

	private fun registerKeybinding(entry: MacroEntry) {
		if (keybindings.containsKey(entry.id)) return
		val binding = AxoKeybinding.create(AxoKeys.KEY_UNKNOWN, "macro_" + entry.id)
		binding.`br$registerOnConsumeClick`(Runnable { fireMacro(entry.id) })
		keybindings[entry.id] = binding
	}

	/**
	 * Fires the macro with [id] if it is enabled, no screen is open, and the rate limiter
	 * allows it. Used as the consume-click callback for the macro's keybind.
	 */
	internal fun fireMacro(id: String) {
		val entry = entries.firstOrNull { it.id == id } ?: return
		if (!entry.enabled) return
		val screenOpen = (client as io.github.axolotlclient.bridge.AxoMinecraftClient).`br$getScreen`() != null
		if (!MacroDispatch.canFire(entry.action, enabled.get(), screenOpen)) return
		if (!rateLimiter.tryConsume(System.currentTimeMillis())) return
		Util.sendChatMessage(entry.action.trim())
	}

	/** Exposed for tests to reset the rate limiter. */
	internal fun resetRateLimiter() {
		rateLimiter.reset()
	}

	private fun nextId(): String {
		var max = 0
		for (entry in entries) {
			val n = entry.id.toIntOrNull()
			if (n != null && n > max) max = n
		}
		for (id in keybindings.keys) {
			val n = id.toIntOrNull()
			if (n != null && n > max) max = n
		}
		return (max + 1).toString()
	}

	companion object {
		const val MODULE_ID: String = "macros"
		const val LOCK_REASON_KEY: String = "imperiumclient.gate.macros"
		const val MACROS_FILE_NAME: String = "macros.json"

		private val Instance = Macros()

		@JvmStatic
		fun getInstance(): Macros = Instance
	}
}
