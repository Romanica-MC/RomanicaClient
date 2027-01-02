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

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * One macro definition: a stable [id] (also used as the keybind name suffix), the [action]
 * text to send (chat message or `/command`), and whether it is [enabled].
 *
 * Pure data + JSON serialization so it can be persisted and unit-tested without Minecraft.
 */
data class MacroEntry(
	val id: String,
	var action: String = "",
	var enabled: Boolean = true,
) {
	fun toJson(): JsonObject {
		val obj = JsonObject()
		obj.addProperty("id", id)
		obj.addProperty("action", action)
		obj.addProperty("enabled", enabled)
		return obj
	}

	companion object {
		fun fromJson(obj: JsonObject): MacroEntry? {
			if (!obj.has("id")) return null
			val id = obj.get("id").asString
			if (id.isBlank()) return null
			val action = if (obj.has("action") && !obj.get("action").isJsonNull) obj.get("action").asString else ""
			val enabled = !obj.has("enabled") || obj.get("enabled").asBoolean
			return MacroEntry(id = id, action = action, enabled = enabled)
		}

		/** Serializes [entries] to a JSON array string for config persistence. */
		fun encode(entries: List<MacroEntry>): String {
			val arr = JsonArray()
			for (entry in entries) {
				arr.add(entry.toJson())
			}
			return arr.toString()
		}

		/**
		 * Parses [data] (a JSON array string) into macro entries. Malformed or unknown entries
		 * are skipped so a bad config value never breaks loading.
		 */
		fun decode(data: String?): MutableList<MacroEntry> {
			if (data.isNullOrBlank()) return mutableListOf()
			return try {
				val parsed = JsonParser.parseString(data)
				if (!parsed.isJsonArray) return mutableListOf()
				val arr = parsed.asJsonArray
				val result = mutableListOf<MacroEntry>()
				for (el in arr) {
					if (!el.isJsonObject) continue
					val entry = fromJson(el.asJsonObject) ?: continue
					result.add(entry)
				}
				result
			} catch (_: Exception) {
				mutableListOf()
			}
		}

		/** Reads macro entries from [path]. Returns an empty list on missing/invalid file. */
		fun readFromFile(path: Path): MutableList<MacroEntry> {
			return try {
				if (!Files.exists(path)) return mutableListOf()
				decode(Files.readString(path, StandardCharsets.UTF_8))
			} catch (_: Exception) {
				mutableListOf()
			}
		}

		/** Writes [entries] to [path] (temp file then move) so a crash doesn't corrupt config. */
		fun writeToFile(path: Path, entries: List<MacroEntry>) {
			try {
				val parent = path.parent
				if (parent != null) {
					Files.createDirectories(parent)
				}
				val tmp = path.resolveSibling(path.fileName.toString() + ".tmp")
				Files.writeString(tmp, encode(entries), StandardCharsets.UTF_8)
				try {
					Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
				} catch (_: Exception) {
					Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING)
				}
			} catch (_: Exception) {
				// Best-effort persistence: a failed save must not crash the client.
			}
		}
	}
}
