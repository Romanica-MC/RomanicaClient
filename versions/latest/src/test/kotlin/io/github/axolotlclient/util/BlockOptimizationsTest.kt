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

import io.github.axolotlclient.util.BlockOptimizations.FluidKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BlockOptimizationsTest {

	@Test
	fun signTextDistanceUsesTheStricterLimitAndZeroMeansOff() {
		assertEquals(16, BlockOptimizations.effectiveSignTextDistance(16, 0))
		assertEquals(32, BlockOptimizations.effectiveSignTextDistance(0, 32))
		assertEquals(12, BlockOptimizations.effectiveSignTextDistance(16, 12))
		assertEquals(12, BlockOptimizations.effectiveSignTextDistance(12, 16))
		assertEquals(0, BlockOptimizations.effectiveSignTextDistance(0, 0))
	}

	@Test
	fun beyondSignTextDistanceFollowsTheEffectiveLimit() {
		// Both disabled: nothing is ever too far.
		assertFalse(BlockOptimizations.isBeyondSignTextDistance(1000.0, 0.0, 0.0, 0, 0))
		// Only sign_render_distance active: 32 blocks means the boundary is exclusive.
		assertFalse(BlockOptimizations.isBeyondSignTextDistance(32.0, 0.0, 0.0, 0, 32))
		assertTrue(BlockOptimizations.isBeyondSignTextDistance(32.1, 0.0, 0.0, 0, 32))
		// Only text_render_distance active.
		assertTrue(BlockOptimizations.isBeyondSignTextDistance(0.0, 0.0, 17.0, 16, 0))
		// Both active: the stricter (smaller) limit applies whichever option holds it.
		assertTrue(BlockOptimizations.isBeyondSignTextDistance(13.0, 0.0, 0.0, 16, 12))
		assertFalse(BlockOptimizations.isBeyondSignTextDistance(11.0, 0.0, 0.0, 16, 12))
		assertTrue(BlockOptimizations.isBeyondSignTextDistance(13.0, 0.0, 0.0, 12, 16))
	}

	@Test
	fun offScreenSignTextIsOnlyCulledWhenEnabledAndOutsideTheFrustum() {
		assertTrue(BlockOptimizations.shouldCullOffScreenSignText(true, false))
		assertFalse(BlockOptimizations.shouldCullOffScreenSignText(true, true))
		assertFalse(BlockOptimizations.shouldCullOffScreenSignText(false, false))
	}

	@Test
	fun signStyleTogglesFollowTheirOptions() {
		assertTrue(BlockOptimizations.shouldHideSignText(true))
		assertFalse(BlockOptimizations.shouldHideSignText(false))
		assertTrue(BlockOptimizations.shouldDisableSignGlow(true))
		assertFalse(BlockOptimizations.shouldDisableSignGlow(false))
		assertTrue(BlockOptimizations.shouldDisableSignOutline(true))
		assertFalse(BlockOptimizations.shouldDisableSignOutline(false))
	}

	@Test
	fun fluidKindClassifiesWaterLavaAndEverythingElse() {
		assertEquals(FluidKind.WATER, BlockOptimizations.fluidKind(isWater = true, isLava = false))
		assertEquals(FluidKind.LAVA, BlockOptimizations.fluidKind(isWater = false, isLava = true))
		assertEquals(FluidKind.OTHER, BlockOptimizations.fluidKind(isWater = false, isLava = false))
	}

	@Test
	fun eachFluidOnlyHidesBehindItsOwnToggle() {
		assertTrue(BlockOptimizations.shouldHideFluid(FluidKind.WATER, hideWater = true, hideLava = false))
		assertFalse(BlockOptimizations.shouldHideFluid(FluidKind.WATER, hideWater = false, hideLava = true))
		assertTrue(BlockOptimizations.shouldHideFluid(FluidKind.LAVA, hideWater = false, hideLava = true))
		assertFalse(BlockOptimizations.shouldHideFluid(FluidKind.LAVA, hideWater = true, hideLava = false))
		assertFalse(BlockOptimizations.shouldHideFluid(FluidKind.OTHER, hideWater = true, hideLava = true))
	}

	@Test
	fun placedHopperHidesOnlyWithHideHoppersOn() {
		assertTrue(BlockOptimizations.shouldHidePlacedHopper(hideHoppers = true, isHopper = true))
		assertFalse(BlockOptimizations.shouldHidePlacedHopper(hideHoppers = false, isHopper = true))
		assertFalse(BlockOptimizations.shouldHidePlacedHopper(hideHoppers = true, isHopper = false))
	}

	@Test
	fun chestStaysStaticClosedUntilFullyOpen() {
		// Option off: the vanilla lid openness passes through untouched.
		assertEquals(0.4f, BlockOptimizations.staticChestOpen(false, 0.4f))
		assertEquals(1f, BlockOptimizations.staticChestOpen(false, 1f))
		// Option on: anything short of fully open renders with the shut lid pose.
		assertEquals(0f, BlockOptimizations.staticChestOpen(true, 0f))
		assertEquals(0f, BlockOptimizations.staticChestOpen(true, 0.4f))
		assertEquals(0f, BlockOptimizations.staticChestOpen(true, 0.99f))
		// Fully open chests keep rendering open.
		assertEquals(1f, BlockOptimizations.staticChestOpen(true, 1f))
	}
}
