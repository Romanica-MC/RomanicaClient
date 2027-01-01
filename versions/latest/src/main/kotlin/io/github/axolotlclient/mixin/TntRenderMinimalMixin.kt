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

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition
import com.mojang.blaze3d.vertex.PoseStack
import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.util.MinimalRenderCube
import io.github.axolotlclient.util.MinimalRenderDecisions
import io.github.axolotlclient.util.PerformanceStats
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.block.BlockModelRenderState
import net.minecraft.client.renderer.entity.TntRenderer
import net.minecraft.client.renderer.entity.state.TntRenderState
import net.minecraft.client.renderer.state.level.CameraRenderState
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/**
 * `hide_tnt` and `minimal` (performance category, issue #192): both act on the TNT block
 * model submission inside `TntRenderer.submit` — `hide_tnt` skips it, `minimal` replaces it
 * with a plain flat-coloured cube. The rest of the submit (name tags, other render hooks)
 * keeps running, and the entity itself is untouched, so physics and explosions are unchanged.
 */
@Mixin(TntRenderer::class)
abstract class TntRenderMinimalMixin {

    @WrapWithCondition(
        method = ["submit(Lnet/minecraft/client/renderer/entity/state/TntRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"],
        at = [At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/TntMinecartRenderer;submitWhiteSolidBlock(Lnet/minecraft/client/renderer/block/BlockModelRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IZI)V")]
    )
    private fun `axolotlclient$hideOrMinimizeTnt`(
        blockState: BlockModelRenderState, poseStack: PoseStack, collector: SubmitNodeCollector,
        lightCoords: Int, lit: Boolean, outlineColor: Int
    ): Boolean {
        val action = MinimalRenderDecisions.tntAction(
            AxolotlClient.config().hideTnt.get(),
            AxolotlClient.config().minimal.get()
        )
        return when (action) {
            MinimalRenderDecisions.Action.HIDDEN -> {
                PerformanceStats.tntHidden()
                false
            }
            MinimalRenderDecisions.Action.MINIMAL -> {
                PerformanceStats.tntMinimal()
                false
            }
            MinimalRenderDecisions.Action.NORMAL -> true
        }
    }

    @Inject(
        method = ["submit(Lnet/minecraft/client/renderer/entity/state/TntRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"],
        at = [At("TAIL")]
    )
    private fun `axolotlclient$submitMinimalTnt`(
        state: TntRenderState, poseStack: PoseStack, collector: SubmitNodeCollector,
        camera: CameraRenderState, ci: CallbackInfo
    ) {
        val action = MinimalRenderDecisions.tntAction(
            AxolotlClient.config().hideTnt.get(),
            AxolotlClient.config().minimal.get()
        )
        if (action != MinimalRenderDecisions.Action.MINIMAL) {
            return
        }
        val scale = MinimalRenderDecisions.tntCubeScale(
            state.fuseRemainingInTicks,
            AxolotlClient.config().disableTntExpansion.get(),
            TntRenderer.getSwellAmount(state.fuseRemainingInTicks)
        )
        poseStack.pushPose()
        poseStack.translate(0.0, 0.5, 0.0)
        poseStack.scale(scale, scale, scale)
        MinimalRenderCube.submitCube(poseStack, collector, MinimalRenderCube.TNT_COLOR)
        poseStack.popPose()
    }
}
