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

/**
 * Pure conversion of styled text segments to legacy `§` formatting codes (the "Copy with
 * formatting" chat-copy action, issue #8). The Minecraft-facing walk lives in `ChatCopy`;
 * this core takes already-extracted segments so it unit-tests without a client.
 */
object LegacyChatFormatter {
    /** One run of text under one effective style. [colorCode] is the legacy code letter, or null. */
    data class Segment(
        val text: String,
        val colorCode: Char? = null,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underlined: Boolean = false,
        val strikethrough: Boolean = false,
        val obfuscated: Boolean = false
    )

    private val PLAIN = Segment("")

    @JvmStatic
    fun format(segments: List<Segment>): String {
        val out = StringBuilder()
        var current = PLAIN
        for (segment in segments) {
            if (segment.text.isEmpty()) {
                continue
            }
            val style = segment.copy(text = "")
            if (style != current) {
                out.append('§').append('r')
                style.colorCode?.let { out.append('§').append(it) }
                if (style.bold) out.append("§l")
                if (style.italic) out.append("§o")
                if (style.underlined) out.append("§n")
                if (style.strikethrough) out.append("§m")
                if (style.obfuscated) out.append("§k")
                current = style
            }
            out.append(segment.text)
        }
        return out.toString()
    }
}
