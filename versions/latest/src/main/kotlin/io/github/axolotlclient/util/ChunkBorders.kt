/*
 * Copyright © 2025 moehreag <moehreag@gmail.com> & Contributors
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

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientConfigCommon
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.gizmos.Gizmos
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3

/**
 * chunk_borders (Alpine parity): world-space boundary lines for the player's current chunk
 * (16x16 column) and, optionally, the containing region (512x512 grid).
 *
 * 26.3 has a gizmo layer exactly for this ([Gizmos.line] — the same path the
 * vanilla F3+G chunk border debug renderer uses). The lines are emitted into a gizmo
 * collection window opened from Fabric's `LevelRenderEvents.BEFORE_GIZMOS` every
 * frame the option is on, and are drawn on top of the world.
 */
object ChunkBorders {

    /**
     * Blocks per region (32 chunks), used for the optional region border grid.
     */
    const val REGION_SIZE: Int = 512

    private const val REGION_EXTRA_WIDTH = 1.0f

    /** Chunk line width from the `chunk_borders.line_thickness` option (>= 1). */
    @JvmStatic
    fun chunkLineWidth(): Float = maxOf(1.0f, AxolotlClient.config().chunkBorderThickness.get().toFloat())

    /**
     * Opens the module's own per-frame gizmo collection window. `BEFORE_GIZMOS` fires
     * inside `LevelRenderer#submitFeatures` on every frame; without our own window the
     * lines could only ride a debug gizmo mode (F3+G) or another module's window, neither
     * of which is guaranteed in a normal frame.
     */
    @JvmStatic
    fun register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(LevelRenderEvents.BeforeGizmos { context ->
            val minecraft = Minecraft.getInstance()
            if (!AxolotlClient.config().chunkBorders.get() || minecraft.level == null || minecraft.player == null) {
                return@BeforeGizmos
            }
            context.levelRenderer().collectPerFrameRenderThreadGizmos().use { emit() }
        })
    }

    /**
     * Chunk base coordinate of a world block coordinate (works for negatives; the two's
     * complement mask is equivalent to floorDiv/floorMul by 16).
     */
    @JvmStatic
    fun chunkBase(blockCoord: Int): Int {
        return blockCoord and 0xF.inv()
    }

    /**
     * Region base coordinate of a world block coordinate (multiples of 512).
     */
    @JvmStatic
    fun regionBase(blockCoord: Int): Int {
        return blockCoord and (REGION_SIZE - 1).inv()
    }

    @JvmStatic
    fun emit() {
        val minecraft = Minecraft.getInstance()
        if (!AxolotlClient.config().chunkBorders.get() || minecraft.level == null || minecraft.player == null) {
            return
        }
        val level = minecraft.level!!
        val blockX = Mth.floor(minecraft.player!!.x)
        val blockZ = Mth.floor(minecraft.player!!.z)
        // Border box of radius chunks (radius x radius x 16 block cells).
        val radius = AxolotlClient.config().chunkBorderRadius.get()
        val mode = AxolotlClient.config().chunkBorderMode.get()
        val box = computeBox(
            blockX, blockZ, radius,
            AxolotlClient.config().chunkBorderYOffset.get(),
            AxolotlClient.config().chunkBorderLockY.get(),
            AxolotlClient.config().chunkBorderLockYValue.get(),
            level.minY, level.maxY + 1
        )

        emitCell(
            box.baseX, box.baseZ, box.size,
            AxolotlClient.config().chunkBorderColor.get().toInt(), chunkLineWidth(), box.minY, box.maxY, mode
        )

        if (AxolotlClient.config().regionBorders.get()) {
            emitCell(
                regionBase(blockX), regionBase(blockZ), REGION_SIZE,
                AxolotlClient.config().regionBorderColor.get().toInt(), chunkLineWidth() + REGION_EXTRA_WIDTH, box.minY, box.maxY, mode
            )
        }
    }

    /**
     * The border box for a radius in chunks: a square of `radius * 16` blocks centred
     * on the player, with the y range shifted by [yOffset] unless [lockY] pins it to
     * [lockYValue].
     */
    data class ChunkBorderBox(
        val baseX: Int,
        val baseZ: Int,
        val size: Int,
        val minY: Int,
        val maxY: Int
    )

    @JvmStatic
    fun computeBox(blockX: Int, blockZ: Int, radius: Int, yOffset: Int, lockY: Boolean, lockYValue: Int, levelMinY: Int, levelMaxY: Int): ChunkBorderBox {
        val size = radius * 16
        val baseX = chunkBase(blockX) - (radius - 1) * 16
        val baseZ = chunkBase(blockZ) - (radius - 1) * 16
        val minY: Int
        val maxY: Int
        if (lockY) {
            minY = lockYValue
            maxY = lockYValue
        } else {
            minY = levelMinY + yOffset
            maxY = levelMaxY + yOffset
        }
        return ChunkBorderBox(baseX, baseZ, size, minY, maxY)
    }

    /**
     * Draws the vertical pillars and the top/bottom perimeter of a cell whose north-west
     * corner is (`baseX`, `baseZ`) and whose edge length is `size`. The mode picks
     * which of the two groups are drawn: HORIZONTAL (top/bottom perimeter), VERTICAL
     * (the four corner pillars) or BOTH.
     */
    private fun emitCell(baseX: Int, baseZ: Int, size: Int, color: Int, width: Float, minY: Int, maxY: Int, mode: AxolotlClientConfigCommon.ChunkBorderMode) {
        val x1 = baseX
        val z1 = baseZ
        val x2 = baseX + size
        val z2 = baseZ + size

        if (mode != AxolotlClientConfigCommon.ChunkBorderMode.HORIZONTAL) {
            line(x1, minY, z1, x1, maxY, z1, color, width)
            line(x2, minY, z1, x2, maxY, z1, color, width)
            line(x2, minY, z2, x2, maxY, z2, color, width)
            line(x1, minY, z2, x1, maxY, z2, color, width)
        }

        if (mode != AxolotlClientConfigCommon.ChunkBorderMode.VERTICAL) {
            for (y in intArrayOf(minY, maxY)) {
                line(x1, y, z1, x2, y, z1, color, width)
                line(x2, y, z1, x2, y, z2, color, width)
                line(x2, y, z2, x1, y, z2, color, width)
                line(x1, y, z2, x1, y, z1, color, width)
            }
        }
    }

    private fun line(x1: Int, y1: Int, z1: Int, x2: Int, y2: Int, z2: Int, color: Int, width: Float) {
        val gizmo = Gizmos.line(Vec3(x1.toDouble(), y1.toDouble(), z1.toDouble()), Vec3(x2.toDouble(), y2.toDouble(), z2.toDouble()), color, width) ?: return
        // Depth-test the lines unless the see_through option is on.
        if (AxolotlClient.config().chunkBordersSeeThrough.get()) {
            gizmo.setAlwaysOnTop()
        }
    }
}
