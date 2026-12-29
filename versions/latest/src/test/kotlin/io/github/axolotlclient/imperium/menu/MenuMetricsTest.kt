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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Issue #172: the settings row height must meet the readability floor (rows are at
 * least 20 GUI px at GUI scale 2).
 */
class MenuMetricsTest {

	@Test
	fun settingRowHeightMeetsTheFloor() {
		assertTrue(
			MenuMetrics.SETTINGS_ROW_HEIGHT_PX >= MenuMetrics.SETTINGS_ROW_MIN_HEIGHT_PX,
			"settings rows must be at least " + MenuMetrics.SETTINGS_ROW_MIN_HEIGHT_PX + " GUI px"
		)
		assertTrue(MenuMetrics.SETTINGS_ROW_HEIGHT_PX >= 20, "settings rows must be at least 20 GUI px")
	}

	@Test
	fun settingRowHeightIsPinnedToTheSpecHeight() {
		// The screen binds its SETTINGS_ROW_H to MenuMetrics.SETTINGS_ROW_HEIGHT_PX,
		// so the drawn row height is exactly this pinned 22 GUI px (the floor is 20).
		assertEquals(22, MenuMetrics.SETTINGS_ROW_HEIGHT_PX)
	}
}
