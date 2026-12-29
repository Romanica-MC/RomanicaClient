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

package io.github.axolotlclient.imperium.lang

import java.io.File
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test

/**
 * Stage A of the independence roadmap (#206): a player must never see "Axolotl" or
 * "Imperium" in UI text. Keys and package/mod-id names keep their old prefixes until
 * Stage B, so only JSON values are scanned. splashes.txt feeds the title-screen splash
 * and the Toggle Sprint HUD placeholder.
 */
class PlayerVisibleBrandTest {

	private val langDir = dir("romanica.langDir")
	private val commonLangDir = dir("romanica.commonLangDir")
	private val splashes = File(langDir.parentFile, "texts/splashes.txt")

	@Test
	fun everyLangValueIsFreeOfRetiredBrands() {
		val problems = mutableListOf<String>()
		for (dir in listOf(langDir, commonLangDir)) {
			val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.sortedBy { it.name } ?: emptyList()
			assertTrue(files.isNotEmpty(), "no locale files found in $dir")
			for (file in files) {
				for ((key, value) in load(file).entrySet()) {
					if (!value.isJsonPrimitive || !value.asJsonPrimitive.isString) continue
					val text = value.asString
					if (BRAND.containsMatchIn(text)) problems += "${dir.name}/${file.name} $key: $text"
				}
			}
		}
		if (problems.isNotEmpty()) fail<Unit>("player-visible brand remains:\n" + problems.joinToString("\n"))
	}

	@Test
	fun splashesAreFreeOfRetiredBrands() {
		assertTrue(splashes.isFile, "splashes.txt not found at $splashes")
		val problems = splashes.readLines()
			.withIndex()
			.filter { (_, line) -> BRAND.containsMatchIn(line) }
			.map { (index, line) -> "splashes.txt:${index + 1}: $line" }
		if (problems.isNotEmpty()) fail<Unit>("player-visible brand remains:\n" + problems.joinToString("\n"))
	}

	@Test
	fun brandedUiStringsResolveToRomanica() {
		for (file in latestLocales()) {
			val strings = load(file)
			val locale = file.nameWithoutExtension
			val friendsOption = stringOf(strings, "title_screen_friends_button_mode.button")
			assertTrue(friendsOption.contains("Romanica"), "$locale title_screen_friends_button_mode.button must say Romanica, got: $friendsOption")
			// The pause screen's shell entry point (#217): imperium.pause.client is the key
			// GameMenuScreenMixin resolves; the old imperiumclient.pause.* keys are gone.
			assertEquals("Romanica Client", stringOf(strings, "imperium.pause.client"), "$locale pause button must say Romanica Client")
			assertFalse(strings.has("imperiumclient.pause.imperium_client"), "$locale must not carry the retired Imperium pause label key")
			val hint = stringOf(strings, "imperium.social.hint")
			assertTrue(hint.contains("Romanica"), "$locale imperium.social.hint must say Romanica, got: $hint")
		}
		val commonEn = load(File(commonLangDir, "en_us.json"))
		assertTrue(stringOf(commonEn, "imperium.social.hint").contains("Romanica"), "common en_us imperium.social.hint must say Romanica")
	}

	private fun latestLocales(): List<File> =
		langDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }!!.sortedBy { it.name }

	private fun stringOf(strings: JsonObject, key: String): String {
		assertTrue(strings.has(key), "missing lang key $key")
		return strings.get(key).asString
	}

	private companion object {
		val BRAND = Regex("(?i)axolotl|imperium")

		fun dir(property: String): File {
			val path = System.getProperty(property) ?: error("$property is not set; run through Gradle")
			return File(path).also { check(it.isDirectory) { "$property=$path is not a directory" } }
		}

		fun load(file: File): JsonObject = file.reader(Charsets.UTF_8).use { JsonParser.parseReader(it).asJsonObject }
	}
}
