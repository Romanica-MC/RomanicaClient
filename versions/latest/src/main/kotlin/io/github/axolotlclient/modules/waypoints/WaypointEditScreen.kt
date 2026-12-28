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

/**
 * Small edit form for a waypoint (name, coordinates, color, visibility). Opened from the
 * per-row edit action on the waypoints list.
 */
class WaypointEditScreen(
	private val grandParent: Screen?,
	private val original: Waypoint,
) : Screen(Component.translatable("waypoints.edit.title")) {

	private lateinit var nameBox: EditBox
	private lateinit var xBox: EditBox
	private lateinit var yBox: EditBox
	private lateinit var zBox: EditBox
	private var color: Int = original.color
	private var enabled: Boolean = original.enabled

	override fun init() {
		val center = width / 2
		val fieldW = 200
		val left = center - fieldW / 2

		nameBox = addRenderableWidget(EditBox(font, left, 55, fieldW, 20, Component.translatable("waypoints.add.name")))
		nameBox.value = original.name
		nameBox.setMaxLength(64)

		val coordW = 62
		val gap = 7
		xBox = addRenderableWidget(EditBox(font, left, 95, coordW, 20, Component.translatable("waypoints.edit.x")))
		yBox = addRenderableWidget(EditBox(font, left + coordW + gap, 95, coordW, 20, Component.translatable("waypoints.edit.y")))
		zBox = addRenderableWidget(EditBox(font, left + (coordW + gap) * 2, 95, coordW, 20, Component.translatable("waypoints.edit.z")))
		xBox.setMaxLength(32)
		yBox.setMaxLength(32)
		zBox.setMaxLength(32)
		xBox.value = formatCoord(original.x)
		yBox.value = formatCoord(original.y)
		zBox.value = formatCoord(original.z)

		addRenderableWidget(
			Button.builder(Component.translatable("waypoints.edit.use_current")) {
				val player = minecraft.player ?: return@builder
				xBox.value = formatCoord(player.x)
				yBox.value = formatCoord(player.y)
				zBox.value = formatCoord(player.z)
			}.bounds(left, 125, fieldW, 20).build()
		)

		addRenderableWidget(
			Button.builder(colorLabel()) { button ->
				color = nextPaletteColor(color)
				button.message = colorLabel()
			}.bounds(left, 155, 97, 20).build()
		)

		addRenderableWidget(
			Button.builder(visibilityLabel()) { button ->
				enabled = !enabled
				button.message = visibilityLabel()
			}.bounds(left + 103, 155, 97, 20).build()
		)

		addRenderableWidget(
			Button.builder(CommonComponents.GUI_CANCEL) { minecraft.gui.setScreen(WaypointsScreen(grandParent)) }
				.bounds(center - 155, height - 28, 150, 20).build()
		)
		addRenderableWidget(
			Button.builder(CommonComponents.GUI_DONE) { save() }
				.bounds(center + 5, height - 28, 150, 20).build()
		)
	}

	private fun save() {
		val name = nameBox.value.trim().ifEmpty { original.name }
		val x = parseCoord(xBox.value, original.x)
		val y = parseCoord(yBox.value, original.y)
		val z = parseCoord(zBox.value, original.z)
		WaypointManager.getInstance().replace(original, Waypoint(name, x, y, z, original.dimension, color, enabled, original.death))
		minecraft.gui.setScreen(WaypointsScreen(grandParent))
	}

	private fun colorLabel(): Component =
		Component.translatable("waypoints.edit.color")

	private fun visibilityLabel(): Component =
		Component.translatable(if (enabled) "waypoints.enabled" else "waypoints.disabled")

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)
		val center = width / 2
		val left = center - 100
		graphics.centeredText(font, title, center, 20, -1)
		graphics.text(font, Component.translatable("waypoints.add.name"), left, 44, 0xFFAAAAAA.toInt())
		graphics.text(font, Component.translatable("waypoints.edit.coordinates"), left, 84, 0xFFAAAAAA.toInt())

		// color swatch next to the color button
		val swatchX = left + 84
		val swatchY = 160
		graphics.fill(swatchX - 1, swatchY - 1, swatchX + 11, swatchY + 11, 0xFF000000.toInt())
		graphics.fill(swatchX, swatchY, swatchX + 10, swatchY + 10, 0xFF000000.toInt() or color)
	}

	companion object {
		private val PALETTE = intArrayOf(
			0xFF55FF55.toInt(), 0xFF55FFFF.toInt(), 0xFFFFFF55.toInt(), 0xFFFFAA00.toInt(),
			0xFFAA55FF.toInt(), 0xFF55AAFF.toInt(), 0xFFFF55AA.toInt(), 0xFFAAFF55.toInt(),
			0xFFFFFFFF.toInt(), 0xFFFF5555.toInt()
		)

		private fun nextPaletteColor(current: Int): Int {
			val idx = PALETTE.indexOfFirst { it == current || (it and 0xFFFFFF) == (current and 0xFFFFFF) }
			return PALETTE[(if (idx < 0) 0 else idx + 1) % PALETTE.size]
		}

		private fun formatCoord(value: Double): String {
			val l = value.toLong()
			return if (value == l.toDouble()) l.toString() else value.toString()
		}

		private fun parseCoord(text: String, fallback: Double): Double = text.trim().toDoubleOrNull() ?: fallback
	}
}
