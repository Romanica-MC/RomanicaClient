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

package io.github.axolotlclient.imperium.performance

import io.github.axolotlclient.AxolotlClientConfigCommon
import io.github.axolotlclient.util.options.ForceableBooleanOption
import io.github.axolotlclient.util.options.ForceableEnumOption
import net.fabricmc.loader.api.FabricLoader
import java.util.Locale

/**
 * Performance layer foundation (issue #187): which performance-relevant mods are loaded,
 * and whether each `performance` option is owned by this client or handled by another
 * loaded mod that already provides the same optimisation.
 *
 * Detection happens once at client init into an immutable snapshot (mods cannot load
 * mid-session); everything downstream — options, menus, future mixins — reads the cached
 * state, so there is no steady-state allocation in hot paths.
 */
enum class PerformanceMod(val modId: String, val displayName: String) {
	SODIUM("sodium", "Sodium"),
	LITHIUM("lithium", "Lithium"),
	ENTITY_CULLING("entityculling", "EntityCulling"),
	IMMEDIATELY_FAST("immediatelyfast", "ImmediatelyFast"),
	MODERN_FIX("modernfix", "ModernFix"),
	SODIUM_EXTRA("sodium-extra", "Sodium Extra"),
	IRIS("iris", "Iris"),

	/**
	 * Detected in addition to the seven render/game-logic mods because the frame limiter
	 * family genuinely duplicates it — the `limiter` option's own tooltip says "Replaces
	 * Dynamic FPS", and the known-compatibility rule is to never fight a second limiter.
	 */
	DYNAMIC_FPS("dynamicfps", "Dynamic FPS");

	companion object {
		private val BY_ID: Map<String, PerformanceMod> =
			entries.associateBy { it.modId.lowercase(Locale.ROOT) }

		/** The performance mod for a raw Fabric mod id, or null when it is not one of ours. */
		@JvmStatic
		fun byModId(id: String): PerformanceMod? = BY_ID[id.lowercase(Locale.ROOT)]
	}
}

/**
 * Whether a performance option is owned by this client or handled by another loaded mod.
 */
sealed class OptionOwnership {
	/** This client provides the optimisation; the option stays user-controlled. */
	object Owned : OptionOwnership()

	/**
	 * The named mod already provides the same optimisation; the option is disabled with
	 * a handled-by reason instead of fighting the mod over the same job.
	 */
	data class HandledBy(val mod: PerformanceMod) : OptionOwnership()
}

/**
 * Pure ownership core over an injected loaded-mod set — no Fabric or Minecraft types, so
 * the detection and the ownership table are unit-testable (FabricLoader must never be
 * touched here).
 */
class PerformanceModsCore(loadedModIds: Collection<String>) {

	private val loadedModIds: Set<String> =
		loadedModIds.map { it.lowercase(Locale.ROOT) }.toSet()

	fun isModLoaded(mod: PerformanceMod): Boolean = mod.modId in loadedModIds

	val isIrisLoaded: Boolean = isModLoaded(PerformanceMod.IRIS)

	/** Whether [optionKey] is owned or handled by another loaded mod (see [HANDLED_BY]). */
	fun ownership(optionKey: String): OptionOwnership {
		val duplicating = HANDLED_BY[optionKey] ?: return OptionOwnership.Owned
		return if (isModLoaded(duplicating)) OptionOwnership.HandledBy(duplicating) else OptionOwnership.Owned
	}

	companion object {
		/**
		 * The declarative ownership table: performance option name -> the mod that already
		 * provides the same optimisation. Only genuine duplicates belong here — a mod that
		 * merely overlaps in spirit (EntityCulling's occlusion culling vs the distance-based
		 * `hide_distant_entities`, ImmediatelyFast's draw batching vs `hud_frame_limit`'s
		 * re-record cache) stays complementary and must not be listed.
		 *
		 * Today's only genuine duplicate is the frame limiter family vs Dynamic FPS, which
		 * provides the exact same background/AFK caps at the same vanilla seam.
		 */
		@JvmStatic
		val HANDLED_BY: Map<String, PerformanceMod> = setOf(
			"limiter",
			"background_fps",
			"afk_fps",
			"afk_delay",
			"long_afk_fps",
			"long_afk_delay"
		).associateWith { PerformanceMod.DYNAMIC_FPS }
	}
}

