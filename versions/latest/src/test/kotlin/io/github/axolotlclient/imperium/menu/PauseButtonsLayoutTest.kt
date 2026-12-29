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

package io.github.axolotlclient.imperium.menu

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Issue #143: the pause screen's shell entry points follow [PauseButtonsLayout]. The unit test
 * pins the pure rule across the frame sizes the client must survive (the gametest window is
 * 854x480, so its GUI frame is 427x240 at scale 2 and 284x160 at scale 3; 1080p at scale 2 is
 * 960x540); the gametest ties the live screen to the rule.
 */
class PauseButtonsLayoutTest {

	/** Frame sizes in GUI px: the gametest's narrowest, typical, and the spec's 1080p/scale-2. */
	private val screenSizes = listOf(
		284 to 160, // gametest window at GUI scale 3
		427 to 240, // gametest window at GUI scale 2
		640 to 360,
		960 to 540, // 1080p at GUI scale 2 (the design spec's reference frame)
	)

	@Test
	fun bothButtonsExistWithTheRightTargets() {
		val buttons = PauseButtonsLayout.buttons(960, 540, gridBottom = 200)
		assertEquals(
			listOf(PauseButtonsLayout.Target.IMPERIUM_MENU, PauseButtonsLayout.Target.HUD_EDITOR),
			buttons.map { it.target },
			"the client button sits left, the HUD editor right"
		)
	}

	@Test
	fun pairIsCentredWithAGapBetween() {
		for ((w, h) in screenSizes) {
			val (client, editor) = PauseButtonsLayout.buttons(w, h, gridBottom = 100)
			assertEquals(client.y, editor.y, "the pair shares one row (frame ${w}x$h)")
			assertEquals(
				PauseButtonsLayout.PAIR_GAP,
				editor.x - (client.x + PauseButtonsLayout.BUTTON_W),
				"the gap sits between the buttons (frame ${w}x$h)"
			)
			assertEquals(
				w / 2,
				client.x + PauseButtonsLayout.BUTTON_W + PauseButtonsLayout.PAIR_GAP / 2,
				"the pair is centred on the screen (frame ${w}x$h)"
			)
		}
	}

	@Test
	fun rowSitsBelowTheGridWhenThereIsRoom() {
		for ((w, h) in screenSizes) {
			for (gridBottom in listOf(0, 50, 100, h - 40)) {
				val y = PauseButtonsLayout.rowY(gridBottom, h)
				assertEquals(
					gridBottom + PauseButtonsLayout.BELOW_GRID_GAP, y,
					"frame ${w}x$h grid bottom $gridBottom: the row must sit ${PauseButtonsLayout.BELOW_GRID_GAP} px under the grid"
				)
			}
		}
	}

	@Test
	fun rowStaysInsideTheScreenOnShortFrames() {
		for ((w, h) in screenSizes) {
			for (gridBottom in listOf(h - 30, h - 12, h, h + 100)) {
				val y = PauseButtonsLayout.rowY(gridBottom, h)
				assertTrue(
					y + PauseButtonsLayout.BUTTON_H <= h,
					"frame ${w}x$h grid bottom $gridBottom: row $y pushes the buttons off the screen"
				)
				assertTrue(y >= 0, "frame ${w}x$h grid bottom $gridBottom: row $y is above the screen")
			}
		}
	}

	@Test
	fun buttonsStayInsideTheScreen() {
		for ((w, h) in screenSizes) {
			for (gridBottom in listOf(0, h / 2, h - 12, h + 50)) {
				for (b in PauseButtonsLayout.buttons(w, h, gridBottom)) {
					assertTrue(
						PauseButtonsLayout.insideScreen(b, w, h),
						"frame ${w}x$h grid bottom $gridBottom: ${b.target} out of screen at ${b.x},${b.y}"
					)
				}
			}
		}
	}

	@Test
	fun themesButtonSitsCentredOnItsOwnRowUnderThePair() {
		for ((w, h) in screenSizes) {
			val themes = PauseButtonsLayout.themesButton(w, h, gridBottom = 100) ?: continue
			val pair = PauseButtonsLayout.buttons(w, h, gridBottom = 100)
			assertEquals(
				w / 2 - PauseButtonsLayout.BUTTON_W / 2, themes.x,
				"frame ${w}x$h: the Themes button must be centred"
			)
			assertEquals(
				pair[0].y + PauseButtonsLayout.BUTTON_H + PauseButtonsLayout.THEMES_ROW_GAP, themes.y,
				"frame ${w}x$h: the Themes button must sit on its own row under the pair"
			)
			assertTrue(
				PauseButtonsLayout.insideScreen(themes, w, h),
				"frame ${w}x$h: the Themes button must stay inside the screen"
			)
		}
	}

	@Test
	fun themesRowCollapsesWhenItDoesNotFit() {
		// The degenerate GUI-scale-3 gametest window (854x480 / 3): the pair clamps to the
		// screen bottom, so a Themes row below it cannot fit and must collapse (#176, #57).
		assertNull(PauseButtonsLayout.themesButton(284, 160, gridBottom = 143))
		assertNull(PauseButtonsLayout.themesButton(284, 160, gridBottom = 160))
		// On a normal frame the row fits and renders.
		assertNotNull(PauseButtonsLayout.themesButton(427, 240, gridBottom = 143))
	}

	@Test
	fun pairDoesNotOverlapItself() {
		for ((w, h) in screenSizes) {
			val (a, b) = PauseButtonsLayout.buttons(w, h, gridBottom = 100)
			assertFalse(
				a.x < b.x + PauseButtonsLayout.BUTTON_W && b.x < a.x + PauseButtonsLayout.BUTTON_W &&
					a.y < b.y + PauseButtonsLayout.BUTTON_H && b.y < a.y + PauseButtonsLayout.BUTTON_H,
				"frame ${w}x$h: the two buttons must not overlap"
			)
		}
	}
}
