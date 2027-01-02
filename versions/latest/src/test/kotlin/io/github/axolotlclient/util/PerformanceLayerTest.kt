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

package io.github.axolotlclient.util

import net.minecraft.client.renderer.fog.FogData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The pure rules behind the remaining performance-layer options of issue #9: toast
 * filtering, the font-shadow flag and the no-fog fog data rewrite.
 */
class PerformanceLayerTest {

	@Test
	fun `render_toasts off hides every toast`() {
		assertTrue(PerformanceLayer.shouldHideToast(false, false, true), "a recipe toast is hidden when toasts are off")
		assertTrue(PerformanceLayer.shouldHideToast(true, false, true), "an advancement toast is hidden when toasts are off")
		assertTrue(PerformanceLayer.shouldHideToast(true, false, false), "even with advancements on, toasts off wins")
	}

	@Test
	fun `render_advancements off hides only advancement toasts`() {
		assertTrue(PerformanceLayer.shouldHideToast(true, true, false), "advancement toast is dropped when render_advancements is off")
		assertFalse(PerformanceLayer.shouldHideToast(false, true, false), "other toasts stay when only advancements are off")
	}

	@Test
	fun `both toasts on keeps everything`() {
		assertFalse(PerformanceLayer.shouldHideToast(false, true, true), "a non-advancement toast stays")
		assertFalse(PerformanceLayer.shouldHideToast(true, true, true), "an advancement toast stays")
	}

	@Test
	fun `font shadows only suppress draws that asked for a shadow`() {
		assertFalse(PerformanceLayer.keepsShadow(true, true), "a shadowed draw loses its shadow when the option is on")
		assertTrue(PerformanceLayer.keepsShadow(true, false), "a shadowed draw keeps its shadow by default")
		assertFalse(PerformanceLayer.keepsShadow(false, true), "a draw without a shadow stays without one")
		assertFalse(PerformanceLayer.keepsShadow(false, false), "a draw without a shadow stays without one by default")
	}

	@Test
	fun `no fog pushes every fog end to the sentinel distance`() {
		val fog = FogData()
		fog.environmentalStart = 5f
		fog.environmentalEnd = 50f
		fog.renderDistanceStart = 80f
		fog.renderDistanceEnd = 96f
		fog.skyEnd = 96f
		fog.cloudEnd = 96f
		PerformanceLayer.applyNoFog(fog, true)
		assertEquals(PerformanceLayer.NO_FOG_DISTANCE, fog.environmentalStart)
		assertEquals(PerformanceLayer.NO_FOG_DISTANCE, fog.environmentalEnd)
		assertEquals(PerformanceLayer.NO_FOG_DISTANCE, fog.renderDistanceStart)
		assertEquals(PerformanceLayer.NO_FOG_DISTANCE, fog.renderDistanceEnd)
		assertEquals(PerformanceLayer.NO_FOG_DISTANCE, fog.skyEnd)
		assertEquals(PerformanceLayer.NO_FOG_DISTANCE, fog.cloudEnd)
	}

	@Test
	fun `no fog off leaves the fog untouched`() {
		val fog = FogData()
		fog.environmentalStart = 5f
		fog.environmentalEnd = 50f
		fog.renderDistanceStart = 80f
		fog.renderDistanceEnd = 96f
		fog.skyEnd = 96f
		fog.cloudEnd = 96f
		PerformanceLayer.applyNoFog(fog, false)
		assertEquals(5f, fog.environmentalStart)
		assertEquals(50f, fog.environmentalEnd)
		assertEquals(80f, fog.renderDistanceStart)
		assertEquals(96f, fog.renderDistanceEnd)
		assertEquals(96f, fog.skyEnd)
		assertEquals(96f, fog.cloudEnd)
	}

	@Test
	fun `no fog tolerates a missing fog data`() {
		PerformanceLayer.applyNoFog(null, true)
	}
}
