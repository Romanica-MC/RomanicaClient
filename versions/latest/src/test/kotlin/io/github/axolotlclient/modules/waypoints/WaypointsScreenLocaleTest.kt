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

package io.github.axolotlclient.modules.waypoints

import java.io.File
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test

/**
 * The Waypoints screen's own lang keys must exist in every shipped locale so the UI
 * never falls back to raw translation keys (issue #142).
 */
class WaypointsScreenLocaleTest {

	private val langDir = dir("romanica.langDir")

	// Keys the WaypointsScreen renders (title, add flow, toggle, row state labels, the
	// #140 row actions, the #141 add/edit form and the #224 filter chips / empty state).
	private val screenKeys = listOf(
		"waypoints.screen.title",
		"waypoints.add",
		"waypoints.add.title",
		"waypoints.add.name",
		"waypoints.toggle",
		"waypoints.enabled",
		"waypoints.disabled",
		"waypoints.show",
		"waypoints.hide",
		"waypoints.edit",
		"waypoints.delete",
		"waypoints.filter.this_world",
		"waypoints.filter.all",
		"waypoints.no_world",
		"waypoints.edit.title",
		"waypoints.form.color",
		"waypoints.form.x",
		"waypoints.form.y",
		"waypoints.form.z",
		"waypoints.form.dimension",
		"waypoints.form.use_current",
		"waypoints.form.enabled",
	)

	@Test
	fun screenKeysExistInAllFourLocales() {
		val locales = listOf("en_us.json", "de_de.json", "es_es.json", "pt_br.json")
		val problems = locales.mapNotNull { name ->
			val file = File(langDir, name)
			assertTrue(file.isFile, "locale file missing: $name")
			val keys = load(file).keySet()
			val missing = screenKeys.filter { it !in keys }
			if (missing.isEmpty()) null else "$name is missing waypoints screen keys: $missing"
		}
		if (problems.isNotEmpty()) fail<Unit>(problems.joinToString("\n"))
	}

	@Test
	fun screenKeysAreNotBlank() {
		val locales = listOf("en_us.json", "de_de.json", "es_es.json", "pt_br.json")
		val problems = mutableListOf<String>()
		for (name in locales) {
			val json = load(File(langDir, name))
			for (key in screenKeys) {
				if (!json.has(key)) continue
				val value = json.get(key).asString
				if (value.isBlank()) problems += "$name $key is blank"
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
