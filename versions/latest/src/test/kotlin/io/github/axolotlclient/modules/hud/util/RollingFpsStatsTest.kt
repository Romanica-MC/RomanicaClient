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

class RollingFpsStatsTest {

    @Test
    fun `empty snapshot is zero`() {
        val stats = RollingFpsStats(windowMs = 5000)
        val snap = stats.snapshot(1000)
        assertEquals(0, snap.onePercentLow)
        assertEquals(0, snap.max)
    }

    @Test
    fun `snapshot reports one percent low and max within window`() {
        val stats = RollingFpsStats(windowMs = 5000)
        // 100 samples: 1..100
        for (i in 1..100) {
            stats.sample(i.toLong(), i)
        }
        val snap = stats.snapshot(100)
        assertEquals(100, snap.max)
        // 1% low over 100 sorted values (1..100) -> index 0 = 1
        assertEquals(1, snap.onePercentLow)
    }

    @Test
    fun `samples outside window are pruned`() {
        val stats = RollingFpsStats(windowMs = 5000)
        stats.sample(0, 10)
        stats.sample(2000, 20)
        stats.sample(6001, 30) // cutoff is 1001, so sample at 0 is pruned but 2000 remains
        val snap = stats.snapshot(6001)
        assertEquals(30, snap.max)
        assertEquals(20, snap.onePercentLow)
    }

    @Test
    fun `snapshot prunes by now`() {
        val stats = RollingFpsStats(windowMs = 5000)
        stats.sample(0, 10)
        stats.sample(1000, 20)
        val snap = stats.snapshot(7000)
        assertEquals(0, snap.max)
        assertEquals(0, snap.onePercentLow)
    }
}
