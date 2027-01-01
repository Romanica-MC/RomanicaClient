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
import com.mojang.blaze3d.platform.NativeImage
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import io.github.axolotlclient.util.notifications.Notifications
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.ModContainer
import net.fabricmc.loader.api.metadata.ModMetadata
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

	private var loadedMods: List<ModInfo> = emptyList()
	private var cards: List<Card> = emptyList()
	private var pendingMoves: MutableList<ModTogglePolicy.PendingMove> = mutableListOf()
	private var problems: List<ModProblem> = emptyList()
	private var lastToastTitle: String? = null
	private var lastToastDesc: String? = null
	private var problemsOverlayOpen: Boolean = false

	override fun init() {
		super.init()
		titleText = title.string
		backLabel = Component.translatable("imperium.mods.back").string
		stateEnabled = Component.translatable("imperium.mods.state.enabled").string
		stateDisabled = Component.translatable("imperium.mods.state.disabled").string
		stateCore = Component.translatable("imperium.mods.state.core").string
		stateRendering = Component.translatable("imperium.mods.tag.rendering").string
		stateUtility = Component.translatable("imperium.mods.tag.utility").string
		stateYourOwn = Component.translatable("imperium.mods.tag.your_own_mod").string
		stateBuiltin = Component.translatable("imperium.mods.state.builtin").string
		stateRestart = Component.translatable("imperium.mods.state.restart_required").string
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
		if (problemsOverlayOpen) drawProblemsOverlay(graphics, mouseX, mouseY)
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
		val buttonW = ImperiumFonts.width(font, folderButtonLabel, ImperiumFonts.BARLOW_SEMIBOLD) + BUTTON_PAD_X * 2
		val countW = ImperiumFonts.width(font, problemText, ImperiumFonts.BARLOW)
		val banner = ModsBannerLayout.compute(cardX(), CONTENT_START_Y, cardW(), buttonW, countW)
		bannerLayout = banner

		// Build cards below the banner; the banner is the first row of the scrollable grid.
		val cardList = ArrayList<Card>(loadedMods.size)
		var y = banner.cardStartY
		for ((index, mod) in loadedMods.withIndex()) {
			val rows = ArrayList<Row>(3)
			rows.add(Row("Version: " + mod.version, null, Theme.OVERLAY_TEXT, 0, false))
			rows.add(Row(mod.authors, null, Theme.TEXT_SECONDARY, 0, false))
			rows.add(Row(modTagsLabel(mod), null, Theme.TEXT_SECONDARY, 0, false))
			val stateLabel = if (mod.toggleable) "" else stateLabelFor(mod)
			val card = Card(mod.name, rows, cardX(), y, cardW(), index, mod.toggleable, mod.targetEnabled, stateLabel, mod.pendingRestart)
			cardList.add(card)
			y += card.height + ModsBannerLayout.CARD_GAP
		}
		cards = cardList
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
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
		val top = HEADER_H + 4
		val bottom = height - FOOTER_H
		if (my >= top && my < bottom) {
			val banner = bannerLayout
			if (banner != null && hit(banner.buttonBoundsAt(scroll.toInt()), mx, my)) {
				openModsFolder()
				return true
			}
			for (card in cards) {
				if (!card.toggleable) continue
				val y = card.y - scroll.toInt()
				val bounds = card.toggleBounds
				if (hit(bounds, mx, my)) {
					toggleMod(card.index)
					return true
				}
				// Also allow clicking the whole right-side area of the card for ergonomics.
				val rightX = card.x + card.w - TOGGLE_W - 16
				if (mx >= rightX && mx < card.x + card.w && my >= y && my < y + card.height) {
					toggleMod(card.index)
					return true
				}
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
		// Rebuild cards to refresh labels/bounds.
		val cardList = ArrayList<Card>(loadedMods.size)
		var y = HEADER_H + 4 + CONTENT_GAP
		for ((i, m) in loadedMods.withIndex()) {
			val rows = ArrayList<Row>(3)
			rows.add(Row("Version: " + m.version, null, Theme.OVERLAY_TEXT, 0, false))
			rows.add(Row(m.authors, null, Theme.TEXT_SECONDARY, 0, false))
			rows.add(Row(modTagsLabel(m), null, Theme.TEXT_SECONDARY, 0, false))
			val stateLabel = if (m.toggleable) "" else stateLabelFor(m)
			val card = Card(m.name, rows, cardX(), y, cardW(), i, m.toggleable, m.targetEnabled, stateLabel, m.pendingRestart)
			cardList.add(card)
			y += card.height + ModsBannerLayout.CARD_GAP
		}
		cards = cardList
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
		private const val CONTENT_START_Y = HEADER_H + 4 + CONTENT_GAP
		private const val BUTTON_PAD_X = 8
		private const val TITLE_H = 14
		private const val LINE_H = 12
		private const val SCROLL_STEP = 24.0
		private const val TOGGLE_W = 30
		private const val TOGGLE_H = 16
	}
}
