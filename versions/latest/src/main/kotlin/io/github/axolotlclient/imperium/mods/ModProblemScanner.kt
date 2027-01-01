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

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.zip.ZipFile

/** One detected mods-folder problem; the banner counts these and #235 lists them on click. */
data class ModProblem @JvmOverloads constructor(
	val kind: Kind,
	val file: String,
	val modId: String? = null,
	val missingId: String? = null,
) {
	enum class Kind { WRONG_LOADER, MISSING_DEPENDENCY, INVALID }
}

/**
 * Finds problems in the profile mods folder that the mod loader did not report at launch
 * (issue #234). Only top-level `.jar` files that are not loaded mod roots are inspected, so a
 * normal all-loaded folder does no zip I/O. A jar without `fabric.mod.json` is a wrong-loader
 * jar; a Fabric jar whose required dependency ids are neither loaded, built in, nor provided by
 * another jar in the folder has a missing dependency; an unreadable jar or malformed metadata
 * is invalid. Damaged jars never throw out of [scan].
 */
object ModProblemScanner {
	private const val METADATA_ENTRY = "fabric.mod.json"
	private const val MAX_METADATA_BYTES = 1 shl 20

	/** Provided by the game/loader rather than a jar in the mods folder. */
	private val PLATFORM_IDS = setOf("minecraft", "fabricloader", "java")

	@JvmStatic
	fun validateDrop(jar: Path, loadedIds: Set<String>, siblingIds: Set<String> = emptySet()): ModProblem? {
		val fileName = jar.fileName.toString()
		return when (val read = readMetadata(jar)) {
			is MetadataRead.WrongLoader -> ModProblem(ModProblem.Kind.WRONG_LOADER, fileName)
			is MetadataRead.Invalid -> ModProblem(ModProblem.Kind.INVALID, fileName)
			is MetadataRead.Ok -> {
				val available = HashSet<String>(loadedIds)
				available.addAll(PLATFORM_IDS)
				available.addAll(siblingIds)
				for (dependency in read.depends) {
					if (dependency !in available) {
						return ModProblem(ModProblem.Kind.MISSING_DEPENDENCY, fileName, read.id, dependency)
					}
				}
				null
			}
		}
	}

	@JvmStatic
	fun scan(modsDir: Path, loadedRoots: Set<Path>, loadedIds: Set<String>): List<ModProblem> {
		if (!Files.isDirectory(modsDir)) return emptyList()
		val loaded = loadedRoots.mapTo(HashSet()) { it.toAbsolutePath().normalize() }
		val jars = try {
			Files.list(modsDir).use { stream ->
				stream
					.filter { Files.isRegularFile(it) }
					.filter { it.fileName.toString().lowercase(Locale.ROOT).endsWith(".jar") }
					.toList()
			}.sortedBy { it.fileName.toString() }
		} catch (_: IOException) {
			return emptyList()
		} catch (_: SecurityException) {
			return emptyList()
		}

		val problems = ArrayList<ModProblem>()
		val candidates = ArrayList<Candidate>()
		for (jar in jars) {
			if (jar.toAbsolutePath().normalize() in loaded) continue
			val fileName = jar.fileName.toString()
			when (val read = readMetadata(jar)) {
				is MetadataRead.Ok -> candidates.add(Candidate(fileName, read.id, read.provides, read.depends))
				MetadataRead.WrongLoader -> problems.add(ModProblem(ModProblem.Kind.WRONG_LOADER, fileName))
				MetadataRead.Invalid -> problems.add(ModProblem(ModProblem.Kind.INVALID, fileName))
			}
		}

		val available = HashSet<String>(loadedIds)
		available.addAll(PLATFORM_IDS)
		for (candidate in candidates) {
			available.add(candidate.id)
			available.addAll(candidate.provides)
		}
		for (candidate in candidates) {
			for (dependency in candidate.depends) {
				if (dependency !in available) {
					problems.add(
						ModProblem(ModProblem.Kind.MISSING_DEPENDENCY, candidate.file, candidate.id, dependency)
					)
				}
			}
		}

		problems.sortWith(compareBy({ it.file }, { it.kind.ordinal }, { it.missingId ?: "" }))
		return problems
	}

	private data class Candidate(
		val file: String,
		val id: String,
		val provides: Set<String>,
		val depends: Set<String>,
	)

	private sealed interface MetadataRead {
		class Ok(val id: String, val provides: Set<String>, val depends: Set<String>) : MetadataRead
		data object WrongLoader : MetadataRead
		data object Invalid : MetadataRead
	}

	private fun readMetadata(jar: Path): MetadataRead {
		return try {
			ZipFile(jar.toFile()).use { zip ->
				val entry = zip.getEntry(METADATA_ENTRY) ?: return MetadataRead.WrongLoader
				if (entry.size > MAX_METADATA_BYTES) return MetadataRead.Invalid
				val bytes = zip.getInputStream(entry).use { it.readNBytes(MAX_METADATA_BYTES + 1) }
				if (bytes.size > MAX_METADATA_BYTES) return MetadataRead.Invalid
				val root = JsonParser.parseString(String(bytes, StandardCharsets.UTF_8))
				if (!root.isJsonObject) return MetadataRead.Invalid
				val json = root.asJsonObject
				val idElement = json.get("id")
				if (idElement == null || !idElement.isJsonPrimitive || !idElement.asJsonPrimitive.isString) {
					return MetadataRead.Invalid
				}
				val id = idElement.asString
				if (id.isBlank()) return MetadataRead.Invalid

				val provides = when (val el = json.get("provides")) {
					null -> emptySet()
					else -> readStringArray(el) ?: return MetadataRead.Invalid
				}
				val depends = when (val el = json.get("depends")) {
					null -> emptySet()
					else -> {
						if (!el.isJsonObject) return MetadataRead.Invalid
						el.asJsonObject.keySet().filter { it.isNotBlank() }.toSet()
					}
				}
				MetadataRead.Ok(id, provides, depends)
			}
		} catch (_: Exception) {
			MetadataRead.Invalid
		}
	}

	/** Strings from a JSON array; null means the value is not a valid array of strings. */
	private fun readStringArray(element: JsonElement): Set<String>? {
		if (!element.isJsonArray) return null
		val out = LinkedHashSet<String>()
		for (item in element.asJsonArray) {
			if (!item.isJsonPrimitive || !item.asJsonPrimitive.isString) return null
			val value = item.asString
			if (value.isNotBlank()) out.add(value)
		}
		return out
	}
}
