/*
 * Copyright © 2025 moehreag <moehreag@gmail.com> & Contributors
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
import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.AxolotlClientConfigCommon
import io.github.axolotlclient.AxolotlClientConfig.api.util.Color
import io.github.axolotlclient.modules.hud.util.Rectangle
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.VoxelShape
import java.util.function.Function

/**
 * This implementation of Hud modules is based on KronHUD.
 * <a href="https://github.com/DarkKronicle/KronHUD">Github Link.</a>
 *
 * License: GPL-3.0
 */
object DrawUtil {

    private val QUADS: RenderType = RenderType.create(
        "blockoutline_quads",
        RenderSetup.builder(
            RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(AxolotlClientCommon.MODID, "blockoutline_quads"))
                .withDepthStencilState(DepthStencilState.DEFAULT).build()
        )
            .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
            .createRenderSetup()
    )

    @JvmStatic
    fun fillRect(graphics: GuiGraphicsExtractor, rectangle: Rectangle, color: Color) {
        fillRect(graphics, rectangle.x, rectangle.y, rectangle.width, rectangle.height, color.toInt())
    }

    @JvmStatic
    fun fillRect(graphics: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int, color: Int) {
        graphics.fill(x, y, x + width, y + height, color)
    }

    @JvmStatic
    fun outlineRect(graphics: GuiGraphicsExtractor, rectangle: Rectangle, color: Color) {
        outlineRect(graphics, rectangle.x, rectangle.y, rectangle.width, rectangle.height, color.toInt())
    }

    @JvmStatic
    fun outlineRect(graphics: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int, color: Int) {
        graphics.fill(x, y, x + width, y + 1, color)
        graphics.fill(x, y + height - 1, x + width, y + height, color)
        graphics.fill(x, y + 1, x + 1, y + height - 1, color)
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color)
    }

    @JvmStatic
    fun drawCenteredString(graphics: GuiGraphicsExtractor, renderer: Font, text: String, x: Int, y: Int, color: Color, shadow: Boolean) {
        drawCenteredString(graphics, renderer, text, x, y, color.toInt(), shadow)
    }

    @JvmStatic
    fun drawCenteredString(graphics: GuiGraphicsExtractor, renderer: Font, text: String, x: Int, y: Int, color: Int, shadow: Boolean) {
        if (shadow) {
            graphics.centeredText(renderer, text, x, y, color)
        } else graphics.text(renderer, text, (x - renderer.width(text) / 2), y, color)
    }

    @JvmStatic
    fun drawString(graphics: GuiGraphicsExtractor, text: String, x: Int, y: Int, color: Int, shadow: Boolean): Int {
        graphics.text(Minecraft.getInstance().font, text, x, y, color, shadow)
        return x + Minecraft.getInstance().font.width(text)
    }

    @JvmStatic
    fun drawString(graphics: GuiGraphicsExtractor, text: String, x: Int, y: Int, color: Color, shadow: Boolean): Int {
        return drawString(graphics, text, x, y, color.toInt(), shadow)
    }

    @JvmStatic
    fun drawOutlines(bufferSource: Function<RenderType, VertexConsumer>, pose: PoseStack.Pose, shape: VoxelShape) {
        if (AxolotlClient.config().enableCustomOutlines.get() && shouldDrawFill()) {
            // outline_highlight_mode VOXELS: fill the actual VoxelShape of the targeted
            // block (stairs, slabs, ...) instead of the full cube.
            val shapeToDraw = if (AxolotlClient.config().outlineHighlightMode.get() == AxolotlClientConfigCommon.OutlineHighlightMode.VOXELS) {
                resolveTargetShape() ?: shape
            } else {
                shape
            }
            trackFillTarget()
            val color = withAlpha(AxolotlClient.config().outlineFillColor.get().toInt(), currentFillAlpha())
            val x = 0
            val y = 0
            val z = 0
            val consumer = bufferSource.apply(QUADS)
            shapeToDraw.forAllBoxes { x1: Double, y1: Double, z1: Double, x2: Double, y2: Double, z2: Double ->
                fillOutlineQuads(
                    consumer, pose, (x1 + x).toFloat(), (x2 + x).toFloat(),
                    (y1 + y).toFloat(), (y2 + y).toFloat(),
                    (z1 + z).toFloat(), (z2 + z).toFloat(),
                    color
                )
            }
        }
    }

    // --- Block overlay fill: target tracking, voxel shape resolution and fade ---

    private var fillTargetPos: net.minecraft.core.BlockPos? = null
    private var fillStartNs = 0L

    /** Tracks the targeted block so the fill can fade in when the target changes. */
    private fun trackFillTarget() {
        val hit = Minecraft.getInstance().hitResult ?: return
        if (hit !is BlockHitResult) return
        val target = hit.blockPos
        if (target != fillTargetPos) {
            fillTargetPos = target
            fillStartNs = System.nanoTime()
        }
    }

    /**
     * Fill alpha: eases in from 0 over [AxolotlClient.config] outline_fade_duration_s when
     * the target changes (0 while the fade is running, 1 once it finished).
     */
    private fun currentFillAlpha(): Float {
        val duration = AxolotlClient.config().outlineFadeDuration.get()
        if (duration <= 0f || fillTargetPos == null) return 1f
        val elapsed = (System.nanoTime() - fillStartNs) / 1_000_000_000.0
        val t = ((elapsed / duration.toDouble()).coerceIn(0.0, 1.0)).toFloat()
        val eased = t * t * (3f - 2f * t)
        return eased
    }

    /** The actual VoxelShape of the currently targeted block, or null without a hit. */
    private fun resolveTargetShape(): VoxelShape? {
        val hit = Minecraft.getInstance().hitResult ?: return null
        if (hit !is BlockHitResult) return null
        val level = Minecraft.getInstance().level ?: return null
        return level.getBlockState(hit.blockPos).getShape(level, hit.blockPos)
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        val a = ((color ushr 24) and 0xFF).toInt() * alpha
        return ((a.toInt() and 0xFF) shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * The translucent fill draws in fill and both modes, and keeps honouring the legacy
     * `block_outlines.fill` toggle for configs saved before the mode option existed.
     */
    @JvmStatic
    fun shouldDrawFill(): Boolean {
        return AxolotlClient.config().outlineFill.get() ||
            AxolotlClient.config().outlineMode.get() != AxolotlClientConfigCommon.OutlineMode.OUTLINE
    }

    /**
     * In fill mode the outline lines are hidden so only the translucent highlight remains.
     */
    @JvmStatic
    fun shouldHideOutlineLines(): Boolean {
        return AxolotlClient.config().outlineMode.get() == AxolotlClientConfigCommon.OutlineMode.FILL
    }

    private fun fillOutlineQuads(consumer: VertexConsumer, matrix: PoseStack.Pose, x1: Float, x2: Float, y1: Float, y2: Float, z1: Float, z2: Float, color: Int) {
        consumer.addVertex(matrix, x2, y1, z1).setColor(color)
        consumer.addVertex(matrix, x1, y1, z1).setColor(color)
        consumer.addVertex(matrix, x1, y2, z1).setColor(color)
        consumer.addVertex(matrix, x2, y2, z1).setColor(color)

        consumer.addVertex(matrix, x1, y1, z2).setColor(color)
        consumer.addVertex(matrix, x2, y1, z2).setColor(color)
        consumer.addVertex(matrix, x2, y2, z2).setColor(color)
        consumer.addVertex(matrix, x1, y2, z2).setColor(color)

        consumer.addVertex(matrix, x1, y2, z2).setColor(color)
        consumer.addVertex(matrix, x1, y2, z1).setColor(color)
        consumer.addVertex(matrix, x1, y1, z1).setColor(color)
        consumer.addVertex(matrix, x1, y1, z2).setColor(color)

        consumer.addVertex(matrix, x2, y2, z1).setColor(color)
        consumer.addVertex(matrix, x2, y2, z2).setColor(color)
        consumer.addVertex(matrix, x2, y1, z2).setColor(color)
        consumer.addVertex(matrix, x2, y1, z1).setColor(color)

        consumer.addVertex(matrix, x2, y1, z1).setColor(color)
        consumer.addVertex(matrix, x2, y1, z2).setColor(color)
        consumer.addVertex(matrix, x1, y1, z2).setColor(color)
        consumer.addVertex(matrix, x1, y1, z1).setColor(color)

        consumer.addVertex(matrix, x2, y2, z2).setColor(color)
        consumer.addVertex(matrix, x2, y2, z1).setColor(color)
        consumer.addVertex(matrix, x1, y2, z1).setColor(color)
        consumer.addVertex(matrix, x1, y2, z2).setColor(color)
    }
}
