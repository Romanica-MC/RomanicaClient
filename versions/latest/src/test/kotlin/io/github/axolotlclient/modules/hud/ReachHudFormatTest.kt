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

import io.github.axolotlclient.modules.hud.gui.hud.simple.ReachFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ReachHudFormatTest {

	@Test
	fun `formats distance with default two decimals`() {
		assertEquals("3.02", ReachFormat.formatDistance(3.02, 2))
		assertEquals("0.00", ReachFormat.formatDistance(0.0, 2))
	}

	@Test
	fun `rounds half up to requested precision`() {
		assertEquals("3.46", ReachFormat.formatDistance(3.456, 2))
		assertEquals("3.45", ReachFormat.formatDistance(3.454, 2))
		assertEquals("4", ReachFormat.formatDistance(3.5, 0))
	}

	@Test
	fun `supports zero decimal places`() {
		assertEquals("0", ReachFormat.formatDistance(0.0, 0))
		assertEquals("12", ReachFormat.formatDistance(12.34, 0))
	}

	@Test
	fun `clamps negative distances to zero`() {
		assertEquals("0.00", ReachFormat.formatDistance(-1.0, 2))
	}

	@Test
	fun `respects larger decimal precision`() {
		assertEquals("1.234", ReachFormat.formatDistance(1.2344, 3))
	}
}
