/*
 * Copyright © 2024 moehreag <moehreag@gmail.com> & Contributors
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

package io.github.axolotlclient.modules.hud.gui.hud.simple

import io.github.axolotlclient.bridge.key.AxoKeybinding
import io.github.axolotlclient.bridge.key.AxoKeys
import io.github.axolotlclient.bridge.util.AxoI18n
import io.github.axolotlclient.bridge.util.AxoIdentifier
import io.github.axolotlclient.modules.hud.gui.entry.SimpleTextHudEntry

/**
 * Stopwatch (Alpine "stopwatch" module, parity spec M4): a simple stopwatch with two
 * unbound-by-default keybinds — start/stop toggle and reset.
 *
 * <p>Shows `mm:ss.SS` while under an hour, `h:mm:ss` after. It keeps running across
 * world changes and is driven by `System.nanoTime`, not ticks.</p>
 */
class StopwatchHud : SimpleTextHudEntry(true) {
    /** Monotonic start of the current run; negative when the stopwatch is stopped. */
    private var startNanos = -1L

    /** Time accumulated over previous runs, kept when merely stopped. */
    private var accumulatedNanos = 0L

    override fun init() {
        AxoKeybinding.create(AxoKeys.KEY_UNKNOWN, "toggle_stopwatch").`br$registerOnConsumeClick`(Runnable { toggle() })
        AxoKeybinding.create(AxoKeys.KEY_UNKNOWN, "reset_stopwatch").`br$registerOnConsumeClick`(Runnable { reset() })
        // Intentionally no disconnect/world reset: the stopwatch keeps running across world changes.
    }

    private fun toggle() {
        val now = System.nanoTime()
        if (startNanos < 0) {
            startNanos = now
        } else {
            accumulatedNanos += (now - startNanos).coerceAtLeast(0)
            startNanos = -1
        }
    }

    private fun reset() {
        startNanos = -1
        accumulatedNanos = 0
    }

    internal fun elapsedNanos(now: Long = System.nanoTime()): Long {
        return if (startNanos < 0) accumulatedNanos else accumulatedNanos + (now - startNanos).coerceAtLeast(0)
    }

    override fun getValue(): String = StopwatchFormat.formatElapsedNanos(elapsedNanos())

    override fun getPlaceholderValue(): String = "01:23.45"

    override fun getLabel(): String = AxoI18n.translate("stopwatchhud.stopwatch")

    override fun getId(): AxoIdentifier = ID

    companion object {
        @JvmField
        val ID: AxoIdentifier = AxoIdentifier.of("imperiumclient", "stopwatchhud")

        @JvmStatic
        fun formatElapsedNanos(nanos: Long): String = StopwatchFormat.formatElapsedNanos(nanos)
    }
}
