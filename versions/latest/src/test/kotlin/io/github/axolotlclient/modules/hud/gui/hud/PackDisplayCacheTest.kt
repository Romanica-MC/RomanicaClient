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

package io.github.axolotlclient.modules.hud.gui.hud

import java.io.StringReader
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PackDisplayCacheTest {

    private fun key(vararg packs: PackDisplayCache.PackKey): PackDisplayCache.BuildKey =
        PackDisplayCache.BuildKey(packs.toList(), trimExtension = true, displayDescription = false)

    @Test
    fun `unchanged build key skips rebuilding`() {
        val cache = PackDisplayCache<String, String>()
        val buildKey = key(PackDisplayCache.PackKey("vanilla", "Vanilla"))
        var builds = 0

        cache.rebuildIfNeeded(buildKey) { builds++ }
        cache.rebuildIfNeeded(buildKey) { builds++ }
        cache.rebuildIfNeeded(buildKey) { builds++ }

        assertEquals(1, builds)
        assertEquals(1, cache.rebuildCount)
    }

    @Test
    fun `adding removing reordering packs and changing titles or options rebuild`() {
        val cache = PackDisplayCache<String, String>()
        val a = PackDisplayCache.PackKey("file/a.zip", "A")
        val b = PackDisplayCache.PackKey("file/b.zip", "B")
        val renamed = PackDisplayCache.PackKey("file/a.zip", "A renamed")
        var builds = 0

        cache.rebuildIfNeeded(key(a)) { builds++ }
        cache.rebuildIfNeeded(key(a, b)) { builds++ }          // add
        cache.rebuildIfNeeded(key(b)) { builds++ }             // remove
        cache.rebuildIfNeeded(key(b, a)) { builds++ }          // reorder
        cache.rebuildIfNeeded(key(PackDisplayCache.PackKey("file/a.zip", "A renamed"), b)) { builds++ } // title
        cache.rebuildIfNeeded(PackDisplayCache.BuildKey(listOf(a, b), trimExtension = false, displayDescription = false)) { builds++ }
        cache.rebuildIfNeeded(PackDisplayCache.BuildKey(listOf(a, b), trimExtension = true, displayDescription = true)) { builds++ }

        assertEquals(7, builds)
        assertEquals(7, cache.rebuildCount)
        assertNotEquals(key(a, b), key(b, a))
        assertNotEquals(key(a), key(renamed))
    }

    @Test
    fun `repeated unchanged key after a rebuild still reports no rebuild needed`() {
        val cache = PackDisplayCache<String, String>()
        val buildKey = key(PackDisplayCache.PackKey("vanilla", "Vanilla"))
        cache.rebuildIfNeeded(buildKey) {}
        assertTrue(!cache.needsRebuild(buildKey))
        assertTrue(cache.needsRebuild(key(PackDisplayCache.PackKey("vanilla", "Other title"))))
    }

    @Test
    fun `build key is recorded even when a build attempt throws`() {
        val cache = PackDisplayCache<String, String>()
        val buildKey = key(PackDisplayCache.PackKey("vanilla", "Vanilla"))
        var builds = 0

        assertThrows(IllegalStateException::class.java) {
            cache.rebuildIfNeeded(buildKey) {
                builds++
                throw IllegalStateException("boom")
            }
        }
        cache.rebuildIfNeeded(buildKey) { builds++ }

        assertEquals(1, builds)
        assertEquals(1, cache.rebuildCount)
    }

    @Test
    fun `icon cache loads once per pack id and reuses the cached identifier`() {
        val cache = PackDisplayCache<String, String>()
        var loads = 0

        val first = cache.icon("vanilla") {
            loads++
            "identifier:vanilla"
        }
        val second = cache.icon("vanilla") {
            loads++
            "identifier:other"
        }
        val other = cache.icon("file/a.zip") {
            loads++
            "identifier:file/a.zip"
        }

        assertSame(first, second)
        assertEquals("identifier:vanilla", second)
        assertEquals("identifier:file/a.zip", other)
        assertEquals(2, loads)
        assertEquals(2, cache.iconLoadCount)
    }

    @Test
    fun `failed icon load is not cached`() {
        val cache = PackDisplayCache<String, String>()
        var attempts = 0

        assertThrows(IllegalStateException::class.java) {
            cache.icon("broken") {
                attempts++
                throw IllegalStateException("bad png")
            }
        }
        assertEquals(0, cache.iconLoadCount)

        assertThrows(IllegalStateException::class.java) {
            cache.icon("broken") {
                attempts++
                throw IllegalStateException("bad png again")
            }
        }
        assertEquals(2, attempts)
        assertEquals(0, cache.iconLoadCount)

        val id = cache.icon("broken") {
            attempts++
            "identifier:broken"
        }
        assertEquals("identifier:broken", id)
        assertEquals(3, attempts)
        assertEquals(1, cache.iconLoadCount)
    }

    @Test
    fun `description parses once and caches both text and absence`() {
        val cache = PackDisplayCache<String, String>()
        var parses = 0

        val first = cache.description("missing", true) {
            parses++
            null
        }
        val second = cache.description("missing", true) {
            parses++
            "should not be read"
        }
        assertNull(first)
        assertNull(second)
        assertEquals(1, parses)
        assertEquals(1, cache.descriptionParseCount)

        val text = cache.description("pack", true) {
            parses++
            "Hello"
        }
        val again = cache.description("pack", true) {
            parses++
            "Changed"
        }
        assertEquals("Hello", text)
        assertEquals("Hello", again)
        assertEquals(2, parses)
        assertEquals(2, cache.descriptionParseCount)
    }

    @Test
    fun `description is not parsed while disabled and parses once when enabled`() {
        val cache = PackDisplayCache<String, String>()
        var parses = 0

        assertNull(cache.description("pack", false) {
            parses++
            "Hello"
        })
        assertEquals(0, parses)
        assertEquals(0, cache.descriptionParseCount)

        assertEquals("Hello", cache.description("pack", true) {
            parses++
            "Hello"
        })
        assertNull(cache.description("pack", false) {
            parses++
            "ignored"
        })
        assertEquals("Hello", cache.description("pack", true) {
            parses++
            "ignored"
        })
        assertEquals(1, parses)
        assertEquals(1, cache.descriptionParseCount)
    }

    @Test
    fun `pack mcmeta parser handles primitive object blank malformed and missing descriptions`() {
        assertEquals("Hello", PackMetaDescription.parse(StringReader("""{"description":"Hello"}""")))
        assertEquals("Hello", PackMetaDescription.parse(StringReader("""{"description":{"text":"Hello"}}""")))
        assertEquals("12", PackMetaDescription.parse(StringReader("""{"description":12}""")))
        assertNull(PackMetaDescription.parse(StringReader("""{"description":"   "}""")))
        assertNull(PackMetaDescription.parse(StringReader("""{"description":{"text":""}}""")))
        assertNull(PackMetaDescription.parse(StringReader("""{"pack":{"description":"Nested only"}}""")))
        assertNull(PackMetaDescription.parse(StringReader("""[]""")))
        assertNull(PackMetaDescription.parse(StringReader("""{not json""")))
        assertNull(PackMetaDescription.parse(StringReader("")))
    }
}
