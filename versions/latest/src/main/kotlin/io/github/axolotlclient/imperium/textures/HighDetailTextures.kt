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

package io.github.axolotlclient.imperium.textures

import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

import com.google.gson.JsonParser
import io.github.axolotlclient.util.notifications.Notifications
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import org.slf4j.LoggerFactory

/**
 * The in-game half of the "High-detail textures" toggle (issue #28, RomanicaLauncher#15;
 * config key `high_detail_textures.enabled`, default off).
 *
 * Toggling applies the EFFECTS pack above BASE right away (selection change + resource
 * reload, drained on the client tick like the farming render-hides). The feature mods
 * that read the pack's OptiFine features cannot load or unload mid-game, so the
 * preference is also recorded to `<gameDir>/romanica/high-detail-textures.json` for the
 * launcher to resolve at the next launch — see `docs/high-detail-textures.md` for the
 * contract. When the mods are missing the player is told the toggle takes full effect
 * after a restart.
 */
object HighDetailTextures {

	private val LOGGER = LoggerFactory.getLogger("HighDetailTextures")

	/** Directory under the game dir holding the launcher preference file. */
	const val PREF_DIR_NAME = "romanica"

	/** Launcher preference file name; contents: {"highDetailTextures": true|false}. */
	const val PREF_FILE_NAME = "high-detail-textures.json"

	/**
	 * Fabric mod ids that read the EFFECTS pack's OptiFine features (connected textures,
	 * mob variety, colormaps, custom sky). Continuity and Animatica are deliberately not
	 * in this set: the owner directed Continuity out (2026-10-25) and Animatica has no
	 * 26.3 build to pin yet. If either ships later, listing it here only affects the
	 * restart notice.
	 */
	val FEATURE_MOD_IDS: List<String> = listOf(
		"entity_texture_features",
		"entity_model_features",
		"polytone",
		"skyboxify"
	)

	@Volatile
	private var pendingEnabled: Boolean? = null

	@Volatile
	private var pendingAnnounce = false

	/** False until [init] runs; changes requested before that come from config load, not the player. */
	@Volatile
	private var initialized = false

	@JvmStatic
	fun init() {
		ClientTickEvents.END_CLIENT_TICK.register { client -> drain(client) }
		initialized = true
	}

	/**
	 * Records a preference change: writes the launcher preference file immediately
	 * (any thread, atomic replace) and queues the pack application for the next tick.
	 * Changes that arrive during config load (before [init]) apply silently.
	 */
	@JvmStatic
	fun requestApply(enabled: Boolean) {
		try {
			writePreference(FabricLoader.getInstance().gameDir, enabled)
		} catch (e: Exception) {
			LOGGER.warn("Could not write the high-detail textures preference for the launcher", e)
		}
		synchronized(this) {
			pendingEnabled = enabled
			pendingAnnounce = initialized
		}
	}

	private fun drain(client: Minecraft) {
		val enabled: Boolean
		val announce: Boolean
		synchronized(this) {
			enabled = pendingEnabled ?: return
			announce = pendingAnnounce
			pendingEnabled = null
			pendingAnnounce = false
		}
		applyNow(client, enabled, announce)
	}

	/**
	 * Applies [enabled] to the live resource pack selection: EFFECTS on (directly above
	 * BASE when present) or off, preserving every other pack and its order. Reloads
	 * resources only when the selection actually changed. When [announce] is set and the
	 * toggle is on, the player is told about a missing pack or missing feature mods.
	 */
	@JvmStatic
	fun applyNow(client: Minecraft, enabled: Boolean, announce: Boolean) {
		val repository = client.getResourcePackRepository()
		val available = repository.getAvailableIds()
		val selected = repository.getSelectedIds().toList()
		val next = computeSelected(selected, available, enabled)
		val changed = next != selected
		if (changed) {
			repository.setSelected(next)
			client.reloadResourcePacks()
		}
		if (announce && enabled) {
			if (available.none { isEffectsPackId(it) }) {
				Notifications.getInstance().addStatus(
					"high_detail_textures.pack_title",
					"high_detail_textures.pack_desc"
				)
			} else if (missingFeatureMods().isNotEmpty()) {
				Notifications.getInstance().addStatus(
					"high_detail_textures.restart_title",
					"high_detail_textures.restart_desc"
				)
			}
		}
	}

	/** Feature mods (see [FEATURE_MOD_IDS]) not loaded in this process. */
	@JvmStatic
	fun missingFeatureMods(): List<String> =
		FEATURE_MOD_IDS.filter { !FabricLoader.getInstance().isModLoaded(it) }

	// ── pure selection logic (pinned by HighDetailTexturesGameTest) ───────────────────────

	/** An EFFECTS pack id: the pack file name carries the EFFECTS marker. */
	@JvmStatic
	fun isEffectsPackId(id: String): Boolean =
		id.substringAfterLast('/').contains("EFFECTS", ignoreCase = true)

	/** A BASE pack id: the pack file name carries the BASE marker. */
	@JvmStatic
	fun isBasePackId(id: String): Boolean =
		id.substringAfterLast('/').contains("BASE", ignoreCase = true)

	/**
	 * The selected-packs list for the desired state. On: every available EFFECTS pack is
	 * selected directly above BASE (appended last when no BASE is selected). Off: EFFECTS
	 * packs are removed. All other packs keep their relative order.
	 */
	@JvmStatic
	fun computeSelected(selected: List<String>, available: Collection<String>, enabled: Boolean): List<String> {
		val effectsIds = (available + selected).filter { isEffectsPackId(it) }.distinct()
		val withoutEffects = selected.filterNot { isEffectsPackId(it) }
		if (!enabled || effectsIds.isEmpty()) {
			return withoutEffects
		}
		val result = withoutEffects.toMutableList()
		val baseIndex = result.indexOfLast { isBasePackId(it) }
		if (baseIndex >= 0) {
			result.addAll(baseIndex + 1, effectsIds)
		} else {
			result.addAll(effectsIds)
		}
		return result
	}

	// ── launcher preference file ──────────────────────────────────────────────────────────

	@JvmStatic
	fun preferenceFile(gameDir: Path): Path = gameDir.resolve(PREF_DIR_NAME).resolve(PREF_FILE_NAME)

	/** Atomically writes {"highDetailTextures":<enabled>} (temp file + move, same directory). */
	@JvmStatic
	fun writePreference(gameDir: Path, enabled: Boolean) {
		val file = preferenceFile(gameDir)
		Files.createDirectories(file.parent)
		val tmp = file.resolveSibling(PREF_FILE_NAME + ".tmp")
		Files.writeString(tmp, "{\"highDetailTextures\":" + enabled.toString() + "}\n")
		try {
			Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
		} catch (e: AtomicMoveNotSupportedException) {
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING)
		} catch (e: IOException) {
			Files.deleteIfExists(tmp)
			throw e
		}
	}

	/** The recorded preference, or null when the file is absent or unreadable as our shape. */
	@JvmStatic
	fun readPreference(gameDir: Path): Boolean? {
		val file = preferenceFile(gameDir)
		if (!Files.isRegularFile(file)) {
			return null
		}
		return try {
			val root = JsonParser.parseString(Files.readString(file)).asJsonObject
			val value = root.get("highDetailTextures") ?: return null
			if (value.isJsonPrimitive && value.asJsonPrimitive.isBoolean) value.asBoolean else null
		} catch (e: Exception) {
			LOGGER.debug("Ignoring unreadable high-detail textures preference at {}", file, e)
			null
		}
	}
}
