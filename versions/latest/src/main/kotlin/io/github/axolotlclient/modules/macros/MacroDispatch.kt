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

/**
 * Pure routing decision for macro actions (no Minecraft dependency).
 *
 * Command-prefixed actions (`/...`) route through the command path; everything else routes
 * through the chat path. Blank actions are rejected.
 */
object MacroDispatch {
	enum class Route { COMMAND, CHAT }

	/** Returns the route for [action], or null when the action is null/blank. */
	fun route(action: String?): Route? {
		val trimmed = action?.trim() ?: return null
		if (trimmed.isEmpty()) return null
		return if (trimmed.startsWith("/")) Route.COMMAND else Route.CHAT
	}

	/** The payload to send for the command path (leading slash stripped, trimmed). */
	fun commandPayload(action: String): String = action.trim().removePrefix("/")

	/** The payload to send for the chat path (trimmed). */
	fun chatPayload(action: String): String = action.trim()

	/**
	 * Pure preflight check for firing a macro: module must be enabled, no screen may be open,
	 * and the action must be non-blank.
	 */
	fun canFire(action: String?, moduleEnabled: Boolean, screenOpen: Boolean): Boolean {
		if (!moduleEnabled) return false
		if (screenOpen) return false
		return route(action) != null
	}
}
