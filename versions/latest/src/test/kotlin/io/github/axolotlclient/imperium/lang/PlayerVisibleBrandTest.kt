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
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test

/**
 * Stage A of the independence roadmap (issue #206): no player-visible text may name
 * AxolotlClient or the interim "Imperium" brand. Lang *keys* may keep their
 * `imperium.*`/`imperiumclient.*` prefixes (renaming them is Stage B and would break
 * nothing player-visible), but every translated *value* is on screen, in a toast or in a
 * menu title, so every value must be Romanica-branded. The title screen's splash lines are
 * equally player-visible.
 */
class PlayerVisibleBrandTest {

	private val langDir = dir("romanica.langDir")
	private val commonLangDir = dir("romanica.commonLangDir")

	@Test
	fun noLangValueNamesAxolotlOrImperium() {
		val problems = mutableListOf<String>()
		for (dir in listOf(langDir, commonLangDir)) {
			val files = dir.listFiles { f -> f.name.endsWith(".json") }!!.sortedBy { it.name }
			for (file in files) {
				val json = load(file)
				for (key in json.keySet()) {
					val value = json.get(key).asString
					if (BRAND_MATCHER.containsMatchIn(value)) {
						problems += "${dir.name}/${file.name} $key: \"$value\""
					}
				}
			}
		}
		if (problems.isNotEmpty()) {
			fail<Unit>("Player-visible lang values still name AxolotlClient/Imperium:\n" + problems.joinToString("\n"))
		}
	}

	@Test
	fun noSplashLineNamesAxolotlOrImperium() {
		val splashes = File(langDir.parentFile, "texts/splashes.txt")
		check(splashes.isFile) { "missing splash file: $splashes" }
		val problems = mutableListOf<String>()
		splashes.readLines().forEachIndexed { index, line ->
			if (BRAND_MATCHER.containsMatchIn(line)) {
				problems += "splashes.txt line ${index + 1}: \"$line\""
			}
		}
		if (problems.isNotEmpty()) {
			fail<Unit>("Player-visible splash lines still name AxolotlClient/Imperium:\n" + problems.joinToString("\n"))
		}
	}

	private companion object {
		/** Case-insensitive: a player sees "AxolotlClient" and "AXOLOTL" the same way. */
		val BRAND_MATCHER = Regex("(?i)axolotl|imperium")

		fun dir(property: String): File {
			val path = System.getProperty(property) ?: error("$property is not set; run through Gradle")
			return File(path).also { check(it.isDirectory) { "$property=$path is not a directory" } }
		}

		fun load(file: File): JsonObject = file.reader(Charsets.UTF_8).use { JsonParser.parseReader(it).asJsonObject }
	}
}
