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

import io.github.axolotlclient.modules.hud.gui.hud.simple.PlaytimeHud
import io.github.axolotlclient.modules.hud.gui.hud.simple.StopwatchFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TimeHudModulesTest {

	@Test
	fun `stopwatch formats zero as mm ss centiseconds`() {
		assertEquals("00:00.00", StopwatchFormat.formatElapsed(0L))
	}

	@Test
	fun `stopwatch formats subsecond centiseconds`() {
		assertEquals("00:01.50", StopwatchFormat.formatElapsed(1_500_000_000L))
	}

	@Test
	fun `stopwatch formats minutes and seconds under an hour`() {
		assertEquals("01:05.00", StopwatchFormat.formatElapsed(65_000_000_000L))
	}

	@Test
	fun `stopwatch formats hours as h mm ss`() {
		val nanos = (1L * 3600 + 2 * 60 + 3) * 1_000_000_000L
		assertEquals("1:02:03", StopwatchFormat.formatElapsed(nanos))
	}

	@Test
	fun `stopwatch clamps negative to zero`() {
		assertEquals("00:00.00", StopwatchFormat.formatElapsed(-1L))
	}

	@Test
	fun `playtime formats support session durations`() {
		assertEquals("00:00:00", PlaytimeHud.TimeFormat.HH_MM_SS.formatted(0))
		assertEquals("01:23:45", PlaytimeHud.TimeFormat.HH_MM_SS.formatted((1 * 3600 + 23 * 60 + 45) * 1000L))
	}

	@Test
	fun `playtime total format remains stable`() {
		val total = (12 * 3600 + 5 * 60 + 9) * 1000L
		assertEquals("12:05:09", PlaytimeHud.TimeFormat.HH_MM_SS.formatted(total))
		assertEquals("12:05:09", PlaytimeHud.TimeFormat.H_MM_SS.formatted(total))
		assertEquals("725:09", PlaytimeHud.TimeFormat.MM_SS.formatted(total))
	}
}
