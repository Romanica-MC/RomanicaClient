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

/**
 * Layout rule of the pause screen's shell entry points (docs/design/README.md, "Pause screen"
 * row, issue #143): the "Romanica Client" and "HUD Editor" buttons sit as a centred pair under
 * the vanilla button grid, clamped into the screen on short frames, and open
 * [Target.IMPERIUM_MENU] and [Target.HUD_EDITOR] respectively.
 *
 * Pure arithmetic, no Minecraft types, so the rule is unit-testable without launching the game
 * ([PauseButtonsLayoutTest]); the gametest reads the live widget rects back and pins the screen
 * to this rule. The game_menu_screen_button_mode option keeps controlling only the legacy
 * 20x20 badge, never these two buttons.
 */
object PauseButtonsLayout {

	/** The screens the two entry points open, in layout order (the client button sits left). */
	enum class Target {
		IMPERIUM_MENU,
		HUD_EDITOR,
	}

	const val BUTTON_W = 120
	const val BUTTON_H = 20

	/** Gap between the two buttons of the pair. */
	const val PAIR_GAP = 4

	/** Space between the vanilla grid's bottom edge and the button row. */
	const val BELOW_GRID_GAP = 8

	/** One entry point's position; the size is always [BUTTON_W] x [BUTTON_H]. */
	data class ButtonRect(val target: Target, val x: Int, val y: Int)

	fun clientX(screenW: Int): Int = screenW / 2 - BUTTON_W - PAIR_GAP / 2

	fun editorX(screenW: Int): Int = screenW / 2 + PAIR_GAP / 2

	/** Row y: [BELOW_GRID_GAP] under the grid, clamped so the row stays on the screen. */
	fun rowY(gridBottom: Int, screenH: Int): Int =
		(gridBottom + BELOW_GRID_GAP).coerceAtMost(screenH - BUTTON_H)

	/** The two entry points, left to right, at the positions the rule dictates. */
	fun buttons(screenW: Int, screenH: Int, gridBottom: Int): List<ButtonRect> {
		val y = rowY(gridBottom, screenH)
		return listOf(
			ButtonRect(Target.IMPERIUM_MENU, clientX(screenW), y),
			ButtonRect(Target.HUD_EDITOR, editorX(screenW), y),
		)
	}

	/** True when the rect lies fully inside the screen. */
	fun insideScreen(rect: ButtonRect, screenW: Int, screenH: Int): Boolean =
		rect.x >= 0 && rect.y >= 0 &&
			rect.x + BUTTON_W <= screenW && rect.y + BUTTON_H <= screenH
}
