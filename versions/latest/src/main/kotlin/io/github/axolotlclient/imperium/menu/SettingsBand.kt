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
 * Containment rule for a settings row inside the settings page's scroll band.
 *
 * Row positions are band-relative (see [ImperiumMenuScreen.firstSearchHitRowY]): 0 is the
 * band's top edge, and the band's height is the first value that is no longer drawn. The
 * gametest used to assert only `y >= 0`, which a row below the band still satisfies; this
 * rule is the shared predicate so a unit test can pin the upper bound too (#95).
 *
 * Pure arithmetic, no Minecraft types.
 */
object SettingsBand {
	/** Whether a row whose top is [y] is visible in a band [bandHeight] px tall. */
	@JvmStatic
	fun inView(y: Int, bandHeight: Int): Boolean = y >= 0 && y < bandHeight
}
