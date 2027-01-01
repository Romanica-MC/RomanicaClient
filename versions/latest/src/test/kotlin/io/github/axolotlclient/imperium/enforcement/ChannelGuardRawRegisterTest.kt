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

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The raw `minecraft:register`/`minecraft:unregister` bypass: the minecraft namespace is
 * allowlisted, so a raw plugin-messaging registration used to announce third-party channels
 * unfiltered. These pin the byte-list filter and the reflective payload rebuild (incl. the
 * fail-open path when the shape cannot be rebuilt).
 */
class ChannelGuardRawRegisterTest {

	/** A payload that exposes its body as bytes with a single-arg rebuild constructor. */
	class FakeRawRegister(private val data: ByteArray) {
		fun data(): ByteArray = data
	}

	/** A payload whose only constructor cannot be rebuilt from the filtered body. */
	class UnrebuildableRawRegister(private val id: java.util.UUID, private val data: ByteArray) {
		fun data(): ByteArray = data
	}

	/** A payload with no byte accessor at all (e.g. vanilla's DiscardedPayload). */
	class BodilessRegister

	private fun body(vararg names: String): ByteArray =
		names.joinToString("") { it + '\u0000' }.toByteArray(Charsets.UTF_8)

	@Test
	fun rawRegisterIdsAreRecognised() {
		assertTrue(ChannelGuard.isRawRegisterChannel("minecraft:register"))
		assertTrue(ChannelGuard.isRawRegisterChannel("minecraft:unregister"))
		assertTrue(ChannelGuard.isRawRegisterChannel("Minecraft:REGISTER"))
		assertFalse(ChannelGuard.isRawRegisterChannel("minecraft:brand"))
		assertFalse(ChannelGuard.isRawRegisterChannel("c:register"))
		assertFalse(ChannelGuard.isRawRegisterChannel(null))
	}

	@Test
	fun mixedAnnouncementKeepsOnlyAllowlistedChannels() {
		val bytes = body("minecraft:brand", "meteor:main", "imperiumclient:features", "sodium:options")
		val filtered = ChannelGuard.filterRawRegisterBytes(bytes)
		assertArrayEquals(body("minecraft:brand", "imperiumclient:features"), filtered)
	}

	@Test
	fun allRefusedAnnouncementIsSuppressed() {
		assertNull(ChannelGuard.filterRawRegisterBytes(body("meteor:main", "sodium:options")))
	}

	@Test
	fun cleanAnnouncementPassesThroughUnchanged() {
		val bytes = body("minecraft:brand", "worldedit:cui")
		assertSame(bytes, ChannelGuard.filterRawRegisterBytes(bytes))
		val empty = ByteArray(0)
		assertSame(empty, ChannelGuard.filterRawRegisterBytes(empty))
	}

	@Test
	fun rawPayloadIsRebuiltWithoutRefusedChannels() {
		val payload = FakeRawRegister(body("fabric:networking", "hypixel:auxiliary"))
		val rebuilt = ChannelGuard.filterRawRegisterPayload(payload) as FakeRawRegister
		assertArrayEquals(body("fabric:networking"), rebuilt.data())
	}

	@Test
	fun rawPayloadOfOnlyRefusedChannelsIsSuppressed() {
		val payload = FakeRawRegister(body("meteor:main"))
		assertNull(ChannelGuard.filterRawRegisterPayload(payload))
	}

	@Test
	fun cleanRawPayloadIsNotRebuilt() {
		val payload = FakeRawRegister(body("minecraft:brand"))
		assertSame(payload, ChannelGuard.filterRawRegisterPayload(payload))
	}

	@Test
	fun unrebuildableRawPayloadFailsOpenAndIsReportedBroken() {
		val payload = UnrebuildableRawRegister(java.util.UUID.randomUUID(), body("meteor:main", "minecraft:brand"))
		assertSame(payload, ChannelGuard.filterRawRegisterPayload(payload))
		assertTrue(ChannelGuard.isRegisterRebuildBroken(), "an unrebuildable shape must be reported broken (logged once by the service)")
	}

	@Test
	fun bodilessPayloadFailsOpen() {
		val payload = BodilessRegister()
		assertSame(payload, ChannelGuard.filterRawRegisterPayload(payload))
	}
}
