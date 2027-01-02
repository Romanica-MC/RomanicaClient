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

package io.github.axolotlclient.modules.macros

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/** Issue #136: macro definitions persist in client config (JSON file) across save/load. */
class MacroEntryPersistenceTest {

	@TempDir
	lateinit var tempDir: Path

	@Test
	fun encodeDecodeRoundTrip() {
		val entries = listOf(
			MacroEntry(id = "1", action = "/spawn", enabled = true),
			MacroEntry(id = "2", action = "gg", enabled = false),
			MacroEntry(id = "3", action = "", enabled = true),
		)

		val decoded = MacroEntry.decode(MacroEntry.encode(entries))

		assertEquals(entries, decoded)
	}

	@Test
	fun decodeSkipsMalformedEntries() {
		val json = """
			[
			  {"id":"1","action":"/home","enabled":true},
			  {"no_id":"x"},
			  "junk",
			  {"id":"2","action":"hello","enabled":false}
			]
		""".trimIndent()

		val decoded = MacroEntry.decode(json)

		assertEquals(2, decoded.size)
		assertEquals("1", decoded[0].id)
		assertEquals("/home", decoded[0].action)
		assertTrue(decoded[0].enabled)
		assertEquals("2", decoded[1].id)
		assertFalse(decoded[1].enabled)
	}

	@Test
	fun decodeMissingOrBlankDataReturnsEmptyList() {
		assertTrue(MacroEntry.decode(null).isEmpty())
		assertTrue(MacroEntry.decode("").isEmpty())
		assertTrue(MacroEntry.decode("   ").isEmpty())
		assertTrue(MacroEntry.decode("not json").isEmpty())
		assertTrue(MacroEntry.decode("{}").isEmpty())
	}

	@Test
	fun decodeDefaultsEnabledToTrueWhenMissing() {
		val decoded = MacroEntry.decode("""[{"id":"7","action":"/lobby"}]""")

		assertEquals(1, decoded.size)
		assertTrue(decoded[0].enabled)
		assertEquals("/lobby", decoded[0].action)
	}

	@Test
	fun writeAndReadEntriesPersistsDefinitions() {
		val path = tempDir.resolve("config").resolve("macros.json")
		val entries = listOf(
			MacroEntry(id = "1", action = "/warp shop", enabled = true),
			MacroEntry(id = "2", action = "good game", enabled = false),
		)

		MacroEntry.writeToFile(path, entries)
		val loaded = MacroEntry.readFromFile(path)

		assertEquals(entries, loaded)
	}

	@Test
	fun readMissingFileReturnsEmptyList() {
		val loaded = MacroEntry.readFromFile(tempDir.resolve("missing.json"))
		assertTrue(loaded.isEmpty())
	}
}
