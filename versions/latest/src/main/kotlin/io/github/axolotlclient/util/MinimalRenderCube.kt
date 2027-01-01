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

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import io.github.axolotlclient.AxolotlClientCommon
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.resources.Identifier

/**
 * Minimal cube renderer for the `minimal` toggle (issue #192): submits one flat-coloured
 * unit cube centred on the pose origin through `submitCustomGeometry`, using the same
 * view-offset quad route as the block-outline fill and explosion boxes. The mixins call
 * this in place of the detailed block model; the entity itself is untouched, so
 * collision and explosion physics are unaffected.
 */
object MinimalRenderCube {

    const val TNT_COLOR: Int = 0xFFC43A2F.toInt()
    const val FALLING_BLOCK_COLOR: Int = 0xFFD8C38A.toInt()

    private val QUADS: RenderType = RenderType.create(
        "minimal_entity_cube_quads",
        RenderSetup.builder(
            RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(AxolotlClientCommon.MODID, "minimal_entity_cube_quads"))
                .withDepthStencilState(DepthStencilState.DEFAULT).build()
        )
            .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
            .createRenderSetup()
    )

    /**
     * Draws a solid cube of half-extent 0.5 around the current pose origin. The caller
     * positions the pose (entity origin plus a half-block lift) and applies any swell scale.
     */
    @JvmStatic
    fun submitCube(poseStack: PoseStack, collector: SubmitNodeCollector, argb: Int) {
        collector.submitCustomGeometry(poseStack, QUADS) { pose: PoseStack.Pose, consumer: VertexConsumer ->
            fillCubeQuads(consumer, pose, -0.5f, 0.5f, argb)
        }
    }

    private fun fillCubeQuads(consumer: VertexConsumer, matrix: PoseStack.Pose, min: Float, max: Float, color: Int) {
        consumer.addVertex(matrix, max, min, min).setColor(color)
        consumer.addVertex(matrix, min, min, min).setColor(color)
        consumer.addVertex(matrix, min, max, min).setColor(color)
        consumer.addVertex(matrix, max, max, min).setColor(color)

        consumer.addVertex(matrix, min, min, max).setColor(color)
        consumer.addVertex(matrix, max, min, max).setColor(color)
        consumer.addVertex(matrix, max, max, max).setColor(color)
        consumer.addVertex(matrix, min, max, max).setColor(color)

        consumer.addVertex(matrix, min, max, max).setColor(color)
        consumer.addVertex(matrix, min, max, min).setColor(color)
        consumer.addVertex(matrix, min, min, min).setColor(color)
        consumer.addVertex(matrix, min, min, max).setColor(color)

        consumer.addVertex(matrix, max, max, min).setColor(color)
        consumer.addVertex(matrix, max, max, max).setColor(color)
        consumer.addVertex(matrix, max, min, max).setColor(color)
        consumer.addVertex(matrix, max, min, min).setColor(color)

        consumer.addVertex(matrix, max, min, min).setColor(color)
        consumer.addVertex(matrix, max, min, max).setColor(color)
        consumer.addVertex(matrix, min, min, max).setColor(color)
        consumer.addVertex(matrix, min, min, min).setColor(color)

        consumer.addVertex(matrix, max, max, max).setColor(color)
        consumer.addVertex(matrix, max, max, min).setColor(color)
        consumer.addVertex(matrix, min, max, min).setColor(color)
        consumer.addVertex(matrix, min, max, max).setColor(color)
    }
}
