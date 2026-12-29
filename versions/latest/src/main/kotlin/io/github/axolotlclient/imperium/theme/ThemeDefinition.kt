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

package io.github.axolotlclient.imperium.theme

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.LinkedHashMap

/**
 * A single theme: an id, a display name and a token -> colour map.
 * Missing tokens fall back to [ThemeTokens.DEFAULTS].
 */
data class ThemeDefinition(
    val id: String,
    val name: String,
    val tokens: Map<String, Int>,
    val defaults: Map<String, Int> = ThemeTokens.DEFAULTS
) {

    fun value(token: String): Int {
        return tokens[token] ?: defaults[token] ?: ThemeTokens.DEFAULTS[token] ?: 0
    }

    fun withToken(token: String, value: Int): ThemeDefinition {
        val next = LinkedHashMap(tokens)
        next[token] = value
        return copy(tokens = next)
    }

    fun resetToDefaults(): ThemeDefinition {
        return copy(tokens = LinkedHashMap(defaults))
    }

    fun toJson(): String {
        val obj = JsonObject()
        obj.addProperty("id", id)
        obj.addProperty("name", name)
        val toks = JsonObject()
        for ((k, v) in tokens) {
            toks.addProperty(k, ThemeTokens.formatColor(v))
        }
        obj.add("tokens", toks)
        val defs = JsonObject()
        for ((k, v) in defaults) {
            defs.addProperty(k, ThemeTokens.formatColor(v))
        }
        obj.add("defaults", defs)
        return obj.toString()
    }

    companion object {
        fun fromJson(json: String): ThemeDefinition? {
            return try {
                val obj = JsonParser.parseString(json).asJsonObject
                val id = obj.get("id")?.asString ?: return null
                val name = obj.get("name")?.asString ?: id
                val tokens = parseTokenMap(obj.get("tokens"))
                val defaults = parseTokenMap(obj.get("defaults"))
                    .ifEmpty { ThemeTokens.DEFAULTS }
                ThemeDefinition(id, name, tokens, defaults)
            } catch (e: Exception) {
                null
            }
        }

        private fun parseTokenMap(el: com.google.gson.JsonElement?): Map<String, Int> {
            val out = LinkedHashMap<String, Int>()
            if (el == null || !el.isJsonObject) return out
            val o = el.asJsonObject
            for ((k, v) in o.entrySet()) {
                try {
                    val value = when {
                        v.isJsonPrimitive && v.asJsonPrimitive.isString -> ThemeTokens.parseColor(v.asString)
                        v.isJsonPrimitive && v.asJsonPrimitive.isNumber -> v.asInt
                        else -> continue
                    }
                    out[k] = value
                } catch (e: Exception) {
                    // skip malformed token
                }
            }
            return out
        }
    }
}
