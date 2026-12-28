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

package io.github.axolotlclient.imperium.media

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * SpotifyLocalPoller used to leak per toggle: start() built a fresh HttpClient (with its
 * selector thread) and a fresh single-thread worker every time, and stop() shut down
 * neither. These tests pin the lifecycle: one client+worker per start cycle, both
 * threads reaped by stop(), so N toggles leave nothing behind.
 */
class SpotifyLocalPollerLifecycleTest {

    private fun threadExists(name: String): Boolean =
        Thread.getAllStackTraces().keys.any { it.name == name }

    private fun awaitThread(name: String, present: Boolean, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (threadExists(name) == present) {
                return true
            }
            Thread.sleep(20)
        }
        return threadExists(name) == present
    }

    @Test
    fun startStopCyclesReapAllThreads() {
        SpotifyLocalPoller.stop() // idempotent baseline, even if a previous test leaked state
        val creationsBefore = SpotifyLocalPoller.httpClientCreations()

        repeat(3) {
            SpotifyLocalPoller.start()
            assertTrue(SpotifyLocalPoller.isRunning(), "poller running after start")
            // The worker is prestarted, so its thread exists deterministically while running.
            assertTrue(awaitThread("imperium-media-http", true, 2_000), "http worker thread alive while running")
            SpotifyLocalPoller.stop()
            assertFalse(SpotifyLocalPoller.isRunning(), "poller stopped after stop")
            assertTrue(awaitThread("imperium-media-http", false, 2_000), "http worker thread reaped by stop")
            assertTrue(awaitThread("imperium-media-poll", false, 2_000), "scheduler thread reaped by stop")
        }

        assertEquals(creationsBefore + 3, SpotifyLocalPoller.httpClientCreations())
    }

    @Test
    fun startAndStopAreIdempotent() {
        SpotifyLocalPoller.stop()
        SpotifyLocalPoller.stop()
        assertFalse(SpotifyLocalPoller.isRunning())

        SpotifyLocalPoller.start()
        val creations = SpotifyLocalPoller.httpClientCreations()
        SpotifyLocalPoller.start() // second start while running is a no-op
        assertEquals(creations, SpotifyLocalPoller.httpClientCreations())
        assertTrue(SpotifyLocalPoller.isRunning())

        SpotifyLocalPoller.stop()
    }
}
