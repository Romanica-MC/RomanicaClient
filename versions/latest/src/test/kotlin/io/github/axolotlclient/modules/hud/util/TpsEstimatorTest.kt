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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TpsEstimatorTest {

    @Test
    fun `needs two packets before estimating`() {
        val est = TpsEstimator(windowPackets = 5)
        assertNull(est.sample(0, 0))
        val tps = est.sample(20, 1_000_000_000L)
        assertEquals(20.0, tps!!, 0.001)
    }

    @Test
    fun `computes tps over rolling window`() {
        val est = TpsEstimator(windowPackets = 5)
        // 20 ticks per second over 1 second intervals
        est.sample(0, 0L)
        est.sample(20, 1_000_000_000L)
        est.sample(40, 2_000_000_000L)
        val tps = est.sample(60, 3_000_000_000L)
        assertEquals(20.0, tps!!, 0.001)
    }

    @Test
    fun `clamps to 20`() {
        val est = TpsEstimator(windowPackets = 5)
        est.sample(0, 0L)
        // 40 ticks in 1 second would be 40 TPS, clamp to 20
        val tps = est.sample(40, 1_000_000_000L)
        assertEquals(20.0, tps!!, 0.001)
    }

    @Test
    fun `handles lagging server and clamps low values`() {
        val est = TpsEstimator(windowPackets = 5)
        est.sample(0, 0L)
        // 10 ticks in 2 seconds = 5 TPS
        val tps = est.sample(10, 2_000_000_000L)
        assertEquals(5.0, tps!!, 0.001)
    }

    @Test
    fun `rolling window drops old samples`() {
        val est = TpsEstimator(windowPackets = 2)
        est.sample(0, 0L)
        est.sample(10, 1_000_000_000L) // 10 tps in this interval
        est.sample(30, 2_000_000_000L) // 20 tps in this interval
        // window of 2 packets means keep last 3 samples: (0,0),(10,1s),(30,2s) then drop oldest when 4th comes
        val tps = est.sample(50, 3_000_000_000L)
        // now window holds (10,1s),(30,2s),(50,3s) => delta 40 ticks over 2s = 20 tps
        assertEquals(20.0, tps!!, 0.001)
    }

    @Test
    fun `reset clears state`() {
        val est = TpsEstimator(windowPackets = 5)
        est.sample(0, 0L)
        est.sample(20, 1_000_000_000L)
        est.reset()
        assertNull(est.sample(40, 2_000_000_000L))
    }
}
