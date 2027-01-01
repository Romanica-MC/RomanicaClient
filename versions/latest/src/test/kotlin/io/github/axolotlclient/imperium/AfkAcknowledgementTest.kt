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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The per-server AFK acknowledgement store (rule 4): keys are normalized so the
 * same server matches however it was typed, acknowledgements never leak across
 * addresses, and the persisted form round-trips.
 */
class AfkAcknowledgementTest {

	@Test
	fun serverKeyNormalization() {
		assertEquals("play.romanica.net", AfkAcknowledgement.normalizeServerKey("play.romanica.net"))
		assertEquals("play.romanica.net", AfkAcknowledgement.normalizeServerKey("Play.Romanica.NET:25565"))
		assertEquals("play.romanica.net", AfkAcknowledgement.normalizeServerKey(" play.romanica.net. "))
		assertEquals("::1", AfkAcknowledgement.normalizeServerKey("[::1]:25565"))
		assertNull(AfkAcknowledgement.normalizeServerKey(null))
		assertNull(AfkAcknowledgement.normalizeServerKey("  "))
	}

	@Test
	fun acknowledgementRoundTripsPerServer() {
		var stored = AfkAcknowledgement.acknowledge("play.romanica.net", "")
		assertTrue(AfkAcknowledgement.isAcknowledged("play.romanica.net", stored))
		assertFalse(AfkAcknowledgement.isAcknowledged("other.example.org", stored), "ack must not leak across servers")
		stored = AfkAcknowledgement.acknowledge("other.example.org", stored)
		assertEquals("other.example.org,play.romanica.net", stored, "persisted form is the sorted key set")
		assertEquals(stored, AfkAcknowledgement.serializeAcknowledged(AfkAcknowledgement.parseAcknowledged(stored)))
	}

	@Test
	fun noServerContextIsNeverAcknowledged() {
		assertFalse(AfkAcknowledgement.isAcknowledged(null, "play.romanica.net"))
		assertFalse(AfkAcknowledgement.isAcknowledged("play.romanica.net", null))
		assertFalse(AfkAcknowledgement.isAcknowledged("play.romanica.net", ""))
	}

	@Test
	fun onlyAutomationModulesRequireAcknowledgement() {
		assertTrue(AfkAcknowledgement.requiresAcknowledgement(ServerGating.AUTO_FISH))
		assertTrue(AfkAcknowledgement.requiresAcknowledgement(ServerGating.AUTO_CLICK))
		assertFalse(AfkAcknowledgement.requiresAcknowledgement(ServerGating.AUTO_WALK))
		assertFalse(AfkAcknowledgement.requiresAcknowledgement(ServerGating.AUTO_EAT))
		assertFalse(AfkAcknowledgement.requiresAcknowledgement(null))
	}
}
