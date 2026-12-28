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
 * Pure rule for the design-spec pause screen buttons (design spec #4 §5): "Imperium Client"
 * opens the Imperium menu and "HUD Editor" opens the Imperium HUD editor. The buttons are
 * design-system buttons of the policy's size, stacked in the left column with [STEP] between
 * them, and only the ones that fit the screen are kept.
 *
 * Kept free of Minecraft types so the rule is unit-testable without launching the game.
 * It lives outside the mixin package (io.github.axolotlclient.mixin) because that package
 * is reserved for mixin classes.
 */
enum class PauseButtonTarget { MENU, HUD_EDIT }

data class PauseButton(
    val labelKey: String,
    val target: PauseButtonTarget,
)

object PauseButtonPolicy {
    const val LEFT = 10
    const val WIDTH = 98
    const val HEIGHT = 20
    const val STEP = 25

    val DESIGN: List<PauseButton> = listOf(
        PauseButton("imperiumclient.pause.imperium_client", PauseButtonTarget.MENU),
        PauseButton("imperiumclient.pause.hud_editor", PauseButtonTarget.HUD_EDIT),
    )

    data class Rect(val x: Int, val y: Int, val width: Int, val height: Int)

    /**
     * The design buttons stacked from [firstY], filtered to rects inside the screen.
     */
    fun rects(screenWidth: Int, screenHeight: Int, firstY: Int): List<Pair<PauseButton, Rect>> {
        val out = mutableListOf<Pair<PauseButton, Rect>>()
        var y = firstY
        for (spec in DESIGN) {
            val rect = Rect(LEFT, y, WIDTH, HEIGHT)
            if (rect.x >= 0 && rect.y >= 0 && rect.y + rect.height <= screenHeight && rect.x + rect.width <= screenWidth) {
                out.add(spec to rect)
            }
            y -= STEP
        }
        return out
    }
}