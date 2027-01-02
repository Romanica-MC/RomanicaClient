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

import io.github.axolotlclient.modules.hud.gui.hud.simple.SpeedEstimator
import io.github.axolotlclient.modules.hud.gui.hud.simple.SpeedUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.text.DecimalFormat

class SpeedHudTest {
	private val fmt = DecimalFormat("#0.00")

	@Test
	fun averageSpeedEmptyIsZero() {
		assertEquals(0.0, SpeedEstimator.averageSpeed(emptyList()), 0.0001)
	}

	@Test
	fun averageSpeedAveragesSamples() {
		assertEquals(0.2, SpeedEstimator.averageSpeed(listOf(0.1, 0.2, 0.3)), 0.0001)
	}

	@Test
	fun pushSampleKeepsLastWindow() {
		val samples = ArrayDeque<Double>()
		for (i in 1..12) {
			SpeedEstimator.pushSample(samples, i.toDouble(), 10)
		}
		assertEquals(10, samples.size)
		assertEquals(listOf(3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0, 12.0), samples.toList())
	}

	@Test
	fun speedPerSecondConvertsUnits() {
		// 1 block/tick = 20 blocks/s = 72 km/h = 44.7387 mph
		assertEquals(20.0, SpeedEstimator.speedPerSecond(1.0, SpeedUnit.BPS.perTickToUnit), 0.0001)
		assertEquals(20.0, SpeedEstimator.speedPerSecond(1.0, SpeedUnit.MPS.perTickToUnit), 0.0001)
		assertEquals(72.0, SpeedEstimator.speedPerSecond(1.0, SpeedUnit.KMH.perTickToUnit), 0.0001)
		assertEquals(44.7387, SpeedEstimator.speedPerSecond(1.0, SpeedUnit.MPH.perTickToUnit), 0.0001)
	}

	@Test
	fun formatSpeedUsesUnit() {
		assertEquals(fmt.format(20.0), SpeedEstimator.formatSpeed(1.0, SpeedUnit.BPS.perTickToUnit, fmt))
		assertEquals(fmt.format(72.0), SpeedEstimator.formatSpeed(1.0, SpeedUnit.KMH.perTickToUnit, fmt))
	}

	@Test
	fun averageOverTenTickWindow() {
		val samples = ArrayDeque<Double>()
		// simulate 10 ticks of varying speed, average should be stable
		val values = listOf(0.1, 0.2, 0.2, 0.1, 0.3, 0.2, 0.2, 0.1, 0.2, 0.2)
		for (v in values) {
			SpeedEstimator.pushSample(samples, v, SpeedEstimator.SAMPLE_WINDOW)
		}
		assertEquals(10, samples.size)
		assertEquals(0.18, SpeedEstimator.averageSpeed(samples), 0.0001)
	}
}
