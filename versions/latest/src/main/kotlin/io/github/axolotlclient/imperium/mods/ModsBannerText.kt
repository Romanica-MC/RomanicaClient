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

package io.github.axolotlclient.imperium.mods

/** Lang keys for the Mods banner (issue #234), kept together so tests can pin the selection rule. */
object ModsBannerText {
	const val TITLE = "imperium.mods.banner.title"
	const val GUIDE = "imperium.mods.banner.guide"
	const val OPEN_FOLDER = "imperium.mods.banner.open_folder"
	const val PROBLEMS_NONE = "imperium.mods.banner.problems.none"
	const val PROBLEMS_ONE = "imperium.mods.banner.problems.one"
	const val PROBLEMS_MANY = "imperium.mods.banner.problems.many"
	const val FOLDER_ERROR_TITLE = "imperium.mods.folder.error.title"
	const val FOLDER_ERROR_DESC = "imperium.mods.folder.error.desc"

	/** The singular/plural key for [count]; [PROBLEMS_MANY] takes the count as `%s`. */
	@JvmStatic
	fun problemKey(count: Int): String = when {
		count <= 0 -> PROBLEMS_NONE
		count == 1 -> PROBLEMS_ONE
		else -> PROBLEMS_MANY
	}
}
