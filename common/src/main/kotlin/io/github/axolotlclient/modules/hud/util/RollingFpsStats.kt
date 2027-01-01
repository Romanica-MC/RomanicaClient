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

/**
 * Rolling FPS samples over a time window. Used by FPSHud to compute 1% low and max.
 */
class RollingFpsStats(private val windowMs: Long = 5000L) {
    private val samples = ArrayDeque<Sample>()

    fun sample(nowMs: Long, fps: Int) {
        samples.addLast(Sample(nowMs, fps))
        prune(nowMs)
    }

    fun snapshot(nowMs: Long): Snapshot {
        prune(nowMs)
        if (samples.isEmpty()) return Snapshot(onePercentLow = 0, max = 0)
        val values = IntArray(samples.size)
        var i = 0
        var max = Int.MIN_VALUE
        for (s in samples) {
            values[i++] = s.fps
            if (s.fps > max) max = s.fps
        }
        values.sort()
        val idx = ((values.size - 1) * 0.01).toInt().coerceIn(0, values.size - 1)
        return Snapshot(onePercentLow = values[idx], max = max)
    }

    private fun prune(nowMs: Long) {
        val cutoff = nowMs - windowMs
        while (samples.isNotEmpty() && samples.first().timeMs < cutoff) {
            samples.removeFirst()
        }
    }

    private data class Sample(val timeMs: Long, val fps: Int)

    data class Snapshot(val onePercentLow: Int, val max: Int)
}
