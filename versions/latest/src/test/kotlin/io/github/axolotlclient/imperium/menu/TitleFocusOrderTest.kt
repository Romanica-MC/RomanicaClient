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

package io.github.axolotlclient.imperium.menu

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TitleFocusOrderTest {

	@Test
	fun orderStartsAtAccountThenTheQuickCirclesThenTheCentreColumn() {
		assertEquals(
			listOf("account", "circle0", "circle1", "circle2", "circle3", "circle4", "play", "options", "quit", "whatsnew"),
			TitleFocusOrder.of(5)
		)
	}

	@Test
	fun tabFromNoFocusStartsAtTheAccountChip() {
		val order = TitleFocusOrder.of(5)
		val next = TitleFocusOrder.step(-1, 1, order.size)
		assertEquals(0, next)
		assertEquals("account", order[next])
	}

	@Test
	fun shiftTabFromNoFocusWrapsToTheLastControl() {
		val order = TitleFocusOrder.of(5)
		val next = TitleFocusOrder.step(-1, -1, order.size)
		assertEquals(order.size - 1, next)
		assertEquals("whatsnew", order[next])
	}

	@Test
	fun tabAndShiftTabWrapInBothDirections() {
		val size = TitleFocusOrder.of(5).size
		assertEquals(0, TitleFocusOrder.step(size - 1, 1, size))
		assertEquals(size - 1, TitleFocusOrder.step(0, -1, size))
		assertEquals(5, TitleFocusOrder.step(4, 1, size))
		assertEquals(4, TitleFocusOrder.step(5, -1, size))
	}
}
