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
import net.minecraft.client.renderer.block.MovingBlockRenderState
import net.minecraft.client.renderer.entity.FallingBlockRenderer
import net.minecraft.client.renderer.entity.state.FallingBlockRenderState
import net.minecraft.client.renderer.state.level.CameraRenderState
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/**
 * `hide_sand` and `minimal` (performance category, issue #192): both act on the moving-block
 * submission inside `FallingBlockRenderer.submit` — `hide_sand` skips it and `minimal`
 * replaces it with a plain flat-coloured cube. `hide_sand` covers every falling block entity
 * (sand, gravel, concrete powder, ...), as they all share this renderer. Only the visual
 * submission is touched; collision and physics stay vanilla.
 */
@Mixin(FallingBlockRenderer::class)
abstract class FallingBlockRenderMinimalMixin {

    @WrapWithCondition(
        method = ["submit(Lnet/minecraft/client/renderer/entity/state/FallingBlockRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"],
        at = [At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitMovingBlock(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/block/MovingBlockRenderState;I)V")]
    )
    private fun `axolotlclient$hideOrMinimizeFallingBlock`(
        collector: SubmitNodeCollector, poseStack: PoseStack, movingBlock: MovingBlockRenderState, outlineColor: Int
    ): Boolean {
        val action = MinimalRenderDecisions.fallingBlockAction(
            AxolotlClient.config().hideSand.get(),
            AxolotlClient.config().minimal.get()
        )
        return when (action) {
            MinimalRenderDecisions.Action.HIDDEN -> {
                PerformanceStats.fallingBlockHidden()
                false
            }
            MinimalRenderDecisions.Action.MINIMAL -> {
                PerformanceStats.fallingBlockMinimal()
                false
            }
            MinimalRenderDecisions.Action.NORMAL -> true
        }
    }

    @Inject(
        method = ["submit(Lnet/minecraft/client/renderer/entity/state/FallingBlockRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"],
        at = [At("TAIL")]
    )
    private fun `axolotlclient$submitMinimalFallingBlock`(
        state: FallingBlockRenderState, poseStack: PoseStack, collector: SubmitNodeCollector,
        camera: CameraRenderState, ci: CallbackInfo
    ) {
        val action = MinimalRenderDecisions.fallingBlockAction(
            AxolotlClient.config().hideSand.get(),
            AxolotlClient.config().minimal.get()
        )
        if (action != MinimalRenderDecisions.Action.MINIMAL) {
            return
        }
        poseStack.pushPose()
        poseStack.translate(0.0, 0.5, 0.0)
        MinimalRenderCube.submitCube(poseStack, collector, MinimalRenderCube.FALLING_BLOCK_COLOR)
        poseStack.popPose()
    }
}
