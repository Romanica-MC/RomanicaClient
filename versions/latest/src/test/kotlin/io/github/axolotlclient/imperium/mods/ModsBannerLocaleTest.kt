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

package io.github.axolotlclient.imperium.mods

import java.io.File
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test

/** The Mods banner's keys must exist and keep their `%s` placeholders in every shipped locale. */
class ModsBannerLocaleTest {

	private val langDir = dir("romanica.langDir")

	private val keys = listOf(
		ModsBannerText.TITLE,
		ModsBannerText.GUIDE,
		ModsBannerText.OPEN_FOLDER,
		ModsBannerText.PROBLEMS_NONE,
		ModsBannerText.PROBLEMS_ONE,
		ModsBannerText.PROBLEMS_MANY,
		ModsBannerText.FOLDER_ERROR_TITLE,
		ModsBannerText.FOLDER_ERROR_DESC,
	)

	private val locales = listOf("en_us.json", "de_de.json", "es_es.json", "pt_br.json")

	@Test
	fun bannerKeysExistAndAreNotBlankInAllFourLocales() {
		val problems = locales.mapNotNull { name ->
			val file = File(langDir, name)
			assertTrue(file.isFile, "locale file missing: $name")
			val json = load(file)
			val missing = keys.filter { it !in json.keySet() }
			val blank = keys.filter { it in json.keySet() && json.get(it).asString.isBlank() }
			if (missing.isEmpty() && blank.isEmpty()) null
			else "$name missing=$missing blank=$blank"
		}
		if (problems.isNotEmpty()) fail<Unit>(problems.joinToString("\n"))
	}

	@Test
	fun bannerKeysKeepPlaceholderCounts() {
		val placeholder = Regex("%s")
		val english = load(File(langDir, "en_us.json"))
		val problems = mutableListOf<String>()
		for (name in locales) {
			val json = load(File(langDir, name))
			for (key in keys) {
				if (!english.has(key) || !json.has(key)) continue
				val expected = placeholder.findAll(english.get(key).asString).count()
				val actual = placeholder.findAll(json.get(key).asString).count()
				if (expected != actual) problems += "$name $key: expected $expected %s, got $actual"
			}
		}
		if (problems.isNotEmpty()) fail<Unit>(problems.joinToString("\n"))
	}

	private companion object {
		fun dir(property: String): File {
			val path = System.getProperty(property) ?: error("$property is not set; run through Gradle")
			return File(path).also { check(it.isDirectory) { "$property=$path is not a directory" } }
		}

		fun load(file: File): JsonObject = file.reader(Charsets.UTF_8).use { JsonParser.parseReader(it).asJsonObject }
	}
}
