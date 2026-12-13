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
 */

package io.github.axolotlclient.imperium

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * [ImperiumClientSession.applyFeatures] must validate before committing: a malformed or
 * structurally wrong payload leaves the current grants (and rate budgets) intact instead of
 * wiping them mid-session.
 */
class ImperiumClientSessionTest {

	private val session = ImperiumClientSession

	@AfterEach
	fun tearDown() {
		session.reset()
	}

	private fun grantBaseline() {
		session.applyFeatures(
			"{\"version\":2,\"allow\":[\"auto_fish\"],\"limited\":[\"auto_walk\"],\"deny\":[\"freelook\"]," +
				"\"limits\":{\"auto_walk\":{\"per_hour\":30}}}"
		)
		assertTrue(session.tryConsumeBudget("auto_walk"), "baseline budget must be spendable")
	}

	private fun assertBaselineIntact(what: String) {
		assertTrue(session.isAllowed("auto_fish"), "$what must not drop the allow grant")
		assertTrue(session.isLimited("auto_walk"), "$what must not drop the limited tier")
		assertTrue(session.isDenied("freelook"), "$what must not drop the deny")
		assertTrue(session.serverResponded(), "$what must not clear the responded marker")
		val tokens = session.getBudgetTokens("auto_walk")
		assertTrue(tokens > 28.0 && tokens < 30.0, "$what must not rebuild the budget (tokens=$tokens)")
	}

	@Test
	fun structurallyWrongPayloadsPreserveCurrentGrants() {
		grantBaseline()
		val malformed = listOf(
			"{\"version\":2,\"allow\":\"auto_fish\"}" to "allow as a bare string",
			"{\"version\":2,\"allow\":[\"auto_click\",123]}" to "non-string allow element",
			"{\"version\":2,\"deny\":{}}" to "deny as an object",
			"{\"version\":\"two\",\"allow\":[\"auto_click\"]}" to "non-numeric version",
			"{\"version\":2,\"limits\":[1,2]}" to "limits as an array",
			"[\"auto_fish\"]" to "non-object payload",
			"not json at all" to "unparseable payload"
		)
		for ((payload, what) in malformed) {
			session.applyFeatures(payload)
			assertBaselineIntact(what)
		}
	}

	@Test
	fun validReplacementPacketStillReplacesGrants() {
		grantBaseline()
		session.applyFeatures("{\"version\":1,\"allow\":[],\"deny\":[]}")
		assertFalse(session.isAllowed("auto_fish"), "a valid empty re-grant must revoke the allow")
		assertFalse(session.isLimited("auto_walk"), "a valid v1 packet must clear the limited tier")
		assertFalse(session.isDenied("freelook"), "a valid empty re-grant must clear denies")
		assertEquals(Double.POSITIVE_INFINITY, session.getBudgetTokens("auto_walk"), "budgets must be dropped")
	}
}
