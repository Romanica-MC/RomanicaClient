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

package io.github.axolotlclient.mixin

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.util.PerformanceLayer
import net.minecraft.client.Camera
import net.minecraft.client.DeltaTracker
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.fog.FogData
import net.minecraft.client.renderer.fog.FogRenderer
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

/**
 * no_fog (issue #9, #4 section 9): at the tail of `FogRenderer.setupFog` every applicable
 * fog environment has run and vanilla has fixed the render-distance ends, so pushing all
 * fog boundaries out here removes the distance fog in every dimension.
 */
@Mixin(FogRenderer::class)
abstract class FogRendererMixin {

    @Inject(method = ["setupFog"], at = [At("RETURN")])
    private fun `axolotlclient$noFog`(
        camera: Camera, renderDistance: Int, deltaTracker: DeltaTracker, partialTick: Float,
        level: ClientLevel, cir: CallbackInfoReturnable<FogData>
    ) {
        PerformanceLayer.applyNoFog(cir.returnValue, AxolotlClient.config()?.noFog?.get() == true)
    }
}
