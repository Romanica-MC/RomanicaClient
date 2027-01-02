/*
 * Copyright © 2024 moehreag <moehreag@gmail.com> & Contributors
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

package io.github.axolotlclient.modules.hud

import io.github.axolotlclient.modules.hud.gui.hud.simple.TpsEstimator
import io.github.axolotlclient.modules.hud.gui.hud.simple.TpsSample
import io.github.axolotlclient.modules.hud.gui.hud.simple.TpsTier
import io.github.axolotlclient.modules.hud.gui.hud.simple.TpsWindow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TPSHudTest {

	@Test
	fun estimateTpsFromSingleDelta() {
		// 20 ticks in 1000ms => 20 TPS
		assertEquals(20.0, TpsEstimator.estimateTps(20, 1000.0), 0.0001)
		// 10 ticks in 1000ms => 10 TPS
		assertEquals(10.0, TpsEstimator.estimateTps(10, 1000.0), 0.0001)
	}

	@Test
	fun estimateTpsClampsToRange() {
		// Very fast updates should clamp to 20
		assertEquals(20.0, TpsEstimator.estimateTps(20, 500.0), 0.0001)
		// Negative/invalid should be rejected
		assertEquals(-1.0, TpsEstimator.estimateTps(0, 1000.0), 0.0001)
		assertEquals(-1.0, TpsEstimator.estimateTps(20, 0.0), 0.0001)
	}

	@Test
	fun estimateTpsWindowUsesSumOfSamples() {
		val samples = listOf(
			TpsSample(20, 1000.0),
			TpsSample(20, 1000.0),
			TpsSample(20, 1000.0),
			TpsSample(20, 1000.0),
			TpsSample(20, 1000.0),
		)
		assertEquals(20.0, TpsEstimator.estimateTpsWindow(samples), 0.0001)

		// Mixed window: total 60 ticks over 4000ms = 15 TPS
		val mixed = listOf(
			TpsSample(20, 1000.0),
			TpsSample(20, 2000.0),
			TpsSample(20, 1000.0),
		)
		assertEquals(15.0, TpsEstimator.estimateTpsWindow(mixed), 0.0001)
	}

	@Test
	fun estimateTpsWindowIgnoresInvalidSamples() {
		val samples = listOf(
			TpsSample(20, 1000.0),
			TpsSample(0, 1000.0),
			TpsSample(20, 0.0),
		)
		assertEquals(20.0, TpsEstimator.estimateTpsWindow(samples), 0.0001)
		assertEquals(-1.0, TpsEstimator.estimateTpsWindow(emptyList()), 0.0001)
	}

	@Test
	fun windowNeedsTwoPacketsBeforeEstimate() {
		val window = TpsWindow(maxSamples = 5)
		// First packet establishes baseline only
		val first = window.onTimeUpdate(ticks = 100L, nowNano = 0L)
		assertEquals(-1.0, first, 0.0001)
		assertEquals(1, window.packetsReceived())

		// Second packet yields first estimate
		val second = window.onTimeUpdate(ticks = 120L, nowNano = 1_000_000_000L)
		assertEquals(20.0, second, 0.0001)
		assertEquals(2, window.packetsReceived())
	}

	@Test
	fun windowRollsOverLastFiveSamples() {
		val window = TpsWindow(maxSamples = 5)
		window.onTimeUpdate(ticks = 0L, nowNano = 0L) // baseline

		// 5 good samples at 20 TPS
		for (i in 1..5) {
			window.onTimeUpdate(ticks = i * 20L, nowNano = i * 1_000_000_000L)
		}
		assertEquals(5, window.samples().size)
		assertEquals(20.0, TpsEstimator.estimateTpsWindow(window.samples()), 0.0001)

		// Add 5 lagging samples (10 TPS). Window should keep only these last 5.
		for (i in 6..10) {
			window.onTimeUpdate(ticks = i * 20L, nowNano = (5L + (i - 5) * 2L) * 1_000_000_000L)
		}
		assertEquals(5, window.samples().size)
		assertEquals(10.0, TpsEstimator.estimateTpsWindow(window.samples()), 0.0001)
	}

	@Test
	fun tpsTierThresholds() {
		assertEquals(TpsTier.HIGH, TpsEstimator.tpsTier(20.0))
		assertEquals(TpsTier.HIGH, TpsEstimator.tpsTier(19.5))
		assertEquals(TpsTier.MEDIUM, TpsEstimator.tpsTier(19.49))
		assertEquals(TpsTier.MEDIUM, TpsEstimator.tpsTier(17.0))
		assertEquals(TpsTier.LOW, TpsEstimator.tpsTier(16.99))
		assertEquals(TpsTier.LOW, TpsEstimator.tpsTier(14.0))
		assertEquals(TpsTier.CRITICAL, TpsEstimator.tpsTier(13.99))
		assertEquals(TpsTier.CRITICAL, TpsEstimator.tpsTier(0.0))
	}

	@Test
	fun clampTpsBounds() {
		assertEquals(20.0, TpsEstimator.clampTps(25.0), 0.0001)
		assertEquals(0.0, TpsEstimator.clampTps(-1.0), 0.0001)
		assertEquals(15.5, TpsEstimator.clampTps(15.5), 0.0001)
	}
}
