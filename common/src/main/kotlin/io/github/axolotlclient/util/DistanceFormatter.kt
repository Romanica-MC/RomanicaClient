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

package io.github.axolotlclient.util

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure, Minecraft-free formatter for the compact block distances shown by the
 * Waypoints and Breadcrumbs HUDs ("42m", "1.2km", ...).
 *
 * The [format] method keeps a last-value cache so [String.format] only runs when
 * the *rounded* value changes: tiny movements that round to the same metre or
 * tenth-of-a-kilometre reuse the previously built string instead of rebuilding
 * it every frame. The cache key is the rounded value together with the configured
 * locale and kilometre suffix, so a change of either invalidates it.
 */
class DistanceFormatter(
    private val locale: Locale = Locale.ROOT,
    private val kilometerSuffix: String = "m",
) {
    private var cachedKey: Long? = null
    private var cachedText: String? = null

    /** Number of times [format] actually rebuilt the string (cache misses). */
    var formatCount: Int = 0
        private set

    fun format(distance: Double): String {
        val key = cacheKey(distance)
        val cached = cachedText
        if (cachedKey == key && cached != null) {
            return cached
        }
        val text = build(distance)
        cachedKey = key
        cachedText = text
        formatCount++
        return text
    }

    /** Clears the cache (useful for tests). */
    fun reset() {
        cachedKey = null
        cachedText = null
        formatCount = 0
    }

    private fun cacheKey(distance: Double): Long {
        // The key is the value the output actually depends on: metres round to an
        // integer, kilometres to one decimal. Locale and unit are fixed per
        // instance, so they do not need to be part of the key.
        return if (distance < 1000) {
            distance.roundToInt().toLong()
        } else {
            // Negative so 1.2 km (12 tenths) never matches a cached 12 m.
            -Math.round(distance / 1000.0 * 10.0)
        }
    }

    private fun build(distance: Double): String {
        if (distance < 1000) {
            return distance.roundToInt().toString() + "m"
        }
        return String.format(locale, "%.1fk", distance / 1000).replace(',', '.') + kilometerSuffix
    }
}
