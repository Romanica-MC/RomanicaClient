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

package io.github.axolotlclient.modules.chat

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.client.multiplayer.chat.GuiMessageSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

/**
 * A hand-edited/corrupted persistent-chat sidecar row must never throw out of
 * [ChatHistoryCodec.fromJson] ("Damaged entries are skipped, never thrown").
 * Valid rows around a malformed row must still be restored.
 */
class ChatHistoryCodecTest {

	private companion object {
		@BeforeAll
		@JvmStatic
		fun bootstrapMinecraft() {
			net.minecraft.SharedConstants.tryDetectVersion()
			net.minecraft.server.Bootstrap.bootStrap()
		}
	}

	private fun root(json: String): JsonObject = JsonParser.parseString(json).asJsonObject

	private fun validRow(text: String, t: Int): String =
		"""{"t":$t,"s":"PLAYER","c":{"text":"$text"}}"""

	@Test
	fun malformedTValuesDoNotThrowAndValidRowsSurvive() {
		val document = root(
			"""
			{"v":1,"messages":[
				${validRow("before", 100)},
				{"t":true,"s":"PLAYER","c":{"text":"bool-t"}},
				{"t":"oops","s":"PLAYER","c":{"text":"string-t"}},
				{"t":9999999999,"s":"PLAYER","c":{"text":"overflow-t"}},
				${validRow("after", 200)}
			]}
			""".trimIndent()
		)

		// Must not throw: on the pre-fix code this propagates NumberFormatException from asInt.
		val restored = ChatHistoryCodec.fromJson(document, 5_000)

		val texts = restored.map { it.content().string }
		assertTrue("before" in texts, "valid row before malformed rows must survive, got $texts")
		assertTrue("after" in texts, "valid row after malformed rows must survive, got $texts")
		// Timestamps of the valid rows stay clamped to at least 20 ticks old (unchanged behaviour).
		assertEquals(100, restored[texts.indexOf("before")].addedTime())
		assertEquals(200, restored[texts.indexOf("after")].addedTime())
		// Malformed rows are defaulted, not fatal: the (valid) content survives with
		// timestamp 0, and the overflowing number saturates then clamps to the floor.
		assertEquals(0, restored[texts.indexOf("bool-t")].addedTime())
		assertEquals(0, restored[texts.indexOf("string-t")].addedTime())
		assertEquals(5_000 - 20, restored[texts.indexOf("overflow-t")].addedTime())
	}

	@Test
	fun malformedSValuesDefaultToSystemClient() {
		val document = root(
			"""
			{"v":1,"messages":[
				${validRow("player-row", 100)},
				{"t":100,"s":true,"c":{"text":"bool-s"}},
				{"t":100,"s":123,"c":{"text":"number-s"}},
				{"t":100,"s":"NOPE_UNKNOWN_SOURCE","c":{"text":"unknown-s"}},
				{"t":100,"s":{"nested":1},"c":{"text":"object-s"}}
			]}
			""".trimIndent()
		)

		val restored = ChatHistoryCodec.fromJson(document, 5_000)
		val byText = restored.associateBy { it.content().string }

		assertEquals(GuiMessageSource.PLAYER, byText.getValue("player-row").source())
		for (text in listOf("bool-s", "number-s", "unknown-s", "object-s")) {
			assertEquals(
				GuiMessageSource.SYSTEM_CLIENT, byText.getValue(text).source(),
				"malformed s in $text must default to SYSTEM_CLIENT, not throw or drop the row"
			)
		}
	}
}
