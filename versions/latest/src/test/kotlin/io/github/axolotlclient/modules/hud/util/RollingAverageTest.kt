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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RollingAverageTest {

    @Test
    fun `averages over the window`() {
        val avg = RollingAverage(window = 3)
        assertEquals(1.0, avg.add(1.0), 0.0001)
        assertEquals(1.5, avg.add(2.0), 0.0001)
        assertEquals(2.0, avg.add(3.0), 0.0001)
        // window full: drops 1.0
        assertEquals(3.0, avg.add(4.0), 0.0001)
    }

    @Test
    fun `reset clears samples`() {
        val avg = RollingAverage(window = 10)
        avg.add(10.0)
        avg.add(20.0)
        avg.reset()
        assertEquals(5.0, avg.add(5.0), 0.0001)
    }
}
