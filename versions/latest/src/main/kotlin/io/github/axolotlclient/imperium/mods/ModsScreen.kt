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

package io.github.axolotlclient.imperium.mods

import kotlin.math.max
import kotlin.math.min
import java.nio.file.Path

import net.fabricmc.loader.api.FabricLoader
import com.mojang.blaze3d.platform.NativeImage
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import io.github.axolotlclient.util.notifications.Notifications
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.util.Mth
import org.jetbrains.annotations.VisibleForTesting

/**
 * Mods page in the Imperium shell: lists every mod loaded by the Fabric mod loader, with its
 * icon, name, version and authors. Reads only the loader's metadata; no state is mutated.
 */
class ModsScreen @JvmOverloads constructor(private val parent: Screen?) :
	Screen(Component.translatable("imperium.mods.title")) {

	private var scroll = 0.0
	private var titleText = ""
	private var backLabel = ""
	private var backBounds = IntArray(4)

	private var bannerTitle = ""
	private var bannerGuide = ""
	private var folderButtonLabel = ""
	private var problemText = ""
	private var bannerLayout: ModsBannerLayout? = null

	private var loadedMods: List<ModInfo> = emptyList()
	private var cards: List<Card> = emptyList()
	private var problems: List<ModProblem> = emptyList()
	private var lastToastTitle: String? = null
	private var lastToastDesc: String? = null

	override fun init() {
		super.init()
		titleText = title.string
		backLabel = Component.translatable("imperium.mods.back").string
		bannerTitle = Component.translatable(ModsBannerText.TITLE).string
		bannerGuide = Component.translatable(ModsBannerText.GUIDE).string
		folderButtonLabel = Component.translatable(ModsBannerText.OPEN_FOLDER).string
		val backW = ImperiumFonts.width(font, backLabel, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		backBounds = intArrayOf(INSET, HEADER_H / 2 - 9, backW, 18)
		rebuild()
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	override fun resize(width: Int, height: Int) {
		super.resize(width, height)
		if (bannerTitle.isNotEmpty()) layoutContent()
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		super.extractRenderState(graphics, mouseX, mouseY, delta)

		Theme.roundRect(graphics, 0, 0, width, height, Theme.OVERLAY_SHADOW, 0f)

		graphics.text(
			font, ImperiumFonts.semibold(titleText),
			width / 2 - ImperiumFonts.width(font, titleText, ImperiumFonts.BARLOW_SEMIBOLD) / 2,
			HEADER_H / 2 - 5, Theme.OVERLAY_TEXT, false,
		)

		drawPill(graphics, backBounds, backLabel, mouseX, mouseY)

		val top = HEADER_H + 4
		val bottom = height - FOOTER_H
		graphics.enableScissor(0, top, width, bottom)
		drawBanner(graphics, mouseX, mouseY, top, bottom)
		for (card in cards) {
			val y = card.y - scroll.toInt()
			if (y + card.height < top || y > bottom) continue
			drawCard(graphics, card, y, mouseX, mouseY)
		}
		graphics.disableScissor()
		drawScrollbar(graphics, top, bottom)
	}

	private fun drawBanner(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, clipTop: Int, clipBottom: Int) {
		val layout = bannerLayout ?: return
		val scrollPx = scroll.toInt()
		val y = layout.y - scrollPx
		if (y + layout.height <= clipTop || y >= clipBottom) return

		Theme.roundRect(graphics, layout.x, y, layout.width, layout.height, Theme.CARD_BG, 6f)
		Theme.roundOutline(graphics, layout.x, y, layout.width, layout.height, Theme.CARD_BORDER, 6f)

		val title = ImperiumFonts.truncate(font, bannerTitle, layout.titleMaxWidth, ImperiumFonts.BARLOW_SEMIBOLD)
		graphics.text(
			font, ImperiumFonts.semibold(title),
			layout.titleX, y + (layout.titleY - layout.y), Theme.OVERLAY_TEXT, false,
		)
		val guide = ImperiumFonts.truncate(font, bannerGuide, layout.guideMaxWidth, ImperiumFonts.BARLOW)
		graphics.text(
			font, ImperiumFonts.label(guide),
			layout.guideX, y + (layout.guideY - layout.y), Theme.TEXT_SECONDARY, false,
		)

		val bx = layout.buttonX
		val by = y + (layout.buttonY - layout.y)
		val hovered = mouseY >= clipTop && mouseY < clipBottom &&
			mouseX >= bx && mouseX < bx + layout.buttonW && mouseY >= by && mouseY < by + layout.buttonH
		Theme.roundRect(
			graphics, bx, by, layout.buttonW, layout.buttonH,
			if (hovered) Theme.OVERLAY_CONTROL_HOVER else Theme.OVERLAY_CONTROL, 9f,
		)
		Theme.roundOutline(graphics, bx, by, layout.buttonW, layout.buttonH, Theme.OVERLAY_BORDER, 9f)
		val label = ImperiumFonts.truncate(font, folderButtonLabel, layout.buttonW - 8, ImperiumFonts.BARLOW_SEMIBOLD)
		val labelW = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD)
		graphics.text(
			font, ImperiumFonts.semibold(label),
			bx + (layout.buttonW - labelW) / 2, by + 5, Theme.OVERLAY_TEXT, false,
		)

		val problem = ImperiumFonts.truncate(font, problemText, layout.problemMaxWidth, ImperiumFonts.BARLOW)
		graphics.text(
			font, ImperiumFonts.label(problem),
			layout.problemX, y + (layout.problemY - layout.y),
			if (problems.isEmpty()) Theme.TEXT_SECONDARY else Theme.ERROR, false,
		)
	}

	private fun drawPill(graphics: GuiGraphicsExtractor, bounds: IntArray, label: String, mouseX: Int, mouseY: Int) {
		val hovered = hit(bounds, mouseX, mouseY)
		Theme.roundRect(
			graphics, bounds[0], bounds[1], bounds[2], bounds[3],
			if (hovered) Theme.OVERLAY_CONTROL_HOVER else Theme.OVERLAY_CONTROL, 9f,
		)
		Theme.roundOutline(graphics, bounds[0], bounds[1], bounds[2], bounds[3], Theme.OVERLAY_BORDER, 9f)
		graphics.text(font, ImperiumFonts.semibold(label), bounds[0] + 8, bounds[1] + 5, Theme.OVERLAY_TEXT, false)
	}

	private fun drawCard(graphics: GuiGraphicsExtractor, card: Card, y: Int, mouseX: Int, mouseY: Int) {
		Theme.roundRect(graphics, card.x, y, card.w, card.height, Theme.CARD_BG, 6f)
		Theme.roundOutline(graphics, card.x, y, card.w, card.height, Theme.CARD_BORDER, 6f)

		// icon
		val iconSize = 32
		val iconX = card.x + 8
		val iconY = y + (card.height - iconSize) / 2
		val mod = loadedMods.getOrNull(card.index)
		val tex = mod?.icon
		if (tex != null) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, tex, iconX, iconY, 0f, 0f, iconSize, iconSize, iconSize, iconSize)
		} else {
			Theme.roundRect(graphics, iconX, iconY, iconSize, iconSize, Theme.LAYER, 6f)
		}

		val textX = iconX + iconSize + 8
		graphics.text(font, ImperiumFonts.semibold(card.title), textX, y + 7, Theme.OVERLAY_TEXT, false)

		var rowY = y + 7 + TITLE_H
		for (row in card.rows) {
			val left = ImperiumFonts.truncate(font, row.text, card.w - (textX - card.x) - 16, if (row.semibold) ImperiumFonts.BARLOW_SEMIBOLD else ImperiumFonts.BARLOW)
			graphics.text(
				font,
				if (row.semibold) ImperiumFonts.semibold(left) else ImperiumFonts.label(left),
				textX, rowY, row.color, false,
			)
			rowY += LINE_H
		}
	}

	private fun drawScrollbar(graphics: GuiGraphicsExtractor, top: Int, bottom: Int) {
		val max = maxScroll()
		if (max <= 0.0) return
		val track = bottom - top
		val thumbH = max(24, (track * track / (track + contentHeight())).toInt())
		val thumbY = top + ((track - thumbH) * (scroll / max)).toInt()
		Theme.roundRect(graphics, width - 4, thumbY, 3, thumbH, Theme.OVERLAY_TEXT_SECONDARY, 1.5f)
	}

	// ── data ────────────────────────────────────────────────────────────────────────────────

	private fun rebuild() {
		val containerMods = FabricLoader.getInstance().getAllMods()
		val built = ArrayList<ModInfo>(containerMods.size)
		val loadedRoots = HashSet<Path>()
		val loadedIds = HashSet<String>()
		for (container in containerMods) {
			val meta = container.metadata
			val authors = meta.authors.map { it.name }.filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Unknown" }
			val icon = loadIcon(container, meta)
			built.add(ModInfo(meta.id, meta.name, meta.version.friendlyString, authors, icon))
			for (root in container.rootPaths) loadedRoots.add(root.toAbsolutePath().normalize())
			loadedIds.add(meta.id)
			loadedIds.addAll(meta.provides)
		}
		built.sortBy { it.name.lowercase() }
		loadedMods = built
		problems = ModProblemScanner.scan(modsDirectory(), loadedRoots, loadedIds)
		problemText = problemSummary(problems.size)
		layoutContent()
	}

	private fun layoutContent() {
		val buttonW = ImperiumFonts.width(font, folderButtonLabel, ImperiumFonts.BARLOW_SEMIBOLD) + BUTTON_PAD_X * 2
		val countW = ImperiumFonts.width(font, problemText, ImperiumFonts.BARLOW)
		val banner = ModsBannerLayout.compute(cardX(), CONTENT_START_Y, cardW(), buttonW, countW)
		bannerLayout = banner

		// Build cards below the banner; the banner is the first row of the scrollable grid.
		val cardList = ArrayList<Card>(loadedMods.size)
		var y = banner.cardStartY
		for ((index, mod) in loadedMods.withIndex()) {
			val rows = ArrayList<Row>(2)
			rows.add(Row("Version: " + mod.version, null, Theme.OVERLAY_TEXT, 0, false))
			rows.add(Row(mod.authors, null, Theme.TEXT_SECONDARY, 0, false))
			val card = Card(mod.name, rows, cardX(), y, cardW(), index)
			cardList.add(card)
			y += card.height + ModsBannerLayout.CARD_GAP
		}
		cards = cardList
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	private fun modsDirectory(): Path =
		ModsFolder.modsDir(FabricLoader.getInstance().gameDir, System.getProperty(ModsFolder.MODS_FOLDER_PROPERTY))

	private fun problemSummary(count: Int): String = when (ModsBannerText.problemKey(count)) {
		ModsBannerText.PROBLEMS_NONE -> Component.translatable(ModsBannerText.PROBLEMS_NONE).string
		ModsBannerText.PROBLEMS_ONE -> Component.translatable(ModsBannerText.PROBLEMS_ONE).string
		else -> Component.translatable(ModsBannerText.PROBLEMS_MANY, count).string
	}

	private fun openModsFolder(): ModsFolder.Result {
		val dir = modsDirectory()
		val result = try {
			ModsFolderOpener.open(dir)
		} catch (_: Exception) {
			ModsFolder.Result.FAILED
		}
		return ModsFolder.notifyIfFailed(result, dir) { failedDir ->
			lastToastTitle = ModsBannerText.FOLDER_ERROR_TITLE
			lastToastDesc = ModsBannerText.FOLDER_ERROR_DESC
			try {
				Notifications.getInstance().addStatus(
					ModsBannerText.FOLDER_ERROR_TITLE,
					ModsBannerText.FOLDER_ERROR_DESC,
					failedDir.toAbsolutePath().normalize().toString(),
				)
			} catch (_: Exception) {
				// A toast failure must never take the screen down.
			}
		}
	}

	private fun loadIcon(container: net.fabricmc.loader.api.ModContainer, meta: net.fabricmc.loader.api.metadata.ModMetadata): Identifier? {
		return try {
			val iconPath = meta.getIconPath(32).orElse(meta.getIconPath(16).orElse(null)) ?: return null
			val path = container.findPath(iconPath).orElse(null) ?: return null
			val bytes = java.nio.file.Files.readAllBytes(path)
			val image = NativeImage.read(bytes)
			val id = Identifier.fromNamespaceAndPath("imperiumclient", "mod_icon_${meta.id}_${image.width}x${image.height}")
			val texture = DynamicTexture({ id.toString() }, image)
			Minecraft.getInstance().textureManager.register(id, texture)
			id
		} catch (e: Throwable) {
			null
		}
	}

	// ── geometry ────────────────────────────────────────────────────────────────────────────

	private fun cardX(): Int = (width - cardW()) / 2
	private fun cardW(): Int = min(520, width - INSET * 2 - 8)

	private fun contentHeight(): Int = bannerLayout?.contentHeight(lastCardBottom()) ?: 0

	private fun maxScroll(): Double =
		bannerLayout?.maxScroll(lastCardBottom(), height - HEADER_H - 4 - FOOTER_H) ?: 0.0

	private fun lastCardBottom(): Int? = cards.lastOrNull()?.let { it.y + it.height }

	private fun hit(bounds: IntArray, x: Int, y: Int): Boolean =
		x >= bounds[0] && x < bounds[0] + bounds[2] && y >= bounds[1] && y < bounds[1] + bounds[3]

	// ── input ──────────────────────────────────────────────────────────────────────────────

	override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
		scroll = Mth.clamp(scroll - scrollY * SCROLL_STEP, 0.0, maxScroll())
		return true
	}

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		val mx = event.x().toInt()
		val my = event.y().toInt()
		if (hit(backBounds, mx, my)) {
			onClose()
			return true
		}
		val banner = bannerLayout
		if (banner != null) {
			val top = HEADER_H + 4
			val bottom = height - FOOTER_H
			if (my >= top && my < bottom && hit(banner.buttonBoundsAt(scroll.toInt()), mx, my)) {
				openModsFolder()
				return true
			}
		}
		return super.mouseClicked(event, doubleClick)
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		if (event.isEscape) {
			onClose()
			return true
		}
		return super.keyPressed(event)
	}

	override fun onClose() {
		minecraft!!.gui.setScreen(parent)
	}

	override fun isPauseScreen(): Boolean = false

	// ── test hooks ─────────────────────────────────────────────────────────────────────────

	@VisibleForTesting
	fun builtMods(): List<ModInfo> = loadedMods

	@VisibleForTesting
	fun mods(): List<ModInfo> = loadedMods

	@VisibleForTesting
	fun getMods(): List<ModInfo> = loadedMods

	@VisibleForTesting
	fun modList(): List<ModInfo> = loadedMods

	@VisibleForTesting
	fun entries(): List<ModInfo> = loadedMods

	@VisibleForTesting
	fun builtCards(): List<Card> = cards

	@VisibleForTesting
	fun backButtonBounds(): IntArray = backBounds.clone()

	@VisibleForTesting
	fun bannerBounds(): IntArray = bannerLayout?.boundsAt(scroll.toInt()) ?: IntArray(0)

	@VisibleForTesting
	fun folderButtonBounds(): IntArray = bannerLayout?.buttonBoundsAt(scroll.toInt()) ?: IntArray(0)

	@VisibleForTesting
	fun bannerTitleText(): String = bannerTitle

	@VisibleForTesting
	fun bannerGuideText(): String = bannerGuide

	@VisibleForTesting
	fun bannerProblemText(): String = problemText

	@VisibleForTesting
	fun problemCount(): Int = problems.size

	@VisibleForTesting
	fun problemList(): List<ModProblem> = problems

	@VisibleForTesting
	fun lastToastTitleKey(): String? = lastToastTitle

	@VisibleForTesting
	fun lastToastDescriptionKey(): String? = lastToastDesc

	@VisibleForTesting
	fun clickOpenModsFolderForTest(): ModsFolder.Result = openModsFolder()

	@VisibleForTesting
	fun modsDirectoryForTest(): Path = modsDirectory()

	@VisibleForTesting
	fun contentHeightForTest(): Int = contentHeight()

	@VisibleForTesting
	fun maxScrollForTest(): Double = maxScroll()

	@VisibleForTesting
	fun refreshLayoutForTest() {
		rebuild()
	}

	// ── model ───────────────────────────────────────────────────────────────────────────────

	class ModInfo @JvmOverloads constructor(
		@JvmField val id: String,
		@JvmField val name: String,
		@JvmField val version: String,
		@JvmField val authors: String,
		@JvmField val icon: Identifier? = null,
	) {
		val modName: String get() = name
		val title: String get() = name
		val versionString: String get() = version
		val author: String get() = authors
		val authorNames: String get() = authors
		val mods: List<ModInfo> get() = listOf(this)
	}

	data class Row(
		@JvmField val text: String,
		@JvmField val suffix: String?,
		@JvmField val color: Int,
		@JvmField val indent: Int = 0,
		@JvmField val semibold: Boolean = false,
	)

	class Card(
		@JvmField val title: String,
		@JvmField val rows: List<Row>,
		@JvmField val x: Int,
		@JvmField val y: Int,
		@JvmField val w: Int,
		@JvmField val index: Int,
	) {
		@JvmField
		val height: Int = 7 + TITLE_H + max(1, rows.size) * LINE_H + 6 + 24
	}

	companion object {
		private const val HEADER_H = 36
		private const val FOOTER_H = 10
		private const val INSET = 12
		private const val CONTENT_GAP = 8
		private const val CONTENT_START_Y = HEADER_H + 4 + CONTENT_GAP
		private const val BUTTON_PAD_X = 8
		private const val TITLE_H = 14
		private const val LINE_H = 12
		private const val SCROLL_STEP = 24.0
	}
}
