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

/**
 * Central manager for the theme system: holds the available themes, the
 * selected theme, persists selection and applies the active theme to
 * [ImperiumTheme] so open screens pick up the new colours without a restart.
 */
object ThemeManager {

    private val store: ThemeStore = ThemeStore(ThemeStore.defaultDir())
    private val themes = LinkedHashMap<String, ThemeDefinition>()

    var activeId: String = "imperial"
        private set

    fun init() {
        store.ensureDir()
        // materialise built-ins so the directory has one file per theme
        for (b in ThemeStore.builtins()) {
            val file = store.themesDir().resolve("${b.id}.json")
            if (!java.nio.file.Files.exists(file)) {
                store.save(b)
            }
        }
        themes.clear()
        for (t in store.loadAll()) themes[t.id] = t
        val saved = store.loadSelectedId()
        if (saved != null && themes.containsKey(saved)) activeId = saved
        applyActive()
    }

    fun themes(): List<ThemeDefinition> = themes.values.toList()

    fun get(id: String): ThemeDefinition? = themes[id]

    fun active(): ThemeDefinition = themes[activeId] ?: themes.values.first()

    fun select(id: String) {
        if (!themes.containsKey(id)) return
        activeId = id
        store.saveSelectedId(id)
        applyActive()
    }

    fun setToken(token: String, value: Int) {
        val cur = active()
        val updated = cur.withToken(token, value)
        themes[activeId] = updated
        store.save(updated)
        applyActive()
    }

    fun reset(id: String = activeId) {
        val cur = themes[id] ?: return
        val reset = cur.resetToDefaults()
        themes[id] = reset
        store.save(reset)
        if (id == activeId) applyActive()
    }

    fun createTheme(name: String): ThemeDefinition {
        val id = "custom-" + System.currentTimeMillis()
        val def = ThemeDefinition(id, name, LinkedHashMap(ThemeTokens.DEFAULTS), ThemeTokens.DEFAULTS)
        themes[id] = def
        store.save(def)
        return def
    }

    fun delete(id: String) {
        if (id == "imperial" || id == "dark" || id == "light") return
        themes.remove(id)
        store.delete(id)
        if (activeId == id) {
            activeId = "imperial"
            store.saveSelectedId(activeId)
            applyActive()
        }
    }

    private fun applyActive() {
        ImperiumTheme.applyTokens(active().tokens)
    }
}
