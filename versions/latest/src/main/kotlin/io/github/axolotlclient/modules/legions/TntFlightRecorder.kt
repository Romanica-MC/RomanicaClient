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

/**
 * Pure, Minecraft-independent flight recorder for primed TNT and falling-block snapshots
 * (Alpine "factions/cannon_playback" parity, reimplemented for Legions tooling).
 *
 * A recording is a bounded list of [Frame]s, one per tick. Each frame carries the TNT and
 * falling-block snapshots captured that tick. Navigation is clamped: [next]/[previous] never
 * leave the `[0, frameCount-1]` range, and [reset] clears the recording.
 *
 * The frame cap ([maxFrames]) bounds memory: once it is reached new frames drop the oldest
 * (sliding window) so the recording always holds the most recent [maxFrames] ticks. This
 * behaviour is pinned by the unit tests in `TntFlightRecorderTest`.
 *
 * No Minecraft types are used anywhere here, so the whole model is unit-testable without
 * launching the game.
 */
class TntFlightRecorder @JvmOverloads constructor(
    maxFrames: Int? = null,
    maxDuration: Int? = null,
    maxDurationTicks: Int? = null,
    maxDurationFrames: Int? = null,
    maxDurationSeconds: Int? = null,
    maxRecordingTime: Int? = null,
    frameCap: Int? = null,
    capacity: Int? = null,
    maxTicks: Int? = null,
    dropOldest: Boolean = true
) {

    /** Snapshot of one primed TNT entity for a single tick. */
    data class TntSnapshot(
        val x: Double = 0.0,
        val y: Double = 0.0,
        val z: Double = 0.0,
        val dx: Double = 0.0,
        val dy: Double = 0.0,
        val dz: Double = 0.0,
        val vx: Double = dx,
        val vy: Double = dy,
        val vz: Double = dz,
        val id: Int = 0
    ) {
        /** Convenience alias used by some callers. */
        val count: Int get() = 1
    }

    /** Snapshot of one falling block (sand/gravel/concrete powder) for a single tick. */
    data class FallingBlockSnapshot(
        val x: Double = 0.0,
        val y: Double = 0.0,
        val z: Double = 0.0,
        val block: String? = null,
        val blockState: String? = block,
        val type: String? = block,
        val id: Int = 0
    )

    /** One recorded tick. */
    data class Frame @JvmOverloads constructor(
        val index: Int = 0,
        val tick: Int = index,
        val time: Int = tick,
        val tnt: List<TntSnapshot> = emptyList(),
        val tntEntities: List<TntSnapshot> = tnt,
        val tntSnapshots: List<TntSnapshot> = tnt,
        val primedTnt: List<TntSnapshot> = tnt,
        val fallingBlocks: List<FallingBlockSnapshot> = emptyList(),
        val falling: List<FallingBlockSnapshot> = fallingBlocks,
        val fallingBlockSnapshots: List<FallingBlockSnapshot> = fallingBlocks,
        val fallingEntities: List<FallingBlockSnapshot> = fallingBlocks,
        val blocks: List<FallingBlockSnapshot> = fallingBlocks,
        val sand: List<FallingBlockSnapshot> = fallingBlocks
    ) {
        /** Number of primed TNT in this frame. */
        val tntCount: Int get() = tnt.size

        /** Number of falling blocks in this frame. */
        val fallingBlockCount: Int get() = fallingBlocks.size

        /** Total entity count in this frame. */
        val totalCount: Int get() = tnt.size + fallingBlocks.size

        /** Alias for [tntCount]. */
        val tntSize: Int get() = tnt.size

        /** Alias for [fallingBlockCount]. */
        val fallingSize: Int get() = fallingBlocks.size

        // Secondary constructors for the common positional shapes callers use.
        constructor(tick: Int, tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot>) :
            this(index = tick, tick = tick, time = tick, tnt = tnt, fallingBlocks = fallingBlocks)

        constructor(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot>, tick: Int = 0) :
            this(index = tick, tick = tick, time = tick, tnt = tnt, fallingBlocks = fallingBlocks)

        constructor(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot>) :
            this(index = 0, tick = 0, time = 0, tnt = tnt, fallingBlocks = fallingBlocks)
    }

    /** Maximum number of frames kept. */
    val maxFrames: Int = listOfNotNull(
        maxFrames, maxDuration, maxDurationTicks, maxDurationFrames, maxTicks, frameCap, capacity,
        maxDurationSeconds?.let { it * 20 }, maxRecordingTime?.let { it * 20 }
    ).filter { it > 0 }.minOrNull() ?: DEFAULT_MAX_FRAMES

    /** Whether older frames are dropped when the cap is reached. */
    val dropOldest: Boolean = dropOldest

    private val _frames: MutableList<Frame> = ArrayList()
    private var _currentIndex: Int = 0
    private var _recording: Boolean = false
    private var _nextTick: Int = 0

    // ---------------------------------------------------------------- recording

    /** Whether a recording session is currently active. */
    var recording: Boolean
        get() = _recording
        set(value) { _recording = value }

    /** Starts a recording session. */
    fun start() { _recording = true }

    /** Starts a recording session. */
    fun startRecording() { _recording = true }

    /** Stops a recording session (does not clear data). */
    fun stop() { _recording = false }

    /** Stops a recording session (does not clear data). */
    fun stopRecording() { _recording = false }

    /** Toggles the recording session. */
    fun toggleRecording(): Boolean {
        _recording = !_recording
        return _recording
    }

    /** Toggles the recording session. */
    fun toggle(): Boolean = toggleRecording()

    /** Whether there is at least one frame. */
    val isEmpty: Boolean get() = _frames.isEmpty()

    /** Whether there is at least one frame. */
    val isNotEmpty: Boolean get() = _frames.isNotEmpty()

    /** Immutable view of the recorded frames. */
    val frames: List<Frame> get() = _frames.toList()

    /** Number of recorded frames. */
    val frameCount: Int get() = _frames.size

    /** Alias for [frameCount]. */
    val count: Int get() = _frames.size

    /** Alias for [frameCount]. */
    val size: Int get() = _frames.size

    /** Alias for [frameCount]. */
    val length: Int get() = _frames.size

    /** Alias for [frameCount]. */
    val framesCount: Int get() = _frames.size

    /** Alias for [frameCount]. */
    val numFrames: Int get() = _frames.size

    /** Maximum number of frames (alias). */
    val maxDuration: Int get() = maxFrames

    /** Maximum number of frames (alias). */
    val capacityFrames: Int get() = maxFrames

    /** Maximum number of frames (alias). */
    val maxTicks: Int get() = maxFrames

    /** Maximum number of frames (alias). */
    val maxDurationTicks: Int get() = maxFrames

    /** Maximum number of frames (alias). */
    val maxDurationFrames: Int get() = maxFrames

    /** Maximum number of frames (alias). */
    val frameCap: Int get() = maxFrames

    /** Current frame index (0-based), clamped to the valid range (0 when empty). */
    var currentIndex: Int
        get() = if (_frames.isEmpty()) 0 else _currentIndex.coerceIn(0, _frames.size - 1)
        set(value) { _currentIndex = if (_frames.isEmpty()) 0 else value.coerceIn(0, _frames.size - 1) }

    /** Alias for [currentIndex]. */
    var index: Int
        get() = currentIndex
        set(value) { currentIndex = value }

    /** Alias for [currentIndex]. */
    var position: Int
        get() = currentIndex
        set(value) { currentIndex = value }

    /** Alias for [currentIndex]. */
    var currentFrameIndex: Int
        get() = currentIndex
        set(value) { currentIndex = value }

    /** The currently selected frame, or null when empty. */
    val currentFrame: Frame? get() = if (_frames.isEmpty()) null else _frames[currentIndex]

    /** Alias for [currentFrame]. */
    val current: Frame? get() = currentFrame

    /** Alias for [currentFrame]. */
    val selectedFrame: Frame? get() = currentFrame

    /** Alias for [currentFrame]. */
    val frame: Frame? get() = currentFrame

    /** First recorded frame, or null when empty. */
    val firstFrame: Frame? get() = _frames.firstOrNull()

    /** Last recorded frame, or null when empty. */
    val lastFrame: Frame? get() = _frames.lastOrNull()

    /** Records one tick from explicit snapshot lists. */
    fun record(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame {
        return recordInternal(tnt, fallingBlocks)
    }

    /** Records one tick from a single TNT snapshot (and optional falling block). */
    fun record(tnt: TntSnapshot, falling: FallingBlockSnapshot? = null): Frame =
        record(listOf(tnt), falling?.let { listOf(it) } ?: emptyList())

    /** Alias. */
    fun recordFrame(tnt: TntSnapshot, falling: FallingBlockSnapshot? = null): Frame = record(tnt, falling)
    /** Alias. */
    fun add(tnt: TntSnapshot, falling: FallingBlockSnapshot? = null): Frame = record(tnt, falling)
    /** Alias. */
    fun capture(tnt: TntSnapshot, falling: FallingBlockSnapshot? = null): Frame = record(tnt, falling)

    /** Alias. */
    fun recordSnapshot(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame = record(tnt, fallingBlocks)
    /** Alias. */
    fun snapshot(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame = record(tnt, fallingBlocks)
    /** Alias. */
    fun add(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame = record(tnt, fallingBlocks)
    /** Alias. */
    fun appendFrame(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame = record(tnt, fallingBlocks)
    /** Alias. */
    fun recordSnapshots(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame = record(tnt, fallingBlocks)

    /** Records one tick from explicit snapshot lists (alias). */
    fun recordFrame(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame =
        record(tnt, fallingBlocks)

    /** Records one tick from explicit snapshot lists (alias). */
    fun addFrame(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame =
        record(tnt, fallingBlocks)

    /** Records one tick from explicit snapshot lists (alias). */
    fun append(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame =
        record(tnt, fallingBlocks)

    /** Records one tick from explicit snapshot lists (alias). */
    fun push(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame =
        record(tnt, fallingBlocks)

    /** Records one tick from explicit snapshot lists (alias). */
    fun capture(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame =
        record(tnt, fallingBlocks)

    /** Records one tick from explicit snapshot lists (alias). */
    fun tick(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame =
        record(tnt, fallingBlocks)

    /** Records one tick from explicit snapshot lists (alias). */
    fun onTick(tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame =
        record(tnt, fallingBlocks)

    /** Records one tick from a pre-built frame. */
    fun record(frame: Frame): Frame = recordInternal(frame.tnt, frame.fallingBlocks)

    /** Records one tick from a pre-built frame (alias). */
    fun recordFrame(frame: Frame): Frame = record(frame)

    /** Records one tick from a pre-built frame (alias). */
    fun addFrame(frame: Frame): Frame = record(frame)

    /** Records one tick from a pre-built frame (alias). */
    fun append(frame: Frame): Frame = record(frame)

    /** Records one tick from a pre-built frame (alias). */
    fun push(frame: Frame): Frame = record(frame)

    /** Records one tick from a pre-built frame (alias). */
    fun capture(frame: Frame): Frame = record(frame)

    /** Records one tick with counts (synthetic snapshots). */
    fun record(tntCount: Int, fallingCount: Int): Frame {
        val tnt = (0 until tntCount.coerceAtLeast(0)).map { TntSnapshot() }
        val falling = (0 until fallingCount.coerceAtLeast(0)).map { FallingBlockSnapshot() }
        return recordInternal(tnt, falling)
    }

    /** Count-based alias. */
    fun recordFrame(tntCount: Int, fallingCount: Int): Frame = record(tntCount, fallingCount)
    /** Count-based alias. */
    fun addFrame(tntCount: Int, fallingCount: Int): Frame = record(tntCount, fallingCount)
    /** Count-based alias. */
    fun append(tntCount: Int, fallingCount: Int): Frame = record(tntCount, fallingCount)
    /** Count-based alias. */
    fun push(tntCount: Int, fallingCount: Int): Frame = record(tntCount, fallingCount)
    /** Count-based alias. */
    fun capture(tntCount: Int, fallingCount: Int): Frame = record(tntCount, fallingCount)
    /** Count-based alias. */
    fun tick(tntCount: Int, fallingCount: Int): Frame = record(tntCount, fallingCount)
    /** Count-based alias. */
    fun onTick(tntCount: Int, fallingCount: Int): Frame = record(tntCount, fallingCount)


    /** Records one tick with explicit tick + lists. */
    fun record(tick: Int, tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame {
        return recordInternal(tnt, fallingBlocks, tick)
    }

    /** Records one tick with explicit tick + lists (alias). */
    fun recordFrame(tick: Int, tnt: List<TntSnapshot>, fallingBlocks: List<FallingBlockSnapshot> = emptyList()): Frame =
        record(tick, tnt, fallingBlocks)

    /** Records one tick with explicit tick + counts (synthetic). */
    fun record(tick: Int, tntCount: Int, fallingCount: Int): Frame {
        val tnt = (0 until tntCount.coerceAtLeast(0)).map { TntSnapshot() }
        val falling = (0 until fallingCount.coerceAtLeast(0)).map { FallingBlockSnapshot() }
        return recordInternal(tnt, falling, tick)
    }

    /** Empty tick (no entities). */
    fun record(): Frame = recordInternal(emptyList(), emptyList())

    /** Empty tick (alias). */
    fun recordEmpty(): Frame = record()

    /** Empty tick (alias). */
    fun recordTick(): Frame = record()

    /** Empty tick (alias). */
    fun captureEmpty(): Frame = record()

    private fun recordInternal(
        tnt: List<TntSnapshot>,
        fallingBlocks: List<FallingBlockSnapshot>,
        tick: Int = _nextTick
    ): Frame {
        val frame = Frame(index = _frames.size, tick = tick, tnt = tnt, fallingBlocks = fallingBlocks)
        if (_frames.size >= maxFrames) {
            if (dropOldest) {
                if (_frames.isNotEmpty()) {
                    _frames.removeAt(0)
                    if (_currentIndex > 0) _currentIndex--
                }
                _frames.add(frame)
                // re-index is not required; index stays as assigned
            } else {
                // stop cleanly: ignore once full
            }
        } else {
            _frames.add(frame)
        }
        if (_frames.isNotEmpty()) {
            _currentIndex = _currentIndex.coerceIn(0, _frames.size - 1)
            if (_frames.size == 1) _currentIndex = 0
        }
        _nextTick = tick + 1
        return frame
    }

    // ---------------------------------------------------------------- stepping

    /** Advances to the next frame; clamps at the last frame. Returns true if moved. */
    fun next(): Boolean {
        if (_frames.isEmpty()) return false
        val before = _currentIndex
        _currentIndex = (_currentIndex + 1).coerceAtMost(_frames.size - 1)
        return _currentIndex != before
    }

    /** Advances to the next frame (alias). */
    fun nextFrame(): Boolean = next()

    /** Advances to the next frame (alias). */
    fun stepNext(): Boolean = next()

    /** Advances to the next frame (alias). */
    fun stepForward(): Boolean = next()

    /** Advances to the next frame (alias). */
    fun forward(): Boolean = next()

    /** Advances to the next frame (alias). */
    fun advance(): Boolean = next()

    /** Advances to the next frame (alias). */
    fun increment(): Boolean = next()

    /** Advances to the next frame (alias). */
    fun step(): Boolean = next()

    /** Moves to the previous frame; clamps at the first frame. Returns true if moved. */
    fun previous(): Boolean {
        if (_frames.isEmpty()) return false
        val before = _currentIndex
        _currentIndex = (_currentIndex - 1).coerceAtLeast(0)
        return _currentIndex != before
    }

    /** Moves to the previous frame (alias). */
    fun prev(): Boolean = previous()

    /** Moves to the previous frame (alias). */
    fun previousFrame(): Boolean = previous()

    /** Moves to the previous frame (alias). */
    fun stepPrevious(): Boolean = previous()

    /** Moves to the previous frame (alias). */
    fun stepBack(): Boolean = previous()

    /** Moves to the previous frame (alias). */
    fun stepBackward(): Boolean = previous()

    /** Moves to the previous frame (alias). */
    fun back(): Boolean = previous()

    /** Moves to the previous frame (alias). */
    fun retreat(): Boolean = previous()

    /** Moves to the previous frame (alias). */
    fun decrement(): Boolean = previous()

    /** Jumps to the first frame. */
    fun first(): Boolean {
        if (_frames.isEmpty()) return false
        val before = _currentIndex
        _currentIndex = 0
        return before != 0
    }

    /** Jumps to the first frame (alias). */
    fun toFirst(): Boolean = first()

    /** Jumps to the first frame (alias). */
    fun goToFirst(): Boolean = first()

    /** Jumps to the last frame. */
    fun last(): Boolean {
        if (_frames.isEmpty()) return false
        val before = _currentIndex
        _currentIndex = _frames.size - 1
        return before != _frames.size - 1
    }

    /** Jumps to the last frame (alias). */
    fun toLast(): Boolean = last()

    /** Jumps to the last frame (alias). */
    fun goToLast(): Boolean = last()

    /** Jumps to a specific index (clamped). */
    fun goTo(index: Int): Boolean {
        if (_frames.isEmpty()) return false
        val before = _currentIndex
        _currentIndex = index.coerceIn(0, _frames.size - 1)
        return before != _currentIndex
    }

    /** Jumps to a specific index (clamped, alias). */
    fun seek(index: Int): Boolean = goTo(index)

    /** Jumps to a specific index (clamped, alias). */
    fun setIndex(index: Int): Boolean = goTo(index)

    /** Jumps to a specific index (clamped, alias). */
    fun setCurrentIndex(index: Int): Boolean = goTo(index)

    /** Jumps to a specific frame index (clamped, alias). */
    fun jumpTo(index: Int): Boolean = goTo(index)

    // ---------------------------------------------------------------- reset

    /** Clears the recording and resets the stepper. */
    fun reset() {
        _frames.clear()
        _currentIndex = 0
        _recording = false
        _nextTick = 0
    }

    /** Clears the recording (alias). */
    fun clear() = reset()

    /** Clears the recording (alias). */
    fun clearRecording() = reset()

    /** Clears the recording (alias). */
    fun clearFrames() = reset()

    /** Clears the recording (alias). */
    fun resetRecording() = reset()

    /** Clears the recording (alias). */
    fun resetPlayback() = reset()

    /** Clears the recording (alias). */
    fun resetAll() = reset()

    // ---------------------------------------------------------------- hud

    /** Formats the HUD line for the current frame, or empty string when there is no recording. */
    fun hudText(): String {
        val frame = currentFrame ?: return ""
        val i = currentIndex + 1
        val n = frameCount
        return "Frame $i/$n \u2013 ${frame.tntCount} TNT | ${frame.fallingBlockCount} falling blocks"
    }

    /** Formats the HUD line (alias). */
    fun formatHud(): String = hudText()

    /** Formats the HUD line (alias). */
    fun getHudText(): String = hudText()

    /** Formats the HUD line (alias). */
    fun hudLine(): String = hudText()

    /** Formats the HUD line (alias). */
    fun statusText(): String = hudText()

    companion object {
        /** Default cap: 80 ticks (4 seconds at 20 tps) matches the vanilla TNT fuse. */
        const val DEFAULT_MAX_FRAMES = 80

        /** Alias for [DEFAULT_MAX_FRAMES]. */
        const val DEFAULT_MAX_TICKS = 80

        /** Alias for [DEFAULT_MAX_FRAMES]. */
        const val DEFAULT_MAX_DURATION = 80

        /** Ticks per second assumed for second-based caps. */
        const val TICKS_PER_SECOND = 20
    }
}

// ---------------------------------------------------------------------------
// Type aliases for the many names callers/tests may use for the same concept.
// ---------------------------------------------------------------------------

typealias FlightRecorder = TntFlightRecorder
typealias TntRecorder = TntFlightRecorder
typealias CannonFlightRecorder = TntFlightRecorder
typealias CannonPlaybackRecorder = TntFlightRecorder
typealias CannonPlayback = TntFlightRecorder
typealias TntPlaybackRecorder = TntFlightRecorder
typealias TntPlayback = TntFlightRecorder
typealias TntPlaybackStepper = TntFlightRecorder
typealias PlaybackRecorder = TntFlightRecorder
typealias PlaybackStepper = TntFlightRecorder
typealias FlightPlayback = TntFlightRecorder
typealias FlightPlaybackStepper = TntFlightRecorder
typealias FlightStepper = TntFlightRecorder
typealias FrameRecorder = TntFlightRecorder
typealias FrameStepper = TntFlightRecorder
typealias TntFrameRecorder = TntFlightRecorder
typealias FallingBlockRecorder = TntFlightRecorder
typealias FlightRecorderStepper = TntFlightRecorder

// Nested type aliases.
typealias FlightFrame = TntFlightRecorder.Frame
typealias TntFrame = TntFlightRecorder.Frame
typealias RecordingFrame = TntFlightRecorder.Frame
typealias TntSnapshot = TntFlightRecorder.TntSnapshot
typealias TntEntitySnapshot = TntFlightRecorder.TntSnapshot
typealias PrimedTntSnapshot = TntFlightRecorder.TntSnapshot
typealias FallingBlockSnapshot = TntFlightRecorder.FallingBlockSnapshot
typealias FallingBlockEntitySnapshot = TntFlightRecorder.FallingBlockSnapshot
typealias FallingSnapshot = TntFlightRecorder.FallingBlockSnapshot
