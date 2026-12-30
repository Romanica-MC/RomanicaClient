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

import com.mojang.blaze3d.platform.InputConstants
import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.StringOption
import io.github.axolotlclient.bridge.key.AxoKeybinding
import io.github.axolotlclient.bridge.key.AxoKeys
import io.github.axolotlclient.imperium.macros.MacroDispatcher.Result
import io.github.axolotlclient.modules.AbstractModule
import io.github.axolotlclient.util.FeatureDisablerCommon
import io.github.axolotlclient.util.Util
import io.github.axolotlclient.util.options.ForceableBooleanOption
import net.minecraft.client.KeyMapping

/**
 * Macros module (issue #136): macro slots, each with a persisted action string, keybind,
 * and enabled/defined flags. An enabled macro fires its action on the key's press edge
 * (consumeClick), never on auto-repeat, routing `/`-prefixed actions through the command
 * path and other actions through chat, subject to [MacroRateLimiter].
 */
class Macros : AbstractModule() {
	@JvmField
	val enabled = ForceableBooleanOption("enabled", true)

	private val category = OptionCategory.create("macros")

	private val actionOptions = ArrayList<StringOption>(SLOT_COUNT)
	private val enabledOptions = ArrayList<BooleanOption>(SLOT_COUNT)
	private val definedOptions = ArrayList<BooleanOption>(SLOT_COUNT)
	private val keybinds = arrayOfNulls<AxoKeybinding>(SLOT_COUNT)

	val rateLimiter = MacroRateLimiter()
	private val dispatcher = MacroDispatcher(rateLimiter)

	val actions: List<StringOption>
		get() = actionOptions

	override fun init() {
		category.add(enabled)
		for (i in 0 until SLOT_COUNT) {
			val option = StringOption("macro_${i + 1}", "")
			actionOptions.add(option)
			category.add(option)

			val slotEnabled = BooleanOption("macro_${i + 1}_enabled", true)
			enabledOptions.add(slotEnabled)
			category.add(slotEnabled)

			// Presence marker for the Macros screen. Default false; migrated for existing
			// #136 configs in migrateDefinedSlots() (action non-empty => defined).
			val defined = BooleanOption("macro_${i + 1}_defined", false)
			definedOptions.add(defined)
			category.add(defined)

			val keybind = AxoKeybinding.create(AxoKeys.KEY_UNKNOWN, "macro_${i + 1}")
			keybinds[i] = keybind
			val slot = i
			keybind.`br$registerOnConsumeClick`(Runnable { this.fire(slot) })
		}
		AxolotlClientCommon.getInstance().getConfig().addCategory(category)

		FeatureDisablerCommon.registerDeniable(MODULE_ID, enabled)
	}

	/**
	 * Backward-compat migration for configs created by #136 (no _defined options): any slot
	 * with a configured action is treated as present so existing macros remain visible.
	 */
	fun migrateDefinedSlots() {
		for (i in actionOptions.indices) {
			if (!definedOptions[i].get() && !actionOptions[i].get().isNullOrBlank()) {
				definedOptions[i].set(true)
			}
		}
	}

	/**
	 * Fires the macro in [slot] (0-based) if it is enabled and a player is in a world
	 * with no screen open. Uses the press-edge keybind path, so holding the key does
	 * not auto-repeat.
	 */
	fun fire(slot: Int) {
		if (slot !in actionOptions.indices) return
		if (!enabled.get()) return
		if (!enabledOptions[slot].get()) return
		if (client.player == null) return
		if (client.gui?.screen() != null) return
		val action = actionOptions[slot].get()?.trim() ?: ""
		if (action.isEmpty()) return
		dispatcher.dispatch(
			action,
			commandPath = { cmd ->
				try {
					client.player?.connection?.sendCommand(cmd)
				} catch (t: Throwable) {
					AxolotlClientCommon.getInstance().logger.warn("Macro command failed", t)
				}
			},
			chatPath = { msg ->
				try {
					Util.sendChatMessage(msg)
				} catch (t: Throwable) {
					AxolotlClientCommon.getInstance().logger.warn("Macro chat failed", t)
				}
			}
		)
	}

	fun slotCount(): Int = SLOT_COUNT

	fun actionOption(slot: Int): StringOption = actionOptions[slot]

	fun enabledOption(slot: Int): BooleanOption = enabledOptions[slot]

	fun definedOption(slot: Int): BooleanOption = definedOptions[slot]

	fun keybind(slot: Int): AxoKeybinding? = keybinds.getOrNull(slot)

	fun isPresent(slot: Int): Boolean {
		if (slot !in actionOptions.indices) return false
		return definedOptions[slot].get() || !actionOptions[slot].get().isNullOrBlank() || isKeyBound(slot)
	}

	fun presentSlots(): List<Int> {
		val out = ArrayList<Int>()
		for (i in actionOptions.indices) {
			if (isPresent(i)) out.add(i)
		}
		return out
	}

	/** Marks the first not-present slot as defined and returns it, or -1 if full. */
	fun addSlot(): Int {
		for (i in actionOptions.indices) {
			if (!isPresent(i)) {
				definedOptions[i].set(true)
				enabledOptions[i].set(true)
				if (actionOptions[i].get() == null) actionOptions[i].set("")
				return i
			}
		}
		return -1
	}

	/** Clears a slot and marks it not present. */
	fun deleteSlot(slot: Int) {
		if (slot !in actionOptions.indices) return
		actionOptions[slot].set("")
		enabledOptions[slot].set(true)
		definedOptions[slot].set(false)
		unbindKey(slot)
	}

	fun isKeyBound(slot: Int): Boolean {
		val km = keybinds.getOrNull(slot) as? KeyMapping ?: return false
		return !km.isUnbound
	}

	fun unbindKey(slot: Int) {
		val km = keybinds.getOrNull(slot) as? KeyMapping ?: return
		km.setKey(InputConstants.UNKNOWN)
		KeyMapping.resetMapping()
	}

	fun setBoundKey(slot: Int, key: InputConstants.Key) {
		val km = keybinds.getOrNull(slot) as? KeyMapping ?: return
		km.setKey(key)
		KeyMapping.resetMapping()
	}

	fun keyLabel(slot: Int): String {
		val km = keybinds.getOrNull(slot) as? KeyMapping ?: return ""
		return km.translatedKeyMessage.string
	}

	companion object {
		const val SLOT_COUNT = 8
		const val MODULE_ID: String = "macros"
		const val LOCK_REASON_KEY: String = "imperiumclient.gate.macros"

		private val Instance = Macros()

		@JvmStatic
		fun getInstance(): Macros = Instance
	}
}
