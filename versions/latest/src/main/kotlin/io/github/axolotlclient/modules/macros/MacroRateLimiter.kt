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

package io.github.axolotlclient.modules.macros

/**
 * Pure rate limiter for macro sends (no Minecraft dependency).
 *
 * Blocks repeated sends within [minIntervalMs]. A first send is always allowed; a second send
 * is allowed only after the interval has elapsed.
 */
class MacroRateLimiter(private val minIntervalMs: Long = DEFAULT_INTERVAL_MS) {
	private var lastSentAtMs: Long = Long.MIN_VALUE

	/**
	 * Returns true and records the send when no send has been accepted yet or at least
	 * [minIntervalMs] has elapsed since the last accepted send. Returns false (and records
	 * nothing) when the send is within the cooldown window.
	 */
	fun tryConsume(nowMs: Long): Boolean {
		val last = lastSentAtMs
		if (last == Long.MIN_VALUE || nowMs - last >= minIntervalMs) {
			lastSentAtMs = nowMs
			return true
		}
		return false
	}

	/** Clears the cooldown so the next send is allowed. */
	fun reset() {
		lastSentAtMs = Long.MIN_VALUE
	}

	companion object {
		const val DEFAULT_INTERVAL_MS: Long = 500L
	}
}
