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

package io.github.axolotlclient.util.chat

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Drag selection over the chat lines of the open chat screen (issue #8: screenshot chat
 * "or a selected range"). Line 0 is the newest line at the bottom and indices grow upwards,
 * matching vanilla's per-line render index.
 *
 * The chat is drawn inside a pose translated to the bottom-left corner and scaled by the
 * chat scale, so hit-testing converts GUI y into that local space with the same geometry
 * vanilla's own per-line lambda uses.
 */
object ChatSelection {
    /** A rectangle in GUI units, before the GUI scale is applied. */
    data class GuiRect(val x: Int, val y: Int, val width: Int, val height: Int)

    /** The selected line range (inclusive), or null when nothing is selected. */
    var range: IntRange? = null
        private set

    private var pressLine: Int? = null
    private var anchor: Int? = null

    /** Whether a drag is in progress (button still held). */
    fun isSelecting(): Boolean = pressLine != null && anchor != null

    @JvmStatic
    fun isSelected(line: Int): Boolean = range?.contains(line) == true

    /**
     * Left button went down on [line], or off the chat lines when null. A line starts a new
     * selection; anywhere else (input row, camera button) leaves the current one untouched so
     * the screenshot action can still use it.
     */
    fun press(line: Int?) {
        if (line == null) {
            pressLine = null
            return
        }
        pressLine = line
        anchor = null
        range = null
    }

    /** Pointer moved over [line] with the button held; dragging onto another line selects. */
    fun drag(line: Int) {
        val start = pressLine ?: return
        if (anchor == null) {
            if (line == start) {
                return
            }
            anchor = start
        }
        range = minOf(anchor!!, line)..maxOf(anchor!!, line)
    }

    /** Button released: the selection survives for the screenshot action. */
    fun release() {
        pressLine = null
    }

    fun clear() {
        pressLine = null
        anchor = null
        range = null
    }

    /** New chat history shifts line indices; keep an in-progress drag alive. */
    fun onHistoryChanged() {
        if (!isSelecting()) {
            clear()
        }
    }

    /**
     * Visible line index under [guiY] (0 = bottom), or null outside the chat area.
     * [lineHeight] is vanilla's local line height and the chat is drawn at [chatScale].
     */
    fun lineAt(guiY: Int, guiHeight: Int, lineHeight: Int, chatScale: Double, visibleLines: Int): Int? {
        if (visibleLines <= 0 || lineHeight <= 0 || chatScale <= 0.0) {
            return null
        }
        val bottom = guiHeight - 40
        val top = bottom - (visibleLines * lineHeight * chatScale).roundToInt()
        if (guiY < top || guiY > bottom) {
            return null
        }
        val localBottom = floor(bottom / chatScale).toInt()
        val localY = (guiY - bottom) / chatScale + localBottom
        return floor((localBottom - localY) / lineHeight).toInt().coerceIn(0, visibleLines - 1)
    }

    /** GUI-space rectangle covering [range] in the focused chat, for the screenshot crop. */
    fun selectionRect(
        guiHeight: Int, lineHeight: Int, chatScale: Double, chatWidth: Int, pad: Int, range: IntRange
    ): GuiRect {
        val bottom = guiHeight - 40
        val top = bottom - ((range.last + 1) * lineHeight * chatScale).roundToInt()
        val selectedBottom = bottom - (range.first * lineHeight * chatScale).roundToInt()
        return GuiRect(-pad, top, chatWidth + 2 * pad, (selectedBottom - top).coerceAtLeast(1))
    }
}
