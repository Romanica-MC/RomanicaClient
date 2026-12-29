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

import io.github.axolotlclient.AxolotlClientConfigCommon.FrameLimiterMode
import io.github.axolotlclient.util.options.ForceableBooleanOption
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The performance layer's ownership rules (issue #187): every known mod id resolves, the
 * declarative ownership table only reports HandledBy for genuine duplicates that are
 * actually loaded, and applying ownership pins the option with a handled-by reason while
 * an owned option never keeps a stale lock of ours.
 */
class PerformanceModsTest {

	// -- criterion 1: mod ids and display names, detection over injected sets ------------

	@Test
	fun `seven required mod ids map to their display names`() {
		assertEquals("sodium", PerformanceMod.SODIUM.modId)
		assertEquals("Sodium", PerformanceMod.SODIUM.displayName)
		assertEquals("lithium", PerformanceMod.LITHIUM.modId)
		assertEquals("Lithium", PerformanceMod.LITHIUM.displayName)
		assertEquals("entityculling", PerformanceMod.ENTITY_CULLING.modId)
		assertEquals("EntityCulling", PerformanceMod.ENTITY_CULLING.displayName)
		assertEquals("immediatelyfast", PerformanceMod.IMMEDIATELY_FAST.modId)
		assertEquals("ImmediatelyFast", PerformanceMod.IMMEDIATELY_FAST.displayName)
		assertEquals("modernfix", PerformanceMod.MODERN_FIX.modId)
		assertEquals("ModernFix", PerformanceMod.MODERN_FIX.displayName)
		assertEquals("sodium-extra", PerformanceMod.SODIUM_EXTRA.modId)
		assertEquals("Sodium Extra", PerformanceMod.SODIUM_EXTRA.displayName)
		assertEquals("iris", PerformanceMod.IRIS.modId)
		assertEquals("Iris", PerformanceMod.IRIS.displayName)
		// Detected beyond the seven because the limiter family duplicates it.
		assertEquals("dynamicfps", PerformanceMod.DYNAMIC_FPS.modId)
		assertEquals("Dynamic FPS", PerformanceMod.DYNAMIC_FPS.displayName)
	}

	@Test
	fun `byModId resolves every mod id case-insensitively and rejects unknown ids`() {
		PerformanceMod.entries.forEach { mod ->
			assertEquals(mod, PerformanceMod.byModId(mod.modId))
			assertEquals(mod, PerformanceMod.byModId(mod.modId.uppercase()))
		}
		assertNull(PerformanceMod.byModId("vulkanmod"))
		assertNull(PerformanceMod.byModId(""))
	}

	@Test
	fun `detection works over injected loaded-mod sets`() {
		val core = PerformanceModsCore(listOf("sodium", "iris", "dynamicfps"))
		assertTrue(core.isModLoaded(PerformanceMod.SODIUM))
		assertTrue(core.isModLoaded(PerformanceMod.IRIS))
		assertTrue(core.isModLoaded(PerformanceMod.DYNAMIC_FPS))
		assertFalse(core.isModLoaded(PerformanceMod.LITHIUM))
		assertFalse(core.isModLoaded(PerformanceMod.ENTITY_CULLING))
		assertFalse(core.isModLoaded(PerformanceMod.IMMEDIATELY_FAST))
		assertFalse(core.isModLoaded(PerformanceMod.MODERN_FIX))
		assertFalse(core.isModLoaded(PerformanceMod.SODIUM_EXTRA))
		// Case-insensitive ids, so a loader reporting "Sodium-Extra" still matches.
		assertTrue(PerformanceModsCore(listOf("Sodium-Extra")).isModLoaded(PerformanceMod.SODIUM_EXTRA))
	}

	// -- criterion 2: ownership table, handled-by disable with a reason ------------------

	@Test
	fun `with a duplicate-providing mod loaded the limiter family reports HandledBy`() {
		val core = PerformanceModsCore(listOf("dynamicfps"))
		for (key in listOf("limiter", "background_fps", "afk_fps", "afk_delay", "long_afk_fps", "long_afk_delay")) {
			assertEquals(OptionOwnership.HandledBy(PerformanceMod.DYNAMIC_FPS), core.ownership(key), key)
		}
	}

