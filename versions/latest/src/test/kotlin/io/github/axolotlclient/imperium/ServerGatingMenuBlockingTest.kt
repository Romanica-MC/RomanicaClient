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

package io.github.axolotlclient.imperium

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Menu blocking for QoL ids mirrors [ServerGating.enforceQoL]: with no features packet at
 * all (or one without a deny) the card must not render server-blocked; only an explicit deny
 * blocks it, and disconnect ([ImperiumClientSession.reset]) restores it. Gated-id blocking
 * needs the live client for the singleplayer check in [ServerGating.tier] and is pinned by
 * the menu gametest instead.
 */
class ServerGatingMenuBlockingTest {

	private val session = ImperiumClientSession

	@AfterEach
	fun tearDown() {
		session.reset()
	}

	@Test
	fun qoLIdsAreNotBlockedWithoutAnyAllowPacket() {
		for (id in ServerGating.QOL_IDS) {
			assertFalse(ServerGating.isBlockedForMenu(id), "$id must not be menu-blocked with no packet")
		}
	}

	@Test
	fun qoLIdBlocksOnlyAfterAnExplicitDenyAndRestoresOnDisconnect() {
		session.applyFeatures("{\"version\":2,\"allow\":[\"auto_fish\"],\"deny\":[]}")
		assertFalse(ServerGating.isBlockedForMenu(ServerGating.AUTO_EAT), "a packet without a deny must not block a QoL card")

		session.applyFeatures("{\"version\":2,\"allow\":[],\"deny\":[\"auto_eat\"]}")
		assertTrue(ServerGating.isBlockedForMenu(ServerGating.AUTO_EAT), "an explicit deny must block the QoL card")
		assertFalse(ServerGating.isBlockedForMenu(ServerGating.AUTO_TOOL), "an unrelated QoL card must stay unblocked")

		session.reset()
		assertFalse(ServerGating.isBlockedForMenu(ServerGating.AUTO_EAT), "disconnect must restore the QoL card")
	}
}
