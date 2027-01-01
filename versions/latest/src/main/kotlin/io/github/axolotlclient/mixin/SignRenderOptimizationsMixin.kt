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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation
import com.mojang.blaze3d.vertex.PoseStack
import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.util.BlockOptimizations
import io.github.axolotlclient.util.PerformanceStats
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer
import net.minecraft.client.renderer.blockentity.state.SignRenderState
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.world.level.block.entity.SignText
import net.minecraft.world.phys.AABB
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/**
 * Sign render optimizations of GitHub issue #191 (performance category). The sign wood is
 * chunk-meshed and untouched; only the lettering submitted by the block entity renderer is
 * affected.
 *
 * - `hide_sign_text`: cancels the whole sign submit (both faces and their glow).
 * - `hide_off_screen_sign_text`: cancels the submit when the sign block is outside the
 *   camera frustum captured for the frame (no frustum captured = never culled).
 * - `disable_sign_text_outline`: clears `SignRenderState.drawOutline` before the text is
 *   submitted (vanilla re-extracts it every frame).
 * - `disable_sign_text_glow`: answers `SignText.hasGlowingText()` false for the text
 *   submission, so glowing text renders as ordinary coloured text (sign light level, no
 *   full-bright glow or glow outline) instead of the glowing style.
 */
@Mixin(AbstractSignRenderer::class)
abstract class SignRenderOptimizationsMixin {

    @Inject(
        method = ["submit(Lnet/minecraft/client/renderer/blockentity/state/SignRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"],
        at = [At("HEAD")],
        cancellable = true
    )
    private fun `axolotlclient$hideSignText`(
        state: SignRenderState, poseStack: PoseStack, collector: SubmitNodeCollector,
        camera: CameraRenderState, ci: CallbackInfo
    ) {
        val config = AxolotlClient.config() ?: return
        if (BlockOptimizations.shouldHideSignText(config.hideSignText.get())) {
            PerformanceStats.signTextHidden()
            ci.cancel()
            return
        }
        if (!config.hideOffScreenSignText.get()) {
            return
        }
        val frustum = camera.cullFrustum ?: return
        val pos = state.blockPos ?: return
        if (BlockOptimizations.shouldCullOffScreenSignText(true, frustum.isVisible(AABB(pos)))) {
            PerformanceStats.signTextOffScreenSkipped()
            ci.cancel()
        }
    }

    @Inject(method = ["submitSignText"], at = [At("HEAD")])
    private fun `axolotlclient$disableSignTextOutline`(
        state: SignRenderState, poseStack: PoseStack, collector: SubmitNodeCollector,
        text: SignText, ci: CallbackInfo
    ) {
        val config = AxolotlClient.config() ?: return
        if (state.drawOutline && BlockOptimizations.shouldDisableSignOutline(config.disableSignTextOutline.get())) {
            state.drawOutline = false
            PerformanceStats.signTextOutlineDisabled()
        }
    }

    @WrapOperation(
        method = ["submitSignText"],
        at = [At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/SignText;hasGlowingText()Z"
        )]
    )
    private fun `axolotlclient$disableSignTextGlow`(text: SignText, original: Operation<Boolean>): Boolean {
        val config = AxolotlClient.config()
        if (config != null && BlockOptimizations.shouldDisableSignGlow(config.disableSignTextGlow.get())) {
            PerformanceStats.signTextGlowDisabled()
            return false
        }
        return original.call(text)
    }
}
