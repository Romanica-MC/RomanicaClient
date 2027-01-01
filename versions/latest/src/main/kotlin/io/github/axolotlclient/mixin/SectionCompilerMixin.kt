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
import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.util.BlockOptimizations
import io.github.axolotlclient.util.FarmingProtections
import io.github.axolotlclient.util.PerformanceStats
import net.minecraft.client.renderer.chunk.SectionCompiler
import net.minecraft.client.renderer.block.BlockAndTintGetter
import net.minecraft.client.renderer.block.FluidRenderer
import net.minecraft.core.BlockPos
import net.minecraft.tags.FluidTags
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.FluidState
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At

/**
 * The chunk-mesh render-hides. `SectionCompiler.compile` walks every block of a chunk
 * section and asks its state for the [RenderShape] — anything that is not `MODEL` never
 * reaches the tessellator — and tesselates every non-empty fluid state through
 * [FluidRenderer]. Wrapping exactly those two call sites hides:
 *
 * - the farming render-hides (Alpine parity, wave 3): cactus/tripwire, and
 * - the issue #191 hides: `hide_hoppers` for placed hopper blocks, `hide_water` and
 *   `hide_lava` for fluids (still and flowing, including waterlogged blocks' fluid).
 *
 * They are scoped to the chunk mesh: item-held blocks, item-frame contents, the targeted
 * block's outline and collision all stay vanilla because they never ask these call sites.
 *
 * The compile runs off the main thread on the chunk-build workers; a stale boolean read
 * there is harmless (flipping a render-hide re-meshes the world through
 * `FarmingProtections.requestRemesh`, re-running every section with the new value).
 */
@Mixin(SectionCompiler::class)
abstract class SectionCompilerMixin {

    @WrapOperation(
        method = ["compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;)Lnet/minecraft/client/renderer/chunk/SectionCompiler\$Results;"],
        at = [At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"
        )]
    )
    private fun `axolotlclient$hideFarmingRenderBlocks`(state: BlockState, original: Operation<RenderShape>): RenderShape {
        if (FarmingProtections.shouldHideBlockState(state)) {
            return RenderShape.INVISIBLE
        }
        val config = AxolotlClient.config()
        if (config != null &&
            BlockOptimizations.shouldHidePlacedHopper(config.hideHoppers.get(), state.`is`(Blocks.HOPPER))
        ) {
            PerformanceStats.hopperBlockSkipped()
            return RenderShape.INVISIBLE
        }
        return original.call(state)
    }

    @WrapOperation(
        method = ["compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;)Lnet/minecraft/client/renderer/chunk/SectionCompiler\$Results;"],
        at = [At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/FluidRenderer;tesselate(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/client/renderer/block/FluidRenderer\$Output;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"
        )]
    )
    private fun `axolotlclient$hideFluids`(
        renderer: FluidRenderer, region: BlockAndTintGetter, pos: BlockPos, output: FluidRenderer.Output,
        blockState: BlockState, fluidState: FluidState, original: Operation<Void>
    ) {
        val config = AxolotlClient.config()
        if (config != null) {
            val kind = BlockOptimizations.fluidKind(
                fluidState.`is`(FluidTags.WATER),
                fluidState.`is`(FluidTags.LAVA)
            )
            if (BlockOptimizations.shouldHideFluid(kind, config.hideWater.get(), config.hideLava.get())) {
                if (kind == BlockOptimizations.FluidKind.WATER) {
                    PerformanceStats.waterSkipped()
                } else {
                    PerformanceStats.lavaSkipped()
                }
                return
            }
        }
        original.call(renderer, region, pos, output, blockState, fluidState)
    }
}
