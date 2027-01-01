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

package io.github.axolotlclient.util

import io.github.axolotlclient.modules.wecui.WESelectionHolder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RenderCameraWorldGapsTest {

    @Test
    fun chunkBorderBoxRadiusOneUsesSingleChunkCell() {
        val box = ChunkBorders.computeBox(
            blockX = 100, blockZ = 100, radius = 1, yOffset = 0,
            lockY = false, lockYValue = 0, levelMinY = 0, levelMaxY = 100,
        )
        // chunkBase(100) = 96, so a radius of 1 centres on the player's chunk.
        assertEquals(96, box.baseX)
        assertEquals(96, box.baseZ)
        assertEquals(16, box.size)
    }

    @Test
    fun chunkBorderBoxRadiusTwoSpansTwoChunksAcross() {
        val box = ChunkBorders.computeBox(
            blockX = 100, blockZ = 100, radius = 2, yOffset = 0,
            lockY = false, lockYValue = 0, levelMinY = 0, levelMaxY = 100,
        )
        assertEquals(80, box.baseX) // 96 - (2 - 1) * 16
        assertEquals(32, box.size)
    }

    @Test
    fun chunkBorderBoxAppliesYOffset() {
        val box = ChunkBorders.computeBox(
            blockX = 0, blockZ = 0, radius = 1, yOffset = 5,
            lockY = false, lockYValue = 0, levelMinY = 0, levelMaxY = 100,
        )
        assertEquals(5, box.minY)
        assertEquals(105, box.maxY)
    }

    @Test
    fun chunkBorderBoxLockYPinsTheRange() {
        val box = ChunkBorders.computeBox(
            blockX = 0, blockZ = 0, radius = 1, yOffset = 5,
            lockY = true, lockYValue = 64, levelMinY = 0, levelMaxY = 100,
        )
        assertEquals(64, box.minY)
        assertEquals(64, box.maxY)
    }

    @Test
    fun worldEditConvexSelectionParsesPoints() {
        val holder = WESelectionHolder.getInstance()
        holder.handle(false, "s", listOf("convex"))
        assertTrue(holder.hasSelection())
        for (id in listOf("0", "1", "2")) {
            holder.handle(false, "p", listOf(id, "1", "2", "3"))
        }
        assertTrue(holder.isComplete)
        assertEquals(3, holder.convexPoints.size)
    }
}
