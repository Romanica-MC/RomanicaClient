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

package io.github.axolotlclient.imperium.menu

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PauseButtonPolicyTest {

    @Test
    fun designButtonsOpenMenuAndHudEditor() {
        assertEquals(2, PauseButtonPolicy.DESIGN.size)
        assertEquals("imperiumclient.pause.imperium_client", PauseButtonPolicy.DESIGN[0].labelKey)
        assertEquals(PauseButtonTarget.MENU, PauseButtonPolicy.DESIGN[0].target)
        assertEquals("imperiumclient.pause.hud_editor", PauseButtonPolicy.DESIGN[1].labelKey)
        assertEquals(PauseButtonTarget.HUD_EDIT, PauseButtonPolicy.DESIGN[1].target)
    }

    @Test
    fun rectsStayInsideThePauseScreenBounds() {
        val screenWidth = 854
        val screenHeight = 480
        val firstY = screenHeight - 30
        val rects = PauseButtonPolicy.rects(screenWidth, screenHeight, firstY)
        assertEquals(2, rects.size)
        for ((_, rect) in rects) {
            assertTrue(rect.x >= 0, "x off-screen: $rect")
            assertTrue(rect.y >= 0, "y off-screen: $rect")
            assertTrue(rect.x + rect.width <= screenWidth, "x overflow: $rect")
            assertTrue(rect.y + rect.height <= screenHeight, "y overflow: $rect")
        }
        assertEquals(firstY, rects[0].second.y)
        assertEquals(firstY - PauseButtonPolicy.STEP, rects[1].second.y)
    }

    @Test
    fun rectsDropButtonsThatDoNotFit() {
        val tiny = PauseButtonPolicy.rects(50, 50, 40)
        assertTrue(tiny.isEmpty(), "no button fits in a 50x50 screen")
    }
}