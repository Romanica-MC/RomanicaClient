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

import io.github.axolotlclient.modules.hud.gui.hud.simple.WaypointsHud
import io.github.axolotlclient.imperium.menu.ImperiumButton
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import kotlin.math.floor

/**
 * Add/edit form for a waypoint (issue #141). Create mode when [existing] is null, edit
 * mode otherwise. Editing preserves the original waypoint identity for [WaypointManager.replace].
 */
class WaypointEditScreen(
    private val parent: Screen?,
    private val existing: Waypoint?,
) : Screen(
    Component.translatable(if (existing == null) "waypoints.add.title" else "waypoints.edit.title")
) {

    private lateinit var nameBox: EditBox
    private lateinit var xBox: EditBox
    private lateinit var yBox: EditBox
    private lateinit var zBox: EditBox
    private lateinit var dimensionBox: EditBox
    private lateinit var enabledButton: ImperiumButton
    private lateinit var doneButton: ImperiumButton

    private var selectedColor: Int = existing?.color ?: WaypointManager.getInstance().nextColor()
    private var enabled: Boolean = existing?.enabled ?: true

    private val palette = WaypointManager.palette()
    private val swatchRects = ArrayList<SwatchRect>()

    override fun init() {
        swatchRects.clear()

        val formWidth = 240
        val left = width / 2 - formWidth / 2
        var y = 32

        // Name
        nameBox = addRenderableWidget(EditBox(font, left, y + 10, formWidth, 20, Component.translatable("waypoints.add.name")))
        nameBox.setMaxLength(64)
        nameBox.value = existing?.name ?: ""
        y += 34

        // Coordinates row: X Y Z
        val gap = 4
        val fieldW = (formWidth - gap * 2) / 3
        xBox = addRenderableWidget(EditBox(font, left, y + 10, fieldW, 20, Component.translatable("waypoints.form.x")))
        yBox = addRenderableWidget(EditBox(font, left + fieldW + gap, y + 10, fieldW, 20, Component.translatable("waypoints.form.y")))
        zBox = addRenderableWidget(EditBox(font, left + (fieldW + gap) * 2, y + 10, fieldW, 20, Component.translatable("waypoints.form.z")))
        configureCoordBox(xBox)
        configureCoordBox(yBox)
        configureCoordBox(zBox)
        val defaultPos = defaultPosition()
        xBox.value = formatCoord(existing?.x ?: defaultPos[0])
        yBox.value = formatCoord(existing?.y ?: defaultPos[1])
        zBox.value = formatCoord(existing?.z ?: defaultPos[2])
        y += 34

        // Use current position
        addRenderableWidget(
            ImperiumButton(left, y, formWidth, 20, Component.translatable("waypoints.form.use_current")) {
                val player = Minecraft.getInstance().player ?: return@ImperiumButton
                xBox.value = formatCoord(player.x)
                yBox.value = formatCoord(player.y)
                zBox.value = formatCoord(player.z)
            }
        )
        y += 24

        // Dimension
        dimensionBox = addRenderableWidget(EditBox(font, left, y + 10, formWidth, 20, Component.translatable("waypoints.form.dimension")))
        dimensionBox.setMaxLength(128)
        dimensionBox.value = existing?.dimension ?: defaultDimension()
        y += 34

        // Color swatches (rendered manually; clickable area recorded)
        val swatchY = y + 10
        val swatchSize = 12
        val swatchGap = 4
        var sx = left
        for (color in palette) {
            swatchRects.add(SwatchRect(sx, swatchY, swatchSize, swatchSize, color))
            sx += swatchSize + swatchGap
        }
        y += 10 + swatchSize + 6

        // Enabled toggle
        enabledButton = addRenderableWidget(
            ImperiumButton(left, y, formWidth, 20, enabledLabel()) { toggleEnabled() }
        )
        y += 24

        // Footer
        val footerY = height - 28
        addRenderableWidget(
            ImperiumButton(width / 2 - 155, footerY, 150, 20, CommonComponents.GUI_CANCEL) {
                minecraft.gui.setScreen(parent)
            }
        )
        doneButton = addRenderableWidget(
            ImperiumButton(width / 2 + 5, footerY, 150, 20, CommonComponents.GUI_DONE) { submit() }
        )

        val responder = { _: String -> updateDoneState() }
        nameBox.setResponder(responder)
        xBox.setResponder(responder)
        yBox.setResponder(responder)
        zBox.setResponder(responder)
        dimensionBox.setResponder(responder)
        updateDoneState()
    }

    private fun configureCoordBox(box: EditBox) {
        box.setMaxLength(32)
    }

    private fun defaultPosition(): DoubleArray {
        val player = Minecraft.getInstance().player
        return if (player != null) doubleArrayOf(player.x, player.y, player.z) else doubleArrayOf(0.0, 64.0, 0.0)
    }

    private fun defaultDimension(): String {
        val player = Minecraft.getInstance().player
        return if (player != null) WaypointsHud.currentDimension(player) else "minecraft:overworld"
    }

    private fun formatCoord(value: Double): String {
        if (value == floor(value) && !value.isInfinite() && !value.isNaN()) {
            return value.toLong().toString()
        }
        return value.toString()
    }

    private fun enabledLabel(): Component =
        Component.translatable("waypoints.form.enabled").append(": ")
            .append(Component.translatable(if (enabled) "waypoints.enabled" else "waypoints.disabled"))

    private fun toggleEnabled() {
        enabled = !enabled
        enabledButton.message = enabledLabel()
    }

    private fun parseCoord(box: EditBox): Double? = box.value.trim().toDoubleOrNull()

    private fun isValid(): Boolean {
        if (nameBox.value.isBlank()) return false
        if (parseCoord(xBox) == null) return false
        if (parseCoord(yBox) == null) return false
        if (parseCoord(zBox) == null) return false
        if (dimensionBox.value.isBlank()) return false
        return true
    }

    private fun updateDoneState() {
        if (this::doneButton.isInitialized) {
            doneButton.active = isValid()
        }
    }

    private fun submit() {
        if (!isValid()) return
        val name = nameBox.value.trim()
        val x = parseCoord(xBox) ?: return
        val y = parseCoord(yBox) ?: return
        val z = parseCoord(zBox) ?: return
        val dimension = dimensionBox.value.trim().ifEmpty { "minecraft:overworld" }
        val updated = Waypoint(name, x, y, z, dimension, selectedColor, enabled, existing?.death ?: false)

        val manager = WaypointManager.getInstance()
        if (existing != null) {
            manager.replace(existing, updated)
        } else {
            manager.add(updated)
        }
        minecraft.gui.setScreen(parent)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        val mx = event.x().toInt()
        val my = event.y().toInt()
        for (swatch in swatchRects) {
            if (swatch.contains(mx, my)) {
                selectedColor = swatch.color
                return true
            }
        }
        return super.mouseClicked(event, doubleClick)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, delta)

        val formWidth = 240
        val left = width / 2 - formWidth / 2
        val titleText = title.string
        graphics.text(
            font,
            ImperiumFonts.semibold(titleText),
            width / 2 - ImperiumFonts.width(font, titleText, ImperiumFonts.BARLOW_SEMIBOLD) / 2,
            20,
            Theme.OVERLAY_TEXT,
            false
        )

        // Field labels
        val labelColor = Theme.TEXT_SECONDARY
        val nameY = nameBox.y - 10
        graphics.text(font, Component.translatable("waypoints.add.name"), left, nameY, labelColor)

        val coordY = xBox.y - 10
        val gap = 4
        val fieldW = (formWidth - gap * 2) / 3
        graphics.text(font, Component.translatable("waypoints.form.x"), left, coordY, labelColor)
        graphics.text(font, Component.translatable("waypoints.form.y"), left + fieldW + gap, coordY, labelColor)
        graphics.text(font, Component.translatable("waypoints.form.z"), left + (fieldW + gap) * 2, coordY, labelColor)

        val dimY = dimensionBox.y - 10
        graphics.text(font, Component.translatable("waypoints.form.dimension"), left, dimY, labelColor)

        // Color label + swatches
        if (swatchRects.isNotEmpty()) {
            val labelY = swatchRects[0].y - 10
            graphics.text(font, Component.translatable("waypoints.form.color"), left, labelY, labelColor)
            for (swatch in swatchRects) {
                val selected = swatch.color == selectedColor
                val border = if (selected) Theme.ACCENT_HOT else Theme.BORDER
                graphics.fill(swatch.x - 1, swatch.y - 1, swatch.x + swatch.size + 1, swatch.y + swatch.size + 1, border)
                graphics.fill(swatch.x, swatch.y, swatch.x + swatch.size, swatch.y + swatch.size, 0xFF000000.toInt() or swatch.color)
                if (selected) {
                    // inner highlight to make selection obvious
                    graphics.fill(swatch.x + 2, swatch.y + 2, swatch.x + swatch.size - 2, swatch.y + swatch.size - 2, 0xFF000000.toInt() or swatch.color)
                }
            }
        }
    }

    private data class SwatchRect(val x: Int, val y: Int, val w: Int, val size: Int, val color: Int) {
        fun contains(mx: Int, my: Int): Boolean = mx >= x && mx < x + w && my >= y && my < y + size
    }
}
