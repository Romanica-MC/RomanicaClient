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

package io.github.axolotlclient.imperium.onboarding

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The first-join guidance's show-once rules (issue #85): the overlay is scoped to the Romanica
 * network, remembered per player name + server, and opens at most once per join. All helpers here
 * are Minecraft-free, so the persistence and timing rules are proven headless.
 */
class FirstJoinGuidanceTest {

	@Test
	fun hostScopeIsTheRomanicaNetworkOnly() {
		assertTrue(FirstJoinGuidance.isRomanicaHost("romanica.net"))
		assertTrue(FirstJoinGuidance.isRomanicaHost("play.romanica.net"))
		assertTrue(FirstJoinGuidance.isRomanicaHost("mc.romanica.net"))
		assertTrue(FirstJoinGuidance.isRomanicaHost("PLAY.Romanica.NET:25565"))
		assertTrue(FirstJoinGuidance.isRomanicaHost("play.romanica.net."))

		assertFalse(FirstJoinGuidance.isRomanicaHost("evilromanica.net"), "suffix must match on the dot boundary")
		assertFalse(FirstJoinGuidance.isRomanicaHost("romanica.net.example.org"))
		assertFalse(FirstJoinGuidance.isRomanicaHost("example.org"))
		assertFalse(FirstJoinGuidance.isRomanicaHost(""))
		assertFalse(FirstJoinGuidance.isRomanicaHost(null))
	}

	@Test
	fun hostNormalizationStripsPortCaseAndDots() {
		assertEquals("play.romanica.net", FirstJoinGuidance.normalizeHost(" Play.Romanica.NET:25565 "))
		assertEquals("play.romanica.net", FirstJoinGuidance.normalizeHost("play.romanica.net."))
		assertEquals("::1", FirstJoinGuidance.normalizeHost("[::1]:25565"))
		assertNull(FirstJoinGuidance.normalizeHost(null))
		assertNull(FirstJoinGuidance.normalizeHost("  "))
	}

	@Test
	fun seenKeyIsPerPlayerAndPerServer() {
		val key = FirstJoinGuidance.seenKey("Alice", "Play.Romanica.net:25565")
		assertEquals("alice|play.romanica.net", key)
		assertNull(FirstJoinGuidance.seenKey(null, "play.romanica.net"))
		assertNull(FirstJoinGuidance.seenKey("Alice", null))

		var stored = FirstJoinGuidance.markSeen(key!!, "")
		assertTrue(FirstJoinGuidance.hasSeen(key, stored))
		assertFalse(
			FirstJoinGuidance.hasSeen(FirstJoinGuidance.seenKey("Bob", "play.romanica.net"), stored),
			"one player's mark must not hide the overlay for another player on the same client"
		)
		assertFalse(
			FirstJoinGuidance.hasSeen(FirstJoinGuidance.seenKey("Alice", "other.example.org"), stored),
			"one server's mark must not hide the overlay on another server"
		)
	}

	@Test
	fun persistedSetRoundTripsSorted() {
		var stored = FirstJoinGuidance.markSeen("alice|play.romanica.net", "")
		stored = FirstJoinGuidance.markSeen("bob|play.romanica.net", stored)
		stored = FirstJoinGuidance.markSeen("alice|mc.romanica.net", stored)
		assertEquals("alice|mc.romanica.net,alice|play.romanica.net,bob|play.romanica.net", stored)
		assertEquals(stored, FirstJoinGuidance.serializeSeen(FirstJoinGuidance.parseSeen(stored)))
		// marking twice is idempotent
		assertEquals(stored, FirstJoinGuidance.markSeen("alice|play.romanica.net", stored))
	}

	@Test
	fun clearSeenForgetsOnlyThatPair() {
		val stored = FirstJoinGuidance.markSeen(
			"alice|play.romanica.net",
			FirstJoinGuidance.markSeen("bob|play.romanica.net", "")
		)
		val cleared = FirstJoinGuidance.clearSeen("alice|play.romanica.net", stored)
		assertEquals("bob|play.romanica.net", cleared)
		assertFalse(FirstJoinGuidance.hasSeen("alice|play.romanica.net", cleared))
		assertTrue(FirstJoinGuidance.hasSeen("bob|play.romanica.net", cleared))
	}

	@Test
	fun showOnceDecision() {
		val key = "alice|play.romanica.net"
		assertTrue(FirstJoinGuidance.shouldShow(true, key, ""))
		assertFalse(FirstJoinGuidance.shouldShow(false, key, ""), "the master switch suppresses it")
		assertFalse(FirstJoinGuidance.shouldShow(true, key, FirstJoinGuidance.markSeen(key, "")))
		assertFalse(FirstJoinGuidance.shouldShow(true, null, ""), "no player/server context means never")
	}

	@Test
	fun promptOnlyOnTheRomanicaNetwork() {
		assertTrue(FirstJoinGuidance.shouldPrompt(true, "play.romanica.net", "Alice", ""))
		assertFalse(
			FirstJoinGuidance.shouldPrompt(true, "example.org", "Alice", ""),
			"another server must never show Romanica's guidance"
		)
		assertFalse(
			FirstJoinGuidance.shouldPrompt(true, null, "Alice", ""),
			"singleplayer has no server host and must never show it"
		)
		assertFalse(FirstJoinGuidance.shouldPrompt(true, "play.romanica.net", null, ""))
		assertFalse(FirstJoinGuidance.shouldPrompt(false, "play.romanica.net", "Alice", ""))
		assertFalse(
			FirstJoinGuidance.shouldPrompt(
				true, "play.romanica.net", "Alice",
				FirstJoinGuidance.markSeen("alice|play.romanica.net", "")
			)
		)
		assertTrue(
			FirstJoinGuidance.shouldPrompt(
				true, "play.romanica.net", "Bob",
				FirstJoinGuidance.markSeen("alice|play.romanica.net", "")
			),
			"another player on the same server still sees it"
		)
	}

	@Test
	fun pendingShowWaitsForDelayAndOpensOnce() {
		val pending = FirstJoinGuidance.PendingShow(5, 20)
		assertFalse(pending.isPending)
		assertFalse(pending.shouldOpen(10, true))

		pending.onJoin(10)
		assertTrue(pending.isPending)
		assertFalse(pending.shouldOpen(14, true), "not before the delay")
		assertTrue(pending.shouldOpen(15, true))
		assertFalse(pending.isPending, "the show is consumed")
		assertFalse(pending.shouldOpen(16, true), "at most once per join")
	}

	@Test
	fun pendingShowWaitsWhileAScreenIsOpenThenOpens() {
		val pending = FirstJoinGuidance.PendingShow(5, 20)
		pending.onJoin(0)
		assertFalse(pending.shouldOpen(6, false), "a loading screen or an open chat must not be replaced")
		assertTrue(pending.shouldOpen(8, true))
	}

	@Test
	fun pendingShowGivesUpAfterTheWindow() {
		val pending = FirstJoinGuidance.PendingShow(5, 20)
		pending.onJoin(0)
		assertFalse(pending.shouldOpen(21, false))
		assertFalse(pending.isPending, "a stale join is dropped")
		assertFalse(pending.shouldOpen(30, true))
	}

	@Test
	fun cancelDropsThePendingShow() {
		val pending = FirstJoinGuidance.PendingShow(5, 20)
		pending.onJoin(0)
		pending.cancel()
		assertFalse(pending.isPending)
		assertFalse(pending.shouldOpen(10, true))
	}
}
