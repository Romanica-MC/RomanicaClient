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

package io.github.axolotlclient.util.options

import io.github.axolotlclient.AxolotlClientConfig.impl.options.EnumOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.OptionBase

/**
 * An enum option whose effective value can be pinned to the default by a feature outside
 * the player's control (the enum twin of [ForceableBooleanOption]). While [isForceOff] is
 * set, [get] returns the default value and the tooltip explains the reason; the chosen
 * value is kept untouched so clearing the force restores it.
 *
 * Unlike the forceable boolean, no dedicated widget exists: the option keeps the regular
 * enum widget ("enum"), which shows the forced default while the tooltip carries the
 * reason. The reason is a translation key, stored raw like the server-gating locks do.
 */
class ForceableEnumOption<T> : EnumOption<T> {
	constructor(name: String, clazz: Class<T>, defaultValue: T) : super(name, clazz, defaultValue)

	constructor(name: String, clazz: Class<T>, defaultValue: T, changeListener: OptionBase.ChangeListener<T>) :
			super(name, clazz, defaultValue, changeListener)

	var isForceOff: Boolean = false
		private set
	var reason: String? = null
		private set

	override fun get(): T = if (isForceOff) getDefault() else super.get()!!

	fun setForceOff(value: Boolean, reason: String) {
		isForceOff = value
		this.reason = reason
	}

	override fun getTooltip(): String? = if (isForceOff) reason else super.getTooltip()
}
