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
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Nether/Overworld coordinate readout: only X and Z convert, Y is the same height in both dimensions. */
class DimensionCoordinatesTest {

    @Test
    fun fromOverworldToNether() {
        val nether = DimensionCoordinates.convert(Vec3(16.0, 64.0, -32.0), 1 / 8f)
        assertEquals(2.0, nether.x, 1e-9)
        assertEquals(64.0, nether.y, 1e-9)
        assertEquals(-4.0, nether.z, 1e-9)
    }

    @Test
    fun fromNetherToOverworld() {
        val overworld = DimensionCoordinates.convert(Vec3(2.0, 70.0, -4.0), 8f)
        assertEquals(16.0, overworld.x, 1e-9)
        assertEquals(70.0, overworld.y, 1e-9)
        assertEquals(-32.0, overworld.z, 1e-9)
    }
}
