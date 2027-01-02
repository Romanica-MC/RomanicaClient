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

package io.github.axolotlclient.imperium.menu

import java.util.regex.Pattern

/**
 * Server-status parsing for the v4 title screen (issue #213). Kept free of Minecraft types so
 * the offline/unreachable fallback can be unit-tested: any missing, failed or malformed body
 * returns null, and the Play button then shows no player-count line (plain "Play", never a
 * placeholder number).
 */
object TitleStatus {

	private val ONLINE = Pattern.compile(""""online"\s*:\s*(\d+)""")
	private val MAX = Pattern.compile(""""max"\s*:\s*(\d+)""")

	/** Reads `players.online` / `players.max` out of the status JSON, or null if unavailable. */
	@JvmStatic
	fun playerCountLine(body: String?): String? {
		if (body == null) return null
		val online = regexGroup(body, ONLINE) ?: return null
		val max = regexGroup(body, MAX) ?: return online
		return "$online / $max"
	}

	private fun regexGroup(body: String, pattern: Pattern): String? {
		val matcher = pattern.matcher(body)
		return if (matcher.find()) matcher.group(1) else null
	}
}
