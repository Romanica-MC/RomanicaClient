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
import org.junit.jupiter.api.Assertions.assertFalse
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

    @Test
    fun classifiesAllFiveTags() {
        val mods = listOf(
            ModCatalogEntry("fabricloader", "Fabric Loader"),
            ModCatalogEntry("sodium", "Sodium"),
            ModCatalogEntry("modmenu", "Mod Menu"),
            ModCatalogEntry("mymod", "My Mod"),
            ModCatalogEntry("oldmod", "Old Mod"),
        )
        val catalog = ModsCatalog(mods, isEnabled = { it.id != "oldmod" })
        assertEquals(StateTag.CORE, catalog.primaryTag(mods[0]))
        assertEquals(StateTag.RENDERING, catalog.primaryTag(mods[1]))
        assertEquals(StateTag.UTILITY, catalog.primaryTag(mods[2]))
        assertEquals(StateTag.YOUR_OWN_MOD, catalog.primaryTag(mods[3]))
        assertEquals(StateTag.DISABLED, catalog.primaryTag(mods[4]))
        assertEquals(listOf(StateTag.YOUR_OWN_MOD, StateTag.DISABLED), catalog.tags(mods[4]))
    }

    @Test
    fun disabledTagTakesPrecedenceForPrimaryTag() {
        val entry = ModCatalogEntry("sodium", "Sodium")
        val catalog = ModsCatalog(listOf(entry), isEnabled = { false })
        val tags = catalog.tags(entry)
        assertEquals(listOf(StateTag.RENDERING, StateTag.DISABLED), tags)
        assertEquals(StateTag.DISABLED, catalog.primaryTag(entry))
        assertFalse(catalog.isEnabled(entry))
        assertTrue(catalog.isDisabled(entry))
    }

    @Test
    fun searchIsCaseInsensitiveOnNameAndId() {
        val mods = listOf(
            ModCatalogEntry("sodium", "Sodium"),
            ModCatalogEntry("mymod", "My Fancy Mod"),
            ModCatalogEntry("other", "Totally Different"),
        )
        val catalog = ModsCatalog(mods)
        assertEquals(listOf("sodium"), catalog.search("SODIUM").map { it.id })
        assertEquals(listOf("sodium"), catalog.search("  SoDiUm  ").map { it.id })
        assertEquals(listOf("mymod"), catalog.search("fancy").map { it.id })
        assertEquals(listOf("mymod"), catalog.search("MYMOD").map { it.id })
        assertTrue(catalog.search("nomatch").isEmpty())
        assertEquals(3, catalog.search("").size)
    }

    @Test
    fun incompatibilityPredicateFiltersAndCounts() {
        val mods = listOf(
            ModCatalogEntry("sodium", "Sodium"),
            ModCatalogEntry("iris", "Iris"),
            ModCatalogEntry("mymod", "My Mod"),
        )
        val catalog = ModsCatalog(
            mods,
            isEnabled = { it.id != "mymod" },
            isIncompatible = { it.id == "iris" },
        )
        assertTrue(catalog.isIncompatible(mods[1]))
        assertEquals(listOf("iris"), catalog.filter(ModsFilter.INCOMPATIBLE).map { it.id })
        assertEquals(1, catalog.count(ModsFilter.INCOMPATIBLE))
        // An incompatible mod is never counted as enabled.
        assertEquals(listOf("sodium"), catalog.filter(ModsFilter.ENABLED).map { it.id })
        assertEquals(listOf("mymod"), catalog.filter(ModsFilter.DISABLED).map { it.id })
        for (f in ModsFilter.values()) {
            assertEquals(catalog.count(f), catalog.filter(f).size)
            assertEquals(catalog.filter(f).size, catalog.counts()[f])
        }
    }

    @Test
    fun countsAreComputedOverSearchResults() {
        val mods = listOf(
            ModCatalogEntry("sodium", "Sodium"),
            ModCatalogEntry("sodium-extra", "Sodium Extra"),
            ModCatalogEntry("mymod", "My Mod"),
        )
        val catalog = ModsCatalog(
            mods,
            isEnabled = { it.id == "sodium" },
            isIncompatible = { it.id == "sodium-extra" },
        )
        val query = "SODIUM"
        assertEquals(2, catalog.count(ModsFilter.ALL, query))
        assertEquals(1, catalog.count(ModsFilter.ENABLED, query))
        assertEquals(1, catalog.count(ModsFilter.DISABLED, query))
        assertEquals(1, catalog.count(ModsFilter.INCOMPATIBLE, query))
        val counts = catalog.counts(query)
        for (f in ModsFilter.values()) {
            assertEquals(catalog.filter(f, query).size, counts[f])
            assertEquals(catalog.count(f, query), counts[f])
        }
        assertEquals(3, catalog.counts()[ModsFilter.ALL])
        assertEquals(1, catalog.counts("mymod")[ModsFilter.ALL])
    }

    @Test
    fun everyFilterCountEqualsItsFilteredSize() {
        val mods = listOf(
            ModCatalogEntry("fabricloader", "Fabric Loader"),
            ModCatalogEntry("sodium", "Sodium"),
            ModCatalogEntry("iris", "Iris"),
            ModCatalogEntry("modmenu", "Mod Menu"),
            ModCatalogEntry("mymod", "My Mod"),
            ModCatalogEntry("zzz", "Zzz"),
        )
        val catalog = ModsCatalog(
            mods,
            isEnabled = { it.id != "zzz" },
            isIncompatible = { it.id == "iris" },
        )
        for (query in listOf("", "mod", "SODIUM", "zzz")) {
            for (f in ModsFilter.values()) {
                assertEquals(
                    catalog.filter(f, query).size,
                    catalog.count(f, query),
                    "filter $f with query '$query'",
                )
            }
        }
    }
}
