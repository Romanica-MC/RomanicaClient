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

package io.github.axolotlclient.imperium.enforcement

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * The enforcement scope allowlist is server policy (#15) and pinned to the romanica.net
 * default in code. Values saved by pre-cutover builds — the exact shipped defaults from before
 * the domain move — plus any hand-edited or cleared value must be rewritten to the current
 * default on use, never honoured as a player switch.
 */
class EnforcementAllowlistTest {

	/** The two exact allowlist defaults shipped before the romanica.net cutover. */
	private val legacyDefaults = listOf(
		"imperiummc.net,play.imperiummc.net",
		"imperiummc.net,play.imperiummc.net,romanica.net,play.romanica.net"
	)

	private val expected = listOf("romanica.net", "play.romanica.net")

	@AfterEach
	fun tearDown() {
		EnforcementConfig.serverAllowlist.set(EnforcementConfig.DEFAULT_ALLOWLIST)
	}

	@Test
	fun legacySavedDefaultsAreRewrittenToTheRomanicaDefault() {
		for (legacy in legacyDefaults) {
			EnforcementConfig.serverAllowlist.set(legacy)
			assertEquals(expected, EnforcementConfig.allowlist(), "scope entries for legacy value $legacy")
			assertEquals(
				EnforcementConfig.DEFAULT_ALLOWLIST, EnforcementConfig.serverAllowlist.get(),
				"the saved legacy value must be rewritten to the current default"
			)
		}
	}

	@Test
	fun clearedOrCustomAllowlistCannotSwitchEnforcementOff() {
		for (value in listOf("", "example.org")) {
			EnforcementConfig.serverAllowlist.set(value)
			assertEquals(expected, EnforcementConfig.allowlist(), "pinned scope for saved value '$value'")
		}
	}
}
