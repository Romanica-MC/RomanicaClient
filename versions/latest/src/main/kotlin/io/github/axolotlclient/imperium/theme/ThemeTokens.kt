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

package io.github.axolotlclient.imperium.theme

import java.util.LinkedHashMap

/**
 * The Imperium design tokens (docs/design/mockups/imperium-ui.css).
 *
 * A theme is a single JSON file mapping token id -> colour. [DEFAULTS] holds the
 * default Imperial theme values (the values currently shipped in [ImperiumTheme]).
 */
object ThemeTokens {

    /** Canonical token ids, in display order. */
    val IDS: List<String> = listOf(
        // brand
        "imp-accent", "imp-accent-hot", "imp-accent-deep",
        "imp-accent-grad-top", "imp-accent-grad-bottom",
        // surfaces
        "color-surface", "color-layer", "color-layer-hover", "color-panel-base", "color-panel-raised-base",
        "color-field-base", "color-chip-base", "color-component-base", "color-component",
        "color-component-bg", "color-track", "color-border", "color-border-strong",
        // primary / accent fills
        "color-primary", "color-primary-hover", "color-secondary", "color-accent-soft",
        "color-accent", "color-accent-half", "color-text-accent",
        // text
        "color-text", "color-text-secondary", "color-text-tertiary", "color-text-disabled",
        "color-text-on-accent",
        // overlay controls
        "color-overlay-text", "color-overlay-text-secondary", "color-overlay-control",
        "color-overlay-control-hover", "color-overlay-border", "color-overlay-border-hover",
        "color-overlay-glow", "color-overlay-shadow",
        // status
        "color-success", "color-error",
        // module cards
        "card-bg", "card-hover-bg", "card-on-bg", "card-on-border", "card-blocked-bg",
        "card-blocked-border", "card-border", "icon-well", "icon-well-on",
        "icon-well-blocked", "blocked-tag",
        // setting rows
        "row-bg", "row-hover-bg", "row-found-halo"
    )

    /** Default Imperial theme values (the Romanica UI v4 ramp, #249), as ARGB ints.
     * Single source of truth. */
    val DEFAULTS: Map<String, Int> = linkedMapOf(
        "imp-accent" to 0xFFE4C182.toInt(),
        "imp-accent-hot" to 0xFFF4E3B8.toInt(),
        "imp-accent-deep" to 0xFFC9A45C.toInt(),
        "imp-accent-grad-top" to 0xFFEED9A4.toInt(),
        "imp-accent-grad-bottom" to 0xFFD9B473.toInt(),
        "color-surface" to 0xDB0B1121.toInt(),
        "color-layer" to 0x0BFFFFFF.toInt(),
        "color-layer-hover" to 0x17FFFFFF.toInt(),
        "color-panel-base" to 0xEB10192F.toInt(),
        "color-panel-raised-base" to 0xEB1E2A46.toInt(),
        "color-field-base" to 0xA6040812.toInt(),
        "color-chip-base" to 0x14FFFFFF.toInt(),
        "color-component-base" to 0xFF8E96A6.toInt(),
        "color-component" to 0x338E96A6.toInt(),
        "color-component-bg" to 0x8C24365F.toInt(),
        "color-track" to 0x99414E6E.toInt(),
        "color-border" to 0x14FFFFFF.toInt(),
        "color-border-strong" to 0x24FFFFFF.toInt(),
        "color-primary" to 0x40E4C182.toInt(),
        "color-primary-hover" to 0x59E4C182.toInt(),
        "color-secondary" to 0x26E4C182.toInt(),
        "color-accent-soft" to 0x4DE4C182.toInt(),
        "color-accent" to 0x80E4C182.toInt(),
        "color-accent-half" to 0x80E4C182.toInt(),
        "color-text-accent" to 0xFFEFD9A4.toInt(),
        "color-text" to 0xFFF2F5FB.toInt(),
        "color-text-secondary" to 0xB8E2E8F4.toInt(),
        "color-text-tertiary" to 0x8CE2E8F4.toInt(),
        "color-text-disabled" to 0x73E2E8F4.toInt(),
        "color-text-on-accent" to 0xFF241A08.toInt(),
        "color-overlay-text" to 0xFFFFFFFF.toInt(),
        "color-overlay-text-secondary" to 0xC7DFE5EE.toInt(),
        "color-overlay-control" to 0x6B1E2B4E.toInt(),
        "color-overlay-control-hover" to 0x40E4C182.toInt(),
        "color-overlay-border" to 0x29F4E3B8.toInt(),
        "color-overlay-border-hover" to 0x73E4C182.toInt(),
        "color-overlay-glow" to 0x59E4C182.toInt(),
        "color-overlay-shadow" to 0x80000000.toInt(),
        "color-success" to 0xFF62D98C.toInt(),
        "color-error" to 0xFFEF6A52.toInt(),
        "card-bg" to 0x52182647.toInt(),
        "card-hover-bg" to 0xA624365F.toInt(),
        "card-on-bg" to 0x21E4C182.toInt(),
        "card-on-border" to 0x8CE4C182.toInt(),
        "card-blocked-bg" to 0x1AEF6A52.toInt(),
        "card-blocked-border" to 0x73EF6A52.toInt(),
        "card-border" to 0x298E96A6.toInt(),
        "icon-well" to 0x248E96A6.toInt(),
        "icon-well-on" to 0x38E4C182.toInt(),
        "icon-well-blocked" to 0x29EF6A52.toInt(),
        "blocked-tag" to 0xFFF0A088.toInt(),
        "row-bg" to 0x61182647.toInt(),
        "row-hover-bg" to 0x9924365F.toInt(),
        "row-found-halo" to 0x26E4C182.toInt()
    )

    fun isToken(key: String): Boolean = IDS.contains(key)

    /** Parse a colour spec: "#rrggbb", "#aarrggbb", "#rgb", "rgba(r,g,b,a)". */
    fun parseColor(spec: String): Int {
        val s = spec.trim()
        if (s.startsWith("#")) {
            val hex = s.substring(1)
            return when (hex.length) {
                3 -> {
                    val r = hex[0].toString().repeat(2)
                    val g = hex[1].toString().repeat(2)
                    val b = hex[2].toString().repeat(2)
                    ("FF" + r + g + b).toLong(16).toInt()
                }
                6 -> ("FF" + hex).toLong(16).toInt()
                8 -> hex.toLong(16).toInt()
                else -> throw IllegalArgumentException("Bad colour: $spec")
            }
        }
        if (s.startsWith("rgba", ignoreCase = true)) {
            val inside = s.substringAfter('(').substringBefore(')')
            val parts = inside.split(",").map { it.trim() }
            require(parts.size == 4) { "Bad rgba: $spec" }
            val r = parts[0].toInt()
            val g = parts[1].toInt()
            val b = parts[2].toInt()
            val a = parts[3].toFloat()
            val ai = Math.round(a.coerceIn(0f, 1f) * 255f).toInt()
            return (ai shl 24) or (r shl 16) or (g shl 8) or (b and 0xFF)
        }
        // allow bare integer (ARGB)
        return s.toLong().toInt()
    }

    /** Format an ARGB int as "#aarrggbb". */
    fun formatColor(argb: Int): String {
        return "#%08x".format(argb.toLong() and 0xFFFFFFFFL)
    }

    private fun linkedMapOf(vararg entries: Pair<String, Int>): Map<String, Int> {
        val m = LinkedHashMap<String, Int>()
        for ((k, v) in entries) m[k] = v
        return m
    }
}
