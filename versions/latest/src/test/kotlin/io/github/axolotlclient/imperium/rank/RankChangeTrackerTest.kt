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

package io.github.axolotlclient.imperium.rank

import io.github.axolotlclient.imperium.ImperiumClientSession
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * [RankChangeTracker] decides when the rank-up toast fires: the first rank of a session is
 * a baseline, only a later different payload is a change, and a disconnect reset makes the
 * next rank a baseline again. Also pins the tracker against the real rank-perks dispatch in
 * [ImperiumClientSession] so parsing, detection and reset are tested together.
 */
class RankChangeTrackerTest {

	private val tracker = RankChangeTracker()

	@AfterEach
	fun tearDown() {
		tracker.reset()
		ImperiumClientSession.reset()
	}

	@Test
	fun firstRankIsABaselineNotARankUp() {
		assertEquals(RankChangeTracker.Change.Baseline("EQUES"), tracker.observe("EQUES"))
		assertEquals("EQUES", tracker.lastRank())
	}

	@Test
	fun sameRankIsQuiet() {
		tracker.observe("EQUES")
		assertEquals(RankChangeTracker.Change.None, tracker.observe("EQUES"))
		assertEquals("EQUES", tracker.lastRank())
	}

	@Test
	fun changedRankReportsBothSides() {
		tracker.observe("EQUES")
		val change = tracker.observe("CONSUL")
		assertTrue(change is RankChangeTracker.Change.Changed, "a different rank must be the toast case, got $change")
		val changed = change as RankChangeTracker.Change.Changed
		assertEquals("EQUES", changed.from)
		assertEquals("CONSUL", changed.to)
	}

	@Test
	fun disconnectResetMakesTheNextRankABaseline() {
		tracker.observe("EQUES")
		assertEquals(RankChangeTracker.Change.Cleared("EQUES"), tracker.observe(null))
		assertEquals(null, tracker.lastRank())
		assertEquals(RankChangeTracker.Change.Baseline("CONSUL"), tracker.observe("CONSUL"))
	}

	@Test
	fun explicitResetMatchesADisconnect() {
		tracker.observe("EQUES")
		tracker.reset()
		assertEquals(null, tracker.lastRank())
		assertEquals(RankChangeTracker.Change.Baseline("EQUES"), tracker.observe("EQUES"))
	}

	@Test
	fun blankRankCountsAsAbsent() {
		tracker.observe("EQUES")
		assertEquals(RankChangeTracker.Change.Cleared("EQUES"), tracker.observe("   "))
		assertEquals(RankChangeTracker.Change.None, tracker.observe(null))
	}

	/**
	 * End to end through the payload dispatcher: the plugin's rank-perks JSON is parsed into
	 * the session, the tracker sees the parsed rank, a second payload is a change, and the
	 * session's disconnect reset clears the baseline.
	 */
	@Test
	fun rankPayloadDrivesDetectionAndDisconnectReset() {
		ImperiumClientSession.applyFeatures("{\"version\":1,\"rank\":\"EQUES\",\"perks\":[\"waypoints_extra\"]}")
		assertEquals(RankChangeTracker.Change.Baseline("EQUES"), tracker.observe(ImperiumClientSession.getRank()))

		ImperiumClientSession.applyFeatures("{\"version\":1,\"rank\":\"CONSUL\",\"perks\":[]}")
		val change = tracker.observe(ImperiumClientSession.getRank())
		assertTrue(change is RankChangeTracker.Change.Changed, "the second payload must be a rank change, got $change")
		assertEquals("CONSUL", (change as RankChangeTracker.Change.Changed).to)

		ImperiumClientSession.reset()
		assertEquals(RankChangeTracker.Change.Cleared("CONSUL"), tracker.observe(ImperiumClientSession.getRank()))
	}
}
