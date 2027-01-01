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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ModsFilterBarLayoutTest {

    @Test
    fun searchSpansBarAndChipsSitBelow() {
        val layout = ModsFilterBarLayout.compute(10, 40, 403, intArrayOf(36, 58, 62, 96))
        assertEquals(10, layout.searchBounds[0])
        assertEquals(40, layout.searchBounds[1])
        assertEquals(403, layout.searchBounds[2])
        assertEquals(ModsFilterBarLayout.SEARCH_H, layout.searchBounds[3])
        val first = layout.chipBoundsAt(0)
        assertEquals(10, first[0])
        assertEquals(40 + ModsFilterBarLayout.SEARCH_H + ModsFilterBarLayout.ROW_GAP, first[1])
        assertEquals(ModsFilterBarLayout.CHIP_H, first[3])
        // All four chips fit on one row at this width.
        assertEquals(first[1], layout.chipBoundsAt(3)[1])
        assertEquals(first[1] + ModsFilterBarLayout.CHIP_H, layout.bottom)
    }

    @Test
    fun chipsWrapAtNarrowWidth() {
        val layout = ModsFilterBarLayout.compute(12, 40, 260, intArrayOf(36, 58, 62, 96))
        val first = layout.chipBoundsAt(0)
        val last = layout.chipBoundsAt(3)
        assertEquals(first[1], layout.chipBoundsAt(1)[1])
        assertTrue(last[1] > first[1], "fourth chip must wrap to a second row")
        assertEquals(12, last[0])
        for (i in 0..3) {
            val b = layout.chipBoundsAt(i)
            assertTrue(b[0] >= 12 && b[0] + b[2] <= 12 + 260, "chip $i must stay inside the bar")
        }
        assertTrue(layout.bottom <= 40 + ModsFilterBarLayout.SEARCH_H + ModsFilterBarLayout.ROW_GAP +
            ModsFilterBarLayout.CHIP_H * 2 + ModsFilterBarLayout.ROW_GAP)
    }

    @Test
    fun chipWiderThanBarIsClamped() {
        val layout = ModsFilterBarLayout.compute(0, 0, 50, intArrayOf(200))
        val b = layout.chipBoundsAt(0)
        assertEquals(0, b[0])
        assertEquals(50, b[2])
        assertEquals(0, layout.chipBoundsAt(1).size)
        assertEquals(0, layout.chipBoundsAt(-1).size)
    }
}
