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
 */

package io.github.axolotlclient.modules.legions

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TntFlightRecorderTest {

    @Test
    fun recordingSyntheticSnapshotsYieldsExpectedFrameAndPerFrameCounts() {
        val recorder = TntFlightRecorder()
        recorder.record(3, 5)
        recorder.record(1, 2)
        recorder.record(0, 0)

        assertEquals(3, recorder.frameCount)
        assertEquals(3, recorder.frames[0].tntCount)
        assertEquals(5, recorder.frames[0].fallingBlockCount)
        assertEquals(1, recorder.frames[1].tntCount)
        assertEquals(2, recorder.frames[1].fallingBlockCount)
        assertEquals(0, recorder.frames[2].tntCount)
        assertEquals(0, recorder.frames[2].fallingBlockCount)
    }

    @Test
    fun nextAndPreviousClampAtEnds() {
        val recorder = TntFlightRecorder()
        recorder.record(1, 1)
        recorder.record(2, 2)

        // already at first frame (index 0)
        assertFalse(recorder.previous(), "previous at first frame must clamp and report no move")
        assertEquals(0, recorder.currentIndex)

        assertTrue(recorder.next(), "next moves to second frame")
        assertEquals(1, recorder.currentIndex)
        assertFalse(recorder.next(), "next at last frame must clamp and report no move")
        assertEquals(1, recorder.currentIndex)

        assertTrue(recorder.previous(), "previous moves back to first frame")
        assertEquals(0, recorder.currentIndex)
    }

    @Test
    fun resetClearsRecording() {
        val recorder = TntFlightRecorder()
        recorder.record(4, 6)
        recorder.record(2, 3)
        recorder.next()
        recorder.reset()

        assertEquals(0, recorder.frameCount)
        assertEquals(0, recorder.currentIndex)
        assertTrue(recorder.isEmpty)
        assertFalse(recorder.recording)
    }

    @Test
    fun maxDurationCapDropsOldestFrames() {
        val recorder = TntFlightRecorder(maxFrames = 3)
        recorder.record(1, 1) // frame 0: 1 tnt
        recorder.record(2, 2) // frame 1
        recorder.record(3, 3) // frame 2
        recorder.record(4, 4) // drops frame 0

        assertEquals(3, recorder.frameCount)
        // oldest dropped: first remaining frame now has 2 tnt
        assertEquals(2, recorder.frames[0].tntCount)
        assertEquals(4, recorder.frames[2].tntCount)
    }

    @Test
    fun maxDurationCapViaSeconds() {
        val recorder = TntFlightRecorder(maxDurationSeconds = 1) // 20 ticks
        assertEquals(20, recorder.maxFrames)
    }

    @Test
    fun hudTextFormatsSpecString() {
        val recorder = TntFlightRecorder()
        recorder.record(34, 120)
        assertEquals("Frame 1/1 \u2013 34 TNT | 120 falling blocks", recorder.hudText())
    }
}
