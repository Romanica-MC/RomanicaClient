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

import io.github.axolotlclient.modules.hud.gui.hud.simple.StopwatchFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StopwatchHudFormatTest {

	@Test
	fun `formats zero as mm ss centiseconds`() {
		assertEquals("00:00.00", StopwatchFormat.formatElapsedNanos(0L))
	}

	@Test
	fun `formats sub-minute values as mm ss SS`() {
		assertEquals("00:01.23", StopwatchFormat.formatElapsedNanos(1_230_000_000L))
		assertEquals("00:59.99", StopwatchFormat.formatElapsedNanos(59_990_000_000L))
	}

	@Test
	fun `formats minutes under one hour as mm ss SS`() {
		assertEquals("01:00.00", StopwatchFormat.formatElapsedNanos(60_000_000_000L))
		assertEquals("12:34.56", StopwatchFormat.formatElapsedNanos((12 * 60 + 34) * 1_000_000_000L + 560_000_000L))
		assertEquals("59:59.99", StopwatchFormat.formatElapsedNanos((59 * 60 + 59) * 1_000_000_000L + 990_000_000L))
	}

	@Test
	fun `switches to h mm ss at one hour`() {
		assertEquals("1:00:00", StopwatchFormat.formatElapsedNanos(3_600_000_000_000L))
		assertEquals("1:02:03", StopwatchFormat.formatElapsedNanos((1 * 3600 + 2 * 60 + 3) * 1_000_000_000L))
		assertEquals("12:34:56", StopwatchFormat.formatElapsedNanos((12 * 3600 + 34 * 60 + 56) * 1_000_000_000L))
	}

	@Test
	fun `clamps negative values to zero`() {
		assertEquals("00:00.00", StopwatchFormat.formatElapsedNanos(-1L))
		assertEquals("00:00.00", StopwatchFormat.formatElapsedNanos(Long.MIN_VALUE))
	}
}
