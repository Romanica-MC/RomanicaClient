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

import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/**
 * Loads and persists themes from a directory: one JSON file per theme.
 * The default directory is config/imperiumclient/themes/.
 */
class ThemeStore(private val dir: Path) {

    fun themesDir(): Path = dir

    fun ensureDir() {
        try {
            Files.createDirectories(dir)
        } catch (e: Exception) {
            // ignore
        }
    }

    fun loadAll(): List<ThemeDefinition> {
        ensureDir()
        val out = LinkedHashMap<String, ThemeDefinition>()
        // built-ins always available
        for (t in builtins()) out[t.id] = t
        // user files override / add
        try {
            Files.list(dir).use { stream ->
                stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".json") }.forEach { p ->
                    try {
                        val json = Files.readString(p)
                        val def = ThemeDefinition.fromJson(json)
                        if (def != null) out[def.id] = def
                    } catch (e: Exception) {
                        // skip broken file
                    }
                }
            }
        } catch (e: Exception) {
            // ignore
        }
        return out.values.toList()
    }

    fun save(theme: ThemeDefinition) {
        ensureDir()
        val file = dir.resolve("${theme.id}.json")
        Files.writeString(file, theme.toJson(), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)
    }

    fun delete(id: String) {
        try {
            Files.deleteIfExists(dir.resolve("$id.json"))
        } catch (e: Exception) {
            // ignore
        }
    }

    fun loadSelectedId(): String? {
        val selectionFile = dir.parent.resolve("themes.json")
        if (!Files.exists(selectionFile)) return null
        return try {
            val o = com.google.gson.JsonParser.parseString(Files.readString(selectionFile)).asJsonObject
            o.get("selected")?.asString
        } catch (e: Exception) {
            null
        }
    }

    fun saveSelectedId(id: String) {
        try {
            Files.createDirectories(dir.parent)
            val o = com.google.gson.JsonObject()
            o.addProperty("selected", id)
            Files.writeString(dir.parent.resolve("themes.json"), o.toString(),
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)
        } catch (e: Exception) {
            // ignore
        }
    }

    companion object {
        fun defaultDir(): Path {
            return FabricLoader.getInstance().configDir
                .resolve("imperiumclient")
                .resolve("themes")
        }

        fun builtins(): List<ThemeDefinition> = listOf(
            ThemeDefinition("imperial", "Imperial", LinkedHashMap(ThemeTokens.DEFAULTS), ThemeTokens.DEFAULTS),
            ThemeDefinition("dark", "Dark", darkDefaults(), darkDefaults()),
            ThemeDefinition("light", "Light", lightDefaults(), lightDefaults())
        )

        private fun darkDefaults(): Map<String, Int> {
            val m = LinkedHashMap(ThemeTokens.DEFAULTS)
            m["color-surface"] = 0xE0060912.toInt()
            m["color-layer"] = 0x730A0E1A.toInt()
            m["color-panel-base"] = 0xFF0A0F1C.toInt()
            m["color-panel-raised-base"] = 0xFF101828.toInt()
            m["color-field-base"] = 0xFF070B16.toInt()
            m["color-chip-base"] = 0xFF0E1424.toInt()
            m["color-component-base"] = 0xFF7A8699.toInt()
            m["color-component"] = 0x337A8699.toInt()
            m["color-component-bg"] = 0x8C101828.toInt()
            m["color-track"] = 0x99303850.toInt()
            m["card-bg"] = 0x520A0F1C.toInt()
            m["card-hover-bg"] = 0xA6101828.toInt()
            m["row-bg"] = 0x610A0F1C.toInt()
            m["row-hover-bg"] = 0x99101828.toInt()
            return m
        }

        private fun lightDefaults(): Map<String, Int> {
            val m = LinkedHashMap(ThemeTokens.DEFAULTS)
            m["color-surface"] = 0xE0F4F7FC.toInt()
            m["color-layer"] = 0x73E8EDF7.toInt()
            m["color-panel-base"] = 0xFFFFFFFF.toInt()
            m["color-panel-raised-base"] = 0xFFF0F4FA.toInt()
            m["color-field-base"] = 0xFFF7F9FD.toInt()
            m["color-chip-base"] = 0xFFE8EDF7.toInt()
            m["color-component-base"] = 0xFF5A6678.toInt()
            m["color-component"] = 0x335A6678.toInt()
            m["color-component-bg"] = 0x8CE8EDF7.toInt()
            m["color-track"] = 0x99B0B8C8.toInt()
            m["color-text"] = 0xFF1A2333.toInt()
            m["color-text-secondary"] = 0xCC2A3344.toInt()
            m["color-text-tertiary"] = 0xC03A4455.toInt()
            m["color-text-disabled"] = 0xBF5A6478.toInt()
            m["color-text-accent"] = 0xFF6B5A3A.toInt()
            m["color-overlay-text"] = 0xFF1A2333.toInt()
            m["color-overlay-text-secondary"] = 0xCC2A3344.toInt()
            m["color-overlay-control"] = 0x73FFFFFF.toInt()
            m["color-overlay-border"] = 0x2E6B5A3A.toInt()
            m["card-bg"] = 0x52F0F4FA.toInt()
            m["card-hover-bg"] = 0xA6E8EDF7.toInt()
            m["row-bg"] = 0x61F0F4FA.toInt()
            m["row-hover-bg"] = 0x99E8EDF7.toInt()
            m["blocked-tag"] = 0xFFE2603A.toInt()
            return m
        }
    }
}
