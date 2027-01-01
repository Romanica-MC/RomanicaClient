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

/**
 * Pure decision logic for the `hide_tnt`, `hide_sand` and `minimal` render toggles
 * (issue #192), kept free of Minecraft types so the composition rules are unit-testable.
 *
 * Precedence: hiding always wins over minimal rendering. `disable_tnt_flash` and
 * `disable_tnt_expansion` are independent toggles and keep composing with every state;
 * when TNT is rendered minimally the block model (and with it the flash) is not submitted,
 * but the swell scale is still honoured so `disable_tnt_expansion` stays effective.
 *
 * Visual only: nothing here (or in the mixins that call it) touches collision, pushing
 * or explosion physics.
 */
object MinimalRenderDecisions {

    enum class Action {
        NORMAL,
        MINIMAL,
        HIDDEN
    }

    @JvmStatic
    fun tntAction(hideTnt: Boolean, minimal: Boolean): Action = when {
        hideTnt -> Action.HIDDEN
        minimal -> Action.MINIMAL
        else -> Action.NORMAL
    }

    /**
     * `hide_sand` covers every falling block entity (sand, gravel, concrete powder, ...):
     * they all share `FallingBlockRenderer`, and the tooltip says so.
     */
    @JvmStatic
    fun fallingBlockAction(hideSand: Boolean, minimal: Boolean): Action = when {
        hideSand -> Action.HIDDEN
        minimal -> Action.MINIMAL
        else -> Action.NORMAL
    }

    @JvmStatic
    fun tntFlashEnabled(disableTntFlash: Boolean): Boolean = !disableTntFlash

    /**
     * Scale applied to the minimal TNT cube during the final swell: vanilla swells when
     * the fuse drops below 10 ticks, and `disable_tnt_expansion` forces the scale back to 1.
     */
    @JvmStatic
    fun tntCubeScale(fuseRemainingInTicks: Float, disableTntExpansion: Boolean, vanillaSwell: Float): Float =
        if (disableTntExpansion || fuseRemainingInTicks >= 10.0f) 1.0f else 1.0f + vanillaSwell
}
