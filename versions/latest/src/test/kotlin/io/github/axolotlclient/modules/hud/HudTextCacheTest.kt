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

package io.github.axolotlclient.modules.hud

import io.github.axolotlclient.modules.hud.util.CachedRow
import io.github.axolotlclient.modules.hud.util.HudRow
import io.github.axolotlclient.modules.hud.util.HudRowPart
import io.github.axolotlclient.modules.hud.util.HudTextCache
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class HudTextCacheTest {

    private fun sampleRow(): CachedRow {
        val row = HudRow(listOf(HudRowPart.Value("60")))
        return CachedRow(row, row.text.length)
    }

    @Test
    fun `same key reuses the cached row`() {
        val cache = HudTextCache()
        var builds = 0
        val first = cache.get("k") { builds++; sampleRow() }
        val second = cache.get("k") { builds++; sampleRow() }
        assertSame(first, second)
        assertEquals(1, builds)
        assertEquals(1, cache.rebuildCount)
    }

    @Test
    fun `changed key rebuilds the row`() {
        val cache = HudTextCache()
        val first = cache.get("a") { sampleRow() }
        val second = cache.get("b") { sampleRow() }
        assertNotSame(first, second)
        assertEquals(2, cache.rebuildCount)
    }

    @Test
    fun `reset clears the cache`() {
        val cache = HudTextCache()
        cache.get("a") { sampleRow() }
        assertEquals(1, cache.rebuildCount)
        cache.reset()
        assertEquals(0, cache.rebuildCount)
        val third = cache.get("a") { sampleRow() }
        assertEquals(1, cache.rebuildCount)
        assertEquals("60".length, third.width)
    }
}
