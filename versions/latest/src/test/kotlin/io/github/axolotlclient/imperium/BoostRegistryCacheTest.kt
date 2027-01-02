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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * BoostRegistry.active() used to stream-sort the whole map on every call (the boosts HUD
 * calls it twice per frame). These tests pin the cached-snapshot contract: same sorted
 * result, no recomputation while valid, invalidation on mutation and on expiry.
 */
class BoostRegistryCacheTest {

    @BeforeEach
    fun reset() {
        BoostRegistry.clear()
    }

    @Test
    fun activeIsSortedSoonestFirstAndDropsExpired() {
        val now = System.currentTimeMillis()
        BoostRegistry.put("slow", "Slow", now + 60_000)
        BoostRegistry.put("fast", "Fast", now + 30_000)
        BoostRegistry.put("gone", "Gone", now - 1_000)

        val active = BoostRegistry.active()

        assertEquals(listOf("fast", "slow"), active.map { it.id() })
    }

    @Test
    fun activeCachesUntilInvalidation() {
        val now = System.currentTimeMillis()
        BoostRegistry.put("a", "A", now + 60_000)
        val first = BoostRegistry.active()
        val computationsAfterFirst = BoostRegistry.activeComputations()

        repeat(100) {
            assertSame(first, BoostRegistry.active())
        }
        assertEquals(computationsAfterFirst, BoostRegistry.activeComputations())

        BoostRegistry.put("b", "B", now + 90_000)
        val afterPut = BoostRegistry.active()
        assertEquals(listOf("a", "b"), afterPut.map { it.id() })
        assertTrue(BoostRegistry.activeComputations() > computationsAfterFirst)
    }

    @Test
    fun expiryRecomputesAndPrunes() {
        BoostRegistry.put("brief", "Brief", System.currentTimeMillis() + 60)
        assertEquals(1, BoostRegistry.active().size)

        Thread.sleep(200)

        assertEquals(0, BoostRegistry.active().size)
    }

    @Test
    fun removeAndClearAreReflectedImmediately() {
        val now = System.currentTimeMillis()
        BoostRegistry.put("a", "A", now + 60_000)
        BoostRegistry.put("b", "B", now + 60_000)
        BoostRegistry.active() // warm the cache

        BoostRegistry.remove("a")
        assertEquals(listOf("b"), BoostRegistry.active().map { it.id() })

        BoostRegistry.clear()
        assertEquals(0, BoostRegistry.active().size)
    }
}
