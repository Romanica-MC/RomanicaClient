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

import java.nio.file.Files
import java.util.zip.ZipFile
import kotlin.math.max
import kotlin.math.min
import java.nio.file.Path

import com.google.gson.JsonParser
import com.mojang.blaze3d.platform.InputConstants
import com.mojang.blaze3d.platform.NativeImage
import io.github.axolotlclient.imperium.menu.ButtonVisualState
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import io.github.axolotlclient.util.notifications.Notifications
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.ModContainer
import net.fabricmc.loader.api.metadata.ModMetadata
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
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
 * Mods page in the Imperium shell: lists loaded Fabric mods and disabled jars in the
 * managed mods folders. Optional (safe-to-toggle) mods get a runtime toggle that persists
 * the target state and moves the jar for next launch; non-toggleable mods show state only.
 */
class ModsScreen @JvmOverloads constructor(private val parent: Screen?) :
	Screen(Component.translatable("imperium.mods.title")) {

	private var scroll = 0.0
	private var titleText = ""
	private var backLabel = ""
	private var stateEnabled = ""
	private var stateDisabled = ""
	private var stateCore = ""
	private var stateRendering = ""
	private var stateUtility = ""
	private var stateYourOwn = ""
	private var stateBuiltin = ""
	private var stateRestart = ""
	private var backBounds = IntArray(4)

	private var bannerTitle = ""
	private var bannerGuide = ""
	private var folderButtonLabel = ""
	private var problemText = ""
	private var bannerLayout: ModsBannerLayout? = null
	private var filterBar: ModsFilterBarLayout? = null
	private var filterLabels: Map<ModsCatalog.Filter, String> = emptyMap()

	private var loadedMods: List<ModInfo> = emptyList()
	private var cards: List<Card> = emptyList()
	private var pendingMoves: MutableList<ModTogglePolicy.PendingMove> = mutableListOf()
	private var problems: List<ModProblem> = emptyList()
	private var lastToastTitle: String? = null
	private var lastToastDesc: String? = null
	private var problemsOverlayOpen: Boolean = false

	private var searchBox: EditBox? = null
	private var searchText = ""
	private var currentFilter = ModsCatalog.Filter.ALL
	private var filterCounts: Map<ModsCatalog.Filter, Int> = emptyMap()
	private var activeControl: String? = null

	override fun init() {
		super.init()
		titleText = title.string
		backLabel = Component.translatable("imperium.mods.back").string
		stateEnabled = Component.translatable("imperium.mods.state.enabled").string
		stateDisabled = Component.translatable("imperium.mods.state.disabled").string
		stateCore = Component.translatable("imperium.mods.tag.core").string
		stateRendering = Component.translatable("imperium.mods.tag.rendering").string
		stateUtility = Component.translatable("imperium.mods.tag.utility").string
		stateYourOwn = Component.translatable("imperium.mods.tag.your_own_mod").string
		stateBuiltin = Component.translatable("imperium.mods.state.builtin").string
		stateRestart = Component.translatable("imperium.mods.state.restart_required").string
		bannerTitle = Component.translatable(ModsBannerText.TITLE).string
		bannerGuide = Component.translatable(ModsBannerText.GUIDE).string
		folderButtonLabel = Component.translatable(ModsBannerText.OPEN_FOLDER).string
		filterLabels = linkedMapOf(
			ModsCatalog.Filter.ALL to Component.translatable("imperium.mods.filter.all").string,
			ModsCatalog.Filter.ENABLED to Component.translatable("imperium.mods.filter.enabled").string,
			ModsCatalog.Filter.DISABLED to Component.translatable("imperium.mods.filter.disabled").string,
			ModsCatalog.Filter.INCOMPATIBLE to Component.translatable("imperium.mods.filter.incompatible").string,
		)
		val backW = ImperiumFonts.width(font, backLabel, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		backBounds = intArrayOf(INSET, HEADER_H / 2 - 9, backW, 18)

		val box = EditBox(font, 0, 0, 100, 10, Component.translatable("imperium.mods.search"))
		box.setHint(Component.translatable("imperium.mods.search"))
		box.setBordered(false)
		box.setTextColor(Theme.TEXT)
		box.setValue(searchText)
		box.setResponder { value: String ->
			searchText = value
			scroll = 0.0
			layoutContent()
		}
		searchBox = box
		addRenderableWidget(box)
		rebuild()
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
		applyFocus()
	}

	override fun resize(width: Int, height: Int) {
		super.resize(width, height)
		if (bannerTitle.isNotEmpty()) layoutContent()
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		Theme.roundRect(graphics, 0, 0, width, height, Theme.OVERLAY_SHADOW, 0f)

		graphics.text(
			font, ImperiumFonts.semibold(titleText),
			width / 2 - ImperiumFonts.width(font, titleText, ImperiumFonts.BARLOW_SEMIBOLD) / 2,
			HEADER_H / 2 - 5, Theme.OVERLAY_TEXT, false,
		)

		drawPill(graphics, backBounds, backLabel, mouseX, mouseY)
		if (activeControl == CONTROL_BACK) {
			drawFocusRing(graphics, backBounds[0], backBounds[1], backBounds[2], backBounds[3], 9f)
		}

		drawFilterBar(graphics, mouseX, mouseY)

		val top = contentTop()
		val bottom = height - FOOTER_H
		graphics.enableScissor(0, top, width, bottom)
		drawBanner(graphics, mouseX, mouseY, top, bottom)
		for ((visibleIndex, card) in cards.withIndex()) {
			val y = card.y - scroll.toInt()
			if (y + card.height < top || y > bottom) continue
			drawCard(graphics, card, y, mouseX, mouseY)
			if (activeControl == cardControl(visibleIndex)) {
				drawFocusRing(graphics, card.x, y, card.w, card.height, 8f)
			}
		}
		graphics.disableScissor()
		drawScrollbar(graphics, top, bottom)

		// Render the search EditBox above the pill we draw beneath it.
		super.extractRenderState(graphics, mouseX, mouseY, delta)

		if (problemsOverlayOpen) drawProblemsOverlay(graphics, mouseX, mouseY)
	}

	private fun drawFilterBar(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val bar = filterBar ?: return
		val sb = bar.searchBounds
		Theme.roundRect(graphics, sb[0], sb[1], sb[2], sb[3], Theme.FIELD, sb[3] / 2f)
		Theme.roundOutline(graphics, sb[0], sb[1], sb[2], sb[3], Theme.BORDER, sb[3] / 2f)
		if (activeControl == CONTROL_SEARCH) {
			drawFocusRing(graphics, sb[0], sb[1], sb[2], sb[3], sb[3] / 2f)
		}
		for ((i, filter) in ModsCatalog.Filter.values().withIndex()) {
			val b = bar.chipBoundsAt(i)
			if (b.isEmpty()) continue
			val active = filter == currentFilter
			val hovered = hit(b, mouseX, mouseY)
			val fill = when {
				active -> Theme.withAlpha(Theme.ACCENT, 0.14f)
				hovered -> Theme.LAYER_HOVER
				else -> Theme.LAYER
			}
			val border = when {
				active -> Theme.withAlpha(Theme.ACCENT, 0.45f)
				hovered -> Theme.BORDER_STRONG
				else -> Theme.BORDER
			}
			val textColor = if (active) Theme.TEXT_ACCENT else Theme.TEXT_SECONDARY
			Theme.roundRect(graphics, b[0], b[1], b[2], b[3], fill, b[3] / 2f)
			Theme.roundOutline(graphics, b[0], b[1], b[2], b[3], border, b[3] / 2f)
			val label = filterLabel(filter)
			val count = (filterCounts[filter] ?: 0).toString()
			val ty = b[1] + (b[3] - 8) / 2
			graphics.text(font, ImperiumFonts.semibold(label), b[0] + CHIP_PAD_X, ty, textColor, false)
			val labelW = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD)
			graphics.text(
				font, ImperiumFonts.semibold(count),
				b[0] + CHIP_PAD_X + labelW + CHIP_COUNT_GAP, ty, textColor, false,
			)
			if (activeControl == chipControl(filter)) {
				drawFocusRing(graphics, b[0], b[1], b[2], b[3], b[3] / 2f)
			}
		}
	}

	private fun drawFocusRing(graphics: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, radius: Float) {
		val rw = ButtonVisualState.FOCUS_RING_WIDTH
		graphics.`br$outlineRectRoundVarying`(
			x - rw, y - rw, w + rw * 2, h + rw * 2,
			Theme.ACCENT_HOT, radius, radius, radius, radius, rw.toFloat(),
		)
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
		Theme.roundRect(graphics, card.x, y + 1, card.w, card.height, Theme.withAlpha(Theme.OVERLAY_SHADOW, 0.35f), 8f)
		Theme.roundRect(graphics, card.x, y, card.w, card.height, Theme.CARD_BG, 8f)
		Theme.roundOutline(graphics, card.x, y, card.w, card.height, Theme.BORDER, 8f)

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

		val rightReserve = when {
			card.toggleable -> TOGGLE_W + 10
			card.stateLabel.isNotEmpty() -> ImperiumFonts.width(font, card.stateLabel, ImperiumFonts.BARLOW) + 12
			else -> 0
		}
		val textX = iconX + iconSize + 8
		val textMaxW = card.w - (textX - card.x) - rightReserve - 16
		val title = ImperiumFonts.truncate(font, card.title, max(20, textMaxW), ImperiumFonts.BARLOW_SEMIBOLD)
		graphics.text(font, ImperiumFonts.semibold(title), textX, y + 7, Theme.OVERLAY_TEXT, false)

		var rowY = y + 7 + TITLE_H
		for (row in card.rows) {
			val left = ImperiumFonts.truncate(font, row.text, max(20, textMaxW), if (row.semibold) ImperiumFonts.BARLOW_SEMIBOLD else ImperiumFonts.BARLOW)
			graphics.text(
				font,
				if (row.semibold) ImperiumFonts.semibold(left) else ImperiumFonts.label(left),
				textX, rowY, row.color, false,
			)
			rowY += LINE_H
		}

		// Right side: toggle for toggleable mods, plain state label otherwise.
		val controlY = y + (card.height - TOGGLE_H) / 2
		if (card.toggleable) {
			val tx = card.x + card.w - TOGGLE_W - 10
			card.toggleBounds[0] = tx
			card.toggleBounds[1] = controlY
			card.toggleBounds[2] = TOGGLE_W
			card.toggleBounds[3] = TOGGLE_H
			drawToggle(graphics, tx, controlY, card.targetEnabled, hit(card.toggleBounds, mouseX, mouseY))
			if (card.pendingRestart) {
				val label = ImperiumFonts.truncate(font, stateRestart, max(20, tx - textX - 6), ImperiumFonts.BARLOW)
				val lw = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW)
				graphics.text(font, ImperiumFonts.label(label), tx - lw - 6, y + card.height / 2 - 4, Theme.TEXT_SECONDARY, false)
			}
		} else if (card.stateLabel.isNotEmpty()) {
			card.toggleBounds[0] = -1
			card.toggleBounds[1] = -1
			card.toggleBounds[2] = 0
			card.toggleBounds[3] = 0
			val label = ImperiumFonts.truncate(font, card.stateLabel, max(20, rightReserve - 8), ImperiumFonts.BARLOW)
			val lw = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW)
			val lx = card.x + card.w - lw - 10
			graphics.text(font, ImperiumFonts.label(label), lx, y + card.height / 2 - 4, Theme.TEXT_SECONDARY, false)
		} else {
			card.toggleBounds[0] = -1
			card.toggleBounds[1] = -1
			card.toggleBounds[2] = 0
			card.toggleBounds[3] = 0
		}
	}

	private fun drawToggle(graphics: GuiGraphicsExtractor, x: Int, y: Int, on: Boolean, hovered: Boolean) {
		val bg = when {
			on && hovered -> Theme.ACCENT
			on -> Theme.ACCENT_DEEP
			hovered -> Theme.OVERLAY_CONTROL_HOVER
			else -> Theme.OVERLAY_CONTROL
		}
		Theme.roundRect(graphics, x, y, TOGGLE_W, TOGGLE_H, bg, TOGGLE_H / 2f)
		Theme.roundOutline(graphics, x, y, TOGGLE_W, TOGGLE_H, if (on) Theme.ACCENT_HOT else Theme.OVERLAY_BORDER, TOGGLE_H / 2f)
		val knob = TOGGLE_H - 4
		val knobX = if (on) x + TOGGLE_W - knob - 2 else x + 2
		Theme.roundRect(graphics, knobX, y + 2, knob, knob, if (on) Theme.OVERLAY_TEXT else Theme.TEXT_SECONDARY, knob / 2f)
	}

	private fun drawProblemsOverlay(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val w = min(420, width - 40)
		val h = min(260, height - 80)
		val x = (width - w) / 2
		val y = (height - h) / 2
		Theme.roundRect(graphics, x, y, w, h, Theme.CARD_BG, 8f)
		Theme.roundOutline(graphics, x, y, w, h, Theme.CARD_BORDER, 8f)
		var yy = y + 8
		for (p in problems) {
			val line = p.file + " - " + p.kind.name + (p.missingId?.let { " ($it)" } ?: "")
			graphics.text(font, ImperiumFonts.label(line), x + 8, yy, Theme.OVERLAY_TEXT, false)
			yy += 12
			if (yy > y + h - 12) break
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
		val gameDir = FabricLoader.getInstance().gameDir
		pendingMoves = ModTogglePolicy.readPendingMoves(gameDir).toMutableList()
		reconcilePendingMoves(gameDir)

		val containerMods = FabricLoader.getInstance().getAllMods()
		val built = ArrayList<ModInfo>(containerMods.size)
		val seenIds = HashSet<String>()
		val loadedRoots = HashSet<Path>()
		val loadedIds = HashSet<String>()

		for (container in containerMods) {
			val meta = container.metadata
			val id = meta.id
			if (!seenIds.add(id)) continue
			val builtin = isBuiltin(container)
			val originJar = resolveOriginJar(container)
			val pending = pendingMoves.firstOrNull { it.jarName == originJar?.fileName?.toString() }
			val pendingRestart = pending != null
			val targetEnabled = when {
				pending != null -> pending.enable
				originJar != null && ModTogglePolicy.isInDisabledDir(originJar, gameDir) -> false
				else -> true
			}
			val toggleable = ModTogglePolicy.isToggleable(id, builtin, originJar, gameDir)
			val authors = authorsOf(meta)
			val icon = loadIcon(container, meta)
			built.add(ModInfo(id, meta.name, meta.version.friendlyString, authors, icon, toggleable, targetEnabled, true, builtin, originJar, pendingRestart))
			for (root in container.rootPaths) loadedRoots.add(root.toAbsolutePath().normalize())
			loadedIds.add(meta.id)
			loadedIds.addAll(meta.provides)
		}

		// Scan disabled-mods dir for jars that are not currently loaded.
		val disabledDir = ModTogglePolicy.disabledModsDir(gameDir)
		if (Files.isDirectory(disabledDir)) {
			try {
				Files.list(disabledDir).use { stream ->
					stream.forEach { path ->
						if (!Files.isRegularFile(path)) return@forEach
						val name = path.fileName?.toString()?.lowercase() ?: return@forEach
						if (!name.endsWith(".jar")) return@forEach
						val pending = pendingMoves.firstOrNull { it.jarName == path.fileName.toString() }
						val info = readJarModInfo(path) ?: return@forEach
						if (!seenIds.add(info.id)) return@forEach
						val pendingRestart = pending != null
						val targetEnabled = pending?.enable ?: false
						val toggleable = ModTogglePolicy.isToggleable(info.id, builtin = false, originJar = path, gameDir = gameDir)
						built.add(ModInfo(info.id, info.name, info.version, info.authors, null, toggleable, targetEnabled, false, false, path, pendingRestart))
					}
				}
			} catch (_: Throwable) {
				// Broken/unreadable disabled-mods dir must not crash the screen.
			}
		}

		built.sortBy { it.name.lowercase() }
		loadedMods = built
		problems = ModProblemScanner.scan(modsDirectory(), loadedRoots, loadedIds)
		problemText = problemSummary(problems.size)
		layoutContent()
	}

	private fun layoutContent() {
		val catalog = buildCatalog()
		filterCounts = catalog.counts(searchText)

		val barTop = HEADER_H + 4
		val chipWidths = IntArray(ModsCatalog.Filter.values().size) { i ->
			val filter = ModsCatalog.Filter.values()[i]
			chipWidth(filter, filterCounts[filter] ?: 0)
		}
		val bar = ModsFilterBarLayout.compute(cardX(), barTop, cardW(), chipWidths)
		filterBar = bar
		positionSearchBox(bar)

		val buttonW = ImperiumFonts.width(font, folderButtonLabel, ImperiumFonts.BARLOW_SEMIBOLD) + BUTTON_PAD_X * 2
		val countW = ImperiumFonts.width(font, problemText, ImperiumFonts.BARLOW)
		val banner = ModsBannerLayout.compute(cardX(), contentTop(), cardW(), buttonW, countW)
		bannerLayout = banner

		val indexById = HashMap<String, Int>(loadedMods.size * 2)
		for ((i, mod) in loadedMods.withIndex()) indexById[mod.id] = i

		// Build cards for the filtered view; the banner is the first row of the scrollable grid.
		val visible = catalog.filter(currentFilter, searchText)
		val cardList = ArrayList<Card>(visible.size)
		var y = banner.cardStartY
		for (entry in visible) {
			val modIndex = indexById[entry.id] ?: continue
			val mod = loadedMods[modIndex]
			val rows = ArrayList<Row>(3)
			rows.add(Row("Version: " + mod.version, null, Theme.OVERLAY_TEXT, 0, false))
			rows.add(Row(mod.authors, null, Theme.TEXT_SECONDARY, 0, false))
			rows.add(Row(modTagsLabel(mod), null, Theme.TEXT_SECONDARY, 0, false))
			val stateLabel = if (mod.toggleable) "" else stateLabelFor(mod)
			val card = Card(mod.name, rows, cardX(), y, cardW(), modIndex, mod.toggleable, mod.targetEnabled, stateLabel, mod.pendingRestart)
			cardList.add(card)
			y += card.height + ModsBannerLayout.CARD_GAP
		}
		cards = cardList
		if (activeControl != null && activeControl !in focusOrder()) {
			activeControl = null
		}
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	private fun buildCatalog(): ModsCatalog {
		val modsById = HashMap<String, ModInfo>(loadedMods.size * 2)
		for (mod in loadedMods) modsById[mod.id] = mod
		return ModsCatalog(
			loadedMods.map { ModCatalogEntry(it.id, it.name) },
			isEnabled = { entry -> modsById[entry.id]?.targetEnabled ?: true },
			isIncompatible = { false },
		)
	}

	private fun chipWidth(filter: ModsCatalog.Filter, count: Int): Int {
		val label = filterLabel(filter)
		return CHIP_PAD_X * 2 +
			ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD) +
			CHIP_COUNT_GAP +
			ImperiumFonts.width(font, count.toString(), ImperiumFonts.BARLOW_SEMIBOLD)
	}

	private fun filterLabel(filter: ModsCatalog.Filter): String = filterLabels[filter] ?: filter.name

	private fun positionSearchBox(bar: ModsFilterBarLayout) {
		val box = searchBox ?: return
		val b = bar.searchBounds
		box.setPosition(b[0] + SEARCH_TEXT_PAD, b[1] + (b[3] - 8) / 2)
		box.setWidth(max(20, b[2] - SEARCH_TEXT_PAD * 2))
	}

	private fun selectFilter(filter: ModsCatalog.Filter) {
		currentFilter = filter
		scroll = 0.0
		layoutContent()
	}

	// ── keyboard focus ──────────────────────────────────────────────────────────────────────

	private fun focusOrder(): List<String> {
		val order = ArrayList<String>(6 + cards.size)
		order.add(CONTROL_BACK)
		order.add(CONTROL_SEARCH)
		for (filter in ModsCatalog.Filter.values()) order.add(chipControl(filter))
		for (i in cards.indices) order.add(cardControl(i))
		return order
	}

	private fun moveFocus(delta: Int) {
		val order = focusOrder()
		if (order.isEmpty()) return
		val current = order.indexOf(activeControl)
		val next = if (current < 0) {
			if (delta > 0) 0 else order.lastIndex
		} else {
			Math.floorMod(current + delta, order.size)
		}
		setFocus(order[next])
	}

	private fun setFocus(control: String?) {
		activeControl = control
		val box = searchBox
		val searchFocused = control == CONTROL_SEARCH && box != null
		if (box != null) box.setFocused(searchFocused)
		focused = if (searchFocused) box else null
		if (control != null && control.startsWith(CARD_PREFIX)) {
			val visibleIndex = control.removePrefix(CARD_PREFIX).toIntOrNull()
			if (visibleIndex != null) ensureCardVisible(visibleIndex)
		}
	}

	private fun applyFocus() {
		if (activeControl == CONTROL_SEARCH) {
			searchBox?.setFocused(true)
			focused = searchBox
		} else if (activeControl != null && activeControl !in focusOrder()) {
			activeControl = null
		}
	}

	private fun activateFocused(): Boolean {
		val control = activeControl ?: return false
		return when {
			control == CONTROL_BACK -> {
				onClose()
				true
			}
			control == CONTROL_SEARCH -> {
				setFocus(CONTROL_SEARCH)
				true
			}
			control.startsWith(CHIP_PREFIX) -> {
				val filter = runCatching {
					ModsCatalog.Filter.valueOf(control.removePrefix(CHIP_PREFIX))
				}.getOrNull() ?: return false
				selectFilter(filter)
				true
			}
			control.startsWith(CARD_PREFIX) -> {
				val visibleIndex = control.removePrefix(CARD_PREFIX).toIntOrNull() ?: return false
				val card = cards.getOrNull(visibleIndex) ?: return false
				if (card.toggleable) toggleMod(card.index)
				true
			}
			else -> false
		}
	}

	private fun ensureCardVisible(visibleIndex: Int) {
		val card = cards.getOrNull(visibleIndex) ?: return
		val top = contentTop()
		val bottom = height - FOOTER_H
		val screenY = card.y - scroll.toInt()
		val target = when {
			screenY < top -> card.y - top
			screenY + card.height > bottom -> card.y + card.height - bottom
			else -> return
		}
		scroll = Mth.clamp(target.toDouble(), 0.0, maxScroll())
	}

	private fun modTagsLabel(mod: ModInfo): String {
		val entry = ModCatalogEntry(mod.id, mod.name)
		val catalog = ModsCatalog(listOf(entry), isEnabled = { mod.targetEnabled })
		return catalog.tags(entry).joinToString(", ") { localizedTag(it) }
	}

	private fun localizedTag(tag: StateTag): String = when (tag) {
		StateTag.CORE -> stateCore
		StateTag.RENDERING -> stateRendering
		StateTag.UTILITY -> stateUtility
		StateTag.DISABLED -> stateDisabled
		StateTag.YOUR_OWN_MOD -> stateYourOwn
	}

	private fun stateLabelFor(mod: ModInfo): String {
		return when {
			ModTogglePolicy.isProtectedId(mod.id) && !mod.builtin -> stateCore
			mod.builtin || ModTogglePolicy.isProtectedId(mod.id) -> stateBuiltin
			!mod.targetEnabled -> stateDisabled
			else -> stateEnabled
		}
	}

	private fun reconcilePendingMoves(gameDir: Path) {
		val reconciled = ArrayList<ModTogglePolicy.PendingMove>(pendingMoves.size)
		var changed = false
		for (p in pendingMoves) {
			val inMods = ModTogglePolicy.modsDir(gameDir).resolve(p.jarName)
			val inDisabled = ModTogglePolicy.disabledModsDir(gameDir).resolve(p.jarName)
			val done = if (p.enable) Files.exists(inMods) && !Files.exists(inDisabled)
			else Files.exists(inDisabled) && !Files.exists(inMods)
			val impossible = !Files.exists(inMods) && !Files.exists(inDisabled)
			if (done || impossible) {
				changed = true
			} else {
				reconciled.add(p)
			}
		}
		if (changed) {
			pendingMoves = reconciled
			ModTogglePolicy.writePendingMoves(gameDir, pendingMoves)
		}
	}

	private fun isBuiltin(container: ModContainer): Boolean {
		return try {
			val typeName = container.origin.kind.name
			typeName == "BUILTIN" || typeName == "NESTED"
		} catch (_: Throwable) {
			false
		}
	}

	private fun resolveOriginJar(container: ModContainer): Path? {
		return try {
			val paths = container.origin.paths
			if (paths == null || paths.size != 1) return null
			val path = paths[0].toAbsolutePath().normalize()
			val name = path.fileName?.toString()?.lowercase() ?: return null
			if (!name.endsWith(".jar")) return null
			if (!Files.isRegularFile(path)) return null
			path
		} catch (_: Throwable) {
			null
		}
	}

	private fun authorsOf(meta: ModMetadata): String =
		meta.authors.map { it.name }.filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Unknown" }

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

	private fun loadIcon(container: ModContainer, meta: ModMetadata): Identifier? {
		return try {
			val iconPath = meta.getIconPath(32).orElse(meta.getIconPath(16).orElse(null)) ?: return null
			val path = container.findPath(iconPath).orElse(null) ?: return null
			val bytes = Files.readAllBytes(path)
			val image = NativeImage.read(bytes)
			val id = Identifier.fromNamespaceAndPath("imperiumclient", "mod_icon_${meta.id}_${image.width}x${image.height}")
			val texture = DynamicTexture({ id.toString() }, image)
			Minecraft.getInstance().textureManager.register(id, texture)
			id
		} catch (_: Throwable) {
			null
		}
	}

	private fun readJarModInfo(jar: Path): ModInfo? {
		return try {
			ZipFile(jar.toFile()).use { zip ->
				val entry = zip.getEntry("fabric.mod.json") ?: return null
				val bytes = zip.getInputStream(entry).readBytes()
				val json = JsonParser.parseString(bytes.toString(Charsets.UTF_8)).asJsonObject
				val idEl = json.get("id")
				val id = if (idEl != null && idEl.isJsonPrimitive) idEl.asString else return null
				val nameEl = json.get("name")
				val name = if (nameEl != null && nameEl.isJsonPrimitive) nameEl.asString else id
				val verEl = json.get("version")
				val version = if (verEl != null && verEl.isJsonPrimitive) verEl.asString else "?"
				val authors = if (json.has("authors") && json.get("authors").isJsonArray) {
					json.getAsJsonArray("authors").mapNotNull { el ->
						when {
							el.isJsonPrimitive -> runCatching { el.asString }.getOrNull()
							el.isJsonObject -> {
								val obj = el.asJsonObject
								val n = obj.get("name")
								if (n != null && n.isJsonPrimitive) runCatching { n.asString }.getOrNull() else null
							}
							else -> null
						}
					}.filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Unknown" }
				} else {
					"Unknown"
				}
				ModInfo(id, name, version, authors, icon = null, toggleable = true, targetEnabled = false, loadedNow = false, builtin = false, originJar = jar, pendingRestart = false)
			}
		} catch (_: Throwable) {
			null
		}
	}

	// ── geometry ────────────────────────────────────────────────────────────────────────────

	private fun chipControl(filter: ModsCatalog.Filter): String = CHIP_PREFIX + filter.name

	private fun cardControl(visibleIndex: Int): String = CARD_PREFIX + visibleIndex

	private fun cardX(): Int = (width - cardW()) / 2
	private fun cardW(): Int = min(520, width - INSET * 2 - 8)

	private fun contentTop(): Int {
		val bar = filterBar ?: return HEADER_H + 4 + CONTENT_GAP
		return bar.bottom + CONTENT_GAP
	}

	private fun contentHeight(): Int = bannerLayout?.contentHeight(lastCardBottom()) ?: 0

	private fun maxScroll(): Double =
		bannerLayout?.maxScroll(lastCardBottom(), (height - FOOTER_H) - contentTop()) ?: 0.0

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
			setFocus(CONTROL_BACK)
			onClose()
			return true
		}
		val bar = filterBar
		if (bar != null && hit(bar.searchBounds, mx, my)) {
			setFocus(CONTROL_SEARCH)
			return super.mouseClicked(event, doubleClick)
		}
		if (bar != null) {
			for ((i, filter) in ModsCatalog.Filter.values().withIndex()) {
				val bounds = bar.chipBoundsAt(i)
				if (bounds.isNotEmpty() && hit(bounds, mx, my)) {
					setFocus(chipControl(filter))
					selectFilter(filter)
					return true
				}
			}
		}
		val top = contentTop()
		val bottom = height - FOOTER_H
		if (my >= top && my < bottom) {
			val banner = bannerLayout
			if (banner != null && hit(banner.buttonBoundsAt(scroll.toInt()), mx, my)) {
				setFocus(null)
				openModsFolder()
				return true
			}
			for ((visibleIndex, card) in cards.withIndex()) {
				val y = card.y - scroll.toInt()
				if (mx < card.x || mx >= card.x + card.w || my < y || my >= y + card.height) continue
				setFocus(cardControl(visibleIndex))
				if (card.toggleable) {
					val rightX = card.x + card.w - TOGGLE_W - 16
					if (hit(card.toggleBounds, mx, my) || mx >= rightX) {
						toggleMod(card.index)
					}
				}
				return true
			}
		}
		// Clicking the problem count opens/closes the problem detail overlay (#235).
		val banner = bannerLayout
		if (banner != null && problems.isNotEmpty()) {
			val px = banner.problemX
			val py = banner.problemY - scroll.toInt()
			val pw = ImperiumFonts.width(font, problemText, ImperiumFonts.BARLOW)
			val ph = 12
			if (mx >= px && mx < px + pw && my >= py && my < py + ph) {
				problemsOverlayOpen = !problemsOverlayOpen
				return true
			}
		}
		setFocus(null)
		return super.mouseClicked(event, doubleClick)
	}

	private fun toggleMod(index: Int) {
		val mod = loadedMods.getOrNull(index) ?: return
		if (!mod.toggleable) return
		val jar = mod.originJar ?: return
		val gameDir = FabricLoader.getInstance().gameDir
		val newTargetEnabled = !mod.targetEnabled

		val result = ModTogglePolicy.moveJar(jar, enable = newTargetEnabled, gameDir = gameDir)
		var actualJar = jar
		var pending = false
		when (result) {
			is ModTogglePolicy.MoveResult.Moved -> {
				actualJar = result.path
				ModTogglePolicy.removePendingMove(gameDir, jar.fileName.toString())
				ModTogglePolicy.removePendingMove(gameDir, actualJar.fileName.toString())
				pending = true
			}
			is ModTogglePolicy.MoveResult.AlreadyThere -> {
				actualJar = result.path
				ModTogglePolicy.removePendingMove(gameDir, jar.fileName.toString())
				// Already in the target location; restart still needed if runtime state differs.
				pending = mod.loadedNow != newTargetEnabled
			}
			is ModTogglePolicy.MoveResult.Failed -> {
				// Loaded jar locked (common on Windows): persist intent and schedule a post-exit move.
				ModTogglePolicy.addPendingMove(gameDir, jar.fileName.toString(), newTargetEnabled)
				ModTogglePolicy.schedulePostExitMove(jar, newTargetEnabled, gameDir)
				pending = true
			}
			is ModTogglePolicy.MoveResult.Conflict, is ModTogglePolicy.MoveResult.Missing, is ModTogglePolicy.MoveResult.Unsafe -> {
				return
			}
		}

		val updated = loadedMods.toMutableList()
		updated[index] = ModInfo(
			mod.id, mod.name, mod.version, mod.authors, mod.icon,
			mod.toggleable, newTargetEnabled, mod.loadedNow, mod.builtin, actualJar, pending,
		)
		loadedMods = updated
		// Rebuild cards to refresh labels, counts and bounds.
		layoutContent()
	}

	override fun onFilesDrop(files: List<Path>) {
		if (files.isEmpty()) return
		val dir = modsDirectory()
		try { Files.createDirectories(dir) } catch (_: Throwable) { }
		val loadedIds = loadedModIds()
		val existingIds = try {
			Files.list(dir).use { stream ->
				stream.filter { Files.isRegularFile(it) }
					.map { it.fileName.toString() }
					.toList()
				.toSet()
			}
		} catch (_: Throwable) { emptySet() }
		var copiedAny = false
		val updated = ArrayList(problems)
		for (file in files) {
			val name = file.fileName?.toString()?.lowercase() ?: continue
			if (!name.endsWith(".jar")) continue
			val problem = ModProblemScanner.validateDrop(file, loadedIds, loadedIds)
			if (problem != null) {
				updated.add(problem)
				continue
			}
			try {
				val target = dir.resolve(file.fileName.toString())
				Files.copy(file, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
				copiedAny = true
			} catch (_: Throwable) {
				// Copy failure is non-fatal; leave the screen intact.
			}
		}
		problems = updated.sortedWith(compareBy({ it.file }, { it.kind.ordinal }, { it.missingId ?: "" }))
		problemText = problemSummary(problems.size)
		layoutContent()
		if (copiedAny) {
			try {
				Notifications.getInstance().addStatus(
					"imperium.mods.restart_required",
					"imperium.mods.restart_required",
				)
			} catch (_: Throwable) { }
		}
	}

	private fun loadedModIds(): HashSet<String> {
		val ids = HashSet<String>()
		try {
			for (container in FabricLoader.getInstance().getAllMods()) {
				ids.add(container.metadata.id)
				ids.addAll(container.metadata.provides)
			}
		} catch (_: Throwable) { }
		return ids
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		if (event.isEscape) {
			if (problemsOverlayOpen) { problemsOverlayOpen = false; return true }
			onClose()
			return true
		}
		if (event.key() == InputConstants.KEY_TAB) {
			moveFocus(if (event.hasShiftDown()) -1 else 1)
			return true
		}
		if (activeControl != CONTROL_SEARCH) {
			when (event.key()) {
				InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER, InputConstants.KEY_SPACE -> {
					if (activateFocused()) return true
				}
			}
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

	// ── search / filter / keyboard test hooks (issue #232) ──────────────────────────────────

	@VisibleForTesting
	fun visibleMods(): List<ModInfo> = cards.mapNotNull { loadedMods.getOrNull(it.index) }

	@VisibleForTesting
	fun visibleModCount(): Int = cards.size

	@VisibleForTesting
	fun visibleModIds(): List<String> = visibleMods().map { it.id }

	@VisibleForTesting
	fun visibleModNames(): List<String> = visibleMods().map { it.name }

	@VisibleForTesting
	fun activeFilter(): ModsCatalog.Filter = currentFilter

	@VisibleForTesting
	fun setActiveFilter(filter: ModsCatalog.Filter) {
		setFocus(chipControl(filter))
		selectFilter(filter)
	}

	@VisibleForTesting
	fun searchQuery(): String = searchText

	@VisibleForTesting
	fun setSearchQuery(query: String) {
		searchText = query
		searchBox?.setValue(query)
		scroll = 0.0
		layoutContent()
	}

	@VisibleForTesting
	fun chipCount(filter: ModsCatalog.Filter): Int = filterCounts[filter] ?: 0

	@VisibleForTesting
	fun chipCounts(): Map<ModsCatalog.Filter, Int> = filterCounts

	@VisibleForTesting
	fun chipBounds(filter: ModsCatalog.Filter): IntArray =
		filterBar?.chipBoundsAt(filter.ordinal)?.clone() ?: IntArray(0)

	@VisibleForTesting
	fun chipCenter(filter: ModsCatalog.Filter): IntArray {
		val b = chipBounds(filter)
		if (b.size != 4) return IntArray(0)
		return intArrayOf(b[0] + b[2] / 2, b[1] + b[3] / 2)
	}

	@VisibleForTesting
	fun searchBounds(): IntArray = filterBar?.searchBounds?.clone() ?: IntArray(0)

	@VisibleForTesting
	fun searchCenter(): IntArray {
		val b = searchBounds()
		if (b.size != 4) return IntArray(0)
		return intArrayOf(b[0] + b[2] / 2, b[1] + b[3] / 2)
	}

	@VisibleForTesting
	fun cardBounds(visibleIndex: Int): IntArray {
		val card = cards.getOrNull(visibleIndex) ?: return IntArray(0)
		return intArrayOf(card.x, card.y - scroll.toInt(), card.w, card.height)
	}

	@VisibleForTesting
	fun cardCenter(visibleIndex: Int): IntArray {
		val b = cardBounds(visibleIndex)
		if (b.size != 4) return IntArray(0)
		return intArrayOf(b[0] + b[2] / 2, b[1] + b[3] / 2)
	}

	@VisibleForTesting
	fun focusedControl(): String? = activeControl

	@VisibleForTesting
	fun keyboardFocusOrder(): List<String> = focusOrder()

	@VisibleForTesting
	fun stateTagStrings(): List<String> = listOf(stateCore, stateRendering, stateUtility, stateYourOwn, stateDisabled)

	// ── model ───────────────────────────────────────────────────────────────────────────────

	class ModInfo @JvmOverloads constructor(
		@JvmField val id: String,
		@JvmField val name: String,
		@JvmField val version: String,
		@JvmField val authors: String,
		@JvmField val icon: Identifier? = null,
		@JvmField val toggleable: Boolean = false,
		@JvmField val targetEnabled: Boolean = true,
		@JvmField val loadedNow: Boolean = true,
		@JvmField val builtin: Boolean = false,
		@JvmField val originJar: Path? = null,
		@JvmField val pendingRestart: Boolean = false,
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
		@JvmField val toggleable: Boolean = false,
		@JvmField val targetEnabled: Boolean = true,
		@JvmField val stateLabel: String = "",
		@JvmField val pendingRestart: Boolean = false,
	) {
		@JvmField
		val height: Int = 7 + TITLE_H + max(1, rows.size) * LINE_H + 6 + 24
		@JvmField
		val toggleBounds: IntArray = IntArray(4)
	}

	companion object {
		private const val HEADER_H = 36
		private const val FOOTER_H = 10
		private const val INSET = 12
		private const val CONTENT_GAP = 8
		private const val BUTTON_PAD_X = 8
		private const val TITLE_H = 14
		private const val LINE_H = 12
		private const val SCROLL_STEP = 24.0
		private const val TOGGLE_W = 30
		private const val TOGGLE_H = 16
		private const val CHIP_PAD_X = 8
		private const val CHIP_COUNT_GAP = 4
		private const val SEARCH_TEXT_PAD = 10

		private const val CONTROL_BACK = "back"
		private const val CONTROL_SEARCH = "search"
		private const val CHIP_PREFIX = "chip:"
		private const val CARD_PREFIX = "card:"
	}
}
