/*
 * Copyright © 2026 Romanica-MC contributors
 */
package io.github.axolotlclient.modules.hud

import io.github.axolotlclient.modules.hud.gui.hud.simple.PlaytimeHud
import io.github.axolotlclient.modules.hud.gui.hud.simple.SpeedHud
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Unit tests for pure HUD calculations (issue #5).
 *
 * Covers calculations that are pure and do not require the Minecraft bridge runtime:
 * - Playtime time formatting (PlaytimeHud.TimeFormat)
 * - Speed unit conversion factors (SpeedHud.SpeedUnit)
 *
 * Not verified here (require bridge / Minecraft runtime): TPS estimate windowing,
 * reach distance (uses bridge Vec3/entity), CPS sliding window, combo reset timing,
 * in-game day counter, playtime persistence across sessions. Those are covered by
 * client gametests / manual verification.
 */
class HudPureCalculationsTest {

	@Test
	fun `playtime HH_MM_SS formats zero`() {
		assertEquals("00:00:00", PlaytimeHud.TimeFormat.HH_MM_SS.formatted(0))
	}

	@Test
	fun `playtime HH_MM_SS formats hours minutes seconds`() {
		assertEquals("01:23:45", PlaytimeHud.TimeFormat.HH_MM_SS.formatted((1 * 3600 + 23 * 60 + 45) * 1000L))
	}

	@Test
	fun `playtime H_MM_SS omits hour padding`() {
		assertEquals("1:02:03", PlaytimeHud.TimeFormat.H_MM_SS.formatted((1 * 3600 + 2 * 60 + 3) * 1000L))
	}

	@Test
	fun `playtime MM_SS rolls hours into minutes`() {
		assertEquals("83:05", PlaytimeHud.TimeFormat.MM_SS.formatted((1 * 3600 + 23 * 60 + 5) * 1000L))
	}

	@Test
	fun `playtime placeholders are stable`() {
		assertEquals("00:07:24", PlaytimeHud.TimeFormat.HH_MM_SS.placeholder())
		assertEquals("0:07:24", PlaytimeHud.TimeFormat.H_MM_SS.placeholder())
		assertEquals("07:24", PlaytimeHud.TimeFormat.MM_SS.placeholder())
	}

	@Test
	fun `speed BPS is blocks per second`() {
		assertEquals(20.0, SpeedHud.SpeedUnit.BPS.perTickToUnit, 0.0001)
	}

	@Test
	fun `speed MPS matches BPS factor`() {
		assertEquals(20.0, SpeedHud.SpeedUnit.MPS.perTickToUnit, 0.0001)
	}

	@Test
	fun `speed KMH conversion`() {
		// 1 block/tick = 20 blocks/s = 72 km/h
		assertEquals(72.0, SpeedHud.SpeedUnit.KMH.perTickToUnit, 0.0001)
	}

	@Test
	fun `speed MPH conversion`() {
		// 1 block/tick = 20 blocks/s = 44.7387 mph
		assertEquals(44.7387, SpeedHud.SpeedUnit.MPH.perTickToUnit, 0.001)
	}
}
