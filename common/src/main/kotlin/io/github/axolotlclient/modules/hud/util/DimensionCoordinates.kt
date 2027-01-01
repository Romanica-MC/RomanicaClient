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

package io.github.axolotlclient.modules.hud.util

import io.github.axolotlclient.bridge.math.Vec3

/**
 * Position shown next to the coordinates HUD for the other dimension
 * (Alpine `show_nether_conversions`). X and Z scale by [convert]'s factor
 * (x8 going to the Nether, /8 coming back); Y is the same height in both
 * dimensions.
 */
object DimensionCoordinates {
    @JvmStatic
    fun convert(pos: Vec3, factor: Float): Vec3 = Vec3(pos.x * factor, pos.y, pos.z * factor)
}
