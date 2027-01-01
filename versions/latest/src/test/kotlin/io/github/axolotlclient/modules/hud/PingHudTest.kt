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

package io.github.axolotlclient.modules.hud

import io.github.axolotlclient.AxolotlClientConfig.api.util.Color
import io.github.axolotlclient.modules.hud.gui.hud.simple.PingTier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PingHudTest {
	private val low = Color(0xFF00FF00.toInt())
	private val medium = Color(0xFFFFFF00.toInt())
	private val high = Color(0xFFFFA500.toInt())
	private val veryHigh = Color(0xFFFF0000.toInt())

	private fun tier(ping: Int): Color = PingTier.color(ping, low, medium, high, veryHigh)

	@Test
	fun selectsLowTierBelow80() {
		assertEquals(low, tier(0))
		assertEquals(low, tier(42))
		assertEquals(low, tier(79))
	}

	@Test
	fun selectsMediumTierBelow150() {
		assertEquals(medium, tier(80))
		assertEquals(medium, tier(120))
		assertEquals(medium, tier(149))
	}

	@Test
	fun selectsHighTierBelow250() {
		assertEquals(high, tier(150))
		assertEquals(high, tier(200))
		assertEquals(high, tier(249))
	}

	@Test
	fun selectsVeryHighTierAtOrAbove250() {
		assertEquals(veryHigh, tier(250))
		assertEquals(veryHigh, tier(400))
		assertEquals(veryHigh, tier(999))
	}
}
