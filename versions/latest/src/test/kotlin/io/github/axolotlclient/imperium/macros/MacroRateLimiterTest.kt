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
 */

package io.github.axolotlclient.imperium.macros

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MacroRateLimiterTest {
    @Test
    fun firstAllowedSecondBlocked() {
        val rl = MacroRateLimiter()
        val t0 = 1_000_000L
        assertTrue(rl.tryAcquire(t0))
        assertFalse(rl.tryAcquire(t0 + 1))
        assertFalse(rl.tryAcquire(t0 + 499))
        assertTrue(rl.tryAcquire(t0 + 500))
    }

    @Test
    fun rejectedDoesNotMoveWindow() {
        val rl = MacroRateLimiter()
        val t0 = 1_000_000L
        assertTrue(rl.tryAcquire(t0))
        assertFalse(rl.tryAcquire(t0 + 100))
        // still blocked relative to t0
        assertFalse(rl.tryAcquire(t0 + 400))
        assertTrue(rl.tryAcquire(t0 + 500))
    }

    @Test
    fun resetRearms() {
        val rl = MacroRateLimiter()
        val t0 = 1_000_000L
        assertTrue(rl.tryAcquire(t0))
        rl.reset()
        assertTrue(rl.tryAcquire(t0 + 1))
    }

    @Test
    fun injectableInterval() {
        val rl = MacroRateLimiter(100L)
        val t0 = 5L
        assertTrue(rl.tryAcquire(t0))
        assertFalse(rl.tryAcquire(t0 + 99))
        assertTrue(rl.tryAcquire(t0 + 100))
    }
}
