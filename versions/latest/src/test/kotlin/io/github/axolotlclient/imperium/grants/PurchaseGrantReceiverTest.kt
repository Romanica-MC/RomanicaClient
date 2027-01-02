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

package io.github.axolotlclient.imperium.grants

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Unit tests for the client half of purchase-grant delivery (issue #98): lenient payload
 * parsing, de-duplication by grant id, and disconnect/reset semantics. Pure JVM — no Minecraft
 * classes.
 */
class PurchaseGrantReceiverTest {

	@BeforeEach
	fun reset() {
		PurchaseGrantReceiver.reset()
	}

	@Test
	fun validGrantIsParsed() {
		val grant = PurchaseGrantReceiver.parse("""{"type":"grant","id":"order-123:1","item":"Romanica+ Monthly"}""")

		requireNotNull(grant)
		assertEquals("order-123:1", grant.id)
		assertEquals("Romanica+ Monthly", grant.item)
	}

	@Test
	fun nameIsAcceptedAsItemAlias() {
		val grant = PurchaseGrantReceiver.parse("""{"id":"abc","name":"2x Loot Key"}""")

		requireNotNull(grant)
		assertEquals("abc", grant.id)
		assertEquals("2x Loot Key", grant.item)
	}

	@Test
	fun unknownFieldsAreIgnored() {
		val grant = PurchaseGrantReceiver.parse(
			"""{"type":"grant","id":"g1","item":"Cape","player":"Steve","extra":{"nested":true}}"""
		)

		requireNotNull(grant)
		assertEquals("g1", grant.id)
		assertEquals("Cape", grant.item)
	}

	@Test
	fun missingIdIsRejected() {
		assertNull(PurchaseGrantReceiver.parse("""{"type":"grant","item":"Cape"}"""))
	}

	@Test
	fun missingItemIsRejected() {
		assertNull(PurchaseGrantReceiver.parse("""{"type":"grant","id":"g1"}"""))
	}

	@Test
	fun blankFieldsAreRejected() {
		assertNull(PurchaseGrantReceiver.parse("""{"type":"grant","id":"  ","item":"Cape"}"""))
		assertNull(PurchaseGrantReceiver.parse("""{"type":"grant","id":"g1","item":"   "}"""))
		assertNull(PurchaseGrantReceiver.parse("""{"type":"grant","id":"","name":""}"""))
	}

	@Test
	fun malformedJsonIsRejected() {
		assertNull(PurchaseGrantReceiver.parse("not json"))
		assertNull(PurchaseGrantReceiver.parse("{"))
		assertNull(PurchaseGrantReceiver.parse(""))
		assertNull(PurchaseGrantReceiver.parse("[]"))
	}

	@Test
	fun unknownTypeIsIgnored() {
		assertNull(PurchaseGrantReceiver.parse("""{"type":"refund","id":"g1","item":"Cape"}"""))
		assertNull(PurchaseGrantReceiver.parse("""{"type":"other","id":"g1","name":"Cape"}"""))
	}

	@Test
	fun duplicateIdIsNotAcceptedTwice() {
		val json = """{"type":"grant","id":"dup-1","item":"Cape"}"""

		val first = PurchaseGrantReceiver.accept(json)
		val second = PurchaseGrantReceiver.accept(json)

		requireNotNull(first)
		assertEquals("dup-1", first.id)
		assertNull(second, "duplicate grant id must be ignored")
		assertTrue(PurchaseGrantReceiver.hasSeen("dup-1"))
	}

	@Test
	fun differentIdsAreBothAccepted() {
		val first = PurchaseGrantReceiver.accept("""{"type":"grant","id":"g1","item":"Cape"}""")
		val second = PurchaseGrantReceiver.accept("""{"type":"grant","id":"g2","item":"Wings"}""")

		requireNotNull(first)
		requireNotNull(second)
		assertEquals("g1", first.id)
		assertEquals("g2", second.id)
		assertEquals(setOf("g1", "g2"), PurchaseGrantReceiver.seenIds())
	}

	@Test
	fun resetClearsDedupSoSameIdIsAcceptedAgain() {
		val json = """{"type":"grant","id":"reconnect-1","item":"Cape"}"""

		val first = PurchaseGrantReceiver.accept(json)
		assertNull(PurchaseGrantReceiver.accept(json), "duplicate before reset must be ignored")

		PurchaseGrantReceiver.reset() // simulates disconnect

		assertFalse(PurchaseGrantReceiver.hasSeen("reconnect-1"))
		val afterReset = PurchaseGrantReceiver.accept(json)
		requireNotNull(first)
		requireNotNull(afterReset)
		assertEquals(first, afterReset)
	}

	@Test
	fun malformedPayloadDoesNotPoisonDedup() {
		assertNull(PurchaseGrantReceiver.accept("not json"))
		assertNull(PurchaseGrantReceiver.accept("""{"type":"grant","item":"Missing id"}"""))

		val grant = PurchaseGrantReceiver.accept("""{"type":"grant","id":"ok-1","item":"Cape"}""")
		requireNotNull(grant)
		assertEquals("ok-1", grant.id)
	}

	@Test
	fun handleAcceptsAndDedupesLikeAccept() {
		val json = """{"type":"grant","id":"h1","item":"Halo"}"""

		val first = PurchaseGrantReceiver.handle(json, 1_000L)
		val second = PurchaseGrantReceiver.handle(json, 2_000L)

		requireNotNull(first)
		assertEquals("Halo", first.item)
		assertNull(second)
	}
}
