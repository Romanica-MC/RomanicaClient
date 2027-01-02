/*
 * Copyright © 2024 moehreag <moehreag@gmail.com> & Contributors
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

package io.github.axolotlclient.modules.waypoints

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import kotlin.math.floor

/**
 * Simple add/edit form for a waypoint (issue #130).
 * Supports create and edit modes. Fields: name, color (hex), x/y/z, dimension, enabled.
 * "Use current position" fills x/y/z from the player.
 */
class WaypointEditScreen(
    private val parent: Screen?,
    private val existing: Waypoint?,
    private val onSave: (name: String, x: Double, y: Double, z: Double, dimension: String, color: Int, enabled: Boolean) -> Unit,
) : Screen(Component.translatable(if (existing == null) "waypoints.add.title" else "waypoints.edit.title")) {

    private lateinit var nameBox: EditBox
    private lateinit var colorBox: EditBox
    private lateinit var xBox: EditBox
    private lateinit var yBox: EditBox
    private lateinit var zBox: EditBox
    private lateinit var dimensionBox: EditBox
    private var enabled: Boolean = existing?.enabled ?: true
    private var enabledButton: Button? = null

    override fun init() {
        val centerX = width / 2
        val baseY = 40
        val fieldW = 200
        val fieldH = 20
        val left = centerX - 100

        val player = minecraft.player
        val defaultDim = player?.level()?.dimension()?.identifier()?.toString() ?: "minecraft:overworld"
        val defaultX = player?.x ?: 0.0
        val defaultY = player?.y ?: 64.0
        val defaultZ = player?.z ?: 0.0

        nameBox = EditBox(font, left, baseY, fieldW, fieldH, Component.translatable("waypoints.add.name"))
        nameBox.value = existing?.name ?: "waypoint"
        addRenderableWidget(nameBox)

        colorBox = EditBox(font, left, baseY + 28, fieldW, fieldH, Component.translatable("waypoints.color"))
        colorBox.value = toHex(existing?.color ?: WaypointManager.getInstance().nextColor())
        colorBox.setMaxLength(9)
        addRenderableWidget(colorBox)

        xBox = EditBox(font, left, baseY + 56, 62, fieldH, Component.translatable("waypoints.x"))
        xBox.value = formatCoord(existing?.x ?: defaultX)
        addRenderableWidget(xBox)

        yBox = EditBox(font, left + 69, baseY + 56, 62, fieldH, Component.translatable("waypoints.y"))
        yBox.value = formatCoord(existing?.y ?: defaultY)
        addRenderableWidget(yBox)

        zBox = EditBox(font, left + 138, baseY + 56, 62, fieldH, Component.translatable("waypoints.z"))
        zBox.value = formatCoord(existing?.z ?: defaultZ)
        addRenderableWidget(zBox)

        dimensionBox = EditBox(font, left, baseY + 84, fieldW, fieldH, Component.translatable("waypoints.dimension"))
        dimensionBox.value = existing?.dimension ?: defaultDim
        addRenderableWidget(dimensionBox)

        enabledButton = addRenderableWidget(
            Button.builder(enabledLabel()) {
                enabled = !enabled
                enabledButton?.message = enabledLabel()
            }.bounds(left, baseY + 112, fieldW, 20).build()
        )

        addRenderableWidget(
            Button.builder(Component.translatable("waypoints.use_current_position")) {
                val p = minecraft.player ?: return@builder
                xBox.value = formatCoord(p.x)
                yBox.value = formatCoord(p.y)
                zBox.value = formatCoord(p.z)
                dimensionBox.value = p.level().dimension().identifier().toString()
            }.bounds(left, baseY + 140, fieldW, 20).build()
        )

        addRenderableWidget(
            Button.builder(CommonComponents.GUI_CANCEL) { minecraft.gui.setScreen(parent) }
                .bounds(centerX - 155, height - 28, 150, 20).build()
        )

        addRenderableWidget(
            Button.builder(CommonComponents.GUI_DONE) {
                val name = nameBox.value.trim().ifEmpty { "waypoint" }
                val color = parseColor(colorBox.value, existing?.color ?: 0xFFFFFFFF.toInt())
                val x = xBox.value.toDoubleOrNull() ?: (existing?.x ?: defaultX)
                val y = yBox.value.toDoubleOrNull() ?: (existing?.y ?: defaultY)
                val z = zBox.value.toDoubleOrNull() ?: (existing?.z ?: defaultZ)
                val dimension = dimensionBox.value.trim().ifEmpty { defaultDim }
                onSave(name, x, y, z, dimension, color, enabled)
                minecraft.gui.setScreen(parent)
            }.bounds(centerX + 5, height - 28, 150, 20).build()
        )
    }

    private fun enabledLabel(): Component {
        return Component.translatable("waypoints.enabled_state", Component.translatable(if (enabled) "waypoints.enabled" else "waypoints.disabled"))
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, delta)
        val left = width / 2 - 100
        val baseY = 40
        graphics.centeredText(font, title, width / 2, 15, -1)
        graphics.text(font, Component.translatable("waypoints.add.name"), left, baseY - 10, 0xFFAAAAAA.toInt())
        graphics.text(font, Component.translatable("waypoints.color"), left, baseY + 18, 0xFFAAAAAA.toInt())
        graphics.text(font, Component.translatable("waypoints.coordinates"), left, baseY + 46, 0xFFAAAAAA.toInt())
        graphics.text(font, Component.translatable("waypoints.dimension"), left, baseY + 74, 0xFFAAAAAA.toInt())
    }

    companion object {
        fun toHex(color: Int): String {
            val rgb = color and 0xFFFFFF
            return "#" + String.format("%06X", rgb)
        }

        fun parseColor(value: String, fallback: Int): Int {
            val raw = value.trim().removePrefix("#")
            return try {
                val rgb = raw.toLong(16).toInt() and 0xFFFFFF
                (0xFF000000.toInt()) or rgb
            } catch (_: NumberFormatException) {
                fallback
            }
        }

        fun formatCoord(v: Double): String {
            return if (v == floor(v)) {
                v.toInt().toString()
            } else {
                String.format("%.2f", v)
            }
        }
    }
}