	@Test
	fun `without the duplicate every option reports Owned`() {
		val core = PerformanceModsCore(listOf("sodium", "lithium", "entityculling", "immediatelyfast", "modernfix", "sodium-extra", "iris"))
		for (key in PerformanceModsCore.HANDLED_BY.keys) {
			assertEquals(OptionOwnership.Owned, core.ownership(key), key)
		}
		assertEquals(OptionOwnership.Owned, core.ownership("hide_hoppers"))
		assertEquals(OptionOwnership.Owned, core.ownership("disable_tnt_flash"))
		assertEquals(OptionOwnership.Owned, core.ownership("hud_frame_limit"))
	}

	@Test
	fun `ownership applies handled-by force-off with the mod reason to the gating option`() {
		PerformanceMods.init(listOf("dynamicfps"))
		val limiter = io.github.axolotlclient.util.options.ForceableEnumOption(
			"limiter", FrameLimiterMode::class.java, FrameLimiterMode.OFF
		)
		limiter.set(FrameLimiterMode.UNFOCUSED)

		PerformanceMods.applyOwnership(limiter, "limiter")

		assertTrue(limiter.isForceOff)
		// The effective value is the safe default (never fighting the second limiter)...
		assertEquals(FrameLimiterMode.OFF, limiter.get())
		// ...the tooltip carries the handled-by reason...
		assertTrue(limiter.getTooltip()!!.startsWith(PerformanceMods.HANDLED_REASON_PREFIX))
		assertEquals(PerformanceMods.handledReasonKey(PerformanceMod.DYNAMIC_FPS), limiter.getTooltip())
		// ...and the chosen value is kept for when the mod goes away:
		limiter.setForceOff(false, "")
		assertEquals(FrameLimiterMode.UNFOCUSED, limiter.get())
		PerformanceMods.init(emptyList())
	}

	@Test
	fun `ownership clears only our own stale lock from an owned option`() {
		PerformanceMods.init(emptyList())
		val limiter = io.github.axolotlclient.util.options.ForceableEnumOption(
			"limiter", FrameLimiterMode::class.java, FrameLimiterMode.OFF
		)
		limiter.setForceOff(true, "some.other.lock.reason")
		PerformanceMods.applyOwnership(limiter, "limiter")
		assertTrue(limiter.isForceOff, "an external lock must never be cleared")

		limiter.setForceOff(true, PerformanceMods.handledReasonKey(PerformanceMod.DYNAMIC_FPS))
		PerformanceMods.applyOwnership(limiter, "limiter")
		assertFalse(limiter.isForceOff, "our own handled-by lock clears once the option is owned")
		assertEquals("", limiter.reason, "cleared with the empty reason, same as the server-gating locks")
	}

	@Test
	fun `boolean rows get the same handled-by force-off mechanism`() {
		PerformanceMods.init(listOf("sodium-extra"))
		val option = ForceableBooleanOption("disable_tnt_flash", false)
		option.set(true)

		PerformanceMods.applyOwnership(option, "disable_tnt_flash")
		assertFalse(option.isForceOff, "no genuine duplicate exists for the TNT flash toggle")

		PerformanceMods.init(listOf("dynamicfps"))
		PerformanceMods.applyOwnership(option, "background_fps")
		assertTrue(option.isForceOff)
		assertFalse(option.get(), "a handled boolean row reads false")
		assertEquals(
			PerformanceMods.handledReasonKey(PerformanceMod.DYNAMIC_FPS),
			option.getTooltip(),
			"the tooltip carries the handled-by reason"
		)
		PerformanceMods.init(emptyList())
	}

	// -- criterion 3: Iris loaded/active state -------------------------------------------

	@Test
	fun `iris loaded exposes isIrisLoaded and shadersActive defaults false`() {
		assertFalse(PerformanceModsCore(emptyList()).isIrisLoaded)
		val withIris = PerformanceModsCore(listOf("iris"))
		assertTrue(withIris.isIrisLoaded)

		PerformanceMods.init(listOf("iris"))
		assertTrue(PerformanceMods.isIrisLoaded())
		assertFalse(PerformanceMods.shadersActive, "no shader state probe runs yet; the flag defaults false")
		assertTrue(PerformanceMods.isModLoaded(PerformanceMod.IRIS))
		PerformanceMods.init(emptyList())
	}
}
