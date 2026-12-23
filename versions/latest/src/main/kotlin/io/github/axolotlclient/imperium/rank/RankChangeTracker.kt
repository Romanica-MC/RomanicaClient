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

package io.github.axolotlclient.imperium.rank

/**
 * Detects rank changes between successive rank-perks payloads
 * (`{"version":1,"rank":"<TIER>","perks":[...]}`, docs/server-gated-features.md).
 *
 * The first rank seen after joining is a baseline, not a rank-up: the toast must only fire
 * when a later payload changes it. A null rank means the session was reset (disconnect),
 * so the next rank starts a fresh baseline instead of comparing against the previous
 * server's rank. Pure and Minecraft-free so the rules are unit-testable.
 */
class RankChangeTracker {

	/** The last rank observed, or null before the first payload or after a reset. */
	private var lastRank: String? = null

	@Synchronized
	fun lastRank(): String? = lastRank

	/**
	 * Feeds one rank observation. A blank rank counts as absent (the session never stores
	 * one, but a caller must not be able to fake a rank change with "").
	 */
	@Synchronized
	fun observe(rank: String?): Change {
		if (rank.isNullOrBlank()) {
			val previous = lastRank
			lastRank = null
			return if (previous == null) Change.None else Change.Cleared(previous)
		}
		val previous = lastRank
		lastRank = rank
		return when {
			previous == null -> Change.Baseline(rank)
			previous == rank -> Change.None
			else -> Change.Changed(previous, rank)
		}
	}

	@Synchronized
	fun reset() {
		lastRank = null
	}

	/** What one observation meant for the display. */
	sealed interface Change {
		/** No rank yet, or the same rank as before. */
		data object None : Change

		/** First rank of a session: remember it, never toast it. */
		data class Baseline(val rank: String) : Change

		/** The rank differs from the previous payload: this is the rank-up toast case. */
		data class Changed(val from: String, val to: String) : Change

		/** The rank went away (disconnect/reset): the next rank is a baseline again. */
		data class Cleared(val from: String) : Change
	}
}
