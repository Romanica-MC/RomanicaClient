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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Copy-with-formatting core (issue #8): styled segments to legacy `§` codes. */
class LegacyChatFormatterTest {

    @Test
    fun plainTextHasNoCodes() {
        assertEquals(
            "hello world",
            LegacyChatFormatter.format(listOf(LegacyChatFormatter.Segment("hello world")))
        )
    }

    @Test
    fun styledSegmentGetsResetAndCodes() {
        assertEquals(
            "§r§6§lBob§r: hi",
            LegacyChatFormatter.format(
                listOf(
                    LegacyChatFormatter.Segment("Bob", colorCode = '6', bold = true),
                    LegacyChatFormatter.Segment(": hi")
                )
            )
        )
    }

    @Test
    fun sameStyleRunsAreNotSplit() {
        assertEquals(
            "§r§aone two",
            LegacyChatFormatter.format(
                listOf(
                    LegacyChatFormatter.Segment("one ", colorCode = 'a'),
                    LegacyChatFormatter.Segment("two", colorCode = 'a')
                )
            )
        )
    }

    @Test
    fun decorationsEmitInFixedOrder() {
        assertEquals(
            "§r§c§l§o§n§m§kX",
            LegacyChatFormatter.format(
                listOf(
                    LegacyChatFormatter.Segment(
                        "X", colorCode = 'c', bold = true, italic = true,
                        underlined = true, strikethrough = true, obfuscated = true
                    )
                )
            )
        )
    }

    @Test
    fun emptySegmentsAreSkipped() {
        assertEquals("", LegacyChatFormatter.format(emptyList()))
        assertEquals(
            "x",
            LegacyChatFormatter.format(
                listOf(LegacyChatFormatter.Segment("", colorCode = 'c'), LegacyChatFormatter.Segment("x"))
            )
        )
    }
}
