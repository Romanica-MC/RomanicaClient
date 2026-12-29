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

package io.github.axolotlclient.imperium.toasts

import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.util.notifications.Notifications

/**
 * Pure helper for the "module toggled" toast (issue #156 / #153): maps a boolean option's
 * state to the title/body translation keys a status toast should show.
 *
 * [bodyKey], [keys] and [toggle] carry no Minecraft state so the toggle decision is
 * unit-testable headless. [show] is the thin runtime bridge that forwards the keys to
 * [Notifications].
 */
object ModuleToggleToast {

	const val ENABLED_KEY = "imperium.toast.enabled"
	const val DISABLED_KEY = "imperium.toast.disabled"

	/** Immutable toast content: the module name key (title) and the state key (body). */
	data class Content(val titleKey: String, val bodyKey: String)

	/** The body key for a boolean state: [ENABLED_KEY] when on, [DISABLED_KEY] when off. */
	fun bodyKey(enabled: Boolean): String = if (enabled) ENABLED_KEY else DISABLED_KEY

	/** Toast content for [moduleNameKey] in the given [enabled] state. */
	fun keys(moduleNameKey: String, enabled: Boolean): Content = Content(moduleNameKey, bodyKey(enabled))

	/**
	 * Toggles [option], reads its new state, and returns the matching toast content.
	 * The post-toggle read (not the pre-toggle value) is the source of truth, so the
	 * toast always reflects the actual state.
	 */
	fun toggle(moduleNameKey: String, option: BooleanOption): Content {
		option.toggle()
		return keys(moduleNameKey, option.get())
	}

	/** Shows [content] as a status toast. Runtime-only; not called by unit tests. */
	fun show(content: Content) {
		Notifications.getInstance().addStatus(content.titleKey, content.bodyKey)
	}
}
