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
 */

package io.github.axolotlclient.imperium.performance

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.util.options.ForceableBooleanOption
import io.github.axolotlclient.util.options.ForceableIntegerOption
import net.fabricmc.loader.api.FabricLoader

/**
 * Runtime detection of the performance mods (Sodium, Lithium, EntityCulling, ImmediatelyFast,
 * ModernFix, Sodium Extra and Iris) and the ownership view over the built-in performance
 * options.
 *
 * An option is [OptionOwnership.owned] when we provide it; when a loaded mod already
 * provides the same effect, the option is [OptionOwnership.handledByModId] and the option
 * is force-disabled with the [HANDLED_BY_REASON] reason, because the other mod owns it.
 */
object PerformanceMods {

    const val SODIUM = "sodium"
    const val LITHIUM = "lithium"
    const val ENTITY_CULLING = "entityculling"
    const val IMMEDIATELY_FAST = "immediatelyfast"
    const val MODERNFIX = "modernfix"
    const val SODIUM_EXTRA = "sodium-extra"
    const val IRIS = "iris"

    /** Every supported performance mod id. */
    val ALL_MOD_IDS: List<String> = listOf(SODIUM, LITHIUM, ENTITY_CULLING, IMMEDIATELY_FAST, MODERNFIX, SODIUM_EXTRA, IRIS)

    /** Human-readable names for logs and notifications. */
    val DISPLAY_NAMES: Map<String, String> = mapOf(
        SODIUM to "Sodium",
        LITHIUM to "Lithium",
        ENTITY_CULLING to "EntityCulling",
        IMMEDIATELY_FAST to "ImmediatelyFast",
        MODERNFIX to "ModernFix",
        SODIUM_EXTRA to "Sodium Extra",
        IRIS to "Iris"
    )

    /**
     * Built-in option keys that another supported mod already provides, as option key ->
     * mod id. `hide_distant_entities` and `entity_render_distance` are the distance-based
     * entity hide; EntityCulling already culls entities that cannot be seen, so the built-in
     * distance culler must not fight it (never fight a second limiter/culler).
     */
    val HANDLED_OPTIONS: Map<String, String> = mapOf(
        "hide_distant_entities" to ENTITY_CULLING,
        "entity_render_distance" to ENTITY_CULLING
    )

    /** Lang key used as the handled-by reason on force-off options. */
    const val HANDLED_BY_REASON = "performance.handled_by"

    /** Result of asking whether an option is owned or handled by another mod. */
    data class OptionOwnership(val optionKey: String, val owned: Boolean, val handledByModId: String?)

    /**
     * Whether [optionKey] is owned by us, or handled by [modId] when that mod is loaded.
     */
    @JvmStatic
    fun ownership(optionKey: String, loadedMods: Set<String>): OptionOwnership {
        val modId = HANDLED_OPTIONS[optionKey]
        if (modId == null || modId !in loadedMods) {
            return OptionOwnership(optionKey, owned = true, handledByModId = null)
        }
        return OptionOwnership(optionKey, owned = false, handledByModId = modId)
    }

    /** Force-off [option] with the handled-by reason when the duplicate mod is loaded. */
    @JvmStatic
    fun applyOwnership(option: ForceableBooleanOption, optionKey: String, loadedMods: Set<String>) {
        val own = ownership(optionKey, loadedMods)
        option.setForceOff(!own.owned, if (own.owned) "" else HANDLED_BY_REASON)
    }

    /** Force-off [option] with the handled-by reason when the duplicate mod is loaded. */
    @JvmStatic
    fun applyOwnership(option: ForceableIntegerOption, optionKey: String, loadedMods: Set<String>) {
        val own = ownership(optionKey, loadedMods)
        option.setForceOff(!own.owned, if (own.owned) "" else HANDLED_BY_REASON)
    }

    // Runtime snapshot, taken once at client init from FabricLoader.
    @JvmStatic
    private var loadedMods: Set<String> = emptySet()

    @JvmStatic
    private var shadersActive: Boolean = false

    /** Test-only injection of the detected mod set. */
    @JvmStatic
    fun setLoadedModsForTests(mods: Set<String>) {
        loadedMods = mods
    }

    /** Detects the supported mod ids via [loader]; used by tests to inject a mod set. */
    @JvmStatic
    fun detect(loader: (String) -> Boolean): Set<String> = ALL_MOD_IDS.filter(loader).toSet()

    /**
     * Takes the FabricLoader snapshot, applies the ownership to the config options and
     * refreshes the Iris shader state.
     */
    @JvmStatic
    fun init() {
        loadedMods = detect { id -> FabricLoader.getInstance().isModLoaded(id) }
        applyGating()
        refreshShadersActive()
    }

    @JvmStatic
    fun isLoaded(modId: String): Boolean = modId in loadedMods

    @JvmStatic
    fun isIrisLoaded(): Boolean = isLoaded(IRIS)

    /** True when the Iris API reports a shader pack in use (only meaningful when Iris is loaded). */
    @JvmStatic
    fun isShadersActive(): Boolean = shadersActive

    @JvmStatic
    fun refreshShadersActive() {
        if (!isIrisLoaded()) {
            shadersActive = false
            return
        }
        shadersActive = queryIrisShaders()
    }

    /** Runtime view of [ownership] using the detected mod set. */
    @JvmStatic
    fun ownership(optionKey: String): OptionOwnership = ownership(optionKey, loadedMods)

    private fun applyGating() {
        val config = try {
            AxolotlClient.config()
        } catch (e: Exception) {
            null
        } ?: return
        for (key in HANDLED_OPTIONS.keys) {
            when (key) {
                "hide_distant_entities" -> applyOwnership(config.hideDistantEntities, key, loadedMods)
                "entity_render_distance" -> applyOwnership(config.entityRenderDistance, key, loadedMods)
            }
        }
    }

    /** Best-effort Iris API query; any failure means "no shader pack in use". */
    private fun queryIrisShaders(): Boolean {
        return try {
            val apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi")
            val instance = apiClass.getMethod("getInstance").invoke(null)
            val inUse = apiClass.getMethod("isShaderPackInUse").invoke(instance)
            inUse is Boolean && inUse
        } catch (e: Throwable) {
            false
        }
    }
}
