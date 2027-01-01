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

package io.github.axolotlclient.util

import io.github.axolotlclient.util.MinimalRenderDecisions.Action
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Decision logic for issue #192 (`hide_tnt`, `hide_sand`, `minimal`) and its composition
 * with the existing TNT flash/swell toggles.
 */
class MinimalRenderDecisionsTest {

	@Test
	fun `default renders normally`() {
		assertEquals(Action.NORMAL, MinimalRenderDecisions.tntAction(false, false))
		assertEquals(Action.NORMAL, MinimalRenderDecisions.fallingBlockAction(false, false))
	}

	@Test
	fun `hide tnt hides tnt`() {
		assertEquals(Action.HIDDEN, MinimalRenderDecisions.tntAction(true, false))
	}

	@Test
	fun `hide sand hides falling blocks`() {
		assertEquals(Action.HIDDEN, MinimalRenderDecisions.fallingBlockAction(true, false))
	}

	@Test
	fun `minimal renders minimal cubes`() {
		assertEquals(Action.MINIMAL, MinimalRenderDecisions.tntAction(false, true))
		assertEquals(Action.MINIMAL, MinimalRenderDecisions.fallingBlockAction(false, true))
	}

	@Test
	fun `hide tnt beats minimal for tnt`() {
		assertEquals(Action.HIDDEN, MinimalRenderDecisions.tntAction(true, true))
	}

	@Test
	fun `hide sand beats minimal for falling blocks`() {
		assertEquals(Action.HIDDEN, MinimalRenderDecisions.fallingBlockAction(true, true))
	}

	@Test
	fun `hide tnt does not hide falling blocks and hide sand does not hide tnt`() {
		assertEquals(Action.NORMAL, MinimalRenderDecisions.tntAction(false, false))
		assertEquals(Action.NORMAL, MinimalRenderDecisions.fallingBlockAction(false, false))
		// The two entity families are decided independently.
		assertEquals(Action.HIDDEN, MinimalRenderDecisions.tntAction(true, false))
		assertEquals(Action.NORMAL, MinimalRenderDecisions.fallingBlockAction(false, false))
		assertEquals(Action.NORMAL, MinimalRenderDecisions.tntAction(false, false))
		assertEquals(Action.HIDDEN, MinimalRenderDecisions.fallingBlockAction(true, false))
	}

	@Test
	fun `disable tnt flash composes with every action`() {
		assertTrue(MinimalRenderDecisions.tntFlashEnabled(false))
		assertFalse(MinimalRenderDecisions.tntFlashEnabled(true))
		// The flash toggle never changes which render action is taken.
		for (hide in booleanArrayOf(false, true)) {
			for (minimal in booleanArrayOf(false, true)) {
				val expected = if (hide) Action.HIDDEN else if (minimal) Action.MINIMAL else Action.NORMAL
				assertEquals(expected, MinimalRenderDecisions.tntAction(hide, minimal))
			}
		}
	}

	@Test
	fun `disable tnt expansion composes with minimal swell scale`() {
		assertEquals(1.3f, MinimalRenderDecisions.tntCubeScale(5.0f, false, 0.3f))
		assertEquals(1.0f, MinimalRenderDecisions.tntCubeScale(5.0f, true, 0.3f))
		assertEquals(1.0f, MinimalRenderDecisions.tntCubeScale(10.0f, false, 0.3f))
		assertEquals(1.0f, MinimalRenderDecisions.tntCubeScale(40.0f, false, 0.0f))
		assertEquals(1.0f, MinimalRenderDecisions.tntCubeScale(0.0f, true, 1.0f))
	}
}
