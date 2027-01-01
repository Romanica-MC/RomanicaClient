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

package io.github.axolotlclient.imperium

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Active server-side boosts (Alpine "enchantedmc / boosts" parity). ImperiumMC has no boost
 * wire protocol yet, so this registry is the shell the future server channel populates:
 * when the `imperiumclient:features` protocol grows boost sync, its receiver calls
 * [put] / [remove] / [clear] and the Boosts HUD starts listing them.
 *
 * Expiry is absolute wall-clock ([System.currentTimeMillis]), which is what a
 * server payload would carry. Thread-safe: a netty-thread receiver may write before the
 * payload is handed to the client thread.
 */
object BoostRegistry {

	/** One boost: stable id, display name, wall-clock expiry in epoch millis. */
	class ActiveBoost(private val id: String, private val name: String, private val endsAtEpochMs: Long) {

		fun id(): String = id

		fun name(): String = name

		fun endsAtEpochMs(): Long = endsAtEpochMs

		override fun equals(other: Any?): Boolean =
			this === other || (other is ActiveBoost && id == other.id && name == other.name && endsAtEpochMs == other.endsAtEpochMs)

		override fun hashCode(): Int {
			var result = id.hashCode()
			result = 31 * result + name.hashCode()
			result = 31 * result + endsAtEpochMs.hashCode()
			return result
		}

		override fun toString(): String = "ActiveBoost[id=$id, name=$name, endsAtEpochMs=$endsAtEpochMs]"
	}

	private val BOOSTS = ConcurrentHashMap<String, ActiveBoost>()

	/**
	 * Immutable cached snapshot: the sorted active list plus the wall-clock moment it
	 * stops being valid (the soonest expiry in it, or [Long.MAX_VALUE] when empty).
	 * One volatile holder so readers get list+validity in a single atomic read.
	 */
	private class Snapshot(val boosts: List<ActiveBoost>, val validUntilMs: Long)

	@Volatile
	private var snapshot = Snapshot(emptyList(), Long.MAX_VALUE)

	/**
	 * Serializes map mutations against snapshot recomputation, so a snapshot can never
	 * miss a boost whose [put] already returned. Readers on the fast path stay lock-free.
	 */
	private val cacheLock = Any()

	/** Times [active] actually re-sorted (evidence hook: per-frame calls must not re-sort). */
	private val activeComputations = AtomicLong()

	/** Register or refresh a boost that ends `durationMs` from now. */
	@JvmStatic
	fun start(id: String, name: String, durationMs: Long) {
		put(id, name, System.currentTimeMillis() + durationMs)
	}

	/** Register or refresh a boost with an absolute epoch-millis expiry. Blank ids/names are malformed and dropped. */
	@JvmStatic
	fun put(id: String, name: String, endsAtEpochMs: Long) {
		if (id.isBlank() || name.isBlank()) return
		synchronized(cacheLock) {
			BOOSTS.put(id, ActiveBoost(id, name, endsAtEpochMs))
			snapshot = Snapshot(emptyList(), 0L)
		}
	}

	@JvmStatic
	fun remove(id: String) {
		synchronized(cacheLock) {
			BOOSTS.remove(id)
			snapshot = Snapshot(emptyList(), 0L)
		}
	}

	@JvmStatic
	fun clear() {
		synchronized(cacheLock) {
			BOOSTS.clear()
			snapshot = Snapshot(emptyList(), Long.MAX_VALUE)
		}
	}

	/**
	 * Unexpired boosts, soonest-ending first. Prunes expired entries as a side effect.
	 *
	 * The sort is cached: while the snapshot is valid (no mutation since, and the soonest
	 * expiry has not passed) this is one volatile read — the HUD calls it twice per frame.
	 * Expiry pruning is deferred to the first call at/after the soonest cached expiry,
	 * which is when it becomes observable anyway.
	 */
	@JvmStatic
	fun active(): List<ActiveBoost> {
		val snap = snapshot
		if (System.currentTimeMillis() < snap.validUntilMs) {
			return snap.boosts
		}
		synchronized(cacheLock) {
			val now = System.currentTimeMillis()
			val current = snapshot
			if (now < current.validUntilMs) {
				return current.boosts
			}
			BOOSTS.values.removeIf { boost: ActiveBoost -> boost.endsAtEpochMs() <= now }
			val sorted = BOOSTS.values.sortedBy { boost: ActiveBoost -> boost.endsAtEpochMs() }
			val fresh = Snapshot(sorted, sorted.firstOrNull()?.endsAtEpochMs() ?: Long.MAX_VALUE)
			snapshot = fresh
			activeComputations.incrementAndGet()
			return fresh.boosts
		}
	}

	/** Times [active] actually re-sorted (evidence hook, same pattern as EnforcementService.hookPulse). */
	@JvmStatic
	fun activeComputations(): Long = activeComputations.get()
}
