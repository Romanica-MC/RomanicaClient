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

import io.github.axolotlclient.bridge.events.Events
import io.github.axolotlclient.bridge.key.AxoKeybinding
import io.github.axolotlclient.bridge.key.AxoKeys
import io.github.axolotlclient.bridge.util.AxoI18n
import io.github.axolotlclient.bridge.util.AxoIdentifier
import io.github.axolotlclient.modules.hud.gui.entry.SimpleTextHudEntry

/**
 * Stopwatch (Alpine "stopwatch" module, parity spec M4): a simple stopwatch with two
 * unbound-by-default keybinds — start/stop toggle and reset — mirroring Alpine's
 * `start_stop` and `reset` bindings. Leaving a world resets it, so a stale timer never
 * carries into the next session. Timing uses {@link System#nanoTime()} for monotonic
 * elapsed measurement.
 */
class StopwatchHud : SimpleTextHudEntry() {
	/** Monotonic start of the current run; negative when the stopwatch is stopped. */
	private var startNs = -1L

	/** Time accumulated over previous runs of this session, kept when merely stopped. */
	private var accumulatedNs = 0L

	override fun init() {
		AxoKeybinding.create(AxoKeys.KEY_UNKNOWN, "toggle_stopwatch").`br$registerOnConsumeClick`(Runnable { toggle() })
		AxoKeybinding.create(AxoKeys.KEY_UNKNOWN, "reset_stopwatch").`br$registerOnConsumeClick`(Runnable { reset() })
		Events.DISCONNECT.register(Runnable { reset() })
	}

	private fun toggle() {
		val now = System.nanoTime()
		if (startNs < 0L) {
			startNs = now
		} else {
			accumulatedNs += Math.max(0L, now - startNs)
			startNs = -1L
		}
	}

	private fun reset() {
		startNs = -1L
		accumulatedNs = 0L
	}

	private fun elapsedNanos(): Long {
		val now = System.nanoTime()
		return if (startNs < 0L) accumulatedNs else accumulatedNs + Math.max(0L, now - startNs)
	}

	override fun getValue(): String = StopwatchFormat.formatElapsed(elapsedNanos())

	override fun getPlaceholderValue(): String = "00:07.24"

	override fun getLabel(): String = AxoI18n.translate("stopwatchhud.stopwatch")

	override fun getId(): AxoIdentifier = ID

	companion object {
		@JvmField
		val ID: AxoIdentifier = AxoIdentifier.of("imperiumclient", "stopwatchhud")
	}
}

/** Pure formatting for the stopwatch display. */
object StopwatchFormat {
	/**
	 * Formats an elapsed duration. Shows mm:ss.SS while under an hour, h:mm:ss after.
	 */
	@JvmStatic
	fun formatElapsed(nanos: Long): String {
		val totalMillis = Math.max(0L, nanos / 1_000_000L)
		val totalSeconds = totalMillis / 1000
		val hours = totalSeconds / 3600
		val minutes = (totalSeconds % 3600) / 60
		val seconds = totalSeconds % 60
		return if (hours > 0) {
			String.format(java.util.Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
		} else {
			val centis = (totalMillis % 1000) / 10
			String.format(java.util.Locale.ROOT, "%02d:%02d.%02d", minutes, seconds, centis)
		}
	}
}
