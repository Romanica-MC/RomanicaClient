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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * Issue #213: the Play button shows the live player count, and falls back to plain "Play"
 * (no count line) whenever the server status cannot be fetched or parsed.
 */
class TitleStatusTest {

	@Test
	fun parsesOnlineAndMax() {
		assertEquals("12 / 50", TitleStatus.playerCountLine("""{"players":{"online":12,"max":50}}"""))
	}

	@Test
	fun parsesOnlineOnly() {
		assertEquals("7", TitleStatus.playerCountLine("""{"players":{"online":7}}"""))
	}

	@Test
	fun unreachableOrEmptyBodiesFallBackToPlainPlay() {
		assertNull(TitleStatus.playerCountLine(null), "a failed fetch must not show a placeholder number")
		assertNull(TitleStatus.playerCountLine(""))
		assertNull(TitleStatus.playerCountLine("<html>offline</html>"))
		assertNull(TitleStatus.playerCountLine("""{"players":{}}"""))
		assertNull(TitleStatus.playerCountLine("""{"players":{"online":"many"}}"""))
	}
}
