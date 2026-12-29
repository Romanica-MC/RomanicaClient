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
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.math.max
import kotlin.math.min

import com.google.gson.JsonParser
import com.mojang.blaze3d.platform.NativeImage
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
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
	private var stateBuiltin = ""
	private var stateRestart = ""
	private var backBounds = IntArray(4)

	private var loadedMods: List<ModInfo> = emptyList()
	private var cards: List<Card> = emptyList()
	private var pendingMoves: MutableList<ModTogglePolicy.PendingMove> = mutableListOf()

	override fun init() {
		super.init()
		titleText = title.string
		backLabel = Component.translatable("imperium.mods.back").string
		stateEnabled = Component.translatable("imperium.mods.state.enabled").string
		stateDisabled = Component.translatable("imperium.mods.state.disabled").string
		stateCore = Component.translatable("imperium.mods.state.core").string
		stateBuiltin = Component.translatable("imperium.mods.state.builtin").string
		stateRestart = Component.translatable("imperium.mods.state.restart_required").string
		val backW = ImperiumFonts.width(font, backLabel, ImperiumFonts.BARLOW_SEMIBOLD) + 16
		backBounds = intArrayOf(INSET, HEADER_H / 2 - 9, backW, 18)
		rebuild()
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	override fun resize(width: Int, height: Int) {
		super.resize(width, height)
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
		for (card in cards) {
			val y = card.y - scroll.toInt()
			if (y + card.height < top || y > bottom) continue
			drawCard(graphics, card, y, mouseX, mouseY)
		}
		graphics.disableScissor()
		drawScrollbar(graphics, top, bottom)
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

		val built = ArrayList<ModInfo>()
		val seenIds = HashSet<String>()

		for (container in FabricLoader.getInstance().getAllMods()) {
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

		val cardList = ArrayList<Card>(built.size)
		var y = HEADER_H + 4 + CONTENT_GAP
		for ((index, mod) in built.withIndex()) {
			val rows = ArrayList<Row>(2)
			rows.add(Row("Version: " + mod.version, null, Theme.OVERLAY_TEXT, 0, false))
			rows.add(Row(mod.authors, null, Theme.TEXT_SECONDARY, 0, false))
			val stateLabel = if (mod.toggleable) "" else stateLabelFor(mod)
			val card = Card(mod.name, rows, cardX(), y, cardW(), index, mod.toggleable, mod.targetEnabled, stateLabel, mod.pendingRestart)
			cardList.add(card)
			y += card.height + CARD_GAP
		}
		cards = cardList
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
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

	private fun contentHeight(): Int {
		if (cards.isEmpty()) return 0
		val first = HEADER_H + 4 + CONTENT_GAP
		return cards.last().y + cards.last().height - first
	}

	private fun maxScroll(): Double =
		max(0.0, contentHeight() - (height - HEADER_H - 4 - FOOTER_H).toDouble())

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
			val rows = ArrayList<Row>(2)
			rows.add(Row("Version: " + m.version, null, Theme.OVERLAY_TEXT, 0, false))
			rows.add(Row(m.authors, null, Theme.TEXT_SECONDARY, 0, false))
			val stateLabel = if (m.toggleable) "" else stateLabelFor(m)
			val card = Card(m.name, rows, cardX(), y, cardW(), i, m.toggleable, m.targetEnabled, stateLabel, m.pendingRestart)
			cardList.add(card)
			y += card.height + CARD_GAP
		}
		cards = cardList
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
		private const val CARD_GAP = 8
		private const val TITLE_H = 14
		private const val LINE_H = 12
		private const val SCROLL_STEP = 24.0
		private const val TOGGLE_W = 30
		private const val TOGGLE_H = 16
	}
}