/**
 * Runtime holder for the detection snapshot. [init] runs once at client init; tests can
 * re-snapshot over an injected mod-id set. Reads after that are plain field lookups with
 * zero allocation, so hot-path consumers can hold them.
 */
object PerformanceMods {

	/**
	 * Prefix of the handled-by reason keys this layer puts on force-off options; also the
	 * ownership layer's "this lock is ours" marker when clearing (the same only-clear-our-
	 * own-lock rule the server gating applies).
	 */
	const val HANDLED_REASON_PREFIX: String = "imperiumclient.performance.handled_by."

	@Volatile
	private var core: PerformanceModsCore = PerformanceModsCore(emptySet())

	/**
	 * Whether shader pipelines are currently active through Iris. Dependent options read
	 * this instead of probing Iris themselves; there is no Iris state probe yet, so it
	 * stays false until a later slice feeds it.
	 */
	@Volatile
	@JvmStatic
	var shadersActive: Boolean = false
		private set

	/** Snapshot the loaded-mod set once at client init. Mods cannot load mid-session. */
	@JvmStatic
	fun init() {
		init(FabricLoader.getInstance().allMods.map { it.metadata.id })
	}

	/** Test seam: snapshot over an injected loaded-mod set. */
	fun init(loadedModIds: Collection<String>) {
		core = PerformanceModsCore(loadedModIds)
	}

	@JvmStatic
	fun isModLoaded(mod: PerformanceMod): Boolean = core.isModLoaded(mod)

	@JvmStatic
	fun isIrisLoaded(): Boolean = core.isIrisLoaded

	@JvmStatic
	fun ownership(optionKey: String): OptionOwnership = core.ownership(optionKey)

	/** Java-friendly form: true when [optionKey] is owned by this client. */
	@JvmStatic
	fun isOwned(optionKey: String): Boolean = ownership(optionKey) === OptionOwnership.Owned

	/**
	 * Applies ownership to the config once at init: a handled gating option is force-off
	 * with a handled-by reason; an owned one has any earlier lock of ours cleared.
	 *
	 * Only the family's gating option is disabled — with the limiter forced to OFF the
	 * FPS caps are never read, so the remaining handled rows stay report-only state
	 * (readable via [ownership]) until a UI slice renders them.
	 */
	@JvmStatic
	fun applyToConfig(config: AxolotlClientConfigCommon) {
		applyOwnership(config.frameLimiter, "limiter")
		// Boolean render-hide toggles gain rows here the same way when one of them ever
		// gets a genuine duplicate: applyOwnership(config.disableTntFlash, "disable_tnt_flash") ...
	}

	/**
	 * Pins [option] per [optionKey]'s ownership: handled -> force-off with the mod's
	 * handled-by reason; owned -> clear a lock only if it is one of ours, never an
	 * external one (server gating, bans).
	 */
	@JvmStatic
	fun <T> applyOwnership(option: ForceableEnumOption<T>, optionKey: String) {
		when (val own = ownership(optionKey)) {
			is OptionOwnership.HandledBy -> option.setForceOff(true, handledReasonKey(own.mod))
			is OptionOwnership.Owned -> clearOurOwnLock(option.isForceOff, option.reason) { option.setForceOff(false, "") }
		}
	}

	/** Boolean twin of [applyOwnership] for the ForceableBooleanOption render-hide rows. */
	@JvmStatic
	fun applyOwnership(option: ForceableBooleanOption, optionKey: String) {
		when (val own = ownership(optionKey)) {
			is OptionOwnership.HandledBy -> option.setForceOff(true, handledReasonKey(own.mod))
			is OptionOwnership.Owned -> clearOurOwnLock(option.isForceOff, option.reason) { option.setForceOff(false, "") }
		}
	}

	/** The tooltip key explaining that [mod] handles this option's job. */
	@JvmStatic
	fun handledReasonKey(mod: PerformanceMod): String = HANDLED_REASON_PREFIX + mod.modId

	private fun isOurReason(reason: String?): Boolean =
		reason != null && reason.startsWith(HANDLED_REASON_PREFIX)

	private inline fun clearOurOwnLock(forceOff: Boolean, reason: String?, clear: () -> Unit) {
		if (forceOff && isOurReason(reason)) {
			clear()
		}
	}
}
