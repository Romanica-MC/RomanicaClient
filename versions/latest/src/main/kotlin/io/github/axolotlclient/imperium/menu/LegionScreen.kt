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

package io.github.axolotlclient.imperium.menu

import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.jetbrains.annotations.VisibleForTesting

/**
 * A dedicated page inside the Imperium shell that displays the player's current legion
 * information from [LegionStateRegistry]. When a legion state is known, it renders the
 * legion's name, level, online/total members, power, and the known member list. When
 * no legion state is known (not on Romanica, not in a legion, or before the server
 * pushes), it shows an honest empty state such as "Not in a legion".
 *
 * The view reflects pushes that arrive while it is open, reading from
 * [LegionStateRegistry.get()] only — no second state store or new channel.
 *
 * Styled with Imperium theme tokens; all text comes from lang keys present in the
 * four locales.
 */
class LegionScreen @VisibleForTesting constructor(
	private val parent: Screen?
) : Screen(Component.translatable("imperium.legion.title")) {

	private var lastState: io.github.axolotlclient.imperium.LegionStateRegistry.LegionState? = null

	override fun init() {
		// Read the current state once on init
		lastState = io.github.axolotlclient.imperium.LegionStateRegistry.get()
	}

	// ── layout ──────────────────────────────────────────────────────────────

	private val TITLE_H = 22
	private val PADDING = 8
	private val LINE_H = 16

	override fun resize(width: Int, height: Int) {
		super.resize(width, height)
		lastState = io.github.axolotlclient.imperium.LegionStateRegistry.get()
	}

	// ── rendering ──────────────────────────────────────────────────────────

	private val EMPTY_STATE_MESSAGE = "imperium.legion.empty"

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		val ctx = graphics as net.minecraft.client.gui.GuiGraphics

		// Background dim
		Theme.roundRect(graphics, 0, 0, width, height, Theme.SURFACE, 0f)

		// Sidebar layer (full width of the screen dim, matching ImperiumMenuScreen)
		graphics.fill(0, 0, V3_SIDEBAR_W, height, Theme.LAYER)

		// Main content area (right of the sidebar)
		val contentX = V3_SIDEBAR_W
		val contentY = 30
		val contentW = width - V3_SIDEBAR_W
		val contentH = height - contentY - 30

		// Title
		graphics.text(font, Component.translatable("imperium.legion.title"), contentX + 10, contentY + 10, Theme.TEXT, false)

		// Draw legion info or empty state
		val yStart = contentY + TITLE_H + PADDING

		when (lastState) {
			is io.github.axolotlclient.imperium.LegionStateRegistry.LegionState() -> {
				// ── Legion known ──────────────────────────────────────────────
				val ls = lastState
				val nameY = yStart
				graphics.text(font, Component.translatable("imperium.legion.name", ls.name()).string, contentX + PADDING, nameY, Theme.TEXT, false)

				val levelY = nameY + LINE_H
				graphics.text(font, Component.translatable("imperium.legion.level", ls.level()).string, contentX + PADDING, levelY, Theme.TEXT, false)

				val membersY = levelY + LINE_H
				val onlineTotalKey = "imperium.legion.online_total"
				graphics.text(font, Component.translatable(onlineTotalKey, ls.onlineMembers(), ls.totalMembers()).string, contentX + PADDING, membersY, Theme.TEXT, false)

				val powerY = membersY + LINE_H
				val powerKey = "imperium.legion.power"
				graphics.text(font, Component.translatable(powerKey, ls.power()).string, contentX + PADDING, powerY, Theme.TEXT, false)

				// Member list header
				val memberListY = powerY + LINE_H
				graphics.text(font, Component.translatable("imperium.legion.members").string, contentX + PADDING, memberListY, Theme.TEXT_SECONDARY, false)

				// Member names - show up to 5 known members
				val memberNames = ls.memberNames()
				val maxMembersToShow = 5
				var y = memberListY + LINE_H
				for (name in memberNames.take(maxMembersToShow)) {
					graphics.text(font, Component.translatable("imperium.legion.member", name).string, contentX + PADDING + 8, y, Theme.TEXT, false)
					y += LINE_H
				}
				if (memberNames.size > maxMembersToShow) {
					graphics.text(font, Component.translatable("imperium.legion.more_members", memberNames.size - maxMembersToShow).string, contentX + PADDING + 8, y, Theme.TEXT_SECONDARY, false)
				}
			}
			else -> {
				// ── Empty state: not in a legion ────────────────────────────
				val emptyY = yStart + LINE_H
				graphics.text(font, Component.translatable(EMPTY_STATE_MESSAGE).string, contentX + PADDING, emptyY, Theme.TEXT_SECONDARY, false)
			}
		}

		// Back button
		val backLabel = Component.translatable("imperium.legion.back").string
		val backW = ImperiumFonts.width(font, backLabel, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		val backX = contentX + PADDING
		val backY = contentY + contentH - 30
		addRenderableWidget(
			Button.builder(Component.translatable("imperium.legion.back")) { minecraft!!.gui.setScreen(parent) }
				.bounds(backX, backY, backW, 20).build()
		)
	}
}
