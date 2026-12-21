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

package io.github.axolotlclient.imperium

import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * The one-time "Read before enabling" dialog for gated automation (spec #10 §3):
 * shown when the player tries to enable auto_fish/auto_click on a server whose rules
 * they have not acknowledged yet ([AfkAcknowledgement]). All text comes from lang
 * keys; Accept persists the acknowledgement for the current server and runs the
 * pending enable, Cancel (and Esc) just closes — the module stays locked.
 */
class AfkAcknowledgementScreen(private val parent: Screen?, private val onAccept: Runnable) :
	Screen(Component.translatable(TITLE_KEY)) {

	private var bodyLines: List<String> = emptyList()

	override fun init() {
		bodyLines = Component.translatable(BODY_KEY).string.split("\n")
		val buttonY = height / 2 + 56
		val acceptX = width / 2 - 105
		addRenderableWidget(
			Button.builder(Component.translatable(ACCEPT_KEY)) { accept() }
				.bounds(acceptX, buttonY, 100, 20).build()
		)
		addRenderableWidget(
			Button.builder(Component.translatable(CANCEL_KEY)) { onClose() }
				.bounds(width / 2 + 5, buttonY, 100, 20).build()
		)
	}

	override fun extractRenderState(graphics: GuiGraphicsExtractor) {
    val mouseX = graphics.mouseX()
    val mouseY = graphics.mouseY()
    val delta = graphics.partialTicks()
		super.extractRenderState(graphics)
		Theme.roundRect(graphics, 0, 0, width, height, Theme.OVERLAY_SHADOW, 0f)

		val titleText = title.string
		graphics.text(font, titleText, width / 2 - font.width(titleText) / 2, height / 2 - 78, Theme.OVERLAY_TEXT, false)

		var y = height / 2 - 52
		for (line in bodyLines) {
			graphics.text(font, line, width / 2 - font.width(line) / 2, y, Theme.OVERLAY_TEXT_SECONDARY, false)
			y += 12
		}
	}

	/** Accept path without screen switching (the gametest seam): persist + run the enable. */
	fun performAccept() {
		AfkAcknowledgement.acknowledgeCurrentServer()
		onAccept.run()
	}

	private fun accept() {
		performAccept()
		onClose()
	}

	override fun onClose() {
		minecraft!!.gui.setScreen(parent)
	}

	companion object {
		const val TITLE_KEY = "imperiumclient.ack.title"
		const val BODY_KEY = "imperiumclient.ack.body"
		const val ACCEPT_KEY = "imperiumclient.ack.accept"
		const val CANCEL_KEY = "imperiumclient.ack.cancel"

		/** Opens the dialog over [parent] (null = back to the game on close). */
		@JvmStatic
		fun show(parent: Screen?, onAccept: Runnable) {
			Minecraft.getInstance().gui.setScreen(AfkAcknowledgementScreen(parent, onAccept))
		}
	}
}
