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

package io.github.axolotlclient.imperium.enforcement

import java.util.concurrent.atomic.AtomicLong

/**
 * Rate limit for player-visible refusal notices (full rationale in
 * `docs/enforcement-policy.md`): a refused sign/book packet shows one action-bar
 * line, but a burst of refusals (a misbehaving mod resending, a player hammering
 * the sign editor) collapses to a single notice per [WINDOW_MS] instead of
 * spamming the overlay. Pure and thread-safe so the send path can claim from any
 * thread and the burst behaviour is unit-testable without a client.
 *
 * The notice count is monotonic across sessions (tests assert deltas); [reset]
 * only re-arms the window, and is called on join/disconnect alongside the rest
 * of the enforcement session state.
 */
object RefusalNoticeThrottle {

	/** Minimum spacing between two shown refusal notices. */
	const val WINDOW_MS = 5_000L

	private val lastNoticeMs = AtomicLong(0)
	private val noticeCount = AtomicLong(0)

	/**
	 * Claims the right to show a refusal notice at [nowMs]. The first claim of a
	 * burst wins; claims inside the window lose. A won claim counts as one shown
	 * notice (see [notices]).
	 */
	@JvmStatic
	fun claim(nowMs: Long): Boolean {
		while (true) {
			val last = lastNoticeMs.get()
			if (last != 0L && nowMs - last < WINDOW_MS) {
				return false
			}
			if (lastNoticeMs.compareAndSet(last, nowMs)) {
				noticeCount.incrementAndGet()
				return true
			}
		}
	}

	/** Total notices claimed since startup (monotonic; assert deltas in tests). */
	@JvmStatic
	fun notices(): Long = noticeCount.get()

	/** Re-arms the window (session turnover); the count keeps accumulating. */
	@JvmStatic
	fun reset() {
		lastNoticeMs.set(0)
	}
}
