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

package io.github.axolotlclient.modules.hud.util

/**
 * Cache for the formatted row of a text HUD entry (issue #196).
 *
 * The cached [CachedRow] (row text parts plus measured width) is reused while
 * the cache key is unchanged; the key is the (label, value) pair, so a change
 * of either rebuilds the row while an unchanged pair reuses the previously
 * built row instead of re-formatting and re-measuring it.
 */
class HudTextCache {
    private var cachedKey: Any? = null
    private var cachedRow: CachedRow? = null

    /** Number of times [get] actually built a row (cache misses). */
    var rebuildCount: Int = 0
        private set

    fun get(key: Any?, build: () -> CachedRow): CachedRow {
        if (cachedKey != key || cachedRow == null) {
            val row = build()
            cachedKey = key
            cachedRow = row
            rebuildCount++
        }
        return cachedRow!!
    }

    /** Clears the cache (used on language reload so translated labels are re-read). */
    fun reset() {
        cachedKey = null
        cachedRow = null
        rebuildCount = 0
    }
}

/** A cached [HudRow] plus its measured width. */
data class CachedRow(val row: HudRow, val width: Int)
