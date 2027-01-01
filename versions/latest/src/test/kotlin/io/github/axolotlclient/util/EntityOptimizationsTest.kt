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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EntityOptimizationsTest {

	@Test
	fun hologramsAreCustomNamedArmorStandsAndDisplayEntities() {
		assertTrue(EntityOptimizations.isHologram(true, true, false), "a custom-named armour stand is a hologram")
		assertFalse(EntityOptimizations.isHologram(true, false, false), "an unnamed armour stand is not a hologram")
		assertTrue(EntityOptimizations.isHologram(false, false, true), "a display entity is a hologram")
		assertFalse(EntityOptimizations.isHologram(false, false, false), "a cow is not a hologram")
	}

	@Test
	fun mobsAreLivingNonPlayerNonArmorStands() {
		assertTrue(EntityOptimizations.isMob(true, false, false), "a cow is a mob")
		assertFalse(EntityOptimizations.isMob(true, true, false), "a player is not a mob")
		assertFalse(EntityOptimizations.isMob(true, false, true), "an armour stand is not a mob")
		assertFalse(EntityOptimizations.isMob(false, false, false), "a display entity is not a mob")
	}

	@Test
	fun distanceLimitZeroIsOffAndBeyondLimitIsStrict() {
		assertFalse(EntityOptimizations.beyondDistance(1000.0, 1000.0, 0), "0 turns the distance limit off")
		assertFalse(EntityOptimizations.beyondDistance(3.0, 4.0, 5), "exactly at the limit is still visible")
		assertTrue(EntityOptimizations.beyondDistance(4.0, 4.0, 5), "diagonal beyond the limit is hidden")
		assertTrue(EntityOptimizations.beyondDistance(-6.0, 0.0, 5), "negative offsets use the same distance")
	}

	@Test
	fun hideHologramsBeatsDistanceAndBothFire() {
		assertTrue(EntityOptimizations.shouldHideHologram(true, 0, 0.0, 0.0),
			"hide_holograms hides even a hologram at the camera")
		assertFalse(EntityOptimizations.shouldHideHologram(false, 0, 100.0, 100.0),
			"both options off leaves holograms visible")
		assertFalse(EntityOptimizations.shouldHideHologram(false, 16, 5.0, 5.0),
			"a hologram inside hologram_render_distance stays visible")
		assertTrue(EntityOptimizations.shouldHideHologram(false, 16, 20.0, 0.0),
			"hologram_render_distance hides a distant hologram")
	}

	@Test
	fun hideMobsAndMobDistanceFollowTheirOptions() {
		assertTrue(EntityOptimizations.shouldHideMob(true, 0, 0.0, 0.0), "hide_mobs hides nearby mobs")
		assertFalse(EntityOptimizations.shouldHideMob(false, 0, 100.0, 100.0), "no option leaves mobs visible")
		assertFalse(EntityOptimizations.shouldHideMob(false, 16, 8.0, 8.0), "a mob inside mob_render_distance stays")
		assertTrue(EntityOptimizations.shouldHideMob(false, 16, 0.0, 20.0), "mob_render_distance hides a distant mob")
	}

	@Test
	fun mobNameTagOptionExemptsCameraEntity() {
		assertTrue(EntityOptimizations.shouldHideMobNameTag(true, true, false), "mob nametags hide when enabled")
		assertFalse(EntityOptimizations.shouldHideMobNameTag(true, true, true), "the camera entity keeps its nametag")
		assertFalse(EntityOptimizations.shouldHideMobNameTag(true, false, false), "non-mobs keep their nametag")
		assertFalse(EntityOptimizations.shouldHideMobNameTag(false, true, false), "off keeps mob nametags")
	}

	@Test
	fun optimizeHologramsOnlySkipsHologramBodies() {
		assertTrue(EntityOptimizations.shouldOptimizeHologramBody(true, true), "hologram body is skipped")
		assertFalse(EntityOptimizations.shouldOptimizeHologramBody(true, false), "other armour stands are untouched")
		assertFalse(EntityOptimizations.shouldOptimizeHologramBody(false, true), "off keeps the hologram body")
	}

	@Test
	fun entityCollisionSkippingIsClientOnlyAndExemptsPlayerAndCamera() {
		assertTrue(EntityOptimizations.shouldSkipEntityCollisions(true, true, false),
			"other entities skip entity collision on the client")
		assertFalse(EntityOptimizations.shouldSkipEntityCollisions(true, false, false),
			"the server side must keep collisions")
		assertFalse(EntityOptimizations.shouldSkipEntityCollisions(true, true, true),
			"the local player and camera entity are exempt")
		assertFalse(EntityOptimizations.shouldSkipEntityCollisions(false, true, false),
			"off keeps vanilla collisions")
		assertTrue(EntityOptimizations.isCollisionExempt(true, false), "the local player is exempt")
		assertTrue(EntityOptimizations.isCollisionExempt(false, true), "the camera entity is exempt")
		assertFalse(EntityOptimizations.isCollisionExempt(false, false), "other entities are not exempt")
	}

	@Test
	fun displayNameCacheHitsUntilNameOrStyleChanges() {
		val cache = DisplayNameCache<Int, String, String>()
		var computes = 0
		fun lookup(signature: String): DisplayNameCache.Lookup<String> =
			cache.get(7, signature) { computes++; "computed:$signature" }

		val first = lookup("Cow|plain")
		assertFalse(first.cached, "first lookup computes")
		assertEquals("computed:Cow|plain", first.value)

		val second = lookup("Cow|plain")
		assertTrue(second.cached, "same name and style reuses the cached component")
		assertEquals("computed:Cow|plain", second.value)
		assertEquals(1, computes, "compute only ran once")

		val renamed = lookup("Dinnerbone|plain")
		assertFalse(renamed.cached, "a name change invalidates the cache")
		assertEquals("computed:Dinnerbone|plain", renamed.value)

		val restyled = lookup("Dinnerbone|bold")
		assertFalse(restyled.cached, "a style change invalidates the cache")
		assertEquals("computed:Dinnerbone|bold", restyled.value)

		val reused = lookup("Dinnerbone|bold")
		assertTrue(reused.cached, "the new name and style are cached again")
		assertEquals(3, computes, "only the name and style changes recomputed")
		assertEquals(2, cache.hits())
		assertEquals(3, cache.misses())
	}

	@Test
	fun displayNameCacheIsPerEntity() {
		val cache = DisplayNameCache<Int, String, String>()
		cache.get(1, "Cow|plain") { "cow" }
		val other = cache.get(2, "Cow|plain") { "cow" }
		assertFalse(other.cached, "another entity with the same name must not share the entry")
	}
}
