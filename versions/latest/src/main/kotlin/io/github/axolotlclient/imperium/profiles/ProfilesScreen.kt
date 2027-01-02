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

package io.github.axolotlclient.imperium.profiles

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory
import io.github.axolotlclient.AxolotlClientConfig.impl.util.ConfigStyles
import io.github.axolotlclient.AxolotlClientConfigCommon
import io.github.axolotlclient.bridge.render.AxoRenderContext
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen
import io.github.axolotlclient.config.profiles.Profiles
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth

class ImperiumProfilesScreen(private val parent: Screen?) :
	Screen(Component.translatable("imperium.profiles.title")) {

	private val minecraft: Minecraft = Minecraft.getInstance()
	private val haL = com.mojang.blaze3d.systems.RenderSystem

	// Imperium theme tokens
	private val bg = Theme.SURFACE
	private val cardBg = Theme.CARD_BG
	private val cardHoverBg = Theme.CARD_HOVER_BG
	private val cardBorder = Theme.CARD_BORDER
	private val textColor = Theme.TEXT
	private val muted = Theme.TEXT_DISABLED
	private val accent = Theme.TEXT_ACCENT
	private val accentSoft = Theme.ACCENT_SOFT
	private val blockedTag = Theme.BLOCKED_TAG

	// Profile operations
	private var profilesList: List<Profiles.Profile> = emptyList()
	private var currentProfile: Profiles.Profile? = null
	private var selectedProfile: Profiles.Profile? = null

	override fun init() {
		reload()
	}

	fun reload() {
		profilesList = Profiles.getInstance().iterateAvailable().toList()
		currentProfile = Profiles.getInstance().getCurrent()
		selectedProfile = currentProfile
	}

	override fun repositionElements() {
		// Layout handled by Imperium layout system
	}

	override fun onClose() {
		Profiles.getInstance().saveProfiles()
		minecraft.gui.setScreen(parent)
	}

	override fun recreate(): Screen {
		return ImperiumProfilesScreen(RecreatableScreen.tryRecreate(parent))
	}

	// ── UI State ──────────────────────────────────────────────────────────────

	private val showCreate = false
	private val showImport = false
	private val showDeleteConfirmation = false
	private val deleteProfile: Profiles.Profile? = null

	// ── Rendering ────────────────────────────────────────────────────────────

	override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		// Imperium background
		graphics.fill(0, 0, width, height, bg)

		// Sidebar
		graphics.fill(0, 0, 270, height, Theme.LAYER)
		graphics.fill(270, 0, 271, height, Theme.COMPONENT)

		// Header
		if (carved()) {
			CarvedTheme.carvedPanel(graphics, 8, 8, 254, height - 16)
			CarvedTheme.engravedCaps(
				graphics, font, Component.translatable("imperium.profiles.title").string,
				18, 18, CarvedTheme.BRONZE_LIGHT
			)
		} else {
			graphics.fill(8, 8, 262, 32, Theme.SURFACE)
			graphics.fill(8, 8, 4, 32, Theme.COMPONENT)
			graphics.text(font, Component.translatable("imperium.profiles.title"), 18, 22, textColor, false)
		}

		// Content area
		val contentX = 280
		val contentW = width - 280 - 10
		val contentY = 8
		val contentH = height - 16

		graphics.enableScissor(contentX, contentY, contentX + contentW, contentY + contentH)
		extractProfilesBackground(graphics, contentX, contentY, contentW, contentH, mouseX, mouseY)
		graphics.disableScissor()
	}

	private fun extractProfilesBackground(
		graphics: GuiGraphicsExtractor,
		x: Int,
		y: Int,
		w: Int,
		h: Int,
		mouseX: Int,
		mouseY: Int
	) {
		// Card list area
		graphics.fill(x, y, w, h, cardBg)

		// Draw profiles as cards
		val columns = max(1, (w - 10) / (140 + 8))
		val cardW = (w - 8 * (columns - 1)) / columns
		val cardH = 100

		for (i in profilesList.indices) {
			val profile = profilesList[i]
			val col = i % columns
			val row = i / columns
			val cx = x + 4 + col * (cardW + 8)
			val cy = y + 4 + row * (cardH + 8)

			// Card background
            val isCurrent = profile == currentProfile
			val cardBgColor = if (isCurrent) Theme.CARD_ON_BG else cardBg
			val borderColor = if (isCurrent) Theme.ACCENT_SOFT else cardBorder

			graphics.fill(cx, cy, cardW, cardH, cardBgColor)
			graphics.fillOutline(cx, cy, cardW, cardH, borderColor, 4f)

			// Profile name
			graphics.text(
				font,
				font.plainSubstrByWidth(profile.name(), cardW - 16),
				cx + 8, cy + 8,
				if (isCurrent) accent else textColor,
				false
			)

			// Profile status indicator
			val statusText = if (profile == currentProfile) {
				Component.translatable("imperium.profiles.current").string
			} else {
				"" // or "Select"
			}
			graphics.text(
				font,
				statusText,
				cx + 8, cy + 28,
				muted,
				false
			)

			// Buttons (simplified - would need proper Imperium button styling)
			// In a full implementation, these would be ImperiumButton instances
		}

		graphics.disableScissor()
	}

	// ── Input ────────────────────────────────────────────────────────────────

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		// Handle profile selection and button clicks
		return super.mouseClicked(event, doubleClick)
	}

	override fun keyPressed(key: Int, scancode: Int, flags: Int): Boolean {
		if (key == 256) { // ESC
			onClose()
			return true
		}
		return super.keyPressed(key, scancode, flags)
	}

	// ── Helper ──────────────────────────────────────────────────────────────

	private fun carved(): Boolean =
		AxolotlClient.config().menuTheme.get() == AxolotlClientConfigCommon.MenuTheme.CARVED

	// ── Companion object with translatable keys ────────────────────────────

	companion object {
		private val PROFILES_TITLE: Component = Component.translatable("imperium.profiles.title")
		private val CURRENT_TEXT: Component = Component.translatable("imperium.profiles.current")
		private val SELECT_TEXT: Component = Component.translatable("imperium.profiles.select")

		// Button labels (would use ImperiumButton in full implementation)
		val EXPORT_BUTTON_TITLE: Component = Component.translatable("imperium.profiles.export")
		val LOAD_BUTTON_TITLE: Component = Component.translatable("imperium.profiles.load")
		val DUPLICATE_BUTTON_TITLE: Component = Component.translatable("imperium.profiles.duplicate")
		val REMOVE_BUTTON_TITLE: Component = Component.translatable("imperium.profiles.remove")
		val NEW_BUTTON_TITLE: Component = Component.translatable("imperium.profiles.new")
		val IMPORT_BUTTON_TITLE: Component = Component.translatable("imperium.profiles.import")
		val DUPLICATE_CONFIRM: Component = Component.translatable("imperium.profiles.duplicate.confirm")
		val REMOVE_CONFIRM: Component = Component.translatable("imperium.profiles.remove.confirm")
	}
}