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

/**
 * Pure decisions behind the remaining performance-layer options of issue #9: the
 * game-improvements list of #4 section 9 (no fog, toast toggles, font shadows, OpenGL
 * error spam). The mixins call into these so the rules are unit-tested without a client.
 */
object PerformanceLayer {

    /**
     * Distance in blocks the fog boundaries are pushed to while `no_fog` is on. Large
     * enough that no scene reaches it; well inside float range so the fog shader math
     * stays finite.
     */
    const val NO_FOG_DISTANCE: Float = 1_000_000f

    /**
     * Whether a toast must be dropped. `render_toasts` off hides every toast; otherwise
     * only advancement toasts are filtered by `render_advancements`.
     */
    @JvmStatic
    fun shouldHideToast(isAdvancement: Boolean, renderToasts: Boolean, renderAdvancements: Boolean): Boolean =
        !renderToasts || (isAdvancement && !renderAdvancements)

    /**
     * Whether a text draw keeps its drop shadow. Only draws that asked for a shadow are
     * touched; text drawn without one stays unchanged.
     */
    @JvmStatic
    fun keepsShadow(dropShadow: Boolean, disableFontShadows: Boolean): Boolean =
        dropShadow && !disableFontShadows

    /**
     * Pushes every fog boundary of [fog] to [NO_FOG_DISTANCE] while `no_fog` is on, so the
     * terrain, sky and cloud fog all start beyond anything the camera can see.
     */
    @JvmStatic
    fun applyNoFog(fog: FogData?, noFog: Boolean) {
        if (fog == null || !noFog) {
            return
        }
        fog.environmentalStart = NO_FOG_DISTANCE
        fog.environmentalEnd = NO_FOG_DISTANCE
        fog.renderDistanceStart = NO_FOG_DISTANCE
        fog.renderDistanceEnd = NO_FOG_DISTANCE
        fog.skyEnd = NO_FOG_DISTANCE
        fog.cloudEnd = NO_FOG_DISTANCE
    }
}
