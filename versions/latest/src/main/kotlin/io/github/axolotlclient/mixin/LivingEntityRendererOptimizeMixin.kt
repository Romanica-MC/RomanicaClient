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
import io.github.axolotlclient.util.EntityOptimizations
import io.github.axolotlclient.util.PerformanceStats
import io.github.axolotlclient.util.duck.HologramRenderState
import net.minecraft.client.model.Model
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.LivingEntityRenderer
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.UvMapping
import net.minecraft.world.entity.LivingEntity
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

/**
 * Issue #190 render optimizations on `LivingEntityRenderer`:
 *
 * - `disable_upside_down_checks` skips vanilla's Dinnerbone/Grumm upside-down check
 *   (`isEntityUpsideDown`), so a mob custom-named one of those two words renders upright
 *   like every other mob instead of being flipped 180 degrees.
 * - `optimize_holograms` skips the model and render layers of a custom-named armour-stand
 *   hologram while leaving the rest of `submit` intact, so its name tag still renders.
 */
@Mixin(LivingEntityRenderer::class)
abstract class LivingEntityRendererOptimizeMixin {

	@Inject(method = ["isEntityUpsideDown"], at = [At("HEAD")], cancellable = true)
	private fun `axolotlclient$skipUpsideDownCheck`(entity: LivingEntity, cir: CallbackInfoReturnable<Boolean>) {
		val config = AxolotlClient.config() ?: return
		if (config.disableUpsideDownChecks.get()) {
			PerformanceStats.upsideDownCheckSkipped()
			cir.setReturnValue(false)
		}
	}

	@WrapWithCondition(
		method = ["submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"],
		at = [At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V"
		)]
	)
	private fun `axolotlclient$skipHologramBody`(
		collector: SubmitNodeCollector, model: Model<*>, state: Any, poseStack: PoseStack, renderType: RenderType,
		light: Int, overlay: Int, color: Int, uv: UvMapping?, outline: Int
	): Boolean {
		if (isOptimizedHologram(state)) {
			PerformanceStats.hologramBodyOptimized()
			return false
		}
		return true
	}

	@WrapWithCondition(
		method = ["submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"],
		at = [At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"
		)]
	)
	private fun `axolotlclient$skipHologramLayers`(
		layer: RenderLayer<*, *>, poseStack: PoseStack, collector: SubmitNodeCollector, light: Int,
		state: EntityRenderState, yRot: Float, xRot: Float
	): Boolean = !isOptimizedHologram(state)

	private fun isOptimizedHologram(state: Any?): Boolean {
		if (state !is ArmorStandRenderState) {
			return false
		}
		val config = AxolotlClient.config() ?: return false
		val hologram = (state as HologramRenderState).`axolotlclient$isHologram`()
		return EntityOptimizations.shouldOptimizeHologramBody(config.optimizeHolograms.get(), hologram)
	}
}
