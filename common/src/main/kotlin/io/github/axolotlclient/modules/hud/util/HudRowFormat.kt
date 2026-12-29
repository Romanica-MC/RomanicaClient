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
 * Shared row formatting for text/info HUD entries (issue #196).
 *
 * A row is the module label plus its value: by default `<Label>: <value>`, with
 * the label drawn in its own (muted) colour and the value in the entry's text
 * colour. The label position (`BEFORE`, `AFTER`, `HIDDEN`) controls where the
 * label sits relative to the value, and the label wrap style controls how the
 * label text is set off from the row text.
 */
enum class LabelPosition {
    /** The label comes first: `<Label>: <value>`. */
    BEFORE,

    /** The value comes first, then the label: `<value> <Label>`. */
    AFTER,

    /** No label is drawn. */
    HIDDEN
}

enum class LabelWrapStyle {
    COLON,
    BRACKETS,
    DASH,
    NONE
}

/**
 * One drawable part of a row. [HudRowPart.Label] parts are drawn with the label
 * colour; [HudRowPart.Value] parts are drawn with the value (text) colour.
 */
sealed interface HudRowPart {
    /** The part text. */
    val text: String

    /** The label part text, already set off from the value (e.g. `"FPS: "`). */
    data class Label(override val text: String) : HudRowPart

    /** The value part text. */
    data class Value(override val text: String) : HudRowPart
}

/** A formatted row: an ordered list of [HudRowPart]s. */
data class HudRow(val parts: List<HudRowPart>) {
    /** The concatenated row text (used for width measurement). */
    val text: String
        get() = parts.joinToString("") { it.text }
}

/** The [HudRowFormat] configuration of one entry. */
class HudRowFormat(
    val labelPosition: LabelPosition = LabelPosition.BEFORE,
    val labelWrap: LabelWrapStyle = LabelWrapStyle.COLON,
)

/**
 * Builds the row for a label (may be null/blank) and a value.
 *
 * A null or blank label (or [LabelPosition.HIDDEN]) yields a single value part.
 * Otherwise the label is wrapped per [labelWrap] and placed before the value
 * ([BEFORE]) or after it ([AFTER]).
 */
fun HudRowFormat.build(label: String?, value: String): HudRow {
    val textLabel = label?.takeIf { it.isNotBlank() }
    if (textLabel == null || labelPosition == LabelPosition.HIDDEN) {
        return HudRow(listOf(HudRowPart.Value(value)))
    }
    return when (labelPosition) {
        LabelPosition.BEFORE -> HudRow(
            listOf(HudRowPart.Label(labelWrap.wrap(textLabel)), HudRowPart.Value(value)),
        )
        LabelPosition.AFTER -> HudRow(listOf(HudRowPart.Value(value), HudRowPart.Label(textLabel)))
        LabelPosition.HIDDEN -> HudRow(listOf(HudRowPart.Value(value)))
    }
}

private fun LabelWrapStyle.wrap(label: String): String = when (this) {
    LabelWrapStyle.COLON -> "$label: "
    LabelWrapStyle.BRACKETS -> "[$label] "
    LabelWrapStyle.DASH -> "$label - "
    LabelWrapStyle.NONE -> "$label "
}
