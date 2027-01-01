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

import kotlin.math.max
import kotlin.math.min

/**
 * Estimates server TPS from world-time update packets.
 *
 * Uses a rolling window of the last [windowPackets] packet intervals.
 * Formula: 20 * deltaGameTime / deltaSeconds, clamped to [0, 20].
 */
class TpsEstimator(private val windowPackets: Int = 5) {
    private val samples = ArrayDeque<Sample>()

    fun sample(gameTimeTicks: Long, nanoTime: Long): Double? {
        samples.addLast(Sample(gameTimeTicks, nanoTime))
        while (samples.size > windowPackets + 1) {
            samples.removeFirst()
        }
        if (samples.size < 2) return null
        val first = samples.first()
        val last = samples.last()
        val deltaTicks = (last.gameTimeTicks - first.gameTimeTicks).toDouble()
        val deltaSeconds = (last.nanoTime - first.nanoTime).toDouble() / 1_000_000_000.0
        if (deltaSeconds <= 0.0 || deltaTicks <= 0.0) return null
        val tps = deltaTicks / deltaSeconds
        return min(20.0, max(0.0, tps))
    }

    fun reset() {
        samples.clear()
    }

    private data class Sample(val gameTimeTicks: Long, val nanoTime: Long)
}
