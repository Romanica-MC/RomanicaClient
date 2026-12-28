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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Server-fed registries must not accept blank ids/names or negative counts verbatim:
 * a malformed channel/API payload should be dropped or clamped at the registry
 * layer, never rendered as-is, and never disconnect the player.
 */
class ServerFedRegistryValidationTest {

	@BeforeEach
	fun reset() {
		LegionStateRegistry.clear()
		BoostRegistry.clear()
		ServerCooldownsRegistry.clear()
	}

	// LegionStateRegistry

	@Test
	fun legionSetWithBlankNameIsDropped() {
		LegionStateRegistry.set("", 3, 12, 4200L, 5)
		assertNull(LegionStateRegistry.get())

		LegionStateRegistry.set("   ", 3, 12, 4200L, 5)
		assertNull(LegionStateRegistry.get())
	}

	@Test
	fun legionSetWithBlankNameKeepsPreviousSnapshot() {
		LegionStateRegistry.set("Spartans", 3, 12, 4200L, 5)

		LegionStateRegistry.set("  ", 9, 9, 9L, 9)

		val state = LegionStateRegistry.get()
		assertEquals("Spartans", state?.name())
		assertEquals(3, state?.onlineMembers())
	}

	@Test
	fun legionSetClampsNegativeCountsToZero() {
		LegionStateRegistry.set("Spartans", -1, -12, -4200L, -5)

		val state = LegionStateRegistry.get()
		assertEquals("Spartans", state?.name())
		assertEquals(0, state?.onlineMembers())
		assertEquals(0, state?.totalMembers())
		assertEquals(0L, state?.power())
		assertEquals(0, state?.level())
	}

	@Test
	fun legionUpdateClampsNegativesAndKeepsOtherFields() {
		LegionStateRegistry.set("Spartans", 3, 12, 4200L, 5)

		LegionStateRegistry.update(-7, -99L)

		val state = LegionStateRegistry.get()
		assertEquals("Spartans", state?.name())
		assertEquals(0, state?.onlineMembers())
		assertEquals(12, state?.totalMembers())
		assertEquals(0L, state?.power())
		assertEquals(5, state?.level())
	}

	@Test
	fun legionValidSetAndUpdateRoundTripUnchanged() {
		LegionStateRegistry.set("Spartans", 3, 12, 4200L, 5)
		LegionStateRegistry.update(7, null)

		val state = LegionStateRegistry.get()
		assertEquals("Spartans", state?.name())
		assertEquals(7, state?.onlineMembers())
		assertEquals(12, state?.totalMembers())
		assertEquals(4200L, state?.power())
		assertEquals(5, state?.level())
	}

	@Test
	fun legionMembersPreserveDisplayNamesAndSupportLookup() {
		LegionStateRegistry.setMembers(listOf("Leonidas", "Brasidas", "Dienekes"))

		assertEquals(listOf("Leonidas", "Brasidas", "Dienekes"), LegionStateRegistry.members())
		assertTrue(LegionStateRegistry.isMember("leonidas"))
		assertTrue(LegionStateRegistry.isMember("BRASIDAS"))
		assertTrue(!LegionStateRegistry.isMember("Xerxes"))

		LegionStateRegistry.clear()
		assertTrue(LegionStateRegistry.members().isEmpty())
		assertTrue(!LegionStateRegistry.isMember("Leonidas"))
	}

	// BoostRegistry

	@Test
	fun boostPutWithBlankIdOrNameIsDropped() {
		val now = System.currentTimeMillis()
		BoostRegistry.put("", "Double XP", now + 60_000)
		BoostRegistry.put("  ", "Double XP", now + 60_000)
		BoostRegistry.put("xp", "", now + 60_000)
		BoostRegistry.put("sell", "   ", now + 60_000)

		assertTrue(BoostRegistry.active().isEmpty())
	}

	@Test
	fun boostValidPutStillAccepted() {
		val now = System.currentTimeMillis()
		BoostRegistry.put("xp", "Double XP", now + 60_000)

		assertEquals(listOf("xp"), BoostRegistry.active().map { it.id() })
		assertEquals("Double XP", BoostRegistry.active().single().name())
	}

	// ServerCooldownsRegistry

	@Test
	fun cooldownPutDropsBlankIdOrName() {
		val entries = listOf(
			ServerCooldownsRegistry.Entry("", "Home", 1_000L, 1_000L),
			ServerCooldownsRegistry.Entry("  ", "Home", 1_000L, 1_000L),
			ServerCooldownsRegistry.Entry("home", "", 1_000L, 1_000L),
			ServerCooldownsRegistry.Entry("back", "   ", 1_000L, 1_000L),
		)

		ServerCooldownsRegistry.put(entries, 1_000L)

		assertTrue(ServerCooldownsRegistry.active(1_000L).isEmpty())
	}

	@Test
	fun cooldownPutDedupesByIdLastWins() {
		val entries = listOf(
			ServerCooldownsRegistry.Entry("home", "Home (stale)", 60_000L, 60_000L),
			ServerCooldownsRegistry.Entry("back", "Back", 30_000L, 30_000L),
			ServerCooldownsRegistry.Entry("home", "Home", 10_000L, 5_000L),
		)

		ServerCooldownsRegistry.put(entries, 1_000L)

		val active = ServerCooldownsRegistry.active(1_000L)
		assertEquals(2, active.size)
		val home = active.single { it.id() == "home" }
		assertEquals("Home", home.name())
		assertEquals(5_000L, home.remainingMs(1_000L))
	}

	@Test
	fun cooldownValidEntriesStillAccepted() {
		val entries = listOf(
			ServerCooldownsRegistry.Entry("home", "Home", 60_000L, 60_000L),
			ServerCooldownsRegistry.Entry("back", "Back", -5L, -5L),
		)

		ServerCooldownsRegistry.put(entries, 1_000L)

		// Negative remaining is already coerced to 0 (expires at receipt), so only "home" is active.
		assertEquals(listOf("home"), ServerCooldownsRegistry.active(1_000L).map { it.id() })
	}
}
