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

/**
 * Pure decision logic for issue #190's entity rendering and collision optimizations. Kept
 * free of Minecraft types so every option can be unit-tested without a running client.
 *
 * Holograms are armour stands with a custom name or any `Display` entity (text, block and
 * item displays). Mobs are living entities that are neither players nor armour stands.
 * All distance checks use the same horizontal camera distance as the existing
 * `entity_render_distance` option.
 */
object EntityOptimizations {

	@JvmStatic
	fun isArmorStandHologram(isArmorStand: Boolean, hasCustomName: Boolean): Boolean =
		isArmorStand && hasCustomName

	@JvmStatic
	fun isHologram(isArmorStand: Boolean, hasCustomName: Boolean, isDisplay: Boolean): Boolean =
		isDisplay || isArmorStandHologram(isArmorStand, hasCustomName)

	@JvmStatic
	fun isMob(isLiving: Boolean, isPlayer: Boolean, isArmorStand: Boolean): Boolean =
		isLiving && !isPlayer && !isArmorStand

	/**
	 * Whether an entity offset by (`dx`, `dz`) from the camera is beyond a distance limit.
	 * A limit of 0 (or less) disables the check, matching the config's "0 = off".
	 */
	@JvmStatic
	fun beyondDistance(dx: Double, dz: Double, limit: Int): Boolean {
		if (limit <= 0) {
			return false
		}
		val limitSq = limit.toDouble() * limit
		return dx * dx + dz * dz > limitSq
	}

	@JvmStatic
	fun shouldHideHologram(hide: Boolean, distanceLimit: Int, dx: Double, dz: Double): Boolean =
		hide || beyondDistance(dx, dz, distanceLimit)

	@JvmStatic
	fun shouldHideMob(hide: Boolean, distanceLimit: Int, dx: Double, dz: Double): Boolean =
		hide || beyondDistance(dx, dz, distanceLimit)

	/**
	 * `hide_mob_nametags` never hides the camera entity's own name tag (spectating a mob).
	 */
	@JvmStatic
	fun shouldHideMobNameTag(enabled: Boolean, isMob: Boolean, isCameraEntity: Boolean): Boolean =
		enabled && isMob && !isCameraEntity

	/**
	 * `optimize_holograms`: skip the armour-stand body/layers but keep its name tag display.
	 */
	@JvmStatic
	fun shouldOptimizeHologramBody(enabled: Boolean, isHologramArmorStand: Boolean): Boolean =
		enabled && isHologramArmorStand

	/**
	 * `optimize_entity_collisions`: client-side only, and the local player and camera entity
	 * always keep their entity collision (block collision is untouched everywhere).
	 */
	@JvmStatic
	fun shouldSkipEntityCollisions(enabled: Boolean, isClientSide: Boolean, isExempt: Boolean): Boolean =
		enabled && isClientSide && !isExempt

	@JvmStatic
	fun isCollisionExempt(isLocalPlayer: Boolean, isCameraEntity: Boolean): Boolean =
		isLocalPlayer || isCameraEntity
}

/**
 * Per-entity cache for formatted display-name / name-tag components: recomputes only when
 * the supplied signature (name text and style, team formatting, entity identity) changes.
 * Render thread only; callers supply the signature and the component factory.
 */
class DisplayNameCache<K : Any, S : Any, V : Any>(private val maxEntries: Int = 4096) {

	data class Lookup<V>(val value: V, val cached: Boolean)

	private class Entry<S, V>(val signature: S, val value: V)

	private val entries = HashMap<K, Entry<S, V>>()
	private var hits = 0
	private var misses = 0

	fun get(key: K, signature: S, compute: () -> V): Lookup<V> {
		val existing = entries[key]
		if (existing != null && existing.signature == signature) {
			hits++
			@Suppress("UNCHECKED_CAST")
			return Lookup(existing.value as V, true)
		}
		val value = compute()
		if (existing == null && entries.size >= maxEntries) {
			entries.clear()
		}
		entries[key] = Entry(signature, value)
		misses++
		return Lookup(value, false)
	}

	fun hits(): Int = hits

	fun misses(): Int = misses

	fun size(): Int = entries.size

	fun clear() {
		entries.clear()
		hits = 0
		misses = 0
	}
}
