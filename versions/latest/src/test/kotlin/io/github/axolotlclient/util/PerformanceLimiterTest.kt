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

package io.github.axolotlclient.util

import io.github.axolotlclient.AxolotlClientConfigCommon.FrameLimiterMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Issue #188: AFK mode, the menu cap and the combinators the frame limiter seam uses. */
class PerformanceLimiterTest {

    private fun cap(
        mode: FrameLimiterMode,
        minimized: Boolean = false,
        focused: Boolean = true,
        idle: Long = 0L,
        background: Int = 30,
        afk: Int = 15,
        afkDelay: Int = 60,
        longAfk: Int = 5,
        longAfkDelay: Int = 300
    ): Int = FrameLimiter.capFor(
        mode, minimized, focused, idle, background, afk, afkDelay, longAfk, longAfkDelay
    )

    @Test
    fun afkModeCapsAFocusedWindowOnlyOnceIdle() {
        assertEquals(FrameLimiter.NO_CAP, cap(FrameLimiterMode.AFK, idle = 0L))
        assertEquals(FrameLimiter.NO_CAP, cap(FrameLimiterMode.AFK, idle = 59_999L, focused = true))
        assertEquals(15, cap(FrameLimiterMode.AFK, idle = 60_000L, focused = true))
        assertEquals(15, cap(FrameLimiterMode.AFK, idle = 299_999L, focused = true))
        assertEquals(5, cap(FrameLimiterMode.AFK, idle = 300_000L, focused = true))
    }

    @Test
    fun leavingAfkRestoresFullRateOnTheNextFrame() {
        FrameLimiter.noteInput(10_000L)
        assertEquals(15, cap(FrameLimiterMode.AFK, idle = FrameLimiter.idleMillis(70_000L), focused = true))
        FrameLimiter.noteInput(70_000L)
        assertEquals(FrameLimiter.NO_CAP, cap(FrameLimiterMode.AFK, idle = FrameLimiter.idleMillis(70_016L), focused = true))
    }

    @Test
    fun afkModeStillAppliesTheBackgroundCapWhileUnfocused() {
        assertEquals(30, cap(FrameLimiterMode.AFK, focused = false, idle = 0L))
        assertEquals(15, cap(FrameLimiterMode.AFK, focused = false, idle = 60_000L))
        assertEquals(30, cap(FrameLimiterMode.AFK, minimized = true, focused = false, idle = 0L))
    }

    @Test
    fun windowModesDoNotCapAFocusedWindowAfterIdle() {
        assertEquals(FrameLimiter.NO_CAP, cap(FrameLimiterMode.UNFOCUSED, focused = true, idle = 600_000L))
        assertEquals(FrameLimiter.NO_CAP, cap(FrameLimiterMode.MINIMIZED, minimized = false, focused = false, idle = 600_000L))
        assertEquals(FrameLimiter.NO_CAP, cap(FrameLimiterMode.OFF, minimized = true, focused = false, idle = 600_000L))
    }

    @Test
    fun menuCapAppliesOnlyWithAnOpenScreen() {
        assertEquals(60, FrameLimiter.menuCap(true, 60))
        assertEquals(FrameLimiter.NO_CAP, FrameLimiter.menuCap(false, 60))
        assertEquals(FrameLimiter.NO_CAP, FrameLimiter.menuCap(true, 0))
    }

    @Test
    fun strictestPicksTheTighterCapAndIgnoresNoCap() {
        assertEquals(30, FrameLimiter.strictest(FrameLimiter.NO_CAP, 30))
        assertEquals(30, FrameLimiter.strictest(30, FrameLimiter.NO_CAP))
        assertEquals(30, FrameLimiter.strictest(30, 60))
        assertEquals(30, FrameLimiter.strictest(60, 30))
        assertEquals(FrameLimiter.NO_CAP, FrameLimiter.strictest(FrameLimiter.NO_CAP, FrameLimiter.NO_CAP))
        assertEquals(1, FrameLimiter.strictest(-5, 1))
    }

    @Test
    fun hudFrameLimitDefaultsToSixtyAndClampsToTwentyThroughTwoForty() {
        assertEquals(60, HudFrameCache.effectiveLimit(60))
        assertEquals(20, HudFrameCache.effectiveLimit(1))
        assertEquals(20, HudFrameCache.effectiveLimit(20))
        assertEquals(240, HudFrameCache.effectiveLimit(240))
        assertEquals(240, HudFrameCache.effectiveLimit(1000))
        assertEquals(0, HudFrameCache.effectiveLimit(0))
        assertEquals(0, HudFrameCache.effectiveLimit(-5))
    }
}
