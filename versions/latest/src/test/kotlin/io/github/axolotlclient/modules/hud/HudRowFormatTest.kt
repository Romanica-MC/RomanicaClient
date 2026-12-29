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

package io.github.axolotlclient.modules.hud

import io.github.axolotlclient.modules.hud.util.HudRow
import io.github.axolotlclient.modules.hud.util.HudRowFormat
import io.github.axolotlclient.modules.hud.util.HudRowPart
import io.github.axolotlclient.modules.hud.util.LabelPosition
import io.github.axolotlclient.modules.hud.util.LabelWrapStyle
import io.github.axolotlclient.modules.hud.util.build
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HudRowFormatTest {

    private fun partTexts(row: HudRow): List<String> = row.parts.map { it.text }

    @Test
    fun `default row is label before value with colon wrap`() {
        val row = HudRowFormat().build("FPS", "60")
        assertEquals(listOf("FPS: ", "60"), partTexts(row))
        assertEquals("FPS: 60", row.text)
        assertTrue(row.parts[0] is HudRowPart.Label)
        assertTrue(row.parts[1] is HudRowPart.Value)
    }

    @Test
    fun `null label yields value only`() {
        val row = HudRowFormat().build(null, "60")
        assertEquals(listOf("60"), partTexts(row))
        assertEquals("60", row.text)
    }

    @Test
    fun `blank label yields value only`() {
        val row = HudRowFormat().build("   ", "60")
        assertEquals(listOf("60"), partTexts(row))
    }

    @Test
    fun `hidden label yields value only`() {
        val row = HudRowFormat(labelPosition = LabelPosition.HIDDEN).build("FPS", "60")
        assertEquals(listOf("60"), partTexts(row))
    }

    @Test
    fun `after position puts value before label`() {
        val row = HudRowFormat(labelPosition = LabelPosition.AFTER).build("FPS", "60")
        assertEquals(listOf("60", "FPS"), partTexts(row))
        assertTrue(row.parts[0] is HudRowPart.Value)
        assertTrue(row.parts[1] is HudRowPart.Label)
    }

    @Test
    fun `label wrap styles set off the label differently`() {
        assertEquals(listOf("[FPS] ", "60"), partTexts(HudRowFormat(labelWrap = LabelWrapStyle.BRACKETS).build("FPS", "60")))
        assertEquals(listOf("FPS - ", "60"), partTexts(HudRowFormat(labelWrap = LabelWrapStyle.DASH).build("FPS", "60")))
        assertEquals(listOf("FPS ", "60"), partTexts(HudRowFormat(labelWrap = LabelWrapStyle.NONE).build("FPS", "60")))
    }
}
