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

/**
 * Pure menu metric constants, extracted from [ImperiumMenuScreen] so unit tests can pin
 * the readability rules (#172) without constructing a screen: setting rows are at least
 * the 20 GUI px floor at GUI scale 2.
 */
object MenuMetrics {
	/** v3/legacy settings rows: 22 GUI px at GUI scale 2 (the spec minimum is 20 px). */
	const val SETTINGS_ROW_HEIGHT_PX = 22

	/** The readability floor from issue #172: a settings row must be at least 20 GUI px. */
	const val SETTINGS_ROW_MIN_HEIGHT_PX = 20
}
