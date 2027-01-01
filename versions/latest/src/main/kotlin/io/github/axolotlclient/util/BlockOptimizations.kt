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
 * Pure decision logic for the block and block-entity render optimizations of GitHub issue
 * #191 (performance category). Kept free of Minecraft types so every option's rule can be
 * unit-tested without a client; the mixins only translate the world into these calls.
 *
 * Sign text, chest lid and fluid/hopper decisions are all client-side and visual only —
 * nothing here changes what the server sends or what blocks actually exist.
 */
object BlockOptimizations {

    /** Fluid families the `hide_water` / `hide_lava` toggles can hide. */
    enum class FluidKind { WATER, LAVA, OTHER }

    /** Classifies a fluid state by the vanilla tags the compiler checks against. */
    @JvmStatic
    fun fluidKind(isWater: Boolean, isLava: Boolean): FluidKind = when {
        isWater -> FluidKind.WATER
        isLava -> FluidKind.LAVA
        else -> FluidKind.OTHER
    }

    /** Whether the chunk mesh compiler should skip tesselating this fluid. */
    @JvmStatic
    fun shouldHideFluid(kind: FluidKind, hideWater: Boolean, hideLava: Boolean): Boolean = when (kind) {
        FluidKind.WATER -> hideWater
        FluidKind.LAVA -> hideLava
        FluidKind.OTHER -> false
    }

    /** Whether a placed hopper block (chunk-meshed) is hidden by the existing `hide_hoppers` toggle. */
    @JvmStatic
    fun shouldHidePlacedHopper(hideHoppers: Boolean, isHopper: Boolean): Boolean = hideHoppers && isHopper

    /**
     * Effective sign text render distance: the stricter (smallest positive) of
     * `text_render_distance` and `sign_render_distance`; 0 means neither is active.
     */
    @JvmStatic
    fun effectiveSignTextDistance(textRenderDistance: Int, signRenderDistance: Int): Int {
        val text = textRenderDistance.coerceAtLeast(0)
        val sign = signRenderDistance.coerceAtLeast(0)
        return when {
            text == 0 -> sign
            sign == 0 -> text
            else -> minOf(text, sign)
        }
    }

    /** Whether a sign at the given camera-relative offset is beyond the effective sign text distance. */
    @JvmStatic
    fun isBeyondSignTextDistance(
        dx: Double, dy: Double, dz: Double,
        textRenderDistance: Int, signRenderDistance: Int
    ): Boolean {
        val limit = effectiveSignTextDistance(textRenderDistance, signRenderDistance)
        if (limit <= 0) {
            return false
        }
        return dx * dx + dy * dy + dz * dz > limit.toDouble() * limit
    }

    /** Whether sign text is skipped because the sign is outside the camera frustum. */
    @JvmStatic
    fun shouldCullOffScreenSignText(hideOffScreenSignText: Boolean, inFrustum: Boolean): Boolean =
        hideOffScreenSignText && !inFrustum

    /** Whether the whole sign text submission is hidden (`hide_sign_text`). */
    @JvmStatic
    fun shouldHideSignText(hideSignText: Boolean): Boolean = hideSignText

    /** Whether glowing sign text is rendered with the glow style dropped (`disable_sign_text_glow`). */
    @JvmStatic
    fun shouldDisableSignGlow(disableSignTextGlow: Boolean): Boolean = disableSignTextGlow

    /** Whether the sign text outline is dropped (`disable_sign_text_outline`). */
    @JvmStatic
    fun shouldDisableSignOutline(disableSignTextOutline: Boolean): Boolean = disableSignTextOutline

    /**
     * Lid openness the chest renderer uses under `optimize_chests`: a chest that is not
     * fully open renders with the shut, static lid pose; a fully open chest keeps its
     * `open` value so the open model is shown. [`open`] is vanilla's interpolated openness
     * in 0..1.
     */
    @JvmStatic
    fun staticChestOpen(optimizeChests: Boolean, open: Float): Float =
        if (optimizeChests && open < 1f) 0f else open
}
