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

package io.github.axolotlclient.modules.chat

import net.minecraft.client.gui.ActiveTextCollector
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.TextAlignment
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import org.joml.Matrix3x2f
import org.joml.Vector2f

/**
 * Hit-test collector for the chat copy context menu (issue #8): records every segment
 * vanilla's clickable-text capture offers (with both its raw coordinates and the pose-
 * transformed ones), then picks the segment under the cursor so the caller can map it back
 * to its chat line. Vanilla applies the pose itself in its own collectors; whether the
 * coordinates handed here are pre- or post-pose varies by pass, so picking tries the
 * transformed point first and falls back to the raw one.
 */
class ChatCopyCollector : ActiveTextCollector {
    /** One offered segment: [x]/[y] raw, [tx]/[ty] after the parameters' pose. */
    data class Hit(val sequence: FormattedCharSequence, val x: Int, val y: Int, val tx: Int, val ty: Int)

    val hits = mutableListOf<Hit>()
    private var parameters: ActiveTextCollector.Parameters =
        ActiveTextCollector.Parameters(Matrix3x2f())

    override fun defaultParameters(): ActiveTextCollector.Parameters = parameters

    override fun defaultParameters(parameters: ActiveTextCollector.Parameters) {
        this.parameters = parameters
    }

    override fun accept(
        alignment: TextAlignment, x: Int, y: Int,
        parameters: ActiveTextCollector.Parameters, sequence: FormattedCharSequence
    ) {
        val transformed = Vector2f(x.toFloat(), y.toFloat())
        parameters.pose().transformPosition(transformed)
        hits += Hit(sequence, x, y, transformed.x.toInt(), transformed.y.toInt())
    }

    override fun acceptScrolling(
        message: Component, centerX: Int, left: Int, right: Int, top: Int, bottom: Int,
        parameters: ActiveTextCollector.Parameters
    ) {
        // Chat lines never scroll; nothing to record.
    }

    /** The segment under (mouseX, mouseY), or null when the cursor is not over chat text. */
    fun pick(mouseX: Double, mouseY: Double, font: Font): Hit? {
        val lineHeight = font.lineHeight.toDouble()
        fun contained(getX: (Hit) -> Int, getY: (Hit) -> Int): Hit? =
            hits.firstOrNull { hit ->
                val hx = getX(hit).toDouble()
                val hy = getY(hit).toDouble()
                mouseX >= hx && mouseX <= hx + font.width(sequenceText(hit.sequence)) &&
                    mouseY >= hy && mouseY <= hy + lineHeight
            }

        fun nearestAbove(getX: (Hit) -> Int, getY: (Hit) -> Int): Hit? =
            hits.filter { getY(it) <= mouseY }.maxByOrNull { getY(it) }

        return contained(Hit::tx, Hit::ty) ?: contained(Hit::x, Hit::y)
            ?: nearestAbove(Hit::tx, Hit::ty) ?: nearestAbove(Hit::x, Hit::y)
    }

    private fun sequenceText(sequence: FormattedCharSequence): String {
        val out = StringBuilder()
        sequence.accept { _, _, codePoint -> out.appendCodePoint(codePoint); true }
        return out.toString()
    }
}
