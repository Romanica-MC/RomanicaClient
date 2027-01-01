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

/**
 * Minecraft-free catalog of the mods shown on the Mods screen (issue #232).
 *
 * Each mod is classified into a category tag (Core / Rendering / Utility / Your own mod)
 * and gains a Disabled tag when the injected enabled predicate says it is disabled.
 * Incompatibility is supplied by an injected metadata-based predicate and is empty by
 * default until #235 wires real dependency checks.
 */
class ModsCatalog @JvmOverloads constructor(
    val mods: List<ModCatalogEntry>,
    private val isEnabled: (ModCatalogEntry) -> Boolean = { true },
    private val isIncompatible: (ModCatalogEntry) -> Boolean = { false },
    private val coreModIds: Set<String> = DEFAULT_CORE_MOD_IDS,
    private val renderingModIds: Set<String> = DEFAULT_RENDERING_MOD_IDS,
    private val utilityModIds: Set<String> = DEFAULT_UTILITY_MOD_IDS,
) {

    @JvmOverloads
    constructor(
        modIds: Collection<String>,
        isEnabled: (String) -> Boolean = { true },
        isIncompatible: (String) -> Boolean = { false },
    ) : this(
        modIds.map { ModCatalogEntry(it, it) },
        { e -> isEnabled(e.id) },
        { e -> isIncompatible(e.id) },
    )

    enum class Filter { ALL, ENABLED, DISABLED, INCOMPATIBLE }

    fun isEnabled(mod: ModCatalogEntry): Boolean = isEnabled.invoke(mod)
    fun isIncompatible(mod: ModCatalogEntry): Boolean = isIncompatible.invoke(mod)
    fun isDisabled(mod: ModCatalogEntry): Boolean = !isEnabled(mod)

    /** Category tag for [mod], ignoring enabled/disabled state. */
    fun categoryTag(mod: ModCatalogEntry): StateTag {
        val id = mod.id.lowercase()
        return when {
            id in coreModIds.map { it.lowercase() } -> StateTag.CORE
            id in renderingModIds.map { it.lowercase() } -> StateTag.RENDERING
            id in utilityModIds.map { it.lowercase() } -> StateTag.UTILITY
            else -> StateTag.YOUR_OWN_MOD
        }
    }

    /** All state tags for [mod], category first, then Disabled when applicable. */
    fun tags(mod: ModCatalogEntry): List<StateTag> {
        val result = mutableListOf(categoryTag(mod))
        if (isDisabled(mod)) result.add(StateTag.DISABLED)
        return result
    }

    /** Primary (highest precedence) state tag for [mod]. */
    fun primaryTag(mod: ModCatalogEntry): StateTag =
        if (isDisabled(mod)) StateTag.DISABLED else categoryTag(mod)

    fun tag(mod: ModCatalogEntry): StateTag = primaryTag(mod)
    fun stateTags(mod: ModCatalogEntry): List<StateTag> = tags(mod)
    fun stateTag(mod: ModCatalogEntry): StateTag = primaryTag(mod)

    fun tagForId(id: String): StateTag {
        val mod = mods.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ModCatalogEntry(id, id)
        return primaryTag(mod)
    }

    fun tagsForId(id: String): List<StateTag> {
        val mod = mods.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ModCatalogEntry(id, id)
        return tags(mod)
    }

    private fun matchesSearch(mod: ModCatalogEntry, search: String): Boolean {
        if (search.isBlank()) return true
        val q = search.trim().lowercase()
        return mod.name.lowercase().contains(q) || mod.id.lowercase().contains(q)
    }

    private fun matchesFilter(mod: ModCatalogEntry, filter: Filter): Boolean = when (filter) {
        Filter.ALL -> true
        Filter.ENABLED -> isEnabled(mod) && !isIncompatible(mod)
        Filter.DISABLED -> isDisabled(mod)
        Filter.INCOMPATIBLE -> isIncompatible(mod)
    }

    fun search(search: String): List<ModCatalogEntry> =
        mods.filter { matchesSearch(it, search) }

    fun filter(filter: Filter, search: String = ""): List<ModCatalogEntry> =
        search(search).filter { matchesFilter(it, filter) }

    fun filtered(filter: Filter, search: String = ""): List<ModCatalogEntry> = filter(filter, search)
    fun mods(filter: Filter, search: String = ""): List<ModCatalogEntry> = filter(filter, search)
    fun entries(filter: Filter, search: String = ""): List<ModCatalogEntry> = filter(filter, search)
    fun results(filter: Filter, search: String = ""): List<ModCatalogEntry> = filter(filter, search)

    fun searchByName(search: String): List<ModCatalogEntry> = search(search)
    fun filterByName(search: String): List<ModCatalogEntry> = search(search)

    fun count(filter: Filter, search: String = ""): Int = filter(filter, search).size

    fun counts(search: String = ""): Map<Filter, Int> =
        Filter.values().associateWith { count(it, search) }

    fun chipCounts(search: String = ""): Map<Filter, Int> = counts(search)
    fun countsFor(search: String = ""): Map<Filter, Int> = counts(search)

    companion object {
        val DEFAULT_CORE_MOD_IDS: Set<String> = setOf(
            "minecraft", "java", "fabricloader", "fabric", "fabric-api",
            "axolotlclient", "imperium", "axolotl-client", "fabric-language-kotlin",
        )
        val DEFAULT_RENDERING_MOD_IDS: Set<String> = setOf(
            "sodium", "lithium", "iris", "entityculling", "immediatelyfast",
            "modernfix", "sodium-extra", "dynamicfps", "embeddium", "rubidium",
            "oculus", "canvas", "indium",
        )
        val DEFAULT_UTILITY_MOD_IDS: Set<String> = setOf(
            "modmenu", "cloth-config", "cloth-config2", "fabric-resource-loader-v0",
            "fabric-screen-api-v1", "fabric-key-binding-api-v1", "fabric-lifecycle-events-v1",
        )

        // Aliases for the tag enum under common names.
        typealias Tag = StateTag
        typealias ModTag = StateTag
        typealias ModStateTag = StateTag
    }

    // Nested aliases so ModsCatalog.Tag etc. resolve.
    typealias Tag = StateTag
    typealias ModTag = StateTag
    typealias ModStateTag = StateTag
    typealias FilterAlias = Filter
}

enum class StateTag {
    CORE, RENDERING, UTILITY, DISABLED, YOUR_OWN_MOD;

    companion object {
        // Convenience aliases for common naming of the "your own mod" entry.
        val YOUR_OWN: StateTag get() = YOUR_OWN_MOD
        val YOUR_OWN_MODS: StateTag get() = YOUR_OWN_MOD
    }
}

// Top-level aliases for the filter enum / catalog entry.
typealias ModsFilter = ModsCatalog.Filter
typealias ModCatalogEntry = ModCatalogEntryData
typealias ModEntry = ModCatalogEntryData
typealias CatalogMod = ModCatalogEntryData

data class ModCatalogEntryData(
    @JvmField val id: String,
    @JvmField val name: String = id,
)
