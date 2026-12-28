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

package io.github.axolotlclient.imperium.theme

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class ThemeSystemTest {

    @Test
    fun imperialDefaultsCoverAllTokens() {
        for (id in ThemeTokens.IDS) {
            assertTrue(ThemeTokens.DEFAULTS.containsKey(id), "missing default for $id")
        }
    }

    @Test
    fun parseColorHandlesFormats() {
        assertEquals(0xFFFF0000.toInt(), ThemeTokens.parseColor("#FF0000"))
        assertEquals(0x80FF0000.toInt(), ThemeTokens.parseColor("#80FF0000"))
        assertEquals(0xFFFF0000.toInt(), ThemeTokens.parseColor("#F00"))
        assertEquals(0x80FF0000.toInt(), ThemeTokens.parseColor("rgba(255,0,0,0.5)"))
    }

    @Test
    fun formatColorRoundTrips() {
        val v = 0x40CCAF83.toInt()
        assertEquals(v, ThemeTokens.parseColor(ThemeTokens.formatColor(v)))
    }

    @Test
    fun themeDefinitionRoundTripsJson() {
        val def = ThemeDefinition("t", "T", LinkedHashMap(ThemeTokens.DEFAULTS), ThemeTokens.DEFAULTS)
        val parsed = ThemeDefinition.fromJson(def.toJson())
        assertNotNull(parsed)
        assertEquals("t", parsed!!.id)
        assertEquals(ThemeTokens.DEFAULTS.size, parsed.tokens.size)
        for ((k, v) in ThemeTokens.DEFAULTS) {
            assertEquals(v, parsed.value(k))
        }
    }

    @Test
    fun resetRestoresDefaults() {
        val def = ThemeDefinition("t", "T", LinkedHashMap(ThemeTokens.DEFAULTS), ThemeTokens.DEFAULTS)
        val edited = def.withToken("imp-accent", 0xFF000000.toInt())
        val reset = edited.resetToDefaults()
        assertEquals(ThemeTokens.DEFAULTS["imp-accent"], reset.value("imp-accent"))
    }

    @Test
    fun storeLoadsAndSavesThemes(@TempDir dir: Path) {
        val store = ThemeStore(dir.resolve("themes"))
        store.ensureDir()
        val def = ThemeDefinition("custom", "Custom", LinkedHashMap(ThemeTokens.DEFAULTS), ThemeTokens.DEFAULTS)
        store.save(def)
        val loaded = store.loadAll().firstOrNull { it.id == "custom" }
        assertNotNull(loaded)
        assertEquals("Custom", loaded!!.name)
        // selection persistence
        store.saveSelectedId("custom")
        assertEquals("custom", store.loadSelectedId())
    }

    @Test
    fun builtinsIncludeImperialDarkLight() {
        val ids = ThemeStore.builtins().map { it.id }
        assertTrue(ids.contains("imperial"))
        assertTrue(ids.contains("dark"))
        assertTrue(ids.contains("light"))
    }
}
