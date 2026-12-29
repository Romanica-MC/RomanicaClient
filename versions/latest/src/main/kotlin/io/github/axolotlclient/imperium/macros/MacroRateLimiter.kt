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

import java.util.concurrent.atomic.AtomicLong

/**
 * Pure, Minecraft-independent rate limiter for macro sends: a send is allowed only if at
 * least [intervalMs] milliseconds have elapsed since the last *accepted* send. Rejected
 * attempts never move the window, so a spamming keybind cannot extend the lockout.
 *
 * Thread-safe: claims may be made from any thread.
 */
class MacroRateLimiter @JvmOverloads constructor(
    val intervalMs: Long = MIN_INTERVAL_MS
) {
    private val lastAcceptedMs = AtomicLong(0L)

    /**
     * Attempts to claim a send at [nowMs]. Returns true (and records the timestamp) when
     * allowed, false when inside the window. The first call is always allowed.
     */
    fun tryAcquire(nowMs: Long): Boolean {
        while (true) {
            val last = lastAcceptedMs.get()
            if (last != 0L && nowMs - last < intervalMs) {
                return false
            }
            if (lastAcceptedMs.compareAndSet(last, nowMs)) {
                return true
            }
        }
    }

    /** Re-arms the window so the next [tryAcquire] is allowed immediately. */
    fun reset() {
        lastAcceptedMs.set(0L)
    }

    companion object {
        /** Minimum spacing between two accepted macro sends. */
        const val MIN_INTERVAL_MS = 500L

        private val defaultInstance = MacroRateLimiter(MIN_INTERVAL_MS)

        @JvmStatic
        @JvmName("tryAcquireDefault")
        fun tryAcquire(nowMs: Long): Boolean = defaultInstance.tryAcquire(nowMs)

        @JvmStatic
        @JvmName("resetDefault")
        fun reset() = defaultInstance.reset()
    }
}
