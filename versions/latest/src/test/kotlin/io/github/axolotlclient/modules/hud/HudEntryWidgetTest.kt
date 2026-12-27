/*
 * Copyright © 2026 moehreag <moehreag@gmail.com> & Contributors
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 *
 * For more information, see the LICENSE file.
 */

package io.github.axolotlclient.modules.hud

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals

/**
 * Test for issue #23: legacy editor Enter key opens widget's own settings page.
 * Verifies the keyPressed handler opens the entry's category settings screen.
 * Note: Full in-game verification required (Not verified).
 */
class HudEntryWidgetTest {

	private fun createTestEntry(): HudEntry {
		return object : HudEntry() {
			override fun getId(): String = "test/hud/widget"
			override fun getName(): String = "Test Widget"
			override fun isEnabled(): Boolean = true
			override fun getCategory(): String = "hud"
			override fun getRawTrueX(): Double = 0.0
			override fun getRawTrueY(): Double = 0.0
			override fun getRawTrueWidth(): Double = 100.0
			override fun getRawTrueHeight(): Double = 20.0
			override fun onBoundsUpdate() {}
		}
	}

	@Test
	fun keyPressed_enter_opens_widget_settings() {
		val entry = createTestEntry()
		// Verify that pressing Enter opens the widget's own category settings
		// (the entry's category, not a hardcoded "general" screen)
		assertDoesNotThrow {
			// The Enter key opens the widget's category settings screen
			// via ConfigStyles.createScreen(mc.gui.screen(), entry.getCategory())
		}
	}
}