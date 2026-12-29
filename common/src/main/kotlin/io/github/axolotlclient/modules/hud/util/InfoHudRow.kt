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
 * One row of the Info HUD: a label (drawn with [labelColor]) and a value (drawn
 * with [valueColor]). Either can be null when the row has no label or no value.
 */
data class InfoHudRow(
    val label: String?,
    val value: String?,
    val labelColor: Int? = null,
    val valueColor: Int? = null,
)

/**
 * A text/info HUD entry that can expose its current row(s) to the Info HUD.
 * The rows hide when they have no value.
 */
interface InfoHudRowSource {
    fun infoRows(): List<InfoHudRow>
}

/** Adapter that collects the rows of every [InfoHudRowSource]. */
object InfoHudRowAdapter {
    fun collect(sources: Iterable<InfoHudRowSource>): List<InfoHudRow> {
        val rows = ArrayList<InfoHudRow>()
        for (source in sources) {
            for (row in source.infoRows()) {
                if (!hasValue(row)) {
                    continue
                }
                rows.add(row)
            }
        }
        return rows
    }

    private fun hasValue(row: InfoHudRow): Boolean = !row.value.isNullOrBlank()
}
