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

import com.google.gson.JsonParser
import java.io.Reader

/**
 * Pure cache and rebuild-gating logic for [PackDisplayHud] (issue #247).
 *
 * The resource reload event used to clear and rebuild every widget, re-reading and
 * re-registering each pack icon and re-parsing each `pack.mcmeta`. This holds:
 *
 * - the ordered displayed pack identities plus the build-affecting options, compared as the
 *   rebuild signature so an unchanged selection skips rebuilding entirely;
 * - icons keyed by pack id (a failed load is never cached);
 * - descriptions keyed by pack id, caching `null` for absent/blank/unreadable metadata.
 *
 * No Minecraft types are used here so the behaviour is unit-testable without a client.
 */
class PackDisplayCache<I : Any, D> {

    data class PackKey(val id: String, val title: String)

    data class BuildKey(
        val packs: List<PackKey>,
        val trimExtension: Boolean,
        val displayDescription: Boolean
    )

    private val icons = HashMap<String, I>()
    private val descriptions = HashMap<String, D?>()
    private var lastBuildKey: BuildKey? = null

    /** Number of build attempts that actually ran (skipped reloads do not count). */
    var rebuildCount: Int = 0
        private set

    /** Number of icons read from a pack (cache misses that succeeded). */
    var iconLoadCount: Int = 0
        private set

    /** Number of `pack.mcmeta` parses (cache misses while descriptions are requested). */
    var descriptionParseCount: Int = 0
        private set

    /** True when [key] differs from the last build attempt's signature. */
    fun needsRebuild(key: BuildKey): Boolean = lastBuildKey != key

    /**
     * Runs [build] only when [key] differs from the last build attempt's key. The key is
     * recorded even if [build] throws, so a broken attempt cannot rerun every frame.
     */
    fun rebuildIfNeeded(key: BuildKey, build: () -> Unit) {
        if (lastBuildKey == key) return
        try {
            build()
        } finally {
            lastBuildKey = key
            rebuildCount++
        }
    }

    /** Returns the cached icon for [packId], loading it once on a miss; failures are not cached. */
    fun icon(packId: String, load: () -> I): I {
        val cached = icons[packId]
        if (cached != null) return cached
        val loaded = load()
        icons[packId] = loaded
        iconLoadCount++
        return loaded
    }

    /**
     * Returns the cached description for [packId]. When [requested] is false returns null
     * without touching the cache. Otherwise [parse] runs once per pack id and its result
     * (including null for missing, blank or unreadable metadata) is cached.
     */
    fun description(packId: String, requested: Boolean, parse: () -> D?): D? {
        if (!requested) return null
        if (descriptions.containsKey(packId)) return descriptions[packId]
        val parsed = parse()
        descriptions[packId] = parsed
        descriptionParseCount++
        return parsed
    }
}

/** Best-effort parser for the description line of a `pack.mcmeta` document (unchanged rules). */
object PackMetaDescription {

    @JvmStatic
    fun parse(reader: Reader): String? {
        return try {
            val root = JsonParser.parseReader(reader)
            if (!root.isJsonObject) {
                return null
            }
            val description = root.asJsonObject.get("description")
            if (description != null && description.isJsonPrimitive) {
                val text = description.asString
                return if (text.isBlank()) null else text
            }
            if (description != null && description.isJsonObject && description.asJsonObject.has("text")) {
                val text = description.asJsonObject.get("text").asString
                return if (text.isBlank()) null else text
            }
            null
        } catch (ignored: Exception) {
            null
        }
    }
}
