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

package io.github.axolotlclient.util

import io.github.axolotlclient.AxolotlClientConfigCommon.FrameLimiterMode

/**
 * Pure state machine behind the `performance` category's frame limiter (M3), which
 * replaces Dynamic FPS. Kept free of Minecraft types so the cap decision is unit-testable.
 *
 * Semantics:
 *  - [FrameLimiterMode.OFF] disables every cap — nothing of ours touches the framerate.
 *  - [FrameLimiterMode.MINIMIZED] only ever caps while the window is minimized;
 *    [FrameLimiterMode.UNFOCUSED] caps while the window is minimized or unfocused.
 *  - [FrameLimiterMode.AFK] applies the AFK tiers even to a focused window: the background
 *    cap still applies while minimized/unfocused, and the AFK/long-AFK caps apply as soon as
 *    the idle threshold is reached whichever window state holds. Leaving AFK (any input)
 *    resets idle to zero, so the next frame is uncapped again.
 *  - While the mode's window condition holds, the applicable cap is the *strictest* of:
 *    the background cap (always applicable), the AFK cap (idle >= `afkDelay` seconds) and the
 *    long-AFK cap (idle >= `longAfkDelay` seconds). Idle time accumulates without input,
 *    using the same input signals vanilla's inactivity tracker uses.
 *  - The result is never below 1 FPS.
 *
 * Vanilla interplay: [applyCap] only lowers a limit, never raises it, so vanilla's
 * own inactivity throttle (or the user's max framerate) always wins when it is stricter —
 * ours applies exactly when the vanilla option is off or our cap is stricter, and the two
 * never race.
 */
object FrameLimiter {

    /**
     * Sentinel for "no cap of ours applies".
     */
    const val NO_CAP: Int = 0

    @Volatile
    private var lastInputMillis: Long = 0

    @Volatile
    private var hasInput: Boolean = false

    /**
     * Record an input event (any mouse move / key press, i.e. the same signals vanilla's
     * inactivity tracker consumes). The clock is the caller's: always pass readings from
     * one and the same monotonic source (the game uses `Util.getMillis()`, which is
     * nanoTime-based, not epoch time).
     */
    @JvmStatic
    fun noteInput(nowMillis: Long) {
        lastInputMillis = nowMillis
        hasInput = true
    }

    /**
     * Milliseconds elapsed since the last [noteInput], never negative. Before any
     * input was ever noted the idle time starts at zero, so a freshly started game is
     * never considered AFK right away.
     */
    @JvmStatic
    fun idleMillis(nowMillis: Long): Long {
        if (!hasInput) {
            lastInputMillis = nowMillis
            hasInput = true
            return 0L
        }
        return maxOf(0L, nowMillis - lastInputMillis)
    }

    /**
     * The cap this limiter wants, in FPS, or [NO_CAP] when none applies.
     *
     * @param mode             the limiter mode (OFF gates everything)
     * @param minimized        whether the window is currently iconified/minimized
     * @param focused          whether the window currently has focus
     * @param idleMillis       input idle time in milliseconds (see [idleMillis])
     * @param backgroundFps    cap applied while the mode's window condition holds
     * @param afkFps           cap applied once idle reaches `afkDelaySeconds`
     * @param afkDelaySeconds  idle time before the AFK cap applies
     * @param longAfkFps       cap applied once idle reaches `longAfkDelaySeconds`
     * @param longAfkDelaySeconds idle time before the long-AFK cap applies
     */
    @JvmStatic
    fun capFor(
        mode: FrameLimiterMode?,
        minimized: Boolean,
        focused: Boolean,
        idleMillis: Long,
        backgroundFps: Int,
        afkFps: Int,
        afkDelaySeconds: Int,
        longAfkFps: Int,
        longAfkDelaySeconds: Int
    ): Int {
        if (mode == null || mode == FrameLimiterMode.OFF) {
            return NO_CAP
        }
        // The background cap is the baseline while the mode's window condition holds; the
        // AFK tiers apply while the window condition holds or, in AFK mode, always.
        var cap = if (mode.applies(minimized, focused)) atLeastOne(backgroundFps) else NO_CAP
        if (mode.afkApplies(minimized, focused)) {
            if (idleMillis >= secondsToMillis(afkDelaySeconds)) {
                cap = strictest(cap, atLeastOne(afkFps))
            }
            if (idleMillis >= secondsToMillis(longAfkDelaySeconds)) {
                cap = strictest(cap, atLeastOne(longAfkFps))
            }
        }
        return cap
    }

    /**
     * Menu framerate cap: when a screen is open and `menuFps` is positive, the cap is
     * `menuFps`; otherwise [NO_CAP]. The caller combines it with any window/AFK cap through
     * [strictest] so a stricter limit always wins.
     */
    @JvmStatic
    fun menuCap(screenOpen: Boolean, menuFps: Int): Int {
        if (!screenOpen || menuFps <= 0) {
            return NO_CAP
        }
        return menuFps
    }

    /**
     * The stricter of two caps, where [NO_CAP] means "no cap applies" and loses to any real
     * cap. Both real caps are clamped to at least 1 FPS.
     */
    @JvmStatic
    fun strictest(first: Int, second: Int): Int {
        if (first <= NO_CAP) {
            return if (second <= NO_CAP) NO_CAP else atLeastOne(second)
        }
        if (second <= NO_CAP) {
            return atLeastOne(first)
        }
        return minOf(atLeastOne(first), atLeastOne(second))
    }

    /**
     * Combine a limit computed by the game (vanilla inactivity throttle, the user's max
     * framerate, menu throttle...) with our own cap. Ours applies only when it is stricter;
     * the result never drops below 1 FPS and never exceeds `vanillaLimit`, so the
     * built-in limiter can only ever lower a framerate vanilla would already allow.
     */
    @JvmStatic
    fun applyCap(vanillaLimit: Int, ownCap: Int): Int {
        if (vanillaLimit <= 0 || ownCap <= NO_CAP || ownCap >= vanillaLimit) {
            return vanillaLimit
        }
        return maxOf(1, ownCap)
    }

    private fun atLeastOne(fps: Int): Int = maxOf(1, fps)

    private fun secondsToMillis(seconds: Int): Long = seconds * 1000L
}
