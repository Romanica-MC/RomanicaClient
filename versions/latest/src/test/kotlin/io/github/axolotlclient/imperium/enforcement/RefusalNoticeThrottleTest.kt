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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Refused sign/book packets used to vanish silently. The action-bar feedback must fire
 * exactly once per refusal burst: first claim wins, in-window claims lose, the window
 * edge re-arms — so a spamming mod cannot flood the overlay, and a lone refusal is seen.
 */
class RefusalNoticeThrottleTest {

	@Test
	fun burstCollapsesToOneNotice() {
		RefusalNoticeThrottle.reset()
		val before = RefusalNoticeThrottle.notices()
		val t0 = 1_000_000L
		assertTrue(RefusalNoticeThrottle.claim(t0), "first refusal of a burst is shown")
		assertFalse(RefusalNoticeThrottle.claim(t0 + 1), "immediate repeat is suppressed")
		assertFalse(RefusalNoticeThrottle.claim(t0 + 4_999), "last millisecond of the window is suppressed")
		assertTrue(RefusalNoticeThrottle.claim(t0 + 5_000), "the window edge re-arms")
		assertFalse(RefusalNoticeThrottle.claim(t0 + 5_001), "the new burst collapses again")
		assertEquals(before + 2, RefusalNoticeThrottle.notices(), "exactly the two won claims count as notices")
	}

	@Test
	fun resetRearmsImmediately() {
		RefusalNoticeThrottle.reset()
		assertTrue(RefusalNoticeThrottle.claim(2_000_000L))
		RefusalNoticeThrottle.reset()
		assertTrue(RefusalNoticeThrottle.claim(2_000_001L), "a session reset re-arms the window (new session, fresh notice)")
	}
}
