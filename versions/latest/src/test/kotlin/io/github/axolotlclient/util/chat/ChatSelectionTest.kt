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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Issue #8: screenshot-chat selected range (drag selection, hit-test and crop geometry). */
class ChatSelectionTest {

    @BeforeEach
    fun reset() {
        ChatSelection.clear()
    }

    @Test
    fun pressAloneDoesNotSelect() {
        ChatSelection.press(3)
        assertNull(ChatSelection.range)
        assertFalse(ChatSelection.isSelecting())
    }

    @Test
    fun dragSelectsBothDirections() {
        ChatSelection.press(2)
        ChatSelection.drag(5)
        assertEquals(2..5, ChatSelection.range)
        ChatSelection.drag(0)
        assertEquals(0..2, ChatSelection.range)
        assertTrue(ChatSelection.isSelecting())
    }

    @Test
    fun releaseKeepsSelectionForScreenshot() {
        ChatSelection.press(4)
        ChatSelection.drag(6)
        ChatSelection.release()
        assertEquals(4..6, ChatSelection.range)
        assertFalse(ChatSelection.isSelecting())
    }

    @Test
    fun pressOutsideChatKeepsSelection() {
        ChatSelection.press(4)
        ChatSelection.drag(6)
        ChatSelection.release()
        ChatSelection.press(null) // input row / camera button
        assertEquals(4..6, ChatSelection.range)
    }

    @Test
    fun newPressOnLineStartsOver() {
        ChatSelection.press(4)
        ChatSelection.drag(6)
        ChatSelection.release()
        ChatSelection.press(1)
        assertNull(ChatSelection.range)
    }

    @Test
    fun historyChangeKeepsOnlyAnActiveDrag() {
        ChatSelection.press(1)
        ChatSelection.drag(3)
        ChatSelection.onHistoryChanged()
        assertEquals(1..3, ChatSelection.range)
        ChatSelection.release()
        ChatSelection.onHistoryChanged()
        assertNull(ChatSelection.range)
    }

    @Test
    fun lineAtMapsBottomUp() {
        // bottom = 300 - 40 = 260, 20 lines * 9 px at scale 1
        assertEquals(0, ChatSelection.lineAt(260, 300, 9, 1.0, 20))
        assertEquals(1, ChatSelection.lineAt(251, 300, 9, 1.0, 20))
        assertEquals(1, ChatSelection.lineAt(250, 300, 9, 1.0, 20))
        assertEquals(19, ChatSelection.lineAt(80, 300, 9, 1.0, 20))
        assertNull(ChatSelection.lineAt(79, 300, 9, 1.0, 20))
        assertNull(ChatSelection.lineAt(261, 300, 9, 1.0, 20))
    }

    @Test
    fun lineAtAccountsForChatScale() {
        // bottom = 260, local bottom = 130 at scale 2
        assertEquals(0, ChatSelection.lineAt(260, 300, 9, 2.0, 20))
        assertEquals(1, ChatSelection.lineAt(242, 300, 9, 2.0, 20))
        assertEquals(19, ChatSelection.lineAt(-100, 300, 9, 2.0, 20))
        assertNull(ChatSelection.lineAt(-101, 300, 9, 2.0, 20))
    }

    @Test
    fun lineAtRejectsEmptyChat() {
        assertNull(ChatSelection.lineAt(200, 300, 9, 1.0, 0))
    }

    @Test
    fun selectionRectCoversTheRange() {
        val rect = ChatSelection.selectionRect(300, 9, 1.0, 100, 2, 2..4)
        // bottom 260: lines 2..4 span y 215..242
        assertEquals(ChatSelection.GuiRect(-2, 215, 104, 27), rect)
    }

    @Test
    fun selectionRectScalesWithChatScale() {
        val rect = ChatSelection.selectionRect(300, 9, 1.5, 100, 2, 2..4)
        assertEquals(-2, rect.x)
        assertEquals(260 - 68, rect.y)
        assertEquals(104, rect.width)
        assertEquals(233 - 192, rect.height)
    }
}
