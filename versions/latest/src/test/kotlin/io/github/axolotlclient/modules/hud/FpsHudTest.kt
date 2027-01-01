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

import io.github.axolotlclient.modules.hud.gui.hud.simple.FpsFormatter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FpsHudTest {

	@Test
	fun formatsPlainFpsWhenMinMaxDisabled() {
		assertEquals("60 FPS", FpsFormatter.format(60, intArrayOf(60), 1, false))
	}

	@Test
	fun formatsMinMaxOverWindow() {
		val samples = intArrayOf(60, 58, 120, 75, 62)
		assertEquals("60 FPS (58 1% low / 120 max)", FpsFormatter.format(60, samples, 5, true))
	}

	@Test
	fun usesOnlyFilledSamples() {
		val samples = intArrayOf(90, 45, 0, 0, 0)
		assertEquals("45 FPS (45 1% low / 90 max)", FpsFormatter.format(45, samples, 2, true))
	}

	@Test
	fun handlesSingleSampleWindow() {
		assertEquals("144 FPS (144 1% low / 144 max)", FpsFormatter.format(144, intArrayOf(144), 1, true))
	}

	@Test
	fun fallsBackToPlainWhenNoSamples() {
		assertEquals("0 FPS", FpsFormatter.format(0, intArrayOf(), 0, true))
	}
}
