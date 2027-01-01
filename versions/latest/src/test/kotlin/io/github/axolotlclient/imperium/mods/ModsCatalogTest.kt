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

package io.github.axolotlclient.imperium.mods

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ModsCatalogTest {

    @Test
    fun classifiesCategories() {
        val catalog = ModsCatalog(listOf("sodium", "fabricloader", "modmenu", "mymod"))
        assertEquals(StateTag.RENDERING, catalog.primaryTag(ModCatalogEntry("sodium", "Sodium")))
        assertEquals(StateTag.CORE, catalog.primaryTag(ModCatalogEntry("fabricloader", "Fabric Loader")))
        assertEquals(StateTag.UTILITY, catalog.primaryTag(ModCatalogEntry("modmenu", "Mod Menu")))
        assertEquals(StateTag.YOUR_OWN_MOD, catalog.primaryTag(ModCatalogEntry("mymod", "My Mod")))
    }

    @Test
    fun disabledAddsTag() {
        val catalog = ModsCatalog(
            listOf(ModCatalogEntry("sodium", "Sodium")),
            isEnabled = { false },
        )
        val tags = catalog.tags(ModCatalogEntry("sodium", "Sodium"))
        assertTrue(StateTag.DISABLED in tags)
    }

    @Test
    fun searchAndCounts() {
        val mods = listOf(ModCatalogEntry("sodium", "Sodium"), ModCatalogEntry("mymod", "My Mod"))
        val catalog = ModsCatalog(mods, isEnabled = { it.id == "sodium" })
        val searchResults = catalog.search("mod")
        assertEquals(1, searchResults.size)
        val counts = catalog.counts("mod")
        assertEquals(1, counts[ModsFilter.ALL])
        assertEquals(0, counts[ModsFilter.ENABLED])
        assertEquals(1, counts[ModsFilter.DISABLED])
    }

    @Test
    fun filterChipsMatchCounts() {
        val mods = listOf(ModCatalogEntry("a", "Alpha"), ModCatalogEntry("b", "Beta"))
        val catalog = ModsCatalog(mods)
        for (f in ModsFilter.values()) {
            assertEquals(catalog.count(f), catalog.filter(f).size)
        }
    }
}
