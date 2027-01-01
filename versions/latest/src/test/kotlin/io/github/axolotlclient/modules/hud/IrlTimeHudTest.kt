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

import java.time.LocalDateTime
import java.time.Month

import io.github.axolotlclient.modules.hud.gui.hud.simple.IrlTimeFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class IrlTimeHudTest {
	private val sampleTime: LocalDateTime = LocalDateTime.of(2020, Month.AUGUST, 22, 14, 28, 32)

	@Test
	fun formats24Hour() {
		assertEquals("14:28", IrlTimeFormat.formatTime(IrlTimeFormat.H24, false, sampleTime))
	}

	@Test
	fun formats12Hour() {
		assertEquals("02:28 PM", IrlTimeFormat.formatTime(IrlTimeFormat.H12, false, sampleTime))
	}

	@Test
	fun formats12HourWithSeconds() {
		assertEquals("02:28:32 PM", IrlTimeFormat.formatTime(IrlTimeFormat.H12_SECONDS, false, sampleTime))
	}

	@Test
	fun formats24HourWithSeconds() {
		assertEquals("14:28:32", IrlTimeFormat.formatTime(IrlTimeFormat.H24_SECONDS, false, sampleTime))
	}

	@Test
	fun appendsOptionalDate() {
		assertEquals(
			"22/08/2020 14:28:32",
			IrlTimeFormat.formatTime(IrlTimeFormat.H24_SECONDS, true, sampleTime),
		)
	}
}
