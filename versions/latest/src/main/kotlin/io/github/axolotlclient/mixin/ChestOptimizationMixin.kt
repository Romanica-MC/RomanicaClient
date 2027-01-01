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

import com.mojang.blaze3d.vertex.PoseStack
import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.util.BlockOptimizations
import io.github.axolotlclient.util.PerformanceStats
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.ChestRenderer
import net.minecraft.client.renderer.blockentity.state.ChestRenderState
import net.minecraft.client.renderer.state.level.CameraRenderState
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/**
 * `optimize_chests` (GitHub issue #191, performance category): normal, trapped and ender
 * chests all render through [ChestRenderer]. In 26.3 a chest has no baked block-state model
 * (no static chest mesh exists), so the whole chest is a per-frame block-entity model
 * submission. The strongest correct client-side approximation is used here: unless the
 * chest is fully open, its interpolated lid openness is forced to 0 so the chest always
 * submits the static, shut lid pose (no opening/closing lid frames). The submit itself is
 * still performed every frame — this is a visual simplification, and the expected frame-time
 * gain is negligible; skipping the chest would make it invisible.
 */
@Mixin(ChestRenderer::class)
abstract class ChestOptimizationMixin {

    @Inject(
        method = ["submit(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"],
        at = [At("HEAD")]
    )
    private fun `axolotlclient$optimizeChest`(
        state: ChestRenderState, poseStack: PoseStack, collector: SubmitNodeCollector,
        camera: CameraRenderState, ci: CallbackInfo
    ) {
        val config = AxolotlClient.config() ?: return
        val open = BlockOptimizations.staticChestOpen(config.optimizeChests.get(), state.open)
        if (open != state.open) {
            state.open = open
            PerformanceStats.chestStaticPose()
        }
    }
}
