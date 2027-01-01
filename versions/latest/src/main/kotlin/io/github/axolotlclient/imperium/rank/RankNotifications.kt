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

import io.github.axolotlclient.imperium.ImperiumClientSession
import io.github.axolotlclient.util.notifications.Notifications
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.network.chat.Component

/**
 * Rank-up feedback: polls the session's rank once per client tick (the rank-perks packet is
 * applied on the client thread) and shows a toast when a later payload changes the rank.
 * The first rank of a session is a baseline, and a disconnect resets the baseline so the
 * next server's first rank never toasts against the previous one's.
 *
 * Lives outside the HUD on purpose: the feedback must fire even when the rank HUD entry is
 * disabled or hidden.
 */
object RankNotifications {

	private val tracker = RankChangeTracker()

	private var initialized = false

	@JvmStatic
	@Synchronized
	fun init() {
		if (initialized) {
			return
		}
		initialized = true
		ClientTickEvents.END_CLIENT_TICK.register { _ -> poll() }
		// Both edges: JOIN covers a reconnect without a tick in between, DISCONNECT is the
		// protocol rule the session follows.
		ClientPlayConnectionEvents.JOIN.register { _, _, _ -> reset() }
		ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> reset() }
	}

	/**
	 * One poll; returns what it observed so gametests can assert the toast decision without
	 * reading the toast manager. Called from the client tick.
	 */
	@JvmStatic
	fun poll(): RankChangeTracker.Change {
		val change = tracker.observe(ImperiumClientSession.getRank())
		if (change is RankChangeTracker.Change.Changed) {
			Notifications.getInstance().addStatus(
				Component.translatable("rankhud.rank_up.title"),
				Component.translatable("rankhud.rank_up", change.to)
			)
		}
		return change
	}

	/** Drops the baseline: the next observed rank is a first rank again. */
	@JvmStatic
	fun reset() {
		tracker.reset()
	}

	/** The rank the tracker last saw, null before the first payload and after a reset. */
	@JvmStatic
	fun lastRank(): String? = tracker.lastRank()
}
