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

import io.github.axolotlclient.api.SimpleTextInputScreen
import io.github.axolotlclient.modules.hud.gui.hud.simple.WaypointsHud
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ObjectSelectionList
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Waypoint management screen (Alpine "waypoints" module, parity spec M2): lists every
 * waypoint with its coordinates and dimension, lets the player delete, enable/disable
 * (double-click or button) and add a new waypoint at the current position.
 */
class WaypointsScreen(internal val parentScreen: Screen?) :
	Screen(Component.translatable("waypoints.screen.title")) {

	private var list: WaypointListWidget? = null

	override fun init() {
		val list = addRenderableWidget(
			WaypointListWidget(this, minecraft, width, height, 40, height - 40, 34)
		)
		this.list = list
		list.populate()

		addRenderableWidget(
			Button.builder(Component.translatable("waypoints.add")) {
				minecraft.gui.setScreen(
					SimpleTextInputScreen(
						this,
						Component.translatable("waypoints.add.title"),
						Component.translatable("waypoints.add.name")
					) { name ->
						WaypointsHud.addWaypointAtCurrentPosition(name)
						refresh()
					}
				)
			}.bounds(width / 2 - 155, height - 28, 150, 20).build()
		)

		addRenderableWidget(
			Button.builder(CommonComponents.GUI_DONE) { minecraft.gui.setScreen(parentScreen) }
				.bounds(width / 2 + 5, height - 28, 150, 20).build()
		)
	}

	fun refresh() {
		val l = list ?: return
		val selected = l.selected?.waypoint
		l.clearEntriesPublic()
		l.populate()
		// best-effort reselect by identity
		if (selected != null) {
			for (i in 0 until l.itemCountPublic()) {
				val entry = l.entryAtPublic(i)
				if (entry.waypoint === selected) {
					l.setSelected(entry)
					break
				}
			}
		}
	}

	fun openEdit(waypoint: Waypoint) {
		minecraft.gui.setScreen(WaypointEditScreen(parentScreen, waypoint))
	}

	fun waypointEntries(): List<WaypointEntry> {
		val l = list ?: return emptyList()
		val out = ArrayList<WaypointEntry>()
		for (i in 0 until l.itemCountPublic()) out.add(l.entryAtPublic(i))
		return out
	}

	fun toggleVisibility(waypoint: Waypoint) {
		WaypointManager.getInstance().replace(waypoint, waypoint.withEnabled(!waypoint.enabled))
		refresh()
	}

	fun deleteWaypoint(waypoint: Waypoint) {
		WaypointManager.getInstance().remove(waypoint)
		refresh()
	}

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)
		graphics.centeredText(font, title, width / 2, 20, -1)
	}

	private class WaypointListWidget(
		val screen: WaypointsScreen, client: Minecraft, width: Int, height: Int, top: Int, bottom: Int,
		entryHeight: Int
	) : ObjectSelectionList<WaypointEntry>(client, width, bottom - top, top, entryHeight) {

		fun populate() {
			WaypointManager.getInstance().waypoints.forEach { waypoint -> addEntry(WaypointEntry(screen, waypoint)) }
		}

		fun clearEntriesPublic() {
			clearEntries()
		}

		fun itemCountPublic(): Int = children().size

		fun entryAtPublic(index: Int): WaypointEntry = children()[index]

		override fun getRowWidth(): Int = super.getRowWidth() + 100

		override fun isFocused(): Boolean = screen.focused == this
	}

	class WaypointEntry(private val screen: WaypointsScreen, val waypoint: Waypoint) :
		ObjectSelectionList.Entry<WaypointEntry>() {

		private val client = Minecraft.getInstance()

		override fun getNarration(): Component = Component.literal(waypoint.name)

		override fun extractContent(
			graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, tickDelta: Float
		) {
			val x = contentX
			val y = contentY
			val right = x + contentWidth

			// color swatch
			graphics.fill(x, y + 2, x + 8, y + 10, 0xFF000000.toInt() or waypoint.color)
			graphics.fill(x + 1, y + 3, x + 7, y + 9, waypoint.color)

			// action buttons (right-aligned): visibility, edit, delete
			val deleteLabel = Component.translatable("waypoints.delete").getString()
			val editLabel = Component.translatable("waypoints.edit").getString()
			val visLabel = Component.translatable(if (waypoint.enabled) "waypoints.hide" else "waypoints.show").getString()

			val deleteW = client.font.width(deleteLabel) + 6
			val editW = client.font.width(editLabel) + 6
			val visW = client.font.width(visLabel) + 6
			val gap = 4
			val buttonsY = y + 2
			val deleteX = right - deleteW
			val editX = deleteX - gap - editW
			val visX = editX - gap - visW

			drawAction(graphics, visLabel, visX, buttonsY, visW, hovered && isOver(mouseX, mouseY, visX, buttonsY, visW, ACTION_H),
				if (waypoint.enabled) 0xFF55AA55.toInt() else 0xFF777777.toInt())
			drawAction(graphics, editLabel, editX, buttonsY, editW, hovered && isOver(mouseX, mouseY, editX, buttonsY, editW, ACTION_H),
				0xFFAAAAAA.toInt())
			drawAction(graphics, deleteLabel, deleteX, buttonsY, deleteW, hovered && isOver(mouseX, mouseY, deleteX, buttonsY, deleteW, ACTION_H),
				0xFFFF7777.toInt())

			val nameX = x + 14
			val nameColor = if (waypoint.enabled) waypoint.color else dimColor(waypoint.color)
			val maxNameW = (visX - gap - nameX).coerceAtLeast(20)
			graphics.text(client.font, trimToWidth(waypoint.name, maxNameW), nameX, y + 2, nameColor)

			val coords = "${floor(waypoint.x).toInt()} / ${floor(waypoint.y).toInt()} / ${floor(waypoint.z).toInt()}"
			val dimension = waypoint.dimension.removePrefix("minecraft:")
			val distanceText = distanceLabel()
			val details = "$coords  ($dimension)  ·  $distanceText"
			val maxDetailsW = (right - nameX).coerceAtLeast(20)
			graphics.text(client.font, trimToWidth(details, maxDetailsW), nameX, y + 14, 0xFFAAAAAA.toInt())
		}

		override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
			val x = contentX
			val right = x + contentWidth
			val buttonsY = contentY + 2

			val deleteLabel = Component.translatable("waypoints.delete").getString()
			val editLabel = Component.translatable("waypoints.edit").getString()
			val visLabel = Component.translatable(if (waypoint.enabled) "waypoints.hide" else "waypoints.show").getString()

			val deleteW = client.font.width(deleteLabel) + 6
			val editW = client.font.width(editLabel) + 6
			val visW = client.font.width(visLabel) + 6
			val gap = 4
			val deleteX = right - deleteW
			val editX = deleteX - gap - editW
			val visX = editX - gap - visW

			val mx = event.x().toInt()
			val my = event.y().toInt()
			if (isOver(mx, my, visX, buttonsY, visW, ACTION_H)) {
				screen.toggleVisibility(waypoint)
				return true
			}
			if (isOver(mx, my, editX, buttonsY, editW, ACTION_H)) {
				screen.openEdit(waypoint)
				return true
			}
			if (isOver(mx, my, deleteX, buttonsY, deleteW, ACTION_H)) {
				screen.deleteWaypoint(waypoint)
				return true
			}

			screen.list?.setSelected(this)
			if (doubleClick) {
				screen.toggleVisibility(waypoint)
			}
			return false
		}

		fun distanceText(): String = distanceLabel()

		fun coordsText(): String = "${floor(waypoint.x).toInt()} / ${floor(waypoint.y).toInt()} / ${floor(waypoint.z).toInt()}"

		private fun distanceLabel(): String {
			val player = client.player ?: return "—"
			val level = player.level() ?: return "—"
			val playerDim = level.dimension().identifier().toString()
			if (playerDim != waypoint.dimension) return "—"
			val dx = waypoint.x - player.x
			val dy = waypoint.y - player.y
			val dz = waypoint.z - player.z
			return WaypointsHud.formatDistance(sqrt(dx * dx + dy * dy + dz * dz))
		}

		private fun trimToWidth(text: String, maxWidth: Int): String {
			if (client.font.width(text) <= maxWidth) return text
			val ellipsis = "..."
			var end = text.length
			while (end > 0 && client.font.width(text.substring(0, end)) + client.font.width(ellipsis) > maxWidth) end--
			return text.substring(0, end) + ellipsis
		}

		private fun drawAction(
			graphics: GuiGraphicsExtractor, label: String, ax: Int, ay: Int, aw: Int, hovered: Boolean, color: Int
		) {
			val bg = if (hovered) 0x44FFFFFF else 0x22000000
			graphics.fill(ax, ay, ax + aw, ay + ACTION_H, bg)
			graphics.text(client.font, label, ax + 3, ay + 3, if (hovered) 0xFFFFFFFF.toInt() else color)
		}

		private fun isOver(mx: Int, my: Int, ax: Int, ay: Int, aw: Int, ah: Int): Boolean =
			mx >= ax && mx < ax + aw && my >= ay && my < ay + ah

		private fun dimColor(color: Int): Int {
			val r = ((color shr 16) and 0xFF) / 2
			val g = ((color shr 8) and 0xFF) / 2
			val b = (color and 0xFF) / 2
			return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
		}

		companion object {
			private const val ACTION_H = 14
		}
	}
}
