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

package io.github.axolotlclient.modules.macros

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Issue #135/#136: macro rate limiter blocks repeated sends within 500 ms. */
class MacroRateLimiterTest {

	@Test
	fun firstSendIsAllowed() {
		val limiter = MacroRateLimiter()
		assertTrue(limiter.tryConsume(1_000L))
	}

	@Test
	fun secondSendWithin500msIsBlocked() {
		val limiter = MacroRateLimiter()
		assertTrue(limiter.tryConsume(1_000L))
		assertFalse(limiter.tryConsume(1_499L))
		assertFalse(limiter.tryConsume(1_000L)) // clock went backwards: still blocked
	}

	@Test
	fun sendAtExactly500msIsAllowed() {
		val limiter = MacroRateLimiter()
		assertTrue(limiter.tryConsume(1_000L))
		assertTrue(limiter.tryConsume(1_500L))
	}

	@Test
	fun sendAfter500msIsAllowed() {
		val limiter = MacroRateLimiter()
		assertTrue(limiter.tryConsume(1_000L))
		assertFalse(limiter.tryConsume(1_200L))
		assertTrue(limiter.tryConsume(1_700L))
	}

	@Test
	fun resetAllowsImmediateSend() {
		val limiter = MacroRateLimiter()
		assertTrue(limiter.tryConsume(1_000L))
		assertFalse(limiter.tryConsume(1_100L))
		limiter.reset()
		assertTrue(limiter.tryConsume(1_100L))
	}
}
