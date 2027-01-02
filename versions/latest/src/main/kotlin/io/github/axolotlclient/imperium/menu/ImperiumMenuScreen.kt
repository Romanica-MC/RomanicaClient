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

import kotlin.math.max
import kotlin.math.min
import java.util.Locale
import java.util.concurrent.CompletableFuture

import com.mojang.blaze3d.platform.InputConstants
import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.AxolotlClientConfig.impl.util.ConfigStyles
import io.github.axolotlclient.AxolotlClientConfigCommon
import io.github.axolotlclient.bridge.render.AxoRenderContext
import io.github.axolotlclient.bridge.util.AxoI18n
import io.github.axolotlclient.config.profiles.Profiles
import io.github.axolotlclient.imperium.AfkAcknowledgement
import io.github.axolotlclient.imperium.AfkAcknowledgementScreen
import io.github.axolotlclient.imperium.ServerGating
import io.github.axolotlclient.imperium.account.AccountOverviewApi
import io.github.axolotlclient.imperium.account.AccountOverviewLoader
import io.github.axolotlclient.imperium.account.AccountOverviewState
import io.github.axolotlclient.imperium.account.AccountScreen
import io.github.axolotlclient.imperium.account.CosmeticsPageContent
import io.github.axolotlclient.imperium.account.CosmeticsPageModel
import io.github.axolotlclient.imperium.account.CosmeticsSummary
import io.github.axolotlclient.imperium.account.LiveAccountOverviewApi
import io.github.axolotlclient.imperium.account.SectionState
import io.github.axolotlclient.imperium.account.UnavailableReason
import io.github.axolotlclient.imperium.hud.ImperiumHudEditScreen
import io.github.axolotlclient.imperium.social.SocialScreen
import io.github.axolotlclient.imperium.legion.LegionScreen
import io.github.axolotlclient.imperium.macros.MacrosScreen
import io.github.axolotlclient.imperium.mods.ModsScreen
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import io.github.axolotlclient.imperium.theme.ImperiumIcons
import io.github.axolotlclient.modules.auth.Auth
import io.github.axolotlclient.modules.hud.HudEditScreen
import io.github.axolotlclient.modules.hud.HudManagerCommon
import io.github.axolotlclient.modules.hud.gui.component.HudEntry
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import org.jetbrains.annotations.VisibleForTesting

/**
 * The Imperium module menu, UI v3 (docs/design/README.md): a full-screen shell with a 270px
 * sidebar (135 GUI px), category segments, search and an enabled-count badge, and a 3-column
 * grid of module cards in four states (default / hover / enabled / blocked-by-server). Clicking
 * a card toggles the module; its gear opens the module's settings INLINE — v3 setting rows
 * (44 CSS px / 22 GUI px, section headers, half-width boolean pairs, a reset icon per row)
 * built from the same ConfigStyles widgets Axolotl's config screens use.
 *
 * All v3 sizes are the spec's CSS measurements halved (the mockups are 1920x1080 CSS px =
 * GUI px at 1080p / GUI scale 2), so item icons land on their native 16px sprite.
 *
 * The older CARVED (chiseled stone, [CarvedTheme]) and CLASSIC (flat dark-and-gold) themes
 * keep their original centered-panel rendering as fallbacks.
 */
class ImperiumMenuScreen @JvmOverloads constructor(
	private val parent: Screen?,
	private val accountApi: AccountOverviewApi = LiveAccountOverviewApi,
) :
	Screen(Component.translatable("imperium.menu.title")) {
	// CLASSIC palette
	private val bg = 0xE6100D10.toInt()
	private val sidebarColor = 0xF0181316.toInt()
	private val card = 0xFF211A1F.toInt()
	private val cardHover = 0xFF2B2228.toInt()
	private val gold = 0xFFD4AF37.toInt()
	private val crimson = 0xFF8E1F2F.toInt()
	private val textColor = 0xFFEDE6DA.toInt()
	private val muted = 0xFF9A8F86.toInt()
	private val toggleOff = 0xFF4A4045.toInt()
	private val settingsBg = 0xF0141013.toInt()

	// CARVED palette (see CarvedTheme for the full ramp)
	private val sidebarCarved = 0xF013100D.toInt()
	private val cardNameOn = 0xFFE0D1B8.toInt()
	private val cardNameOff = 0xFFC7BEB2.toInt()
	private val settingsTextCarved = 0xFFCFC5B4.toInt()

	private var allEntries: List<MenuEntry> = listOf()
	private var visible: List<MenuEntry> = listOf()
	private var category: MenuCategory = lastCategory
	private var query = ""
	private var scroll = 0.0
	private lateinit var search: EditBox
	private lateinit var editHudButton: ImperiumButton
	private lateinit var profilesButton: ImperiumButton
	private lateinit var allSettingsButton: ImperiumButton
	private lateinit var accountButton: ImperiumButton
	private lateinit var legionButton: ImperiumButton
	private lateinit var storeButton: ImperiumButton
	private lateinit var cosmeticsButton: ImperiumButton

	// v3 adaptive metrics (recomputed in init: the sidebar compresses on short windows and the
	// segment chips wrap when the content column cannot hold them in one row).
	private var navItemH = V3_NAV_H
	private var navGap = V3_NAV_GAP
	private var navTop = 0
	private var footerCompact = false
	private var navScroll = 0.0
	private var segmentBands = 1
	private var footerRectsCache: List<FooterPillLayout.Rect> = emptyList()
	private var footerBlockHeightCache = 0

	/** x/y of each segment chip, indexed by [MenuCategory] ordinal. */
	private var segmentPos = arrayOfNulls<IntArray>(0)

	// Cached per-frame text: category chip labels/widths and the header strings are
	// translation lookups + allocations that used to run every frame (once per chip for
	// the labels). Rebuilt on layout (init/resize) and when the settings panel toggles,
	// which are the only things that change them.
	private var segmentLabelsCache: List<String> = emptyList()
	private var segmentWidthCache = IntArray(0)
	private var headerCacheW = -1
	private var headerTitleTrunc = ""
	private var headerDescriptionTrunc = ""

	// The enabled-count badge: the count is cheap to recompute, the translatable format
	// is not, so only the string rebuilds when the count actually changes.
	private var enabledBadgeCount = -1
	private var enabledBadgeText = ""

	// v3 motion state: the sliding nav pill, per-card hover fades and per-control press fades.
	private var pillFromY = 0f
	private var pillY = 0f
	private var pillStartMs = 0L
	private var pillInit = false
	private val hoverT = HashMap<String, Float>()
	private val pressT = HashMap<String, Float>()

	/** The hand-drawn control currently held by the mouse (its press fade runs to 1). */
	private var pressedKey: String? = null
	private var lastFrameMs = 0L

	// Keyboard focus cursor (v3 + legacy): nav and grid are separate zones. Mouse movement
	// clears the cursor so hover and keyboard focus never fight (issue #148/#150).
	private enum class FocusZone { NONE, NAV, GRID }
	private var focusZone: FocusZone = FocusZone.NONE
	private var focusedNav: Int = -1
	private var focusedCard: Int = -1

	// The inline settings panel. While open, the card grid is not drawn and the search box
	// is parked (removed from the widget tree) so nothing steals input or peeks out from
	// under the panel; closing restores it and saves the config.
	private var settingsEntry: MenuEntry? = null

	// The inline profiles page (replaces the card grid). Renders the profile list and
	// actions inside the shell; back returns to the module grid.
	private var profilesPageOpen = false

	// The in-shell Cosmetics page: read-only equipped slots and owned cosmetics from the
	// account overview API. Independent of the settings/profiles pages; back returns to grid.
	private var cosmeticsPageOpen = false
	private var cosmeticsState: SectionState<CosmeticsSummary> = SectionState.Loading
	private var cosmeticsContent: CosmeticsPageContent = CosmeticsPageContent.Loading
	private val cosmeticsRows = ArrayList<CosmeticsDisplayRow>()
	private var cosmeticsScroll = 0.0

	/** Drops completions superseded by a newer refresh or by closing the page. */
	private var cosmeticsGeneration = 0
	private var cosmeticsLoads = 0
	private val profileNameBoxes = ArrayList<EditBox>()
	private var profilesScroll = 0.0
	private var pendingDeleteProfile: Profiles.Profile? = null

	// Callback hook for the HUD editor's context menu: the element whose settings the editor
	// asked to open, consumed by init() right after the entries are built.
	private var pendingHudEntry: HudEntry? = null

	// Same hook for the title screen's client-settings circle: open the general options
	// page inline as soon as the menu initialises (see requestGeneralSettings).
	private var pendingGeneralSettings = false

	// The HUD element shown in the settings page's sticky live preview (v3 HUD modules only).
	private var previewHudEntry: HudEntry? = null
	private val settingsRows = ArrayList<SettingsRow>()
	private var settingsScroll = 0.0

	private var panelX = 0
	private var panelY = 0
	private var panelW = 0
	private var panelH = 0

	override fun init() {
		allEntries = MenuEntries.build()

		panelW = min(width - 24, 560)
		panelH = min(height - 24, 340)
		panelX = (width - panelW) / 2
		panelY = (height - panelH) / 2
		headerCacheW = -1

		if (v3()) {
			layoutV3Sidebar()
			layoutV3Segments()
			search = EditBox(
				font, searchX() + V3_SEARCH_ICON_W + 4, searchY() + 4,
				V3_SEARCH_W - V3_SEARCH_ICON_W - 12, V3_SEARCH_H - 8,
				Component.translatable("imperium.menu.search")
			)
			search.setHint(Component.translatable("imperium.menu.search"))
			search.setBordered(false)
			search.setTextColor(Theme.TEXT)
			search.setValue(query)
			search.setResponder { value: String ->
				query = value
				scroll = 0.0
				refilter()
			}
			if (settingsEntry == null && !profilesPageOpen && !cosmeticsPageOpen && searchVisible()) {
				addRenderableWidget(search)
				// Typing should search straight away.
				setInitialFocus(search)
			} else if (settingsEntry != null) {
				// Window resized while the settings panel is open: rebuild its widgets at the
				// new layout but keep the panel (and the scroll position) open.
				buildSettingsRows(settingsEntry!!.settings())
				addSettingsWidgets()
				clampSettingsScroll()
				layoutSettingsWidgets()
			} else if (profilesPageOpen) {
				rebuildProfileNameBoxes()
				clampProfilesScroll()
				layoutProfileNameBoxes()
			} else if (cosmeticsPageOpen) {
				rebuildCosmeticsRows()
				clampCosmeticsScroll()
			}
			refilter()
			openPendingHudEntrySettings()
			openPendingGeneralSettings()
			return
		}

		search = EditBox(font, panelX + panelW - 138, panelY + 7, 130, 16, Component.translatable("imperium.menu.search"))
		search.setHint(Component.translatable("imperium.menu.search"))
		search.setValue(query)
		search.setResponder { value: String ->
			query = value
			scroll = 0.0
			refilter()
		}
		val buttonY = panelY + LegacyMenuLayout.actionY(panelH, 0)
		val buttonX = panelX + SIDEBAR_W + GAP
		editHudButton = ImperiumButton(
			buttonX, buttonY, 80, 20, Component.translatable("imperium.menu.edit_hud")
		) { minecraft!!.gui.setScreen(ImperiumHudEditScreen(this)) }
		profilesButton = ImperiumButton(
			buttonX + 84, buttonY, 80, 20, Component.translatable("imperium.menu.profiles")
		) { openProfilesPage() }
		allSettingsButton = ImperiumButton(
			buttonX + 168, buttonY, 90, 20, Component.translatable("imperium.menu.all_settings")
		) { openGeneralSettings() }
		val secondaryButtonY = panelY + LegacyMenuLayout.actionY(panelH, 1)
		accountButton = ImperiumButton(
			buttonX + 84, secondaryButtonY, 80, 20, Component.translatable("imperium.menu.account")
		) { minecraft!!.gui.setScreen(AccountScreen(this)) }
		legionButton = ImperiumButton(
			buttonX + 168, secondaryButtonY, 80, 20, Component.translatable("imperium.menu.legion")
		) { minecraft!!.gui.setScreen(LegionScreen(this)) }
		storeButton = ImperiumButton(
			buttonX, secondaryButtonY, 80, 20, Component.translatable("imperium.menu.store")
		) { StoreLinks.open(this, Auth.getInstance().getCurrent()) }
		val tertiaryButtonY = panelY + LegacyMenuLayout.actionY(panelH, 2)
		cosmeticsButton = ImperiumButton(
			buttonX, tertiaryButtonY, 80, 20, Component.translatable("imperium.menu.cosmetics")
		) { openCosmeticsPage() }

		if (settingsEntry == null && !profilesPageOpen && !cosmeticsPageOpen) {
			addRenderableWidget(search)
			setInitialFocus(search)
			addRenderableWidget(editHudButton)
			addRenderableWidget(profilesButton)
			addRenderableWidget(allSettingsButton)
			addRenderableWidget(accountButton)
			addRenderableWidget(legionButton)
			addRenderableWidget(storeButton)
			addRenderableWidget(cosmeticsButton)
		} else if (settingsEntry != null) {
			buildSettingsRows(settingsEntry!!.settings())
			addSettingsWidgets()
			clampSettingsScroll()
			layoutSettingsWidgets()
		} else if (profilesPageOpen) {
			// profiles page open: keep footer buttons available but rebuild name boxes
			addRenderableWidget(editHudButton)
			addRenderableWidget(profilesButton)
			addRenderableWidget(allSettingsButton)
			addRenderableWidget(accountButton)
			addRenderableWidget(storeButton)
			addRenderableWidget(cosmeticsButton)
			rebuildProfileNameBoxes()
			clampProfilesScroll()
			layoutProfileNameBoxes()
		} else {
			// cosmetics page open: keep the legacy footer buttons available
			addRenderableWidget(editHudButton)
			addRenderableWidget(profilesButton)
			addRenderableWidget(allSettingsButton)
			addRenderableWidget(accountButton)
			addRenderableWidget(legionButton)
			addRenderableWidget(storeButton)
			addRenderableWidget(cosmeticsButton)
			clampCosmeticsScroll()
		}

		refilter()
		openPendingHudEntrySettings()
		openPendingGeneralSettings()
	}

	/**
	 * Consumes a settings request from the HUD editor's context menu (see
	 * [openWithHudSettings]): finds the element's card and opens its inline settings panel.
	 */
	private fun openPendingHudEntrySettings() {
		val hud = pendingHudEntry ?: return
		pendingHudEntry = null
		val wanted = "hud/" + hud.getId().toString()
		var index = visible.indexOfFirst { it.id() == wanted }
		if (index < 0) {
			// `visible` is filtered by the remembered category, which is static and survives
			// across menu sessions (`lastCategory`). If the player last browsed another
			// category the element is not in `visible` and the request would be silently
			// dropped — so reset to ALL first, exactly like openGeneralSettings does.
			selectCategory(MenuCategory.ALL)
			index = visible.indexOfFirst { it.id() == wanted }
		}
		if (index >= 0) {
			openSettings(index)
		}
	}

	/** Consumes a title-screen request to open on the general options page (see companion). */
	private fun openPendingGeneralSettings() {
		if (!pendingGeneralSettings) return
		pendingGeneralSettings = false
		openGeneralSettings()
	}

	private fun clearKeyboardFocus() {
		focusZone = FocusZone.NONE
		focusedNav = -1
		focusedCard = -1
	}

	private fun clampFocusedCard() {
		if (visible.isEmpty()) {
			focusedCard = -1
			if (focusZone == FocusZone.GRID) focusZone = FocusZone.NONE
			return
		}
		if (focusedCard >= visible.size) focusedCard = visible.size - 1
		if (focusedCard < -1) focusedCard = -1
	}

	/** Keeps the focused card fully inside the scroll viewport (issue #150). */
	private fun ensureFocusedCardVisible() {
		if (focusedCard < 0 || focusedCard >= visible.size) return
		val row = focusedCard / columns()
		val cardTopInContent = listTopInset() + row * (cardH() + cardGap())
		val cardBottomInContent = cardTopInContent + cardH()
		// Leave room for the outer focus ring so the grid scissor never clips it (#149).
		val ringPad = ButtonVisualState.FOCUS_RING_WIDTH
		if (cardTopInContent - ringPad < scroll) {
			scroll = (cardTopInContent - ringPad).coerceAtLeast(0).toDouble()
		} else if (cardBottomInContent + ringPad > scroll + contentH()) {
			scroll = (cardBottomInContent + ringPad - contentH()).toDouble()
		}
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
	}

	private fun moveNavFocus(delta: Int) {
		val count = MenuCategory.entries.size
		if (count == 0) return
		val current = if (focusedNav in 0 until count) focusedNav else navIndex(category)
		focusedNav = Math.floorMod(current + delta, count)
		focusZone = FocusZone.NAV
		ensureFocusedNavVisible()
	}

	private fun ensureFocusedNavVisible() {
		if (!v3() || focusedNav < 0) return
		val top = navItemY(focusedNav)
		val bottom = top + navItemH
		val viewTop = navTop
		val viewBottom = navClipBottom()
		if (top - navScroll < viewTop) {
			navScroll = (top - viewTop).toDouble()
		} else if (bottom - navScroll > viewBottom) {
			navScroll = (bottom - viewBottom).toDouble()
		}
		navScroll = Mth.clamp(navScroll, 0.0, maxNavScroll())
	}

	/** Moves the keyboard cursor from the first card column back to the sidebar (#148). */
	private fun focusSidebarFromGrid() {
		focusedCard = -1
		focusedNav = navIndex(category)
		focusZone = FocusZone.NAV
		ensureFocusedNavVisible()
	}

	private fun moveCardFocus(dx: Int, dy: Int) {
		if (visible.isEmpty()) return
		val cols = columns().coerceAtLeast(1)
		val current = if (focusedCard in visible.indices) focusedCard else 0
		val row = current / cols
		val col = current % cols
		var nextRow = row + dy
		var nextCol = col + dx
		// horizontal wrap within row is not desired; clamp.
		nextCol = nextCol.coerceIn(0, cols - 1)
		var next = nextRow * cols + nextCol
		if (next < 0) next = 0
		if (next >= visible.size) {
			// If moving down past last row, clamp to last item; if moving right on last row, clamp.
			next = if (dy > 0 || dx > 0) visible.size - 1 else 0
		}
		focusedCard = next
		focusZone = FocusZone.GRID
		ensureFocusedCardVisible()
	}

	private fun activateFocused() {
		when (focusZone) {
			FocusZone.NAV -> {
				val idx = if (focusedNav in MenuCategory.entries.indices) focusedNav else navIndex(category)
				focusedNav = idx
				selectCategory(MenuCategory.entries[idx])
			}
			FocusZone.GRID -> {
				if (focusedCard in visible.indices) {
					openSettings(focusedCard)
				}
			}
			FocusZone.NONE -> {}
		}
	}

	private fun toggleFocusedCard() {
		if (focusZone != FocusZone.GRID || focusedCard !in visible.indices) return
		val entry = visible[focusedCard]
		if (!isBlocked(entry) && entry.hasToggle()) {
			toggleEntry(entry)
		}
	}

	private fun refilter() {
		visible = allEntries
			.filter { e: MenuEntry -> category == MenuCategory.ALL || e.category() == category }
			.filter { entry: MenuEntry ->
				// Resolve translated setting labels here, on the query-change path, so
				// neither matching nor the card tag pays for translations per frame.
				val labels = if (query.isBlank()) {
					emptyList()
				} else {
					entry.settingNames().map { nameKey: String -> translateSettingLabel(nameKey) }
				}
				entry.matchedSettingLabel = entry.settingMatchLabel(query, labels)
				entry.matches(query, labels)
			}
			.sortedWith(compareByDescending<MenuEntry> { pinnedIds.contains(it.id()) }.thenBy { it.name().lowercase(Locale.ROOT) })
		scroll = Mth.clamp(scroll, 0.0, maxScroll())
		clampFocusedCard()
		if (focusZone == FocusZone.GRID) {
			ensureFocusedCardVisible()
		}
	}

	private fun translateSettingLabel(nameKey: String): String =
		try {
			AxoI18n.translate(nameKey)
		} catch (_: AbstractMethodError) {
			nameKey // no bridge implementation (plain unit tests); the raw key still searches
		}

	private fun v3(): Boolean =
		AxolotlClient.config().menuTheme.get() == AxolotlClientConfigCommon.MenuTheme.IMPERIUM

	private fun reduceMotion(): Boolean = AxolotlClient.config().menuReduceMotion.get()

	// ── v3 geometry ──────────────────────────────────────────────────────────────────────────

	/** Chooses the sidebar's density: full spec sizes, or compressed when the window is short. */
	private fun layoutV3Sidebar() {
		navTop = V3_PAD + V3_HEADER_H + V3_NAV_TOP
		val navCount = MenuCategory.entries.size
		footerCompact = height < 460
		updateFooterLayout()
		val footerBlock = footerBlockHeight()
		val available = height - navTop - footerBlock - V3_PILL_TOP - V3_PAD
		var itemH = V3_NAV_H
		var gap = V3_NAV_GAP
		if (navCount * itemH + (navCount - 1) * gap > available) {
			gap = 2
			itemH = Mth.clamp((available - (navCount - 1) * gap) / navCount, 16, V3_NAV_H)
		}
		navItemH = itemH
		navGap = gap
		navScroll = 0.0
	}

	/** Packs the category chips into centred rows that fit the content column. */
	private fun layoutV3Segments() {
		val labels = segmentLabels()
		// Cache the RAW label widths (what segmentWidth callers add the chip padding to);
		// the row packing below works on the padded widths.
		segmentLabelsCache = labels
		segmentWidthCache = IntArray(labels.size) { ImperiumFonts.width(font, labels[it], ImperiumFonts.BARLOW_SEMIBOLD) }
		val widths = segmentWidthCache.map { it + V3_SEG_PAD * 2 }
		val maxRowW = contentW()
		val rows = MenuGrid.v3SegmentRows(widths, maxRowW, V3_SEG_GAP)
		val bands = if (rows.isEmpty()) 0 else rows.max() + 1
		if (bands > MenuGrid.SEGMENT_MAX_BANDS) {
			// #57: at GUI scale 3 in an 854x480 window the chips wrap into ~5 bands and push
			// the card list out of the frame. The sidebar lists the same categories, so the
			// chip row collapses rather than eating the content column.
			segmentPos = arrayOfNulls(labels.size)
			segmentBands = 0
			return
		}
		val pos = arrayOfNulls<IntArray>(labels.size)
		for (row in 0 until bands) {
			val members = rows.indices.filter { rows[it] == row }
			val used = members.sumOf { widths[it] } + (members.size - 1) * V3_SEG_GAP
			var x = V3_SIDEBAR_W + (maxRowW - used) / 2
			for (j in members) {
				pos[j] = intArrayOf(x, bandY() + row * (V3_SEG_H + V3_SEG_GAP))
				x += widths[j] + V3_SEG_GAP
			}
		}
		segmentPos = pos
		segmentBands = bands
	}

	private fun segmentLabels(): List<String> =
		MenuCategory.entries.map { c: MenuCategory -> Component.translatable(c.translationKey()).string }

	/**
	 * A segment chip's label width in the UI font (the chips render in Barlow SemiBold).
	 * Reads the layout-time cache — building it per call re-translated every label. The
	 * lazy fill only covers a theme flip landing without an init pass; normally
	 * layoutV3Segments ran in init.
	 */
	private fun segmentWidth(index: Int): Int {
		ensureSegmentCache()
		return segmentWidthCache[index]
	}

	private fun ensureSegmentCache() {
		if (segmentLabelsCache.isEmpty()) {
			layoutV3Segments()
		}
	}

	private fun searchX(): Int = width - V3_CONTENT_PAD - V3_SEARCH_W

	private fun searchY(): Int = V3_HEADER_Y + 2

	/**
	 * The search pill only renders while it leaves a usable header beside it: at GUI scale 3
	 * on an 854x480 window it would start left of the sidebar (#57).
	 */
	private fun searchVisible(): Boolean = searchX() >= contentX() + V3_MIN_HEADER_W + 6

	/** First chip row's y; the settings back pill shares this line. */
	private fun bandY(): Int = V3_CONTENT_Y + V3_CONTENT_PAD_TOP

	private fun contentX(): Int = if (v3()) V3_SIDEBAR_W + V3_CONTENT_PAD else panelX + SIDEBAR_W + GAP

	private fun contentY(): Int = if (v3()) V3_CONTENT_Y else panelY + LegacyMenuLayout.contentTop()

	private fun contentW(): Int =
		if (v3()) width - V3_SIDEBAR_W - V3_CONTENT_PAD * 2 else panelW - SIDEBAR_W - GAP * 2

	/** The cards/rows list starts below the segment chips (or the back pill line). */
	private fun listTopInset(): Int {
		// The settings page's back pill shares the segment line: keep at least one band so
		// the live preview never covers it when the chips are collapsed (#57).
		val bands = if (settingsEntry != null || cosmeticsPageOpen) max(1, segmentBands) else segmentBands
		return V3_CONTENT_PAD_TOP + bands * (V3_SEG_H + V3_SEG_GAP) + 6
	}

	private fun contentH(): Int =
		if (v3()) max(1, height - contentY() - listTopInset() - V3_LIST_BOTTOM_PAD)
		else LegacyMenuLayout.contentHeight(panelH)

	private fun columns(): Int {
		if (!v3()) {
			return max(2, (contentW() + GAP) / (120 + GAP))
		}
		return MenuGrid.v3Columns(contentW())
	}

	/** True when the tag needs its own line, so the card is drawn one line taller. */
	private fun tagRow(): Boolean = v3() && CardTagLayout.usesTagRow(cardW())

	private fun cardH(): Int = if (v3()) (if (tagRow()) V3_CARD_H_TAG_ROW else V3_CARD_H) else CARD_H

	private fun cardGap(): Int = if (v3()) V3_CARD_GAP else GAP

	private fun cardW(): Int = (contentW() - cardGap() * (columns() - 1)) / columns()

	private fun cardX(index: Int): Int = contentX() + (index % columns()) * (cardW() + cardGap())

	private fun cardY(index: Int): Int = contentY() + listTopInset() + (index / columns()) * (cardH() + cardGap()) - scroll.toInt()

	private fun maxScroll(): Double {
		val rows = (visible.size + columns() - 1) / columns()
		// Cards start listTopInset() below contentY (cardY), so the scrollable distance to
		// bring the last row's bottom to the band bottom includes that inset; without it
		// the last row stops short of the fold (proven by the #44 gametest at 1 column).
		return max(0.0, listTopInset() + rows * (cardH() + cardGap()) - cardGap() - contentH().toDouble())
	}

	private fun inContent(x: Double, y: Double): Boolean =
		x >= contentX() && x < contentX() + contentW() && y >= contentY() && y < contentY() + contentH()

	// v3 card internals (relative to the card's top-left).

	private fun wellX(x: Int): Int = x + 8

	private fun wellY(y: Int): Int = y + (cardH() - V3_WELL) / 2

	private fun cardNameRight(x: Int): Int = x + cardW() - 8

	private fun cardTagX(x: Int): Int = x + CardTagLayout.TAG_INSET

	/** Tag x: its own line starts at the card padding, the inline slot after the icon well. */
	private fun tagX(x: Int): Int = if (tagRow()) x + CardTagLayout.RIGHT_PAD else cardTagX(x)

	/** X of an action glyph's left edge, left to right: power, pin, settings. */
	private fun actionX(x: Int, which: Int): Int =
		x + cardW() - CardTagLayout.RIGHT_PAD - (2 - which) * CardTagLayout.ICON_SLOT - 10

	/** Glyphs stay on the top section's bottom edge when the tag has its own line below. */
	private fun actionY(y: Int): Int = y + (if (tagRow()) V3_CARD_H else cardH()) - 12

	// v3 nav geometry.

	private fun navIndex(target: MenuCategory): Int {
		var index = 0
		for (c in MenuCategory.entries) {
			if (c == target) break
			index++
		}
		return index
	}

	private fun navItemY(index: Int): Int = navTop + index * (navItemH + navGap)

	private fun navClipBottom(): Int = height - V3_PAD - footerBlockHeight() - V3_PILL_TOP

	private fun maxNavScroll(): Double {
		val navBottom = navTop + MenuCategory.entries.size * navItemH + (MenuCategory.entries.size - 1) * navGap
		return max(0.0, (navBottom - navClipBottom()).toDouble())
	}

	@VisibleForTesting
	fun visibleEntries(): List<MenuEntry> = visible

	/** Keyboard focus accessors for gametests (issue #148/#150). -1 means no keyboard cursor. */
	@VisibleForTesting
	fun focusedSidebarIndex(): Int = focusedNav

	@VisibleForTesting
	fun focusedCardIndex(): Int = focusedCard

	@VisibleForTesting
	fun setCategoryForTest(c: MenuCategory) {
		selectCategory(c)
	}

	@VisibleForTesting
	fun clearKeyboardFocusForTest() {
		clearKeyboardFocus()
	}

	/** Grid geometry for layout tests (issue #44): column count, content/card widths, card origins. */
	@VisibleForTesting
	fun gridColumns(): Int = columns()

	@VisibleForTesting
	fun contentWidthPx(): Int = contentW()

	@VisibleForTesting
	fun cardWidthPx(): Int = cardW()

	@VisibleForTesting
	fun cardLeftPx(index: Int): Int = cardX(index)

	/** Top and bottom of the scrollable content band, in GUI coordinates. */
	@VisibleForTesting
	fun contentBand(): IntArray = intArrayOf(contentY(), contentY() + contentH())

	/** Number of wrapped segment-chip bands; 0 when the narrow layout hides the chips (#57). */
	@VisibleForTesting
	fun segmentBandCount(): Int = segmentBands

	/** Width available to the content header's title/description (#57). */
	@VisibleForTesting
	fun headerWidthPx(): Int = headerWidth()

	/** The search pill rect (x, y, w, h), or null when the narrow layout hides it (#57). */
	@VisibleForTesting
	fun searchPillBounds(): IntArray? =
		if (searchVisible()) intArrayOf(searchX(), searchY(), V3_SEARCH_W, V3_SEARCH_H) else null

	/** The enabled-count badge rect (x, y, w, h), or null when the narrow layout hides it (#57). */
	@VisibleForTesting
	fun enabledBadgeBounds(): IntArray? =
		if (enabledBadgeVisible()) intArrayOf(badgeX(), V3_HEADER_Y + 3, enabledBadgeWidth(), V3_BADGE_H) else null

	/** The header title as drawn (already truncated to [headerWidthPx]). */
	@VisibleForTesting
	fun headerTitleText(): String {
		ensureHeaderCache()
		return headerTitleTrunc
	}

	/** The header description as drawn (already truncated to [headerWidthPx]). */
	@VisibleForTesting
	fun headerDescriptionText(): String {
		ensureHeaderCache()
		return headerDescriptionTrunc
	}

	@VisibleForTesting
	fun headerTitleWidth(): Int = ImperiumFonts.width(font, headerTitleTrunc, ImperiumFonts.BARLOW_SEMIBOLD)

	@VisibleForTesting
	fun maxScrollAmount(): Double = maxScroll()

	/** Geometry of the v3 footer pills, shared by rendering, hit tests and tests. */
	private fun updateFooterLayout() {
		footerRectsCache = if (footerCompact) {
			FooterPillLayout.compactRects(V3_FOOTER_PILLS, height, V3_SIDEBAR_W, V3_PAD, V3_PILL_COMPACT, V3_SEG_GAP)
		} else {
			FooterPillLayout.fullRects(V3_FOOTER_PILLS, height, V3_PAD, V3_SIDEBAR_W - V3_PAD * 2, V3_PILL_H, V3_PILL_GAP)
		}
		footerBlockHeightCache = if (footerCompact) {
			FooterPillLayout.compactHeight(V3_FOOTER_PILLS, V3_SIDEBAR_W, V3_PAD, V3_PILL_COMPACT, V3_SEG_GAP)
		} else {
			FooterPillLayout.fullHeight(V3_FOOTER_PILLS, V3_PILL_H, V3_PILL_GAP)
		}
	}

	private fun footerPillRects(): List<FooterPillLayout.Rect> {
		if (footerRectsCache.isEmpty()) updateFooterLayout()
		return footerRectsCache
	}

	private fun footerBlockHeight(): Int {
		if (footerBlockHeightCache == 0) updateFooterLayout()
		return footerBlockHeightCache
	}

	private fun footerPillCenter(index: Int): IntArray {
		val rect = footerPillRects().getOrNull(index) ?: return intArrayOf(0, 0)
		return intArrayOf(rect.centerX(), rect.centerY())
	}

	/** Bounds (x, y, w, h) of a footer pill, or null when the index is out of range. */
	@VisibleForTesting
	fun footerPillBounds(index: Int): IntArray? =
		footerPillRects().getOrNull(index)?.let { intArrayOf(it.x, it.y, it.w, it.h) }

	@VisibleForTesting
	fun footerPillCount(): Int = V3_FOOTER_PILLS

	@VisibleForTesting
	fun sidebarWidthPx(): Int = V3_SIDEBAR_W

	/** Centre of the footer Legion pill, in GUI coordinates. */
	@VisibleForTesting
	fun legionPillCenter(): IntArray = footerPillCenter(3)

	/** Centre of the footer Social pill, in GUI coordinates. */
	@VisibleForTesting
	fun socialPillCenter(): IntArray = footerPillCenter(4)

	/** Centre of the footer Account pill, in GUI coordinates. */
	@VisibleForTesting
	fun accountPillCenter(): IntArray = footerPillCenter(5)

	/** Centre of the footer Store pill, in GUI coordinates. */
	@VisibleForTesting
	fun storePillCenter(): IntArray = footerPillCenter(6)

	/** Centre of the footer Mods pill, in GUI coordinates. */
	@VisibleForTesting
	fun modsPillCenter(): IntArray = footerPillCenter(7)

	/** Centre of the footer Profiles pill, in GUI coordinates. */
	@VisibleForTesting
	fun profilesPillCenter(): IntArray = footerPillCenter(1)

	/** Centre of the footer Cosmetics pill, in GUI coordinates. */
	@VisibleForTesting
	fun cosmeticsPillCenter(): IntArray = footerPillCenter(8)

	/** Centre of the inline page back pill (settings/profiles), in GUI coordinates. */
	@VisibleForTesting
	fun backPillCenter(): IntArray = if (v3()) {
		intArrayOf(contentX() + 22, bandY() - 2 + (V3_SEG_H + 2) / 2)
	} else {
		intArrayOf(settingsBackX() + SETTINGS_BACK_W / 2, settingsBackY() + SETTINGS_BACK_H / 2)
	}

	/** Scrolls the grid to its end (test hook; restores via [clearGridScrollForTest]). */
	@VisibleForTesting
	fun scrollGridToEndForTest() {
		scroll = maxScroll()
	}

	@VisibleForTesting
	fun clearGridScrollForTest() {
		scroll = 0.0
	}

	/** Centre of the card body (away from the actions), in GUI coordinates. */
	@VisibleForTesting
	fun cardBodyCenter(index: Int): IntArray = intArrayOf(cardX(index) + cardW() / 3, cardY(index) + cardH() / 2)

	/** Centre of the card's settings gear, in GUI coordinates. */
	@VisibleForTesting
	fun cardGearCenter(index: Int): IntArray =
		intArrayOf(actionX(cardX(index), 2) + 5, actionY(cardY(index)) + 5)

	/** Index of the visible card with the given entry id, or -1. */
	@VisibleForTesting
	fun indexOfEntryId(id: String): Int = visible.indexOfFirst { it.id() == id }

	/** Opens settings for the entry with [id] (resets to ALL if filtered out). */
	@VisibleForTesting
	fun openEntrySettingsById(id: String): Boolean {
		var index = visible.indexOfFirst { it.id() == id }
		if (index < 0) {
			selectCategory(MenuCategory.ALL)
			index = visible.indexOfFirst { it.id() == id }
		}
		if (index < 0) return false
		openSettings(index)
		return true
	}

	/** Centre of the card's power glyph, in GUI coordinates. */
	@VisibleForTesting
	fun cardPowerCenter(index: Int): IntArray =
		intArrayOf(actionX(cardX(index), 0) + 5, actionY(cardY(index)) + 5)

	/** Centre of the card's pin glyph, in GUI coordinates. */
	@VisibleForTesting
	fun cardPinCenter(index: Int): IntArray =
		intArrayOf(actionX(cardX(index), 1) + 4, actionY(cardY(index)) + 3)

	/** True when the card renders in the blocked-by-server state ([ServerGating] denies it). */
	@VisibleForTesting
	fun isCardBlocked(index: Int): Boolean =
		index >= 0 && index < visible.size && isBlocked(visible[index])

	/** The tag line the card renders (blocked reason, pin, or matched setting), or null. */
	@VisibleForTesting
	fun cardTagText(index: Int): String? =
		if (index >= 0 && index < visible.size) tagLabel(visible[index]) else null

	/** Drawn bounds of the card tag (x, y, width, line height), or null when it has none. */
	@VisibleForTesting
	fun cardTagBounds(index: Int): IntArray? {
		if (index < 0 || index >= visible.size) return null
		val tag = tagLabel(visible[index]) ?: return null
		return intArrayOf(tagX(cardX(index)), cardY(index) + cardH() - 13, ImperiumFonts.width(font, tag), font.lineHeight)
	}

	private val settingTagPrefix: String by lazy {
		Component.translatable("imperium.menu.setting_match", "").string
	}

	private fun tagFor(entry: MenuEntry): CardTag.Kind =
		CardTag.kind(isBlocked(entry), entry.matchedSettingLabel, pinnedIds.contains(entry.id()))

	private fun tagLabel(entry: MenuEntry): String? = tagLabel(tagFor(entry), entry.matchedSettingLabel)

	private fun tagLabel(tag: CardTag.Kind, settingLabel: String?): String? {
		val maxWidth = CardTagLayout.tagWidth(cardW())
		return when (tag) {
			CardTag.Kind.BLOCKED ->
				ImperiumFonts.truncate(font, Component.translatable("imperium.menu.blocked").string, maxWidth)
			CardTag.Kind.SETTING ->
				if (settingLabel != null)
					CardTagLayout.fitTag(settingTagPrefix, settingLabel, maxWidth) { text -> ImperiumFonts.width(font, text) }
				else null
			CardTag.Kind.PIN ->
				ImperiumFonts.truncate(font, Component.translatable("imperium.menu.pin").string, maxWidth)
			CardTag.Kind.NONE -> null
		}
	}

	private fun tagColor(tag: CardTag.Kind): Int = when (tag) {
		CardTag.Kind.BLOCKED -> Theme.BLOCKED_TAG
		CardTag.Kind.SETTING -> Theme.TEXT_ACCENT
		else -> Theme.TEXT_DISABLED
	}

	/** Centre of a sidebar category row, in GUI coordinates. */
	@VisibleForTesting
	fun categoryCenter(target: MenuCategory): IntArray {
		if (!v3()) {
			val index = navIndex(target)
			val y = panelY + HEADER_H + 6 + index * ROW_H
			return intArrayOf(panelX + SIDEBAR_W / 2, y + ROW_H / 2)
		}
		val y = navItemY(navIndex(target)) - navScroll.toInt()
		return intArrayOf(V3_SIDEBAR_W / 2, y + navItemH / 2)
	}

	/** Centre of a category segment chip, in GUI coordinates (v3 only). */
	@VisibleForTesting
	fun segmentCenter(target: MenuCategory): IntArray {
		val pos = segmentPos[target.ordinal] ?: intArrayOf(contentX(), bandY())
		return intArrayOf(pos[0] + V3_SEG_PAD, pos[1] + V3_SEG_H / 2)
	}

	// gating

	private fun isBlocked(entry: MenuEntry): Boolean {
		val gateId = GATE_IDS[entry.id()] ?: return false
		// QoL ids block only on an explicit deny (isBlockedForMenu), gated ids on tier.
		return ServerGating.isBlockedForMenu(gateId)
	}

	/**
	 * Card toggle with the rule-4 acknowledgement intercept: turning ON auto_fish /
	 * auto_click on a server whose automation rules were never accepted opens the
	 * "Read before enabling" dialog instead; accepting it runs the pending toggle.
	 */
	private fun toggleEntry(entry: MenuEntry) {
		val gateId = GATE_IDS[entry.id()]
		if (gateId != null && AfkAcknowledgement.requiresAcknowledgement(gateId) && !entry.enabled()
			&& !AfkAcknowledgement.isAcknowledgedForCurrentServer()) {
			AfkAcknowledgementScreen.show(this, Runnable { entry.toggle() })
			return
		}
		entry.toggle()
	}

	private fun enabledCount(): Int = allEntries.count { it.enabled() }

	// inline settings panel

	/** Top of the settings panel's scrollable row band (below the live preview, when shown). */
	private fun settingsScrollTop(): Int =
		contentY() + listTopInset() + if (v3() && previewHudEntry != null) PREVIEW_H + PREVIEW_GAP else 0

	/** Top of the sticky live-preview band (v3 settings pages for HUD modules). */
	private fun settingsPreviewTop(): Int = contentY() + listTopInset()

	private fun settingsScrollBottom(): Int = contentY() + contentH()

	private fun settingsWidgetX(): Int = contentX() + contentW() - SETTINGS_WIDGET_W - 10

	private fun settingsContentHeight(): Int {
		var y = 0
		for (row in settingsRows) {
			y += rowAdvance(row)
		}
		return y
	}

	/** Vertical space a row occupies: paired rows share a band with their partner. */
	private fun rowAdvance(row: SettingsRow): Int = when {
		row.header != null -> settingsHeaderH()
		row.paired -> 0
		else -> SETTINGS_ROW_H
	}

	private fun settingsHeaderH(): Int = if (v3()) V3_SETTINGS_HEADER_H else SETTINGS_HEADER_H

	private fun maxSettingsScroll(): Double =
		max(0.0, (settingsContentHeight() - (settingsScrollBottom() - settingsScrollTop())).toDouble())

	private fun clampSettingsScroll() {
		settingsScroll = Mth.clamp(settingsScroll, 0.0, maxSettingsScroll())
	}

	private fun settingsBackX(): Int = contentX() + contentW() - SETTINGS_BACK_W - 6

	private fun settingsBackY(): Int = contentY() + 3

	private fun overSettingsBack(x: Double, y: Double): Boolean =
		x >= settingsBackX() && x < settingsBackX() + SETTINGS_BACK_W && y >= settingsBackY() && y < settingsBackY() + SETTINGS_BACK_H

	/** Left x and width of the row's pill: full width, or one half of a boolean pair. */
	private fun rowRect(row: SettingsRow): IntArray =
		if (row.pairRight) intArrayOf(contentX() + halfRowW() + V3_PAIR_GAP, halfRowW())
		else intArrayOf(contentX(), if (row.paired) halfRowW() else contentW())

	private fun halfRowW(): Int = (contentW() - V3_PAIR_GAP) / 2

	/**
	 * Opens the given visible card's settings inline, over the card grid. The library widgets set
	 * the options as soon as they are used; the config is saved when the panel closes.
	 */
	@VisibleForTesting
	fun openSettings(visibleIndex: Int) {
		if (visibleIndex < 0 || visibleIndex >= visible.size) return
		val entry = visible[visibleIndex]
		if (entry.id() == "macros") {
			// Macros has a dedicated screen (issue #137) rather than the generic settings panel.
			AxolotlClientCommon.getInstance().saveConfig()
			minecraft!!.gui.setScreen(MacrosScreen(this))
			return
		}
		if (profilesPageOpen) {
			closeProfilesPage()
		}
		if (cosmeticsPageOpen) {
			closeCosmeticsPage()
		}
		if (settingsEntry != null) {
			stripSettingsWidgets()
		} else {
			// Park the search box: while the panel is open nothing else may take input or
			// render outside the scroll band's scissor.
			removeWidget(search)
		}
		// A previously focused option widget is about to be discarded.
		clearFocus()
		settingsEntry = entry
		// HUD modules get a live preview of their element (mockup 02); anything else none.
		previewHudEntry = if (entry.id().startsWith("hud/")) {
			HudManagerCommon.getInstance()!!.getEntries()
				.firstOrNull { hud -> "hud/" + hud.getId().toString() == entry.id() }
				?.also { hud -> hud.onBoundsUpdate() }
		} else {
			null
		}
		headerCacheW = -1 // the header switches to the module name; rebuild the cache
		settingsScroll = 0.0
		buildSettingsRows(entry.settings())
		addSettingsWidgets()
		scrollToFirstSearchHit()
		layoutSettingsWidgets()
	}

	/** The id of the entry whose settings page is open, or null while the grid shows. */
	@VisibleForTesting
	fun settingsEntryId(): String? = settingsEntry?.id()

	/** The HUD entry id rendered in the settings page's live preview, or null when there is none. */
	@VisibleForTesting
	fun settingsPreviewHudId(): String? = previewHudEntry?.getId()?.toString()

	/**
	 * Opens the general client options page inline, inside this shell — the page the old
	 * standalone AxolotlClient screen hosts (docs/design/README.md: the old screens are a
	 * hidden fallback only). Used by the All Settings pills and the title screen's circle.
	 */
	@VisibleForTesting
	fun openGeneralSettings() {
		if (settingsEntry?.id() == "general") return
		selectCategory(MenuCategory.ALL)
		if (query.isNotBlank()) {
			search.setValue("") // fires the responder: clears the query and refilters
		}
		val index = visible.indexOfFirst { it.id() == "general" }
		if (index >= 0) openSettings(index)
	}

	/** Closes the inline settings panel, restores the grid widgets and saves the config. */
	@VisibleForTesting
	fun closeSettingsPanel() {
		if (settingsEntry == null) return
		stripSettingsWidgets()
		settingsEntry = null
		previewHudEntry = null
		headerCacheW = -1 // the header switches back to the menu title; rebuild the cache
		settingsScroll = 0.0
		if (searchVisible()) {
			addRenderableWidget(search)
			setInitialFocus(search)
		}
		AxolotlClientCommon.getInstance().saveConfig()
	}

	@VisibleForTesting
	fun isSettingsPanelOpen(): Boolean = settingsEntry != null

	/** Opens the Profiles page inline inside the shell (replaces the card grid). */
	@VisibleForTesting
	fun openProfilesPage() {
		if (profilesPageOpen) return
		if (settingsEntry != null) closeSettingsPanel()
		if (cosmeticsPageOpen) closeCosmeticsPage()
		// Park the search box while the profiles page owns the content area.
		removeWidget(search)
		clearFocus()
		profilesPageOpen = true
		pendingDeleteProfile = null
		profilesScroll = 0.0
		headerCacheW = -1
		rebuildProfileNameBoxes()
	}

	/** Closes the inline Profiles page and restores the grid. */
	@VisibleForTesting
	fun closeProfilesPage() {
		if (!profilesPageOpen) return
		stripProfileNameBoxes()
		profilesPageOpen = false
		pendingDeleteProfile = null
		profilesScroll = 0.0
		headerCacheW = -1
		if (searchVisible()) {
			addRenderableWidget(search)
			setInitialFocus(search)
		}
		Profiles.getInstance().saveProfiles()
	}

	@VisibleForTesting
	fun isProfilesPageOpen(): Boolean = profilesPageOpen

	// ── Cosmetics page ────────────────────────────────────────────────────────────────────────

	/** Opens the in-shell Cosmetics page, closing the settings or profiles page first. */
	@VisibleForTesting
	fun openCosmeticsPage() {
		if (cosmeticsPageOpen) return
		if (profilesPageOpen) closeProfilesPage()
		if (settingsEntry != null) closeSettingsPanel()
		if (::search.isInitialized) removeWidget(search)
		clearFocus()
		cosmeticsPageOpen = true
		cosmeticsScroll = 0.0
		headerCacheW = -1
		refreshCosmetics()
	}

	/** Closes the Cosmetics page and restores the module grid. */
	@VisibleForTesting
	fun closeCosmeticsPage() {
		if (!cosmeticsPageOpen) return
		cosmeticsPageOpen = false
		cosmeticsScroll = 0.0
		headerCacheW = -1
		cosmeticsGeneration++
		if (::search.isInitialized) {
			if (v3()) {
				if (searchVisible()) {
					addRenderableWidget(search)
					setInitialFocus(search)
				}
			} else {
				addRenderableWidget(search)
				setInitialFocus(search)
			}
		}
	}

	@VisibleForTesting
	fun isCosmeticsPageOpen(): Boolean = cosmeticsPageOpen

	private fun refreshCosmetics() {
		val current = ++cosmeticsGeneration
		cosmeticsLoads++
		applyCosmeticsState(SectionState.Loading)
		val future = try {
			AccountOverviewLoader.load(accountApi)
		} catch (ignored: Exception) {
			CompletableFuture.completedFuture(
				AccountOverviewState(
					SectionState.Unavailable(UnavailableReason.SERVER),
					SectionState.Unavailable(UnavailableReason.SERVER),
				)
			)
		}
		future.whenComplete { loaded, _ ->
			val next = loaded?.cosmetics ?: SectionState.Unavailable(UnavailableReason.SERVER)
			val client = minecraft
			if (client == null) {
				if (current == cosmeticsGeneration && cosmeticsPageOpen) {
					applyCosmeticsState(next)
				}
				return@whenComplete
			}
			client.execute {
				if (current == cosmeticsGeneration && cosmeticsPageOpen) {
					applyCosmeticsState(next)
				}
			}
		}
	}

	private fun applyCosmeticsState(next: SectionState<CosmeticsSummary>) {
		cosmeticsState = next
		cosmeticsContent = CosmeticsPageModel.from(next)
		rebuildCosmeticsRows()
	}

	/** Resolves the page's translated rows once per state change/resize, never per frame. */
	private fun rebuildCosmeticsRows() {
		cosmeticsRows.clear()
		when (val content = cosmeticsContent) {
			CosmeticsPageContent.Loading ->
				addCosmeticsMessage(translateCosmeticsKey(CosmeticsPageModel.KEY_LOADING), Theme.TEXT_SECONDARY)
			CosmeticsPageContent.Empty ->
				addCosmeticsMessage(translateCosmeticsKey(CosmeticsPageModel.KEY_EMPTY), Theme.TEXT_SECONDARY)
			is CosmeticsPageContent.Unavailable ->
				addCosmeticsMessage(
					translateCosmeticsKey(CosmeticsPageModel.unavailableKey(content.reason)),
					if (content.reason == UnavailableReason.OFFLINE) Theme.TEXT_SECONDARY else Theme.BLOCKED_TAG,
				)
			is CosmeticsPageContent.Ready -> {
				cosmeticsRows.add(
					CosmeticsDisplayRow(
						CosmeticsRowKind.SECTION,
						translateCosmeticsKey(CosmeticsPageModel.KEY_EQUIPPED),
						color = Theme.TEXT_ACCENT,
					)
				)
				for (slot in content.equipped) {
					val value = slot.display ?: translateCosmeticsKey(slot.emptyKey ?: CosmeticsPageModel.KEY_NONE)
					cosmeticsRows.add(
						CosmeticsDisplayRow(
							CosmeticsRowKind.ROW,
							translateCosmeticsKey(slot.slotKey),
							rightText = value,
							color = Theme.TEXT_SECONDARY,
							rightColor = if (slot.id == null) Theme.TEXT_TERTIARY else Theme.TEXT,
						)
					)
				}
				if (content.owned.isNotEmpty()) {
					cosmeticsRows.add(
						CosmeticsDisplayRow(
							CosmeticsRowKind.SECTION,
							translateCosmeticsKey(CosmeticsPageModel.KEY_OWNED),
							color = Theme.TEXT_ACCENT,
						)
					)
					for (group in content.owned) {
						cosmeticsRows.add(
							CosmeticsDisplayRow(
								CosmeticsRowKind.GROUP,
								translateCosmeticsKey(group.labelKey),
								rightText = group.ids.size.toString(),
								color = Theme.TEXT,
								rightColor = Theme.TEXT_SECONDARY,
							)
						)
						for (item in group.items) {
							cosmeticsRows.add(
								CosmeticsDisplayRow(
									CosmeticsRowKind.ROW,
									"- " + item.display,
									rightText = item.activeKey?.let { translateCosmeticsKey(it) },
									color = if (item.active) Theme.TEXT_ACCENT else Theme.TEXT_SECONDARY,
									rightColor = Theme.TEXT_ACCENT,
									active = item.active,
									indent = 6,
								)
							)
						}
					}
				}
			}
		}
		clampCosmeticsScroll()
	}

	private fun translateCosmeticsKey(key: String): String =
		try {
			Component.translatable(key).string
		} catch (_: Exception) {
			key
		}

	private fun addCosmeticsMessage(message: String, color: Int) {
		val maxWidth = max(40, contentW() - 16)
		var remaining = message.trim()
		while (remaining.isNotEmpty()) {
			val fit = ImperiumFonts.truncateWords(font, remaining, maxWidth)
			if (fit.isEmpty()) {
				cosmeticsRows.add(
					CosmeticsDisplayRow(
						CosmeticsRowKind.MESSAGE,
						ImperiumFonts.truncate(font, remaining, maxWidth),
						color = color,
					)
				)
				break
			}
			cosmeticsRows.add(CosmeticsDisplayRow(CosmeticsRowKind.MESSAGE, fit, color = color))
			remaining = remaining.substring(fit.length).trimStart()
		}
	}

	private fun cosmeticsTop(): Int = contentY() + listTopInset()

	private fun cosmeticsBottom(): Int = contentY() + contentH()

	private fun cosmeticsContentHeight(): Int {
		var h = 0
		for (row in cosmeticsRows) {
			h += cosmeticsRowAdvance(row)
		}
		return h
	}

	private fun cosmeticsRowAdvance(row: CosmeticsDisplayRow): Int = when (row.kind) {
		CosmeticsRowKind.SECTION -> COSMETICS_SECTION_H
		CosmeticsRowKind.GROUP -> COSMETICS_GROUP_H
		CosmeticsRowKind.MESSAGE -> COSMETICS_MESSAGE_H
		CosmeticsRowKind.ROW -> COSMETICS_ROW_H + COSMETICS_ROW_GAP
	}

	private fun maxCosmeticsScroll(): Double =
		max(0.0, (cosmeticsContentHeight() - (cosmeticsBottom() - cosmeticsTop())).toDouble())

	private fun clampCosmeticsScroll() {
		cosmeticsScroll = Mth.clamp(cosmeticsScroll, 0.0, maxCosmeticsScroll())
	}

	private fun legacyCosmeticsRefreshX(): Int = settingsBackX() - SETTINGS_BACK_W - 4

	private fun overCosmeticsRefresh(mx: Int, my: Int): Boolean =
		if (v3()) {
			val x = contentX() + contentW() - V3_REFRESH_W
			val y = bandY() - 2
			mx >= x && mx < x + V3_REFRESH_W && my >= y && my < y + V3_SEG_H + 2
		} else {
			val x = legacyCosmeticsRefreshX()
			val y = settingsBackY()
			mx >= x && mx < x + SETTINGS_BACK_W && my >= y && my < y + SETTINGS_BACK_H
		}

	// Cosmetics page gametest hooks

	@VisibleForTesting
	fun cosmeticsStateName(): String = stateName(cosmeticsState)

	@VisibleForTesting
	fun cosmeticsEquippedRowCount(): Int =
		(cosmeticsContent as? CosmeticsPageContent.Ready)?.equipped?.size ?: 0

	@VisibleForTesting
	fun cosmeticsOwnedGroupCount(): Int =
		(cosmeticsContent as? CosmeticsPageContent.Ready)?.owned?.size ?: 0

	@VisibleForTesting
	fun cosmeticsActiveMarkerCount(): Int =
		(cosmeticsContent as? CosmeticsPageContent.Ready)?.owned?.sumOf { group -> group.items.count { it.active } } ?: 0

	@VisibleForTesting
	fun cosmeticsLoadCount(): Int = cosmeticsLoads

	@VisibleForTesting
	fun cosmeticsBand(): IntArray = intArrayOf(cosmeticsTop(), cosmeticsBottom())

	@VisibleForTesting
	fun cosmeticsRefreshCenter(): IntArray =
		if (v3()) {
			intArrayOf(
				contentX() + contentW() - V3_REFRESH_W / 2,
				bandY() - 2 + (V3_SEG_H + 2) / 2,
			)
		} else {
			intArrayOf(legacyCosmeticsRefreshX() + SETTINGS_BACK_W / 2, settingsBackY() + SETTINGS_BACK_H / 2)
		}

	/** Number of option rows (one per option, sub-category headers excluded). */
	@VisibleForTesting
	fun settingsRowCount(): Int = settingsRows.count { row: SettingsRow -> row.option != null }

	/** Height of one v3 settings row in GUI pixels (issue #172). */
	@VisibleForTesting
	fun settingsRowHeight(): Int = SETTINGS_ROW_H

	/** Number of option widgets that are live children of this screen. */
	@VisibleForTesting
	fun settingsWidgetCount(): Int = settingsRows.count { row: SettingsRow ->
		val widget = row.widget
		widget != null && children().contains(widget)
	}

	/** Centre of the panel's back button, in GUI coordinates (legacy themes). */
	@VisibleForTesting
	fun settingsBackCenter(): IntArray = intArrayOf(settingsBackX() + SETTINGS_BACK_W / 2, settingsBackY() + SETTINGS_BACK_H / 2)

	/** How far the settings rows are currently scrolled down, in pixels. */
	@VisibleForTesting
	fun settingsScrollAmount(): Double = settingsScroll

	/** Top and bottom of the settings page's scrollable row band, in GUI coordinates. */
	@VisibleForTesting
	fun settingsBand(): IntArray = intArrayOf(settingsScrollTop(), settingsScrollBottom())

	/**
	 * Y of the first search-hit row relative to the scroll band's top, or -1 when no
	 * row matches the active query. In view when between 0 and the band height.
	 */
	@VisibleForTesting
	fun firstSearchHitRowY(): Int {
		var y = 0
		for (row in settingsRows) {
			if (isRowSearchHit(row)) return y - settingsScroll.toInt()
			y += rowAdvance(row)
		}
		return -1
	}

	/** Scrolls so the first row matching the active query is at the band's top. */
	private fun scrollToFirstSearchHit() {
		if (query.isBlank()) return
		var y = 0
		for (row in settingsRows) {
			if (isRowSearchHit(row)) {
				settingsScroll = Mth.clamp(y.toDouble(), 0.0, maxSettingsScroll())
				return
			}
			y += rowAdvance(row)
		}
	}

	// ── Profiles page ────────────────────────────────────────────────────────────────────────

	private fun collectProfiles(): List<Profiles.Profile> {
		val out = ArrayList<Profiles.Profile>()
		Profiles.getInstance().iterateAvailable { out.add(it) }
		return out
	}

	private fun stripProfileNameBoxes() {
		for (box in profileNameBoxes) {
			removeWidget(box)
		}
		profileNameBoxes.clear()
	}

	private fun rebuildProfileNameBoxes() {
		stripProfileNameBoxes()
		val profiles = collectProfiles()
		for (p in profiles) {
			val box = EditBox(font, 0, 0, 120, 14, Component.empty())
			box.setValue(p.name())
			box.setBordered(false)
			box.setTextColor(if (v3()) Theme.TEXT else textColor)
			box.setResponder { v: String -> p.name = v }
			profileNameBoxes.add(box)
			addRenderableWidget(box)
		}
		layoutProfileNameBoxes()
	}

	private fun profilesTop(): Int = contentY() + listTopInset()

	private fun profilesBottom(): Int = contentY() + contentH()

	private fun profileRowH(): Int = if (v3()) 28 else 24

	private fun profileActionH(): Int = if (v3()) 18 else 16

	private fun profilesContentHeight(): Int {
		val profiles = collectProfiles()
		val presets = Profiles.getInstance().findPresets()
		var h = 0
		h += 10 // section label
		h += profiles.size * (profileRowH() + 4)
		h += 8
		h += profileActionH() + 6 // new/import row
		if (presets.isNotEmpty()) {
			h += 14 // presets header
			h += presets.size * (profileRowH() + 4)
		}
		h += 8
		return h
	}

	private fun maxProfilesScroll(): Double =
		max(0.0, (profilesContentHeight() - (profilesBottom() - profilesTop())).toDouble())

	private fun clampProfilesScroll() {
		profilesScroll = Mth.clamp(profilesScroll, 0.0, maxProfilesScroll())
	}

	private fun layoutProfileNameBoxes() {
		val top = profilesTop()
		val bottom = profilesBottom()
		val rowH = profileRowH()
		val profiles = collectProfiles()
		var y = top - profilesScroll.toInt() + 10 // after section label
		for (i in profiles.indices) {
			val box = profileNameBoxes.getOrNull(i) ?: break
			val rowY = y
			val nameX = contentX() + 10
			val nameW = max(60, contentW() / 3)
			box.setX(nameX)
			box.setY(rowY + (rowH - 14) / 2)
			box.width = nameW
			box.visible = rowY + rowH > top && rowY < bottom
			y += rowH + 4
		}
	}

	private data class ProfileAction(val id: String, val label: String, val x: Int, val y: Int, val w: Int, val h: Int)

	private fun profileRowActions(profile: Profiles.Profile, rowY: Int, rowH: Int): List<ProfileAction> {
		val current = Profiles.getInstance().getCurrent()
		val isCurrent = current === profile
		val labels = ArrayList<Pair<String, String>>()
		if (pendingDeleteProfile === profile) {
			labels.add("delete_confirm" to Component.translatable("gui.yes").string)
			labels.add("delete_cancel" to Component.translatable("gui.cancel").string)
		} else {
			if (!isCurrent) labels.add("switch" to Component.translatable("profiles.profile.load").string)
			labels.add("duplicate" to Component.translatable("profiles.profile.duplicate").string)
			labels.add("export" to Component.translatable("profiles.profile.export").string)
			if (!isCurrent) labels.add("delete" to Component.translatable("profiles.profile.remove").string)
		}
		val out = ArrayList<ProfileAction>()
		var right = contentX() + contentW() - 8
		val bh = profileActionH()
		val by = rowY + (rowH - bh) / 2
		// lay out right-to-left
		for (i in labels.indices.reversed()) {
			val (id, label) = labels[i]
			val bw = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD) + 10
			val bx = right - bw
			out.add(0, ProfileAction(id, label, bx, by, bw, bh))
			right = bx - 4
		}
		return out
	}

	private fun profilesFooterActions(y: Int): List<ProfileAction> {
		val labels = listOf(
			"new" to Component.translatable("profiles.profile.add").string,
			"import" to Component.translatable("profiles.profile.import").string
		)
		val out = ArrayList<ProfileAction>()
		var x = contentX() + 8
		val bh = profileActionH()
		for ((id, label) in labels) {
			val bw = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD) + 10
			out.add(ProfileAction(id, label, x, y, bw, bh))
			x += bw + 6
		}
		return out
	}

	private fun presetActions(preset: Profiles.ProfilePreset, y: Int): List<ProfileAction> {
		val label = Component.translatable("profiles.profile.import_preset").string
		val bw = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD) + 10
		val bh = profileActionH()
		val bx = contentX() + contentW() - 8 - bw
		return listOf(ProfileAction("preset_import:${preset.info.id}", label, bx, y + (profileRowH() - bh) / 2, bw, bh))
	}

	private fun handleProfilesClick(mx: Int, my: Int): Boolean {
		val top = profilesTop()
		val rowH = profileRowH()
		val profiles = collectProfiles()
		var y = top - profilesScroll.toInt() + 10
		for (profile in profiles) {
			val rowY = y
			if (my >= rowY && my < rowY + rowH && my >= top && my < profilesBottom()) {
				for (action in profileRowActions(profile, rowY, rowH)) {
					if (mx >= action.x && mx < action.x + action.w && my >= action.y && my < action.y + action.h) {
						return performProfileAction(action.id, profile)
					}
				}
			}
			y += rowH + 4
		}

		// footer actions (new/import)
		val footerY = y + 8
		for (action in profilesFooterActions(footerY)) {
			if (mx >= action.x && mx < action.x + action.w && my >= action.y && my < action.y + action.h) {
				return performProfileAction(action.id, null)
			}
		}

		// presets
		val presets = Profiles.getInstance().findPresets()
		if (presets.isNotEmpty()) {
			var py = footerY + profileActionH() + 14
			for (preset in presets) {
				if (my >= py && my < py + rowH && my >= top && my < profilesBottom()) {
					for (action in presetActions(preset, py)) {
						if (mx >= action.x && mx < action.x + action.w && my >= action.y && my < action.y + action.h) {
							preset.importProfile()
							rebuildProfileNameBoxes()
							clampProfilesScroll()
							return true
						}
					}
				}
				py += rowH + 4
			}
		}
		return false
	}

	private fun performProfileAction(id: String, profile: Profiles.Profile?): Boolean {
		when (id) {
			"switch" -> {
				if (profile != null) {
					Profiles.getInstance().switchTo(profile)
					pendingDeleteProfile = null
				}
				return true
			}
			"duplicate" -> {
				if (profile != null) {
					Profiles.getInstance().duplicate(profile)
					pendingDeleteProfile = null
					rebuildProfileNameBoxes()
					profilesScroll = maxProfilesScroll()
					layoutProfileNameBoxes()
				}
				return true
			}
			"export" -> {
				if (profile != null) {
					Profiles.getInstance().exportProfile(profile)
				}
				return true
			}
			"delete" -> {
				pendingDeleteProfile = profile
				return true
			}
			"delete_cancel" -> {
				pendingDeleteProfile = null
				return true
			}
			"delete_confirm" -> {
				if (profile != null && Profiles.getInstance().getCurrent() !== profile) {
					Profiles.getInstance().remove(profile)
					pendingDeleteProfile = null
					rebuildProfileNameBoxes()
					clampProfilesScroll()
				} else {
					pendingDeleteProfile = null
				}
				return true
			}
			"new" -> {
				val name = try {
					AxoI18n.translate("profiles.profile.default_new_name")
				} catch (_: Exception) {
					"New Profile"
				}
				Profiles.getInstance().newProfile(name)
				Profiles.getInstance().saveProfiles()
				pendingDeleteProfile = null
				rebuildProfileNameBoxes()
				clampProfilesScroll()
				// scroll to bottom so the new profile is visible
				profilesScroll = maxProfilesScroll()
				layoutProfileNameBoxes()
				return true
			}
			"import" -> {
				Profiles.getInstance().importProfiles().thenRun {
					minecraft!!.execute {
						if (profilesPageOpen) {
							rebuildProfileNameBoxes()
							clampProfilesScroll()
						}
					}
				}
				return true
			}
		}
		return false
	}

	@VisibleForTesting
	fun profileRowCountForTest(): Int = collectProfiles().size

	@VisibleForTesting
	fun profileNameForTest(index: Int): String = collectProfiles()[index].name()

	@VisibleForTesting
	fun isProfileCurrentForTest(index: Int): Boolean = Profiles.getInstance().getCurrent() === collectProfiles().getOrNull(index)

	@VisibleForTesting
	fun hasPendingDeleteForTest(): Boolean = pendingDeleteProfile != null

	@VisibleForTesting
	fun scrollProfileRowIntoViewForTest(index: Int) {
		val step = profileRowH() + 4
		val viewH = profilesBottom() - profilesTop()
		val minScroll = max(0.0, (10 + index * step + profileRowH() - viewH).toDouble())
		val maxScroll = min(maxProfilesScroll(), (10 + index * step).toDouble())
		profilesScroll = if (minScroll <= maxScroll) Mth.clamp(profilesScroll, minScroll, maxScroll) else minScroll
		layoutProfileNameBoxes()
	}

	@VisibleForTesting
	fun presetCountForTest(): Int = Profiles.getInstance().findPresets().size

	@VisibleForTesting
	fun profileActionCenterForTest(profileIndex: Int, actionId: String): IntArray {
		val profiles = collectProfiles()
		val profile = profiles[profileIndex]
		val rowY = profilesTop() - profilesScroll.toInt() + 10 + profileIndex * (profileRowH() + 4)
		val action = profileRowActions(profile, rowY, profileRowH()).first { it.id == actionId }
		return intArrayOf(action.x + action.w / 2, action.y + action.h / 2)
	}

	/** Performs a profile-row action by index/id (test hook). */
	@VisibleForTesting
	fun performProfileActionForTest(profileIndex: Int, actionId: String) {
		val profiles = collectProfiles()
		performProfileAction(actionId, profiles[profileIndex])
	}

	@VisibleForTesting
	fun profilesFooterActionCenterForTest(actionId: String): IntArray {
		val profiles = collectProfiles()
		val footerY = profilesTop() - profilesScroll.toInt() + 10 + profiles.size * (profileRowH() + 4) + 8
		val action = profilesFooterActions(footerY).first { it.id == actionId }
		return intArrayOf(action.x + action.w / 2, action.y + action.h / 2)
	}

	@VisibleForTesting
	fun presetActionCenterForTest(presetIndex: Int): IntArray {
		val profiles = collectProfiles()
		val footerY = profilesTop() - profilesScroll.toInt() + 10 + profiles.size * (profileRowH() + 4) + 8
		val py = footerY + profileActionH() + 14 + presetIndex * (profileRowH() + 4)
		val preset = Profiles.getInstance().findPresets()[presetIndex]
		val action = presetActions(preset, py).first()
		return intArrayOf(action.x + action.w / 2, action.y + action.h / 2)
	}

	/** A point over the settings row band (safe scroll target), in GUI coordinates. */
	@VisibleForTesting
	fun settingsScrollCenter(): IntArray = intArrayOf(contentX() + contentW() / 2, settingsScrollTop() + 24)

	/** Sets the search box contents as if typed (test hook; refilters the grid). */
	@VisibleForTesting
	fun setSearchQuery(value: String) {
		search.setValue(value)
	}

	private fun buildSettingsRows(category: OptionCategory) {
		settingsRows.clear()
		appendSettingsRows(category, 0)
		if (v3()) {
			// Mark half-width pairs: two consecutive boolean options share one 44px band.
			var i = 0
			while (i < settingsRows.size) {
				val row = settingsRows[i]
				if (row.option != null && row.option is BooleanOption && i + 1 < settingsRows.size &&
					settingsRows[i + 1].header == null && settingsRows[i + 1].option is BooleanOption
				) {
					row.paired = true
					settingsRows[i + 1].pairRight = true
					i += 2
				} else {
					i++
				}
			}
		}
	}

	private fun appendSettingsRows(category: OptionCategory, indent: Int) {
		for (option in category.options) {
			val width = if (v3() && option is BooleanOption) V3_CHECK_W else SETTINGS_WIDGET_W
			settingsRows.add(SettingsRow(null, option, ConfigStyles.createWidget(0, 0, width, SETTINGS_WIDGET_H, option), indent))
		}
		for (sub in category.subCategories) {
			settingsRows.add(SettingsRow(AxoI18n.translate(sub.name), null, null, indent))
			appendSettingsRows(sub, indent + 1)
		}
	}

	private fun addSettingsWidgets() {
		for (row in settingsRows) {
			row.widget?.let { addRenderableWidget(it) }
		}
	}

	private fun stripSettingsWidgets() {
		for (row in settingsRows) {
			row.widget?.let { removeWidget(it) }
		}
		settingsRows.clear()
	}

	/** Places every option widget for the current scroll; rows outside the band are hidden. */
	private fun layoutSettingsWidgets() {
		val top = settingsScrollTop()
		val bottom = settingsScrollBottom()
		var y = 0
		for (row in settingsRows) {
			val widget = row.widget
			if (widget != null) {
				val wy = top + y - settingsScroll.toInt()
				val rightEdge = if (v3()) rowRect(row)[0] + rowRect(row)[1] - V3_RESET_W - 7 else settingsWidgetX() + SETTINGS_WIDGET_W
				widget.setX(rightEdge - widget.width)
				widget.setY(wy + (SETTINGS_ROW_H - SETTINGS_WIDGET_H) / 2)
				widget.visible = wy + SETTINGS_ROW_H > top && wy < bottom
			}
			y += rowAdvance(row)
		}
	}

	/** Resets one option to its default and swaps in a fresh widget that shows the new value. */
	private fun resetOption(row: SettingsRow) {
		val option = row.option ?: return
		option.setDefault()
		val widget = row.widget ?: return
		removeWidget(widget)
		val width = if (v3() && option is BooleanOption) V3_CHECK_W else SETTINGS_WIDGET_W
		row.widget = ConfigStyles.createWidget(0, 0, width, SETTINGS_WIDGET_H, option)
		row.widget?.let { addRenderableWidget(it) }
		layoutSettingsWidgets()
	}

	// rendering

	override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		if (v3()) {
			extractBackgroundV3(graphics)
			return
		}
		super.extractBackground(graphics, mouseX, mouseY, delta)
		if (carved()) {
			CarvedTheme.carvedPanel(graphics, panelX, panelY, panelW, panelH)
			// sidebar rail
			graphics.fill(panelX + 1, panelY + HEADER_H, panelX + SIDEBAR_W - 1, panelY + panelH - 1, sidebarCarved)
			graphics.fill(panelX + SIDEBAR_W - 1, panelY + HEADER_H, panelX + SIDEBAR_W, panelY + panelH - 1, CarvedTheme.BRONZE_DARK)
			CarvedTheme.carvedRule(graphics, panelX, panelY + HEADER_H - 2, panelW)
			CarvedTheme.carvedRule(graphics, panelX, panelY + panelH - FOOTER_H, panelW)
			if (settingsEntry != null) {
				CarvedTheme.carvedPanel(graphics, contentX(), contentY(), contentW(), contentH())
			}
			return
		}
		val ctx = graphics as AxoRenderContext
		ctx.`br$fillRectRound`(panelX, panelY, panelW, panelH, bg, 6f)
		ctx.`br$fillRectRoundVarying`(panelX, panelY + HEADER_H, SIDEBAR_W, panelH - HEADER_H, sidebarColor, 0f, 6f, 0f, 0f)
		graphics.fill(panelX, panelY + HEADER_H - 1, panelX + panelW, panelY + HEADER_H, crimson)
		if (settingsEntry != null) {
			ctx.`br$fillRectRound`(contentX(), contentY(), contentW(), contentH(), settingsBg, 4f)
		}
	}

	/**
	 * The v3 shell's background stratum: everything that must sit UNDER the option widgets
	 * (card bodies, row pills, the search pill).
	 *
	 * In-world the vanilla background layers are replaced by the spec's own recipe: the soft
	 * world blur ([extractBlurredBackground] places the frame's blur boundary here, running the
	 * vanilla menu-blur post pass over everything drawn before this screen) under the spec's
	 * surface dim - no vanilla menu texture, so the blurred world reads through exactly as the
	 * CSS mockup's `.dim` intends. The blur honours the vanilla "Menu Background Blurriness"
	 * option (at 0 the dim falls back to plain translucency) and, because the boundary only
	 * exists while this screen draws it, it costs nothing when no screen is open. The
	 * HUD-element blur (HudBlur) is a separate, earlier pass and composes under this untouched.
	 * Over the title screen (no world) the vanilla panorama and its blur stay, via super.
	 */
	private fun extractBackgroundV3(graphics: GuiGraphicsExtractor) {
		if (minecraft == null || minecraft!!.level == null) {
			super.extractBackground(graphics, 0, 0, 0f)
		} else {
			extractBlurredBackground(graphics)
		}
		graphics.fill(0, 0, width, height, Theme.SURFACE)

		// sidebar surface (v4: translucent navy) and its 1px hairline border
		graphics.fill(0, 0, V3_SIDEBAR_W, height, Theme.FIELD)
		graphics.fill(V3_SIDEBAR_W, 0, V3_SIDEBAR_W + 1, height, Theme.BORDER)

		// search pill under the (borderless) EditBox: v4 field fill, hairline border
		if (searchVisible()) {
			Theme.roundRect(graphics, searchX(), searchY(), V3_SEARCH_W, V3_SEARCH_H, Theme.FIELD, V3_SEARCH_H / 2f)
			Theme.roundOutline(graphics, searchX(), searchY(), V3_SEARCH_W, V3_SEARCH_H, Theme.BORDER, V3_SEARCH_H / 2f)
		}

		if (settingsEntry != null) {
			extractSettingsRowsBackgroundV3(graphics)
		} else if (!cosmeticsPageOpen) {
			extractCardsBackgroundV3(graphics)
		}
	}

	/** Card bodies (state colours, hover fade, scale) in the background stratum. */
	private fun extractCardsBackgroundV3(graphics: GuiGraphicsExtractor) {
		if (visible.isEmpty()) return
		graphics.enableScissor(contentX(), contentY(), contentX() + contentW(), contentY() + contentH())
		for (i in visible.indices) {
			val entry = visible[i]
			val x = cardX(i)
			val y = cardY(i)
			if (y + cardH() < contentY() || y > contentY() + contentH()) continue
			val t = hoverFade(entry.id())
			val scale = controlScale(min(1f, t * 2), pressFade("card:${entry.id()}"))
			val pose = graphics.pose()
			pose.pushMatrix()
			pose.translate((x + cardW() / 2).toFloat(), (y + cardH() / 2).toFloat())
			pose.scale(scale, scale)
			pose.translate(-(x + cardW() / 2).toFloat(), -(y + cardH() / 2).toFloat())
			val blocked = isBlocked(entry)
			val on = entry.enabled() && !blocked
			val body: Int
			val border: Int
			when {
				blocked -> {
					body = Theme.CARD_BLOCKED_BG
					border = Theme.CARD_BLOCKED_BORDER
				}
				on -> {
					body = lerpColor(Theme.CARD_ON_BG, Theme.CARD_HOVER_BG, t * 0.5f)
					border = lerpColor(Theme.CARD_ON_BORDER, Theme.ACCENT_SOFT, t)
				}
				else -> {
					body = lerpColor(Theme.CARD_BG, Theme.CARD_HOVER_BG, t)
					border = lerpColor(Theme.BORDER, Theme.BORDER_STRONG, t)
				}
			}
			// soft v4 shadow behind the card
			Theme.roundRect(graphics, x, y + 1, cardW(), cardH(), Theme.withAlpha(Theme.OVERLAY_SHADOW, 0.35f), V3_CARD_R)
			Theme.roundRect(graphics, x, y, cardW(), cardH(), body, V3_CARD_R)
			Theme.roundOutline(graphics, x, y, cardW(), cardH(), border, V3_CARD_R)
			val well = when {
				blocked -> Theme.ICON_WELL_BLOCKED
				on -> Theme.ICON_WELL_ON
				else -> Theme.ICON_WELL
			}
			Theme.roundRect(graphics, wellX(x), wellY(y), V3_WELL, V3_WELL, well, V3_WELL_R)
			pose.popMatrix()
		}
		graphics.disableScissor()
	}

	/** v3 setting-row chrome under the widgets: row pills, search-hit halos. */
	private fun extractSettingsRowsBackgroundV3(graphics: GuiGraphicsExtractor) {
		val top = settingsScrollTop()
		val bottom = settingsScrollBottom()
		graphics.enableScissor(contentX(), top, contentX() + contentW(), bottom)
		var y = top - settingsScroll.toInt()
		for (row in settingsRows) {
			if (row.header != null) {
				y += settingsHeaderH()
				continue
			}
			val rect = rowRect(row)
			if (isRowSearchHit(row)) {
				// search-hit halo: a secondary ring just outside the row
				Theme.roundRect(graphics, rect[0] - 1, y - 1, rect[1] + 2, SETTINGS_ROW_H + 2, Theme.ROW_FOUND_HALO, V3_ROW_R + 1f)
			}
			Theme.roundRect(graphics, rect[0], y, rect[1], SETTINGS_ROW_H, Theme.ROW_BG, V3_ROW_R)
			Theme.roundOutline(
				graphics, rect[0], y, rect[1], SETTINGS_ROW_H,
				if (isRowSearchHit(row)) Theme.ACCENT_HALF else Theme.BORDER, V3_ROW_R
			)
			y += rowAdvance(row)
		}
		graphics.disableScissor()
	}

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		if (v3()) {
			extractRenderStateV3(graphics, mouseX, mouseY, delta)
			return
		}
		if (settingsEntry != null) {
			// The option widgets are real children, so they render (and hover) inside this pass:
			// scissor them to the row band so no row bleeds over the panel's title or footer.
			graphics.enableScissor(contentX(), settingsScrollTop(), contentX() + contentW(), settingsScrollBottom())
			super.extractRenderState(graphics, mouseX, mouseY, delta)
			graphics.disableScissor()
			if (carved()) {
				CarvedTheme.engravedCaps(
					graphics, font, Component.translatable("imperium.menu.title").string,
					panelX + 10, panelY + 11, CarvedTheme.BRONZE_LIGHT
				)
			} else {
				graphics.text(font, Component.translatable("imperium.menu.title"), panelX + 10, panelY + 11, gold, false)
			}
			extractSidebar(graphics, mouseX, mouseY)
			extractSettingsPanel(graphics, mouseX, mouseY)
			return
		}
		if (profilesPageOpen) {
			graphics.enableScissor(contentX(), profilesTop(), contentX() + contentW(), profilesBottom())
			super.extractRenderState(graphics, mouseX, mouseY, delta)
			graphics.disableScissor()
			if (carved()) {
				CarvedTheme.engravedCaps(
					graphics, font, Component.translatable("imperium.menu.title").string,
					panelX + 10, panelY + 11, CarvedTheme.BRONZE_LIGHT
				)
			} else {
				graphics.text(font, Component.translatable("imperium.menu.title"), panelX + 10, panelY + 11, gold, false)
			}
			extractSidebar(graphics, mouseX, mouseY)
			extractProfilesPageLegacy(graphics, mouseX, mouseY)
			return
		}
		if (cosmeticsPageOpen) {
			super.extractRenderState(graphics, mouseX, mouseY, delta)
			if (carved()) {
				CarvedTheme.engravedCaps(
					graphics, font, Component.translatable("imperium.menu.title").string,
					panelX + 10, panelY + 11, CarvedTheme.BRONZE_LIGHT
				)
			} else {
				graphics.text(font, Component.translatable("imperium.menu.title"), panelX + 10, panelY + 11, gold, false)
			}
			extractSidebar(graphics, mouseX, mouseY)
			extractCosmeticsPageLegacy(graphics, mouseX, mouseY)
			return
		}
		super.extractRenderState(graphics, mouseX, mouseY, delta)
		if (carved()) {
			CarvedTheme.engravedCaps(
				graphics, font, Component.translatable("imperium.menu.title").string,
				panelX + 10, panelY + 11, CarvedTheme.BRONZE_LIGHT
			)
		} else {
			graphics.text(font, Component.translatable("imperium.menu.title"), panelX + 10, panelY + 11, gold, false)
		}
		extractSidebar(graphics, mouseX, mouseY)
		extractCards(graphics, mouseX, mouseY)
	}

	private fun extractSidebar(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		var y = panelY + HEADER_H + 6
		for (i in MenuCategory.entries.indices) {
			val c = MenuCategory.entries[i]
			val selected = c == category
			val hovered = mouseX >= panelX && mouseX < panelX + SIDEBAR_W && mouseY >= y && mouseY < y + ROW_H
			if (carved()) {
				if (selected) {
					// the row is pressed into the rail: shadow top/left, catch-light bottom/right
					graphics.fill(panelX + 1, y, panelX + SIDEBAR_W - 1, y + ROW_H, 0x33A8823F)
					graphics.fill(panelX + 1, y, panelX + SIDEBAR_W - 1, y + 1, 0x660B0908)
					graphics.fill(panelX + 1, y, panelX + 2, y + ROW_H, 0x660B0908)
					graphics.fill(panelX + 1, y + ROW_H - 1, panelX + SIDEBAR_W - 1, y + ROW_H, CarvedTheme.BRONZE_DARK)
					// carved marker: a bronze wedge anchored to the rail's edge
					graphics.fill(panelX + 2, y + 2, panelX + 5, y + ROW_H - 2, CarvedTheme.BRONZE)
					graphics.fill(panelX + 2, y + 2, panelX + 5, y + 3, CarvedTheme.BRONZE_LIGHT)
				} else if (hovered) {
					graphics.fill(panelX + 1, y, panelX + SIDEBAR_W - 1, y + ROW_H, 0x1ACEA464)
				}
				CarvedTheme.engravedText(
					graphics, font, Component.translatable(c.translationKey()).string.uppercase(Locale.ROOT),
					panelX + 9, y + 5, if (selected) CarvedTheme.BRONZE_LIGHT else settingsTextCarved
				)
			} else {
				if (selected) {
					graphics.fill(panelX, y, panelX + 2, y + ROW_H, gold)
					graphics.fill(panelX + 2, y, panelX + SIDEBAR_W, y + ROW_H, 0x30D4AF37)
				} else if (hovered) {
					graphics.fill(panelX, y, panelX + SIDEBAR_W, y + ROW_H, 0x18FFFFFF)
				}
				graphics.text(font, Component.translatable(c.translationKey()), panelX + 10, y + 5, if (selected) gold else textColor, false)
			}
			if (focusZone == FocusZone.NAV && focusedNav == i) {
				val rw = ButtonVisualState.FOCUS_RING_WIDTH
				graphics.`br$outlineRectRoundVarying`(
					panelX + 2 - rw, y - rw, SIDEBAR_W - 4 + rw * 2, ROW_H + rw * 2,
					Theme.ACCENT_HOT, 4f + rw, 4f + rw, 4f + rw, 4f + rw, rw.toFloat()
				)
			}
			y += ROW_H
		}
	}

	private fun extractCards(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val ctx = graphics as AxoRenderContext
		val carved = carved()
		if (visible.isEmpty()) {
			if (carved) {
				CarvedTheme.engravedText(
					graphics, font, Component.translatable("imperium.menu.no_results").string,
					contentX() + contentW() / 2 - font.width(Component.translatable("imperium.menu.no_results").string) / 2,
					contentY() + contentH() / 2 - 4, CarvedTheme.MUTED
				)
			} else {
				graphics.centeredText(
					font, Component.translatable("imperium.menu.no_results"),
					contentX() + contentW() / 2, contentY() + contentH() / 2 - 4, muted
				)
			}
			return
		}
		graphics.enableScissor(contentX(), contentY(), contentX() + contentW(), contentY() + contentH())
		val w = cardW()
		for (i in visible.indices) {
			val x = cardX(i)
			val y = cardY(i)
			if (y + cardH() < contentY() || y > contentY() + contentH()) continue
			val entry = visible[i]
			val hovered = inContent(mouseX.toDouble(), mouseY.toDouble()) &&
				mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + cardH()
			val enabled = entry.enabled()
			if (carved) {
				CarvedTheme.raisedTile(graphics, x, y, w, cardH(), hovered, enabled)
				drawCarvedCardContent(graphics, entry, x, y, w, hovered, enabled)
			} else {
				ctx.`br$fillRectRound`(x, y, w, cardH(), if (hovered) cardHover else card, 4f)
				if (enabled) {
					ctx.`br$outlineRectRound`(x, y, w, cardH(), gold, 4f)
				}
				graphics.text(font, font.plainSubstrByWidth(entry.name(), w - 12), x + 6, y + 7, textColor, false)
				if (entry.hasToggle()) {
					val tx = x + 6
					val ty = y + cardH() - 15
					ctx.`br$fillRectRound`(tx, ty, 22, 10, if (enabled) gold else toggleOff, 5f)
					ctx.`br$fillRectRound`(if (enabled) tx + 13 else tx + 1, ty + 1, 8, 8, 0xFFFFFFFF.toInt(), 4f)
					graphics.text(
						font, Component.translatable(if (enabled) "options.on" else "options.off"),
						tx + 27, ty + 1, if (enabled) gold else muted, false
					)
				}
			}

			val gx = x + w - GEAR_SIZE - 5
			val gy = y + cardH() - GEAR_SIZE - 4
			val gearHovered = hovered && mouseX >= gx && mouseX < gx + GEAR_SIZE && mouseY >= gy && mouseY < gy + GEAR_SIZE
			graphics.text(
				font, "⚙", gx + 2, gy + 2,
				if (gearHovered) (if (carved) CarvedTheme.BRONZE else gold) else (if (carved) CarvedTheme.MUTED else muted), false
			)

			if (focusZone == FocusZone.GRID && focusedCard == i) {
				val rw = ButtonVisualState.FOCUS_RING_WIDTH
				graphics.`br$outlineRectRoundVarying`(
					x - rw, y - rw, w + rw * 2, cardH() + rw * 2,
					Theme.ACCENT_HOT, 4f + rw, 4f + rw, 4f + rw, 4f + rw, rw.toFloat()
				)
			}
		}
		graphics.disableScissor()

		val max = maxScroll()
		if (max > 0) {
			val trackX = contentX() + contentW() + 2
			val thumbH = max(16, (contentH() * (contentH() / (contentH() + max))).toInt())
			val thumbY = contentY() + ((contentH() - thumbH) * (scroll / max)).toInt()
			if (carved) {
				graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, CarvedTheme.BRONZE_DARK)
				graphics.fill(trackX, thumbY, trackX + 1, thumbY + thumbH, CarvedTheme.BRONZE)
			} else {
				graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0x80D4AF37.toInt())
			}
		}
	}

	/**
	 * Carved card interior: item sprite in a fixed left column, the module name beside it, and
	 * the bronze/marble toggle under the name.
	 */
	private fun drawCarvedCardContent(graphics: GuiGraphicsExtractor, entry: MenuEntry, x: Int, y: Int, w: Int, hovered: Boolean, enabled: Boolean) {
		val iconX = x + 5
		val iconY = y + 5
		CarvedTheme.carvedSlot(graphics, iconX, iconY, ICON_SIZE)
		graphics.fakeItem(CarvedTheme.iconFor(entry), iconX, iconY)

		val textX = iconX + ICON_SIZE + 4
		val nameColor = if (enabled) cardNameOn else cardNameOff
		graphics.text(
			font, font.plainSubstrByWidth(entry.name(), w - (textX - x) - GEAR_SIZE - 4),
			textX, y + 7, if (hovered) CarvedTheme.MARBLE else nameColor, false
		)

		if (entry.hasToggle()) {
			val tx = textX - 1
			val ty = y + cardH() - 15
			CarvedTheme.carvedToggle(graphics, tx, ty, enabled)
			graphics.text(
				font, Component.translatable(if (enabled) "options.on" else "options.off"), tx + 27, ty + 1,
				if (enabled) CarvedTheme.BRONZE else CarvedTheme.MUTED, false
			)
		}
	}

	/**
	 * The legacy inline settings panel: module name and a back button in a title band, then one
	 * row per option (translated label left, themed widget right) with sub-categories as indented
	 * groups under a small engraved header.
	 */
	private fun extractSettingsPanel(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val ctx = graphics as AxoRenderContext
		val carved = carved()
		val top = settingsScrollTop()
		val bottom = settingsScrollBottom()

		// title band
		if (carved) {
			CarvedTheme.engravedCaps(graphics, font, settingsEntry!!.name(), contentX() + 8, contentY() + 6, CarvedTheme.BRONZE_LIGHT)
			CarvedTheme.carvedRule(graphics, contentX() + 2, contentY() + SETTINGS_TITLE_H - 2, contentW() - 4)
		} else {
			graphics.text(font, settingsEntry!!.name(), contentX() + 8, contentY() + 6, gold, false)
			graphics.fill(contentX() + 4, contentY() + SETTINGS_TITLE_H - 1, contentX() + contentW() - 4, contentY() + SETTINGS_TITLE_H, crimson)
		}

		// back button, drawn by hand so it sits above every scrolled row
		val backHovered = overSettingsBack(mouseX.toDouble(), mouseY.toDouble())
		val bx = settingsBackX()
		val by = settingsBackY()
		val backLabel = "< " + Component.translatable("imperium.menu.settings_back").string
		if (carved) {
			CarvedTheme.raisedTile(graphics, bx, by, SETTINGS_BACK_W, SETTINGS_BACK_H, backHovered, false)
			CarvedTheme.engravedText(graphics, font, backLabel, bx + 6, by + 3, if (backHovered) CarvedTheme.BRONZE_LIGHT else CarvedTheme.MUTED)
		} else {
			ctx.`br$fillRectRound`(bx, by, SETTINGS_BACK_W, SETTINGS_BACK_H, if (backHovered) cardHover else card, 3f)
			graphics.text(font, backLabel, bx + 6, by + 3, if (backHovered) gold else textColor, false)
		}

		// rows (labels and headers; the widgets are children rendering between these draws)
		graphics.enableScissor(contentX(), top, contentX() + contentW(), bottom)
		var y = top - settingsScroll.toInt()
		val widgetX = settingsWidgetX()
		for (row in settingsRows) {
			if (row.header != null) {
				val hx = contentX() + 6 + row.indent * SETTINGS_INDENT
				if (carved) {
					CarvedTheme.engravedText(graphics, font, row.header.uppercase(Locale.ROOT), hx, y + 4, CarvedTheme.BRONZE)
					graphics.fill(hx, y + SETTINGS_HEADER_H - 3, contentX() + contentW() - 10, y + SETTINGS_HEADER_H - 2, 0x40A8823F)
				} else {
					graphics.text(font, row.header.uppercase(Locale.ROOT), hx, y + 4, gold, false)
					graphics.fill(hx, y + SETTINGS_HEADER_H - 3, contentX() + contentW() - 10, y + SETTINGS_HEADER_H - 2, 0x30D4AF37)
				}
				y += SETTINGS_HEADER_H
				continue
			}
			val hovered = mouseX >= contentX() && mouseX < contentX() + contentW() && mouseY >= y && mouseY < y + SETTINGS_ROW_H
			val labelX = contentX() + 8 + row.indent * SETTINGS_INDENT
			val label = font.plainSubstrByWidth(AxoI18n.translate(row.option!!.name), widgetX - labelX - 6)
			if (hovered) {
				graphics.fill(contentX() + 2, y, contentX() + contentW() - 2, y + SETTINGS_ROW_H, if (carved) 0x12CEA464 else 0x10FFFFFF)
			}
			graphics.text(
				font, label, labelX, y + (SETTINGS_ROW_H - 8) / 2,
				if (carved) (if (hovered) CarvedTheme.MARBLE else settingsTextCarved) else textColor, false
			)
			y += SETTINGS_ROW_H
		}
		graphics.disableScissor()

		// scrollbar, in the same voice as the grid's
		val max = maxSettingsScroll()
		if (max > 0) {
			val trackX = contentX() + contentW() + 2
			val bandH = bottom - top
			val thumbH = max(16, (bandH * (bandH / (bandH + max))).toInt())
			val thumbY = top + ((bandH - thumbH) * (settingsScroll / max)).toInt()
			if (carved) {
				graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, CarvedTheme.BRONZE_DARK)
				graphics.fill(trackX, thumbY, trackX + 1, thumbY + thumbH, CarvedTheme.BRONZE)
			} else {
				graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0x80D4AF37.toInt())
			}
		}
	}

	private fun extractProfilesPageLegacy(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val ctx = graphics as AxoRenderContext
		val carved = carved()
		val top = profilesTop()
		val bottom = profilesBottom()

		// title band
		val title = Component.translatable("profiles.title").string
		if (carved) {
			CarvedTheme.engravedCaps(graphics, font, title, contentX() + 8, contentY() + 6, CarvedTheme.BRONZE_LIGHT)
			CarvedTheme.carvedRule(graphics, contentX() + 2, contentY() + SETTINGS_TITLE_H - 2, contentW() - 4)
		} else {
			graphics.text(font, title, contentX() + 8, contentY() + 6, gold, false)
			graphics.fill(contentX() + 4, contentY() + SETTINGS_TITLE_H - 1, contentX() + contentW() - 4, contentY() + SETTINGS_TITLE_H, crimson)
		}

		// back button
		val backHovered = overSettingsBack(mouseX.toDouble(), mouseY.toDouble())
		val bx = settingsBackX()
		val by = settingsBackY()
		val backLabel = "< " + Component.translatable("imperium.menu.settings_back").string
		if (carved) {
			CarvedTheme.raisedTile(graphics, bx, by, SETTINGS_BACK_W, SETTINGS_BACK_H, backHovered, false)
			CarvedTheme.engravedText(graphics, font, backLabel, bx + 6, by + 3, if (backHovered) CarvedTheme.BRONZE_LIGHT else CarvedTheme.MUTED)
		} else {
			ctx.`br$fillRectRound`(bx, by, SETTINGS_BACK_W, SETTINGS_BACK_H, if (backHovered) cardHover else card, 3f)
			graphics.text(font, backLabel, bx + 6, by + 3, if (backHovered) gold else textColor, false)
		}

		graphics.enableScissor(contentX(), top, contentX() + contentW(), bottom)
		val rowH = profileRowH()
		val profiles = collectProfiles()
		val current = Profiles.getInstance().getCurrent()
		var y = top - profilesScroll.toInt() + 10

		for (profile in profiles) {
			val rowY = y
			if (rowY + rowH >= top && rowY <= bottom) {
				val isCurrent = current === profile
				val hovered = mouseX >= contentX() && mouseX < contentX() + contentW() && mouseY >= rowY && mouseY < rowY + rowH
				if (carved) {
					CarvedTheme.raisedTile(graphics, contentX() + 2, rowY, contentW() - 4, rowH, hovered, isCurrent)
				} else {
					ctx.`br$fillRectRound`(contentX() + 2, rowY, contentW() - 4, rowH, if (hovered) cardHover else card, 4f)
					if (isCurrent) ctx.`br$outlineRectRound`(contentX() + 2, rowY, contentW() - 4, rowH, gold, 4f)
				}

				val nameBox = profileNameBoxes.getOrNull(profiles.indexOf(profile))
				val nameRight = (nameBox?.x ?: (contentX() + 10)) + (nameBox?.width ?: 80)
				if (pendingDeleteProfile === profile) {
					graphics.text(font, Component.translatable("profiles.profile.remove").string + "?", nameRight + 6, rowY + (rowH - 8) / 2, if (carved) 0xFFE05A5A.toInt() else 0xFFE05A5A.toInt(), false)
				} else if (isCurrent) {
					graphics.text(font, Component.translatable("profiles.profile.current"), nameRight + 6, rowY + (rowH - 8) / 2, if (carved) CarvedTheme.BRONZE else gold, false)
				}

				for (action in profileRowActions(profile, rowY, rowH)) {
					val ah = mouseX >= action.x && mouseX < action.x + action.w && mouseY >= action.y && mouseY < action.y + action.h
					val danger = action.id == "delete" || action.id == "delete_confirm"
					val bg = if (carved) (if (ah) 0x33CEA464 else 0x221A1410.toInt()) else (if (ah) cardHover else card)
					ctx.`br$fillRectRound`(action.x, action.y, action.w, action.h, bg, 3f)
					val fg = when {
						danger -> 0xFFE05A5A.toInt()
						ah -> if (carved) CarvedTheme.BRONZE_LIGHT else gold
						else -> if (carved) CarvedTheme.MUTED else textColor
					}
					graphics.text(font, action.label, action.x + 5, action.y + (action.h - 8) / 2, fg, false)
				}
			}
			y += rowH + 4
		}

		val footerY = y + 8
		for (action in profilesFooterActions(footerY)) {
			val ah = mouseX >= action.x && mouseX < action.x + action.w && mouseY >= action.y && mouseY < action.y + action.h
			val bg = if (carved) (if (ah) 0x33CEA464 else 0x221A1410.toInt()) else (if (ah) cardHover else card)
			ctx.`br$fillRectRound`(action.x, action.y, action.w, action.h, bg, 3f)
			graphics.text(font, action.label, action.x + 5, action.y + (action.h - 8) / 2, if (ah) (if (carved) CarvedTheme.BRONZE_LIGHT else gold) else (if (carved) CarvedTheme.MUTED else textColor), false)
		}

		val presets = Profiles.getInstance().findPresets()
		if (presets.isNotEmpty()) {
			var py = footerY + profileActionH() + 14
			val presetHeader = Component.translatable("profiles.profile.import_preset").string
			graphics.text(font, presetHeader, contentX() + 8, py - 12, if (carved) CarvedTheme.BRONZE else gold, false)
			for (preset in presets) {
				if (py + rowH >= top && py <= bottom) {
					val hovered = mouseX >= contentX() && mouseX < contentX() + contentW() && mouseY >= py && mouseY < py + rowH
					if (carved) {
						CarvedTheme.raisedTile(graphics, contentX() + 2, py, contentW() - 4, rowH, hovered, false)
					} else {
						ctx.`br$fillRectRound`(contentX() + 2, py, contentW() - 4, rowH, if (hovered) cardHover else card, 4f)
					}
					graphics.text(font, preset.info.name, contentX() + 10, py + (rowH - 8) / 2, if (carved) cardNameOff else textColor, false)
					for (action in presetActions(preset, py)) {
						val ah = mouseX >= action.x && mouseX < action.x + action.w && mouseY >= action.y && mouseY < action.y + action.h
						val bg = if (carved) (if (ah) 0x33CEA464 else 0x221A1410.toInt()) else (if (ah) cardHover else card)
						ctx.`br$fillRectRound`(action.x, action.y, action.w, action.h, bg, 3f)
						graphics.text(font, action.label, action.x + 5, action.y + (action.h - 8) / 2, if (ah) (if (carved) CarvedTheme.BRONZE_LIGHT else gold) else (if (carved) CarvedTheme.MUTED else textColor), false)
					}
				}
				py += rowH + 4
			}
		}

		graphics.disableScissor()

		val maxS = maxProfilesScroll()
		if (maxS > 0) {
			val trackX = contentX() + contentW() + 2
			val bandH = bottom - top
			val thumbH = max(16, (bandH * (bandH / (bandH + maxS))).toInt())
			val thumbY = top + ((bandH - thumbH) * (profilesScroll / maxS)).toInt()
			if (carved) {
				graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, CarvedTheme.BRONZE_DARK)
				graphics.fill(trackX, thumbY, trackX + 1, thumbY + thumbH, CarvedTheme.BRONZE)
			} else {
				graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0x80D4AF37.toInt())
			}
		}
	}

	// ── v3 rendering ─────────────────────────────────────────────────────────────────────────

	private fun extractRenderStateV3(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		advanceHoverFades(mouseX, mouseY)
		// A theme switch mid-session may have created the legacy footer buttons; park them.
		if (::editHudButton.isInitialized) {
			editHudButton.visible = false
			profilesButton.visible = false
			allSettingsButton.visible = false
			accountButton.visible = false
			legionButton.visible = false
			storeButton.visible = false
			cosmeticsButton.visible = false
		}
		val panelOpen = settingsEntry != null || profilesPageOpen || cosmeticsPageOpen
		if (panelOpen) {
			val top = when {
				settingsEntry != null -> settingsScrollTop()
				profilesPageOpen -> profilesTop()
				else -> cosmeticsTop()
			}
			val bottom = when {
				settingsEntry != null -> settingsScrollBottom()
				profilesPageOpen -> profilesBottom()
				else -> cosmeticsBottom()
			}
			graphics.enableScissor(contentX(), top, contentX() + contentW(), bottom)
		}
		super.extractRenderState(graphics, mouseX, mouseY, delta)
		if (panelOpen) {
			graphics.disableScissor()
		}

		extractSidebarV3(graphics, mouseX, mouseY)
		extractHeaderV3(graphics)
		if (settingsEntry != null) {
			extractSettingsPanelV3(graphics, mouseX, mouseY)
		} else if (profilesPageOpen) {
			extractProfilesPageV3(graphics, mouseX, mouseY)
		} else if (cosmeticsPageOpen) {
			extractCosmeticsPageV3(graphics, mouseX, mouseY)
		} else {
			extractSegmentsV3(graphics, mouseX, mouseY)
			extractCardsV3(graphics, mouseX, mouseY)
		}
	}

	private fun extractSidebarV3(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		// header: emblem and the two-line wordmark
		graphics.blit(RenderPipelines.GUI_TEXTURED, Theme.EMBLEM, V3_PAD, V3_PAD, 0f, 0f, V3_HEADER_H, V3_HEADER_H, 256, 256, 256, 256)
		Theme.trackedCaps(graphics, font, "ROMANICA", V3_PAD + V3_HEADER_H + 6, V3_PAD + 4, Theme.TEXT_ACCENT)
		Theme.trackedCaps(graphics, font, "CLIENT", V3_PAD + V3_HEADER_H + 6, V3_PAD + 15, Theme.TEXT_SECONDARY)

		val selectedIndex = navIndex(category)
		val targetY = navItemY(selectedIndex) - navScroll.toInt()
		if (!pillInit) {
			pillFromY = targetY.toFloat()
			pillY = targetY.toFloat()
			pillStartMs = now()
			pillInit = true
		}
		val t = if (reduceMotion()) 1f else Mth.clamp((now() - pillStartMs) / V3_PILL_MS, 0f, 1f)
		pillY = pillFromY + (targetY - pillFromY) * easeOut(t)

		// nav items (clipped when a very short window compresses them toward the footer)
		graphics.enableScissor(0, navTop - 4, V3_SIDEBAR_W, navClipBottom() + 4)
		// the sliding active indicator: v4 accent-tinted 14 px rounded fill under a hairline border
		val pillX = V3_PAD
		val pillW = V3_SIDEBAR_W - V3_PAD * 2
		Theme.roundRect(graphics, pillX - 2, pillY.toInt() - 1, pillW + 4, navItemH + 2, Theme.CARD_ON_BG, V3_NAV_R + 1f)
		Theme.roundRect(graphics, pillX, pillY.toInt(), pillW, navItemH, Theme.CARD_ON_BG, V3_NAV_R)
		Theme.roundOutline(graphics, pillX, pillY.toInt(), pillW, navItemH, Theme.CARD_ON_BORDER, V3_NAV_R)
		// v4 active rail: a short accent bar to the left of the active item
		Theme.roundRect(graphics, max(2, pillX - 7), pillY.toInt() + 5, 2, navItemH - 10, Theme.ACCENT, 1f)
		for (i in MenuCategory.entries.indices) {
			val c = MenuCategory.entries[i]
			val y = navItemY(i) - navScroll.toInt()
			if (y + navItemH < navTop - 2 || y > navClipBottom() + 2) continue
			val selected = i == selectedIndex
			val hovered = mouseX < V3_SIDEBAR_W && mouseY >= y && mouseY < y + navItemH &&
				y + navItemH > navTop - 2 && y < navClipBottom() + 2
			if (hovered && !selected) {
				Theme.roundRect(graphics, pillX, y, pillW, navItemH, Theme.LAYER, V3_NAV_R)
			}
			val icon = iconFor(c)
			val iconX = V3_PAD + 10
			val iconY = y + (navItemH - ImperiumIcons.iconSize()) / 2
			ImperiumIcons.draw(
				graphics, icon, iconX, iconY,
				if (selected) Theme.TEXT_ACCENT else if (hovered) Theme.TEXT else Theme.TEXT_SECONDARY
			)
			val label = Component.translatable(c.translationKey()).string
			val labelX = iconX + 13
			val labelY = y + (navItemH - font.lineHeight + 1) / 2
			val text = ImperiumFonts.truncate(font, label, V3_SIDEBAR_W - V3_PAD - labelX - 4)
			graphics.text(
				font, ImperiumFonts.label(text), labelX, labelY,
				if (selected) Theme.TEXT_ACCENT else if (hovered) Theme.TEXT else Theme.TEXT_SECONDARY, false
			)
			if (focusZone == FocusZone.NAV && focusedNav == i) {
				val rw = ButtonVisualState.FOCUS_RING_WIDTH
				val radius = V3_NAV_R
				graphics.`br$outlineRectRoundVarying`(
					pillX - rw, y - rw, pillW + rw * 2, navItemH + rw * 2,
					Theme.ACCENT_HOT, radius + rw, radius + rw, radius + rw, radius + rw, rw.toFloat()
				)
			}
		}
		graphics.disableScissor()

		// footer pills: edit hud / profiles / all settings / legion / social / account / store /
		// mods / cosmetics
		val actions = arrayOf(
			Component.translatable("imperium.menu.edit_hud").string to ImperiumIcons.Icon.HUD,
			Component.translatable("imperium.menu.profiles").string to ImperiumIcons.Icon.PERSON,
			Component.translatable("imperium.menu.all_settings").string to ImperiumIcons.Icon.AUTOMATION,
			Component.translatable("imperium.menu.legion").string to ImperiumIcons.Icon.SHIELD,
			Component.translatable("imperium.menu.social").string to ImperiumIcons.Icon.PERSON,
			Component.translatable("imperium.menu.account").string to ImperiumIcons.Icon.PERSON,
			Component.translatable("imperium.menu.store").string to ImperiumIcons.Icon.STORE,
			Component.translatable("imperium.menu.mods").string to ImperiumIcons.Icon.MENU,
			Component.translatable("imperium.menu.cosmetics").string to ImperiumIcons.Icon.COSMETICS
		)
		val pillRects = footerPillRects()
		for (i in actions.indices) {
			val rect = pillRects.getOrNull(i) ?: continue
			val (label, icon) = actions[i]
			val hovered = rect.contains(mouseX, mouseY)
			val t = controlFade("pill:$i", hovered)
			val scale = controlScale(t, pressFade("pill:$i"))
			poseScale(graphics, rect.x, rect.y, rect.w, rect.h, scale) {
				Theme.roundRect(graphics, rect.x, rect.y, rect.w, rect.h, lerpColor(Theme.LAYER, Theme.PRIMARY_HOVER, t), rect.h / 2f)
				Theme.roundOutline(graphics, rect.x, rect.y, rect.w, rect.h, lerpColor(Theme.BORDER, Theme.ACCENT_SOFT, t), rect.h / 2f)
				if (footerCompact) {
					ImperiumIcons.draw(graphics, icon, rect.x + (rect.w - ImperiumIcons.iconSize()) / 2, rect.y + (rect.h - ImperiumIcons.iconSize()) / 2, if (t > 0.5f) Theme.TEXT else Theme.TEXT_SECONDARY)
				} else {
					ImperiumIcons.draw(graphics, icon, rect.x + 8, rect.y + (rect.h - ImperiumIcons.iconSize()) / 2, if (t > 0.5f) Theme.TEXT else Theme.TEXT_SECONDARY)
					val text = ImperiumFonts.truncate(font, label, rect.w - 22 - 4)
					graphics.text(
						font, ImperiumFonts.semibold(text), rect.x + 22, rect.y + (rect.h - font.lineHeight + 1) / 2,
						if (t > 0.5f) Theme.TEXT else Theme.TEXT_SECONDARY, false
					)
				}
			}
		}
	}

	/** Width the content header can use: up to the badge/search pill, or the content edge. */
	private fun headerWidth(): Int {
		val headerRight = when {
			settingsEntry != null || cosmeticsPageOpen || !searchVisible() -> width - V3_CONTENT_PAD
			enabledBadgeVisible() -> badgeX() - 4
			else -> searchX() - 6
		}
		return headerRight - (V3_SIDEBAR_W + V3_CONTENT_PAD)
	}

	private fun ensureHeaderCache() {
		val headerW = headerWidth()
		if (headerW == headerCacheW) return
		headerCacheW = headerW
		val title: String
		val description: String
		if (settingsEntry != null) {
			title = settingsEntry!!.name()
			description = Component.translatable(settingsEntry!!.category().translationKey()).string
		} else if (profilesPageOpen) {
			title = Component.translatable("profiles.title").string
			description = Component.translatable("profiles.configure.list").string
		} else if (cosmeticsPageOpen) {
			title = translateCosmeticsKey(CosmeticsPageModel.KEY_TITLE)
			description = translateCosmeticsKey(CosmeticsPageModel.KEY_DESCRIPTION)
		} else {
			title = Component.translatable("imperium.menu.header.title").string
			description = Component.translatable("imperium.menu.header.description").string
		}
		// #57: word-aware truncation - a squeezed header must not end mid-word.
		headerTitleTrunc = ImperiumFonts.truncateWords(font, title, headerW, ImperiumFonts.BARLOW_SEMIBOLD)
		headerDescriptionTrunc = ImperiumFonts.truncateWords(font, description, headerW)
	}

	private fun badgeX(): Int = searchX() - 6 - enabledBadgeWidth()

	/** The badge only renders when it leaves a usable title beside it (#57). */
	private fun enabledBadgeVisible(): Boolean =
		settingsEntry == null && !profilesPageOpen && !cosmeticsPageOpen && searchVisible() && badgeX() - 4 - contentX() >= V3_MIN_HEADER_W

	private fun enabledBadgeWidth(): Int =
		ImperiumFonts.width(font, enabledBadgeText(), ImperiumFonts.BARLOW_SEMIBOLD) + 28

	private fun enabledBadgeText(): String {
		val count = enabledCount()
		if (count != enabledBadgeCount) {
			enabledBadgeCount = count
			enabledBadgeText = Component.translatable("imperium.menu.enabled_count", count).string
		}
		return enabledBadgeText
	}

	private fun extractHeaderV3(graphics: GuiGraphicsExtractor) {
		ensureHeaderCache()
		graphics.text(font, ImperiumFonts.semibold(headerTitleTrunc), V3_SIDEBAR_W + V3_CONTENT_PAD, V3_HEADER_Y, Theme.TEXT, false)
		graphics.text(font, ImperiumFonts.label(headerDescriptionTrunc), V3_SIDEBAR_W + V3_CONTENT_PAD, V3_HEADER_Y + 11, Theme.TEXT_SECONDARY, false)

		if (settingsEntry != null || profilesPageOpen || cosmeticsPageOpen) return
		// search affordance over the pill + the enabled-count badge
		if (searchVisible()) {
			ImperiumIcons.draw(graphics, ImperiumIcons.Icon.SEARCH, searchX() + 7, searchY() + 4, Theme.TEXT_TERTIARY)
		}
		val badge = enabledBadgeBounds() ?: return
		val text = enabledBadgeText()
		Theme.roundRect(graphics, badge[0], badge[1], badge[2], badge[3], Theme.CARD_ON_BG, V3_BADGE_H / 2f)
		Theme.roundOutline(graphics, badge[0], badge[1], badge[2], badge[3], Theme.CARD_ON_BORDER, V3_BADGE_H / 2f)
		ImperiumIcons.draw(
			graphics, ImperiumIcons.Icon.BOLT, badge[0] + 6,
			badge[1] + (V3_BADGE_H - ImperiumIcons.iconSize()) / 2, Theme.TEXT_ACCENT
		)
		graphics.text(
			font, ImperiumFonts.semibold(text), badge[0] + 22,
			badge[1] + (V3_BADGE_H - font.lineHeight + 1) / 2, Theme.TEXT_ACCENT, false
		)
	}

	private fun extractSegmentsV3(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		ensureSegmentCache()
		val labels = segmentLabelsCache
		for (i in MenuCategory.entries.indices) {
			val c = MenuCategory.entries[i]
			val selected = c == category
			val pos = segmentPos[i] ?: continue
			val x = pos[0]
			val y = pos[1]
			val w = segmentWidth(i) + V3_SEG_PAD * 2
			val hovered = !selected && mxInPill(mouseX, mouseY, x, y, w, V3_SEG_H)
			val t = controlFade("seg:$i", hovered)
			val scale = controlScale(t, pressFade("seg:$i"))
			poseScale(graphics, x, y, w, V3_SEG_H, scale) {
				if (selected) {
					Theme.roundRect(graphics, x, y, w, V3_SEG_H, Theme.CARD_ON_BG, V3_SEG_H / 2f)
					Theme.roundOutline(graphics, x + 1, y + 1, w - 2, V3_SEG_H - 2, Theme.CARD_ON_BORDER, (V3_SEG_H - 2) / 2f)
				} else {
					Theme.roundRect(graphics, x, y, w, V3_SEG_H, lerpColor(Theme.LAYER, Theme.PRIMARY_HOVER, t), V3_SEG_H / 2f)
					Theme.roundOutline(graphics, x, y, w, V3_SEG_H, lerpColor(Theme.BORDER, Theme.ACCENT_SOFT, t), V3_SEG_H / 2f)
				}
				graphics.text(
					font, ImperiumFonts.semibold(labels[i]), x + V3_SEG_PAD, y + (V3_SEG_H - font.lineHeight + 1) / 2,
					if (selected) Theme.TEXT_ACCENT else if (t > 0.5f) Theme.TEXT else Theme.TEXT_SECONDARY, false
				)
			}
		}
	}

	private fun extractCardsV3(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		if (visible.isEmpty()) {
			graphics.centeredText(
				font, ImperiumFonts.label(Component.translatable("imperium.menu.no_results").string),
				contentX() + contentW() / 2, contentY() + listTopInset() + contentH() / 2 - 4, Theme.TEXT_TERTIARY
			)
			return
		}
		graphics.enableScissor(contentX(), contentY(), contentX() + contentW(), contentY() + contentH())
		for (i in visible.indices) {
			val entry = visible[i]
			val x = cardX(i)
			val y = cardY(i)
			if (y + cardH() < contentY() || y > contentY() + contentH()) continue
			val t = hoverFade(entry.id())
			val scale = controlScale(min(1f, t * 2), pressFade("card:${entry.id()}"))
			val pose = graphics.pose()
			pose.pushMatrix()
			pose.translate((x + cardW() / 2).toFloat(), (y + cardH() / 2).toFloat())
			pose.scale(scale, scale)
			pose.translate(-(x + cardW() / 2).toFloat(), -(y + cardH() / 2).toFloat())

			// vanilla item icon at its native 16px inside the well
			graphics.fakeItem(CarvedTheme.iconFor(entry), wellX(x) + 3, wellY(y) + 3)

			val blocked = isBlocked(entry)
			val on = entry.enabled() && !blocked
			val hovered = inContent(mouseX.toDouble(), mouseY.toDouble()) &&
				mouseX >= x && mouseX < x + cardW() && mouseY >= y && mouseY < y + cardH()

			// name, top-right
			val nameColor = if (on || hovered || t > 0.5f) Theme.TEXT else Theme.TEXT_TERTIARY
			val name = ImperiumFonts.truncate(font, entry.name(), cardNameRight(x) - cardTagX(x))
			graphics.text(font, ImperiumFonts.label(name), cardNameRight(x) - ImperiumFonts.width(font, name), y + 6, nameColor, false)

			// reason / tag line, bottom-left
			val pinned = pinnedIds.contains(entry.id())
			val tag = tagFor(entry)
			val tagText = tagLabel(tag, entry.matchedSettingLabel)
			if (tagText != null) {
				graphics.text(
					font, ImperiumFonts.label(tagText), tagX(x), y + cardH() - 13,
					tagColor(tag), false
				)
			}

			// action glyphs, bottom-right: power / pin / settings
			val powerColor = when {
				blocked -> Theme.ERROR
				on -> Theme.TEXT_ACCENT
				else -> Theme.TEXT_DISABLED
			}
			ImperiumIcons.draw(graphics, ImperiumIcons.Icon.POWER, actionX(x, 0), actionY(y), powerColor)
			ImperiumIcons.draw(graphics, ImperiumIcons.Icon.PIN, actionX(x, 1), actionY(y), if (pinned) Theme.TEXT_ACCENT else Theme.TEXT_DISABLED)
			val gearHovered = hovered && mouseX >= actionX(x, 2) && mouseX < actionX(x, 2) + ImperiumIcons.iconSize()
			ImperiumIcons.draw(
				graphics, ImperiumIcons.Icon.AUTOMATION, actionX(x, 2), actionY(y),
				if (gearHovered) Theme.TEXT_ACCENT else Theme.TEXT_DISABLED
			)
			if (blocked) {
				// state is never colour-alone: a block mark beside the power icon
				ImperiumIcons.draw(graphics, ImperiumIcons.Icon.BLOCK, actionX(x, 0) - 12, actionY(y), Theme.ERROR)
			}
			pose.popMatrix()

			if (focusZone == FocusZone.GRID && focusedCard == i) {
				val rw = ButtonVisualState.FOCUS_RING_WIDTH
				val radius = V3_CARD_R
				graphics.`br$outlineRectRoundVarying`(
					x - rw, y - rw, cardW() + rw * 2, cardH() + rw * 2,
					Theme.ACCENT_HOT, radius + rw, radius + rw, radius + rw, radius + rw, rw.toFloat()
				)
			}
		}
		graphics.disableScissor()

		val max = maxScroll()
		if (max > 0) {
			val trackX = contentX() + contentW() - 2
			val thumbH = max(16, (contentH() * (contentH() / (contentH() + max))).toInt())
			val thumbY = contentY() + ((contentH() - thumbH) * (scroll / max)).toInt()
			Theme.roundRect(graphics, trackX, thumbY, 2, thumbH, Theme.ACCENT_HALF, 1f)
		}
	}

	/** The v3 settings panel chrome: back pill, section headers, labels, reset icons. */
	private fun extractSettingsPanelV3(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		// back pill on the segment line
		val bx = contentX()
		val by = bandY() - 2
		val bw = 44
		val bh = V3_SEG_H + 2
		val backHovered = mxInPill(mouseX, mouseY, bx, by, bw, bh)
		val bt = controlFade("back", backHovered)
		val bScale = controlScale(bt, pressFade("back"))
		poseScale(graphics, bx, by, bw, bh, bScale) {
			Theme.roundRect(graphics, bx, by, bw, bh, lerpColor(Theme.LAYER, Theme.PRIMARY_HOVER, bt), V3_CONTROL_R)
			Theme.roundOutline(graphics, bx, by, bw, bh, lerpColor(Theme.BORDER, Theme.ACCENT_SOFT, bt), V3_CONTROL_R)
			val text = ImperiumFonts.truncate(font, "< " + Component.translatable("imperium.menu.settings_back").string, bw - 12, ImperiumFonts.BARLOW_SEMIBOLD)
			graphics.text(
				font, ImperiumFonts.semibold(text), bx + 8,
				by + (bh - font.lineHeight) / 2, if (bt > 0.5f) Theme.TEXT else Theme.TEXT_SECONDARY, false
			)
		}

		// Sticky live preview (HUD modules only, mockup 02): the element rendered with the
		// current settings over a checkerboard. Re-drawn every frame, so the option widgets
		// (which mutate the element's options live) show through immediately.
		previewHudEntry?.let { hud ->
			drawPreview(graphics, hud, contentX(), settingsPreviewTop(), contentW(), PREVIEW_H)
		}

		val top = settingsScrollTop()
		val bottom = settingsScrollBottom()
		graphics.enableScissor(contentX(), top, contentX() + contentW(), bottom)
		var y = top - settingsScroll.toInt()
		for (row in settingsRows) {
			if (row.header != null) {
				// section header: 14x2 accent dash + label
				graphics.fill(contentX() + 2, y + 4, contentX() + 16, y + 6, Theme.TEXT_ACCENT)
				graphics.text(font, ImperiumFonts.semibold(row.header.uppercase(Locale.ROOT)), contentX() + 21, y + 1, Theme.TEXT_SECONDARY, false)
				y += settingsHeaderH()
				continue
			}
			val rect = rowRect(row)
			val hovered = mxInPill(mouseX, mouseY, rect[0], y, rect[1], SETTINGS_ROW_H)
			if (hovered) {
				Theme.roundRect(graphics, rect[0], y, rect[1], SETTINGS_ROW_H, Theme.ROW_HOVER_BG, V3_ROW_R)
				Theme.roundOutline(graphics, rect[0], y, rect[1], SETTINGS_ROW_H, Theme.BORDER_STRONG, V3_ROW_R)
			}
			val labelX = rect[0] + 8 + row.indent * SETTINGS_INDENT
			val resetX = rect[0] + rect[1] - V3_RESET_W - 7
			val widgetLeft = row.widget?.x ?: (resetX - 1)
			val label = ImperiumFonts.truncate(font, AxoI18n.translate(row.option!!.name), max(8, widgetLeft - labelX - 4))
			graphics.text(
				font, ImperiumFonts.label(label), labelX, y + 2,
				if (hovered) Theme.TEXT else Theme.TEXT_SECONDARY, false
			)
			val desc = ImperiumFonts.truncate(font, row.option!!.getTooltip(), max(8, widgetLeft - labelX - 4))
			if (desc.isNotBlank()) {
				graphics.text(font, desc, labelX, y + 2 + font.lineHeight, Theme.TEXT_DISABLED, false)
			}
			// reset icon at the row end
			val resetHovered = mouseX >= resetX && mouseX < resetX + V3_RESET_W && mouseY >= y && mouseY < y + SETTINGS_ROW_H
			val resetEnabled = row.option!!.get() != row.option!!.getDefault()
			ImperiumIcons.draw(
				graphics, ImperiumIcons.Icon.RESET, resetX, y + (SETTINGS_ROW_H - ImperiumIcons.iconSize()) / 2,
				if (!resetEnabled) Theme.TEXT_DISABLED else if (resetHovered) Theme.TEXT_ACCENT else Theme.TEXT_SECONDARY
			)
			y += rowAdvance(row)
		}
		graphics.disableScissor()

		val max = maxSettingsScroll()
		if (max > 0) {
			val trackX = contentX() + contentW() - 2
			val bandH = bottom - top
			val thumbH = max(16, (bandH * (bandH / (bandH + max))).toInt())
			val thumbY = top + ((bandH - thumbH) * (settingsScroll / max)).toInt()
			Theme.roundRect(graphics, trackX, thumbY, 2, thumbH, Theme.ACCENT_HALF, 1f)
		}
	}

	private fun extractProfilesPageV3(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		// back pill on the segment line
		val bx = contentX()
		val by = bandY() - 2
		val bw = 44
		val bh = V3_SEG_H + 2
		val backHovered = mxInPill(mouseX, mouseY, bx, by, bw, bh)
		val bt = controlFade("back", backHovered)
		val bScale = controlScale(bt, pressFade("back"))
		poseScale(graphics, bx, by, bw, bh, bScale) {
			Theme.roundRect(graphics, bx, by, bw, bh, lerpColor(Theme.LAYER, Theme.PRIMARY_HOVER, bt), V3_CONTROL_R)
			Theme.roundOutline(graphics, bx, by, bw, bh, lerpColor(Theme.BORDER, Theme.ACCENT_SOFT, bt), V3_CONTROL_R)
			val text = ImperiumFonts.truncate(font, "< " + Component.translatable("imperium.menu.settings_back").string, bw - 12, ImperiumFonts.BARLOW_SEMIBOLD)
			graphics.text(
				font, ImperiumFonts.semibold(text), bx + 8,
				by + (bh - font.lineHeight) / 2, if (bt > 0.5f) Theme.TEXT else Theme.TEXT_SECONDARY, false
			)
		}

		val top = profilesTop()
		val bottom = profilesBottom()
		graphics.enableScissor(contentX(), top, contentX() + contentW(), bottom)
		val rowH = profileRowH()
		val profiles = collectProfiles()
		val current = Profiles.getInstance().getCurrent()
		var y = top - profilesScroll.toInt() + 10

		// section label
		graphics.fill(contentX() + 2, y - 7, contentX() + 16, y - 5, Theme.TEXT_ACCENT)
		graphics.text(font, ImperiumFonts.semibold(Component.translatable("profiles.title").string.uppercase(Locale.ROOT)), contentX() + 21, y - 10, Theme.TEXT_SECONDARY, false)

		for (profile in profiles) {
			val rowY = y
			if (rowY + rowH >= top && rowY <= bottom) {
				val isCurrent = current === profile
				val hovered = mouseX >= contentX() && mouseX < contentX() + contentW() && mouseY >= rowY && mouseY < rowY + rowH
				Theme.roundRect(graphics, contentX(), rowY, contentW(), rowH, if (hovered) Theme.ROW_HOVER_BG else Theme.ROW_BG, V3_ROW_R)
				Theme.roundOutline(graphics, contentX(), rowY, contentW(), rowH, if (isCurrent) Theme.ACCENT_HALF else if (hovered) Theme.BORDER_STRONG else Theme.BORDER, V3_ROW_R)

				// active marker
				val markerX = contentX() + 4
				val markerY = rowY + (rowH - 8) / 2
				if (isCurrent) {
					Theme.roundRect(graphics, markerX, markerY, 3, 8, Theme.TEXT_ACCENT, 1.5f)
				}

				// current / delete-confirm badge
				val nameBox = profileNameBoxes.getOrNull(profiles.indexOf(profile))
				val nameRight = (nameBox?.x ?: (contentX() + 10)) + (nameBox?.width ?: 80)
				if (pendingDeleteProfile === profile) {
					val badge = Component.translatable("profiles.profile.remove").string + "?"
					graphics.text(font, ImperiumFonts.label(badge), nameRight + 6, rowY + (rowH - font.lineHeight + 1) / 2, Theme.ERROR, false)
				} else if (isCurrent) {
					val badge = Component.translatable("profiles.profile.current").string
					graphics.text(font, ImperiumFonts.label(badge), nameRight + 6, rowY + (rowH - font.lineHeight + 1) / 2, Theme.TEXT_ACCENT, false)
				}

				// action buttons
				for (action in profileRowActions(profile, rowY, rowH)) {
					val ah = mouseX >= action.x && mouseX < action.x + action.w && mouseY >= action.y && mouseY < action.y + action.h
					val danger = action.id == "delete" || action.id == "delete_confirm"
					val fill = when {
						ah && danger -> Theme.withAlpha(Theme.ERROR, 0.25f)
						ah -> Theme.PRIMARY_HOVER
						else -> Theme.LAYER
					}
					val border = when {
						danger -> Theme.ERROR
						ah -> Theme.ACCENT_SOFT
						else -> Theme.BORDER
					}
					Theme.roundRect(graphics, action.x, action.y, action.w, action.h, fill, V3_CONTROL_R)
					Theme.roundOutline(graphics, action.x, action.y, action.w, action.h, border, V3_CONTROL_R)
					graphics.text(
						font, ImperiumFonts.semibold(action.label), action.x + 5, action.y + (action.h - font.lineHeight + 1) / 2,
						if (danger) Theme.ERROR else if (ah) Theme.TEXT else Theme.TEXT_SECONDARY, false
					)
				}


			}
			y += rowH + 4
		}

		// footer actions (new/import)
		val footerY = y + 8
		for (action in profilesFooterActions(footerY)) {
			val ah = mouseX >= action.x && mouseX < action.x + action.w && mouseY >= action.y && mouseY < action.y + action.h
			Theme.roundRect(graphics, action.x, action.y, action.w, action.h, if (ah) Theme.PRIMARY_HOVER else Theme.LAYER, V3_CONTROL_R)
			Theme.roundOutline(graphics, action.x, action.y, action.w, action.h, if (ah) Theme.ACCENT_SOFT else Theme.BORDER, V3_CONTROL_R)
			graphics.text(font, ImperiumFonts.semibold(action.label), action.x + 5, action.y + (action.h - font.lineHeight + 1) / 2, if (ah) Theme.TEXT else Theme.TEXT_SECONDARY, false)
		}

		// presets
		val presets = Profiles.getInstance().findPresets()
		if (presets.isNotEmpty()) {
			var py = footerY + profileActionH() + 14
			graphics.fill(contentX() + 2, py - 11, contentX() + 16, py - 9, Theme.TEXT_ACCENT)
			graphics.text(font, ImperiumFonts.semibold(Component.translatable("profiles.profile.import_preset").string.uppercase(Locale.ROOT)), contentX() + 21, py - 14, Theme.TEXT_SECONDARY, false)
			for (preset in presets) {
				if (py + rowH >= top && py <= bottom) {
					val hovered = mouseX >= contentX() && mouseX < contentX() + contentW() && mouseY >= py && mouseY < py + rowH
					Theme.roundRect(graphics, contentX(), py, contentW(), rowH, if (hovered) Theme.ROW_HOVER_BG else Theme.ROW_BG, V3_ROW_R)
					Theme.roundOutline(graphics, contentX(), py, contentW(), rowH, if (hovered) Theme.BORDER_STRONG else Theme.BORDER, V3_ROW_R)
					val label = ImperiumFonts.truncate(font, preset.info.name, contentW() - 170)
					graphics.text(font, ImperiumFonts.label(label), contentX() + 10, py + (rowH - font.lineHeight + 1) / 2, Theme.TEXT, false)
					for (action in presetActions(preset, py)) {
						val ah = mouseX >= action.x && mouseX < action.x + action.w && mouseY >= action.y && mouseY < action.y + action.h
						Theme.roundRect(graphics, action.x, action.y, action.w, action.h, if (ah) Theme.PRIMARY_HOVER else Theme.LAYER, V3_CONTROL_R)
						Theme.roundOutline(graphics, action.x, action.y, action.w, action.h, if (ah) Theme.ACCENT_SOFT else Theme.BORDER, V3_CONTROL_R)
						graphics.text(font, ImperiumFonts.semibold(action.label), action.x + 5, action.y + (action.h - font.lineHeight + 1) / 2, if (ah) Theme.TEXT else Theme.TEXT_SECONDARY, false)
					}
				}
				py += rowH + 4
			}
		}

		graphics.disableScissor()

		// scrollbar
		val maxS = maxProfilesScroll()
		if (maxS > 0) {
			val trackX = contentX() + contentW() - 2
			val bandH = bottom - top
			val thumbH = max(16, (bandH * (bandH / (bandH + maxS))).toInt())
			val thumbY = top + ((bandH - thumbH) * (profilesScroll / maxS)).toInt()
			Theme.roundRect(graphics, trackX, thumbY, 2, thumbH, Theme.ACCENT_HALF, 1f)
		}
	}

	// ── Cosmetics page rendering ──────────────────────────────────────────────────────────────

	private fun extractCosmeticsPageV3(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		// back pill on the segment line
		val bx = contentX()
		val by = bandY() - 2
		val bw = 44
		val bh = V3_SEG_H + 2
		val backHovered = mxInPill(mouseX, mouseY, bx, by, bw, bh)
		val bt = controlFade("back", backHovered)
		val bScale = controlScale(bt, pressFade("back"))
		poseScale(graphics, bx, by, bw, bh, bScale) {
			Theme.roundRect(graphics, bx, by, bw, bh, lerpColor(Theme.LAYER, Theme.PRIMARY_HOVER, bt), bh / 2f)
			Theme.roundOutline(graphics, bx, by, bw, bh, lerpColor(Theme.COMPONENT, Theme.ACCENT_SOFT, bt), bh / 2f)
			val text = ImperiumFonts.truncate(
				font, "< " + translateCosmeticsKey(CosmeticsPageModel.KEY_BACK), bw - 12, ImperiumFonts.BARLOW_SEMIBOLD
			)
			graphics.text(
				font, ImperiumFonts.semibold(text), bx + 8,
				by + (bh - font.lineHeight) / 2, if (bt > 0.5f) Theme.TEXT else Theme.TEXT_SECONDARY, false
			)
		}

		// refresh pill, right-aligned on the same line
		val rx = contentX() + contentW() - V3_REFRESH_W
		val ry = bandY() - 2
		val refreshHovered = mxInPill(mouseX, mouseY, rx, ry, V3_REFRESH_W, bh)
		val rt = controlFade("refresh", refreshHovered)
		val rScale = controlScale(rt, pressFade("refresh"))
		poseScale(graphics, rx, ry, V3_REFRESH_W, bh, rScale) {
			Theme.roundRect(graphics, rx, ry, V3_REFRESH_W, bh, lerpColor(Theme.LAYER, Theme.PRIMARY_HOVER, rt), bh / 2f)
			Theme.roundOutline(graphics, rx, ry, V3_REFRESH_W, bh, lerpColor(Theme.COMPONENT, Theme.ACCENT_SOFT, rt), bh / 2f)
			val text = ImperiumFonts.truncate(
				font, translateCosmeticsKey(CosmeticsPageModel.KEY_REFRESH), V3_REFRESH_W - 12, ImperiumFonts.BARLOW_SEMIBOLD
			)
			graphics.text(
				font, ImperiumFonts.semibold(text), rx + 8,
				ry + (bh - font.lineHeight) / 2, if (rt > 0.5f) Theme.TEXT else Theme.TEXT_SECONDARY, false
			)
		}

		val top = cosmeticsTop()
		val bottom = cosmeticsBottom()
		graphics.enableScissor(contentX(), top, contentX() + contentW(), bottom)
		var y = top - cosmeticsScroll.toInt()
		for (row in cosmeticsRows) {
			val advance = cosmeticsRowAdvance(row)
			if (y + advance >= top && y <= bottom) {
				drawCosmeticsRowV3(graphics, row, y)
			}
			y += advance
		}
		graphics.disableScissor()

		val maxS = maxCosmeticsScroll()
		if (maxS > 0) {
			val trackX = contentX() + contentW() - 2
			val bandH = bottom - top
			val thumbH = max(16, (bandH * (bandH / (bandH + maxS))).toInt())
			val thumbY = top + ((bandH - thumbH) * (cosmeticsScroll / maxS)).toInt()
			Theme.roundRect(graphics, trackX, thumbY, 2, thumbH, Theme.ACCENT_HALF, 1f)
		}
	}

	private fun drawCosmeticsRowV3(graphics: GuiGraphicsExtractor, row: CosmeticsDisplayRow, y: Int) {
		when (row.kind) {
			CosmeticsRowKind.SECTION -> {
				graphics.fill(contentX() + 2, y + 4, contentX() + 16, y + 6, Theme.TEXT_ACCENT)
				graphics.text(font, ImperiumFonts.semibold(row.label.uppercase(Locale.ROOT)), contentX() + 21, y + 1, row.color, false)
			}
			CosmeticsRowKind.GROUP -> {
				val label = ImperiumFonts.truncate(font, row.label, contentW() - 40)
				graphics.text(font, ImperiumFonts.semibold(label), contentX() + 2, y + 3, row.color, false)
				val right = row.rightText ?: return
				val rightW = ImperiumFonts.width(font, right, ImperiumFonts.BARLOW_SEMIBOLD)
				graphics.text(font, ImperiumFonts.semibold(right), contentX() + contentW() - 8 - rightW, y + 3, row.rightColor, false)
			}
			CosmeticsRowKind.MESSAGE -> {
				val label = ImperiumFonts.truncate(font, row.label, contentW() - 8)
				graphics.text(font, ImperiumFonts.label(label), contentX() + 4, y + 2, row.color, false)
			}
			CosmeticsRowKind.ROW -> {
				val rowH = COSMETICS_ROW_H
				val x = contentX() + row.indent
				val w = contentW() - row.indent
				Theme.roundRect(graphics, x, y, w, rowH, Theme.ROW_BG, V3_ROW_R)
				Theme.roundOutline(graphics, x, y, w, rowH, if (row.active) Theme.ACCENT_HALF else Theme.CARD_BORDER, V3_ROW_R)
				val right = row.rightText
				val rightW = if (right == null) 0 else ImperiumFonts.width(font, right)
				val rightGap = if (right == null) 0 else 6
				val label = ImperiumFonts.truncate(font, row.label, w - 16 - rightW - rightGap)
				graphics.text(font, ImperiumFonts.label(label), x + 8, y + (rowH - font.lineHeight + 1) / 2, row.color, false)
				if (right != null) {
					graphics.text(
						font, ImperiumFonts.label(right), x + w - 8 - rightW,
						y + (rowH - font.lineHeight + 1) / 2, row.rightColor, false
					)
				}
			}
		}
	}

	private fun extractCosmeticsPageLegacy(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val ctx = graphics as AxoRenderContext
		val carved = carved()
		val top = cosmeticsTop()
		val bottom = cosmeticsBottom()

		val title = translateCosmeticsKey(CosmeticsPageModel.KEY_TITLE)
		if (carved) {
			CarvedTheme.engravedCaps(graphics, font, title, contentX() + 8, contentY() + 6, CarvedTheme.BRONZE_LIGHT)
			CarvedTheme.carvedRule(graphics, contentX() + 2, contentY() + SETTINGS_TITLE_H - 2, contentW() - 4)
		} else {
			graphics.text(font, title, contentX() + 8, contentY() + 6, gold, false)
			graphics.fill(contentX() + 4, contentY() + SETTINGS_TITLE_H - 1, contentX() + contentW() - 4, contentY() + SETTINGS_TITLE_H, crimson)
		}

		// back button (right side of the legacy title band)
		val backHovered = overSettingsBack(mouseX.toDouble(), mouseY.toDouble())
		val bx = settingsBackX()
		val by = settingsBackY()
		val backLabel = "< " + translateCosmeticsKey(CosmeticsPageModel.KEY_BACK)
		if (carved) {
			CarvedTheme.raisedTile(graphics, bx, by, SETTINGS_BACK_W, SETTINGS_BACK_H, backHovered, false)
			CarvedTheme.engravedText(graphics, font, backLabel, bx + 6, by + 3, if (backHovered) CarvedTheme.BRONZE_LIGHT else CarvedTheme.MUTED)
		} else {
			ctx.`br$fillRectRound`(bx, by, SETTINGS_BACK_W, SETTINGS_BACK_H, if (backHovered) cardHover else card, 3f)
			graphics.text(font, backLabel, bx + 6, by + 3, if (backHovered) gold else textColor, false)
		}

		// refresh button, left of back
		val rx = legacyCosmeticsRefreshX()
		val refreshHovered = overCosmeticsRefresh(mouseX, mouseY)
		val refreshLabel = ImperiumFonts.truncate(font, translateCosmeticsKey(CosmeticsPageModel.KEY_REFRESH), SETTINGS_BACK_W - 8)
		if (carved) {
			CarvedTheme.raisedTile(graphics, rx, by, SETTINGS_BACK_W, SETTINGS_BACK_H, refreshHovered, false)
			CarvedTheme.engravedText(graphics, font, refreshLabel, rx + 4, by + 3, if (refreshHovered) CarvedTheme.BRONZE_LIGHT else CarvedTheme.MUTED)
		} else {
			ctx.`br$fillRectRound`(rx, by, SETTINGS_BACK_W, SETTINGS_BACK_H, if (refreshHovered) cardHover else card, 3f)
			graphics.text(font, refreshLabel, rx + 4, by + 3, if (refreshHovered) gold else textColor, false)
		}

		graphics.enableScissor(contentX(), top, contentX() + contentW(), bottom)
		var y = top - cosmeticsScroll.toInt()
		for (row in cosmeticsRows) {
			val advance = cosmeticsRowAdvance(row)
			if (y + advance >= top && y <= bottom) {
				drawCosmeticsRowLegacy(graphics, row, y, carved)
			}
			y += advance
		}
		graphics.disableScissor()

		val maxS = maxCosmeticsScroll()
		if (maxS > 0) {
			val trackX = contentX() + contentW() - 2
			val bandH = bottom - top
			val thumbH = max(16, (bandH * (bandH / (bandH + maxS))).toInt())
			val thumbY = top + ((bandH - thumbH) * (cosmeticsScroll / maxS)).toInt()
			if (carved) {
				graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, CarvedTheme.BRONZE_DARK)
				graphics.fill(trackX, thumbY, trackX + 1, thumbY + thumbH, CarvedTheme.BRONZE)
			} else {
				graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0x80D4AF37.toInt())
			}
		}
	}

	private fun drawCosmeticsRowLegacy(graphics: GuiGraphicsExtractor, row: CosmeticsDisplayRow, y: Int, carved: Boolean) {
		val ctx = graphics as AxoRenderContext
		when (row.kind) {
			CosmeticsRowKind.SECTION -> {
				val label = row.label.uppercase(Locale.ROOT)
				if (carved) CarvedTheme.engravedText(graphics, font, label, contentX() + 4, y + 2, CarvedTheme.BRONZE)
				else graphics.text(font, label, contentX() + 4, y + 2, gold, false)
			}
			CosmeticsRowKind.GROUP -> {
				val label = ImperiumFonts.truncate(font, row.label, contentW() - 40)
				graphics.text(font, label, contentX() + 2, y + 3, if (carved) CarvedTheme.MARBLE else textColor, false)
				val right = row.rightText ?: return
				val rightW = font.width(right)
				graphics.text(font, right, contentX() + contentW() - 8 - rightW, y + 3, if (carved) CarvedTheme.MUTED else muted, false)
			}
			CosmeticsRowKind.MESSAGE -> {
				val label = ImperiumFonts.truncate(font, row.label, contentW() - 8)
				graphics.text(font, label, contentX() + 4, y + 2, if (carved) CarvedTheme.MUTED else textColor, false)
			}
			CosmeticsRowKind.ROW -> {
				val rowH = COSMETICS_ROW_H
				val x = contentX() + row.indent
				val w = contentW() - row.indent
				if (carved) {
					CarvedTheme.raisedTile(graphics, x, y, w, rowH, row.active, row.active)
				} else {
					ctx.`br$fillRectRound`(x, y, w, rowH, if (row.active) cardHover else card, 4f)
					if (row.active) ctx.`br$outlineRectRound`(x, y, w, rowH, gold, 4f)
				}
				val right = row.rightText
				val rightW = if (right == null) 0 else font.width(right)
				val rightGap = if (right == null) 0 else 6
				val label = ImperiumFonts.truncate(font, row.label, w - 16 - rightW - rightGap)
				val labelColor = when {
					row.active -> if (carved) CarvedTheme.BRONZE_LIGHT else gold
					carved -> CarvedTheme.MARBLE
					else -> textColor
				}
				graphics.text(font, label, x + 8, y + (rowH - 8) / 2, labelColor, false)
				if (right != null) {
					graphics.text(font, right, x + w - 8 - rightW, y + (rowH - 8) / 2, if (carved) CarvedTheme.BRONZE else gold, false)
				}
			}
		}
	}

	/** The settings page's live-preview band: checkerboard, then the element centred in it. */
	private fun drawPreview(graphics: GuiGraphicsExtractor, hud: HudEntry, px: Int, py: Int, pw: Int, ph: Int) {
		Theme.roundRect(graphics, px, py + 1, pw, ph, Theme.withAlpha(Theme.OVERLAY_SHADOW, 0.3f), V3_PANEL_R)
		Theme.roundRect(graphics, px, py, pw, ph, Theme.FIELD, V3_PANEL_R)
		graphics.enableScissor(px + 1, py + 1, px + pw - 1, py + ph - 1)
		var cy = py + 1
		var row = 0
		while (cy < py + ph - 1) {
			var cellX = if (row % 2 == 0) 0 else -1
			var cx = px + 1 + cellX * 8
			while (cx < px + pw - 1) {
				graphics.fill(
					cx, cy, minOf(cx + 8, px + pw - 1), minOf(cy + 8, py + ph - 1),
					if (Math.floorMod(cellX + row, 2) == 0) Theme.FIELD else Theme.PANEL_BASE
				)
				cx += 8
				cellX++
			}
			cy += 8
			row++
		}
		graphics.disableScissor()

		// The element draws at its own screen bounds; translate that into the band and clip.
		val bounds = hud.getTrueBounds()
		val dx = px + maxOf(4, (pw - bounds.width()) / 2) - bounds.x()
		val dy = py + maxOf(2, (ph - bounds.height()) / 2) - bounds.y()
		graphics.enableScissor(px + 1, py + 1, px + pw - 1, py + ph - 1)
		val pose = graphics.pose()
		pose.pushMatrix()
		pose.translate(dx.toFloat(), dy.toFloat())
		hud.render(graphics as AxoRenderContext, 0.05f)
		pose.popMatrix()
		graphics.disableScissor()

		Theme.roundOutline(graphics, px, py, pw, ph, Theme.BORDER, V3_PANEL_R)
		val label = Component.translatable("imperium.menu.live_preview").string
		val labelW = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD) + 8
		val lx = px + pw - labelW - 4
		val ly = py + ph - 13
		Theme.roundRect(graphics, lx, ly, labelW, 11, Theme.CARD_HOVER_BG, 5f)
		graphics.text(font, ImperiumFonts.semibold(label), lx + 4, ly + 2, Theme.TEXT_SECONDARY, false)
	}

	private fun isRowSearchHit(row: SettingsRow): Boolean {
		if (query.isBlank() || row.option == null) return false
		val q = query.lowercase(Locale.ROOT).trim()
		val label = AxoI18n.translate(row.option!!.name).lowercase(Locale.ROOT)
		val desc = row.option!!.getTooltip().lowercase(Locale.ROOT)
		return label.contains(q) || desc.contains(q)
	}

	// hover/press fades: 150 ms ease-out colour toward the hovered state, 100 ms for the scale
	// (the spec's control motion: 1.033 hover, 0.966 press, the nav pill sliding in 125 ms).

	private fun hoverFade(id: String): Float = hoverT[id] ?: 0f

	/** A press fade for hand-drawn controls (cards, pills, segments), 1 while held. */
	private fun pressFade(key: String): Float = pressT[key] ?: 0f

	private fun controlScale(t: Float, p: Float): Float =
		if (reduceMotion()) 1f else 1f + 0.033f * easeOut(t) - 0.067f * easeOut(p)

	/** A hovered test for the hand-drawn controls (GUI ints from the mouse position). */
	private fun mxInPill(mouseX: Int, mouseY: Int, x: Int, y: Int, w: Int, h: Int): Boolean =
		mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h

	/** The control's hover fade value, snapped when "Reduce motion" is on. */
	private fun controlFade(key: String, hovered: Boolean): Float {
		if (reduceMotion()) return if (hovered) 1f else 0f
		return hoverT[key] ?: 0f
	}

	/** Draws [block] scaled by [scale] around the rect's centre. */
	private inline fun poseScale(graphics: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, scale: Float, block: () -> Unit) {
		if (scale == 1f) {
			block()
			return
		}
		val pose = graphics.pose()
		pose.pushMatrix()
		pose.translate((x + w / 2).toFloat(), (y + h / 2).toFloat())
		pose.scale(scale, scale)
		pose.translate(-(x + w / 2).toFloat(), -(y + h / 2).toFloat())
		block()
		pose.popMatrix()
	}

	private fun advanceHoverFades(mouseX: Int, mouseY: Int) {
		val now = now()
		val dt = if (lastFrameMs == 0L) 0f else Mth.clamp((now - lastFrameMs) / 1000f, 0f, 0.1f)
		lastFrameMs = now
		if (reduceMotion()) {
			return
		}
		val targets = LinkedHashMap<String, Float>()
		if (settingsEntry == null && !profilesPageOpen && !cosmeticsPageOpen && visible.isNotEmpty()) {
			for (i in visible.indices) {
				val entry = visible[i]
				val x = cardX(i)
				val y = cardY(i)
				if (y + cardH() < contentY() || y > contentY() + contentH()) continue
				val hovered = inContent(mouseX.toDouble(), mouseY.toDouble()) &&
					mouseX >= x && mouseX < x + cardW() && mouseY >= y && mouseY < y + cardH()
				targets[entry.id()] = if (hovered) 1f else 0f
			}
			// category segments
			for (i in MenuCategory.entries.indices) {
				val pos = segmentPos[i] ?: continue
				val w = segmentWidth(i) + V3_SEG_PAD * 2
				targets["seg:$i"] = if (category != MenuCategory.entries[i] && mxInPill(mouseX, mouseY, pos[0], pos[1], w, V3_SEG_H)) 1f else 0f
			}
		}
		if (settingsEntry != null || profilesPageOpen || cosmeticsPageOpen) {
			targets["back"] = if (overBackPillV3(mouseX, mouseY)) 1f else 0f
		}
		if (cosmeticsPageOpen) {
			targets["refresh"] = if (overCosmeticsRefresh(mouseX, mouseY)) 1f else 0f
		}
		val pillRects = footerPillRects()
		for (i in pillRects.indices) {
			val rect = pillRects[i]
			targets["pill:$i"] = if (rect.contains(mouseX, mouseY)) 1f else 0f
		}
		for ((key, target) in targets) {
			val t = hoverT[key] ?: 0f
			val next = if (t < target) min(target, t + dt / 0.15f) else max(target, t - dt / 0.15f)
			if (next <= 0f) hoverT.remove(key) else hoverT[key] = next
		}
		// press fades run on their own faster curve toward "the control that is held"
		for (key in pressT.keys.toList()) {
			val target = if (key == pressedKey) 1f else 0f
			val t = pressT[key] ?: 0f
			val next = if (t < target) min(target, t + dt / 0.1f) else max(target, t - dt / 0.1f)
			if (next <= 0f) pressT.remove(key) else pressT[key] = next
		}
		val pressed = pressedKey
		if (pressed != null) {
			pressT.putIfAbsent(pressed, 0f)
		}
	}

	private fun now(): Long = System.currentTimeMillis()

	private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t)

	private fun lerpColor(from: Int, to: Int, t: Float): Int {
		if (t <= 0f) return from
		if (t >= 1f) return to
		val fa = (from ushr 24) and 0xFF
		val fr = (from ushr 16) and 0xFF
		val fg = (from ushr 8) and 0xFF
		val fb = from and 0xFF
		val ta = (to ushr 24) and 0xFF
		val tr = (to ushr 16) and 0xFF
		val tg = (to ushr 8) and 0xFF
		val tb = to and 0xFF
		return ((fa + (ta - fa) * t).toInt() shl 24) or ((fr + (tr - fr) * t).toInt() shl 16) or
			((fg + (tg - fg) * t).toInt() shl 8) or (fb + (tb - fb) * t).toInt()
	}

	private fun iconFor(c: MenuCategory): ImperiumIcons.Icon = when (c) {
		MenuCategory.ALL -> ImperiumIcons.Icon.ALL
		MenuCategory.HUD -> ImperiumIcons.Icon.HUD
		MenuCategory.RENDER -> ImperiumIcons.Icon.RENDER
		MenuCategory.CHAT -> ImperiumIcons.Icon.CHAT
		MenuCategory.WORLD -> ImperiumIcons.Icon.WORLD
		MenuCategory.UTILITY -> ImperiumIcons.Icon.UTILITY
		MenuCategory.AUTOMATION -> ImperiumIcons.Icon.AUTOMATION
		MenuCategory.SERVER -> ImperiumIcons.Icon.SERVER
	}

	// input

	override fun mouseMoved(mouseX: Double, mouseY: Double) {
		if (focusZone != FocusZone.NONE) {
			clearKeyboardFocus()
		}
		super.mouseMoved(mouseX, mouseY)
	}

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		clearKeyboardFocus()
		val mx = event.x()
		val my = event.y()
		if (v3()) {
			return mouseClickedV3(event, mx.toInt(), my.toInt())
		}
		if (profilesPageOpen) {
			if (overSettingsBack(mx, my)) {
				closeProfilesPage()
				return true
			}
			if (my >= profilesTop() && my < profilesBottom()) {
				if (handleProfilesClick(mx.toInt(), my.toInt())) return true
				if (super.mouseClicked(event, doubleClick)) return true
			}
			if (super.mouseClicked(event, doubleClick)) return true
		} else if (cosmeticsPageOpen) {
			if (overSettingsBack(mx, my)) {
				closeCosmeticsPage()
				return true
			}
			if (overCosmeticsRefresh(mx.toInt(), my.toInt())) {
				refreshCosmetics()
				return true
			}
			if (super.mouseClicked(event, doubleClick)) return true
		} else if (settingsEntry != null) {
			// the back button wins over any row scrolled under it
			if (overSettingsBack(mx, my)) {
				closeSettingsPanel()
				return true
			}
			// widgets only answer inside the row band; the title band never leaks clicks to them
			if (my >= settingsScrollTop() && my < settingsScrollBottom() && super.mouseClicked(event, doubleClick)) return true
		} else if (super.mouseClicked(event, doubleClick)) return true

		var y = panelY + HEADER_H + 6
		for (c in MenuCategory.entries) {
			if (mx >= panelX && mx < panelX + SIDEBAR_W && my >= y && my < y + ROW_H) {
				if (profilesPageOpen) closeProfilesPage()
				if (cosmeticsPageOpen) closeCosmeticsPage()
				if (settingsEntry != null) closeSettingsPanel()
				category = c
				lastCategory = c
				scroll = 0.0
				refilter()
				return true
			}
			y += ROW_H
		}

		if (settingsEntry != null || profilesPageOpen || cosmeticsPageOpen || !inContent(mx, my)) return false
		for (i in visible.indices) {
			val x = cardX(i)
			val cy = cardY(i)
			if (mx < x || mx >= x + cardW() || my < cy || my >= cy + cardH()) continue
			val entry = visible[i]
			val gx = x + cardW() - GEAR_SIZE - 5
			val gy = cy + cardH() - GEAR_SIZE - 4
			val onGear = mx >= gx && mx < gx + GEAR_SIZE && my >= gy && my < gy + GEAR_SIZE
			if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT || onGear || !entry.hasToggle()) {
				openSettings(i)
			} else {
				toggleEntry(entry)
			}
			return true
		}
		return false
	}

	private fun mouseClickedV3(event: MouseButtonEvent, mx: Int, my: Int): Boolean {
		if (cosmeticsPageOpen) {
			if (overBackPillV3(mx, my)) {
				pressedKey = "back"
				closeCosmeticsPage()
				return true
			}
			if (overCosmeticsRefresh(mx, my)) {
				pressedKey = "refresh"
				refreshCosmetics()
				return true
			}
		} else if (profilesPageOpen) {
			if (overBackPillV3(mx, my)) {
				pressedKey = "back"
				closeProfilesPage()
				return true
			}
			if (my >= profilesTop() && my < profilesBottom()) {
				if (handleProfilesClick(mx, my)) return true
				if (super.mouseClicked(event, false)) return true
			}
		} else if (settingsEntry != null) {
			// the back pill wins over any row scrolled under it
			if (overBackPillV3(mx, my)) {
				pressedKey = "back"
				closeSettingsPanel()
				return true
			}
			if (my >= settingsScrollTop() && my < settingsScrollBottom()) {
				val hit = resetHitV3(mx, my)
				if (hit != null) {
					resetOption(hit)
					return true
				}
				if (super.mouseClicked(event, false)) return true
			}
		} else if (super.mouseClicked(event, false)) return true

		// sidebar nav items
		for (i in MenuCategory.entries.indices) {
			val y = navItemY(i) - navScroll.toInt()
			if (mx < V3_SIDEBAR_W && my >= navTop - 4 && my < navClipBottom() && my >= y && my < y + navItemH) {
				if (profilesPageOpen) closeProfilesPage()
				if (cosmeticsPageOpen) closeCosmeticsPage()
				if (settingsEntry != null) closeSettingsPanel()
				selectCategory(MenuCategory.entries[i])
				return true
			}
		}

		// footer action pills
		val pillRects = footerPillRects()
		for (i in pillRects.indices) {
			val rect = pillRects[i]
			if (!rect.contains(mx, my)) continue
			pressedKey = "pill:$i"
			when (i) {
				0 -> minecraft!!.gui.setScreen(ImperiumHudEditScreen(this))
				1 -> openProfilesPage()
				2 -> openGeneralSettings()
				3 -> minecraft!!.gui.setScreen(LegionScreen(this))
				4 -> minecraft!!.gui.setScreen(SocialScreen(this))
				5 -> minecraft!!.gui.setScreen(AccountScreen(this))
				6 -> StoreLinks.open(this, Auth.getInstance().getCurrent())
				7 -> minecraft!!.gui.setScreen(ModsScreen(this))
				8 -> openCosmeticsPage()
			}
			return true
		}

		// category segments
		if (settingsEntry == null && !profilesPageOpen && !cosmeticsPageOpen) {
			for (i in MenuCategory.entries.indices) {
				val pos = segmentPos[i] ?: continue
				val w = segmentWidth(i) + V3_SEG_PAD * 2
				if (my >= pos[1] && my < pos[1] + V3_SEG_H && mx >= pos[0] && mx < pos[0] + w) {
					pressedKey = "seg:$i"
					selectCategory(MenuCategory.entries[i])
					return true
				}
			}
		}

		if (settingsEntry != null || profilesPageOpen || cosmeticsPageOpen || !inContent(mx.toDouble(), my.toDouble())) return false
		for (i in visible.indices) {
			val x = cardX(i)
			val cy = cardY(i)
			if (mx < x || mx >= x + cardW() || my < cy || my >= cy + cardH()) continue
			val entry = visible[i]
			pressedKey = "card:${entry.id()}"
			if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT || !entry.hasToggle()) {
				openSettings(i)
				return true
			}
			// action glyphs: power toggles, pin pins, gear opens settings
			if (my >= actionY(cy) - 2 && my < actionY(cy) + 12) {
				if (mx >= actionX(x, 2) - 2 && mx < actionX(x, 2) + 12) {
					openSettings(i)
					return true
				}
				if (mx >= actionX(x, 1) - 2 && mx < actionX(x, 1) + 12) {
					togglePin(entry)
					return true
				}
				if (mx >= actionX(x, 0) - 2 && mx < actionX(x, 0) + 12) {
					if (!isBlocked(entry)) toggleEntry(entry)
					return true
				}
			}
			if (!isBlocked(entry)) toggleEntry(entry)
			return true
		}
		return false
	}

	private fun selectCategory(c: MenuCategory) {
		pillFromY = pillY
		pillStartMs = now()
		category = c
		lastCategory = c
		scroll = 0.0
		refilter()
	}

	private fun togglePin(entry: MenuEntry) {
		if (!pinnedIds.add(entry.id())) {
			pinnedIds.remove(entry.id())
		}
		refilter()
	}

	private fun overBackPillV3(mx: Int, my: Int): Boolean {
		val bx = contentX()
		val by = bandY() - 2
		return mx >= bx && mx < bx + 44 && my >= by && my < by + V3_SEG_H + 2
	}

	private fun resetHitV3(mx: Int, my: Int): SettingsRow? {
		var y = settingsScrollTop() - settingsScroll.toInt()
		for (row in settingsRows) {
			if (row.header != null) {
				y += settingsHeaderH()
				continue
			}
			if (row.option != null && my >= y && my < y + SETTINGS_ROW_H) {
				val opt = row.option!!
				if (opt.get() == opt.getDefault()) {
					y += rowAdvance(row)
					continue
				}
				val rect = rowRect(row)
				val resetX = rect[0] + rect[1] - V3_RESET_W - 7
				if (mx >= resetX && mx < resetX + V3_RESET_W) {
					return if (row.paired && mx >= rect[0] + rect[1]) {
						nextOptionRow(row) ?: row
					} else {
						row
					}
				}
				if (!row.paired && !row.pairRight) {
					break
				}
			}
			y += rowAdvance(row)
		}
		return null
	}

	private fun nextOptionRow(row: SettingsRow): SettingsRow? {
		val index = settingsRows.indexOf(row)
		if (index < 0 || index + 1 >= settingsRows.size) return null
		val next = settingsRows[index + 1]
		return if (next.option != null) next else null
	}

	override fun mouseReleased(event: MouseButtonEvent): Boolean {
		// the press scale (0.966) holds only while the control is held
		pressedKey = null
		return super.mouseReleased(event)
	}

	override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
		if (cosmeticsPageOpen) {
			if (mouseX >= contentX() && mouseX < contentX() + contentW() && mouseY >= cosmeticsTop() && mouseY < cosmeticsBottom()) {
				cosmeticsScroll = Mth.clamp(cosmeticsScroll - scrollY * COSMETICS_SCROLL_STEP, 0.0, maxCosmeticsScroll())
				return true
			}
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
		}
		if (profilesPageOpen) {
			if (mouseX >= contentX() && mouseX < contentX() + contentW() && mouseY >= profilesTop() && mouseY < profilesBottom()) {
				profilesScroll = Mth.clamp(profilesScroll - scrollY * (profileRowH() + 4) / 2, 0.0, maxProfilesScroll())
				layoutProfileNameBoxes()
				return true
			}
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
		}
		if (settingsEntry != null) {
			if (mouseX >= contentX() && mouseX < contentX() + contentW() && mouseY >= settingsScrollTop() && mouseY < settingsScrollBottom()) {
				settingsScroll = Mth.clamp(settingsScroll - scrollY * SETTINGS_ROW_H / 2, 0.0, maxSettingsScroll())
				layoutSettingsWidgets()
				return true
			}
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
		}
		if (v3() && mouseX >= 0 && mouseX < V3_SIDEBAR_W && maxNavScroll() > 0) {
			navScroll = Mth.clamp(navScroll - scrollY * navItemH / 2, 0.0, maxNavScroll())
			return true
		}
		if (inContent(mouseX, mouseY)) {
			scroll = Mth.clamp(scroll - scrollY * (cardH() + cardGap()) / 2, 0.0, maxScroll())
			return true
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		// The first Escape closes the settings/profiles/cosmetics panel; only the second closes the menu.
		if (cosmeticsPageOpen && event.isEscape) {
			closeCosmeticsPage()
			return true
		}
		if (profilesPageOpen && event.isEscape) {
			closeProfilesPage()
			return true
		}
		if (settingsEntry != null && event.isEscape) {
			closeSettingsPanel()
			return true
		}
		if (settingsEntry == null && !cosmeticsPageOpen && handleMenuNavigation(event)) {
			return true
		}
		return super.keyPressed(event)
	}

	private fun handleMenuNavigation(event: KeyEvent): Boolean {
		val key = event.key()
		val searchFocused = ::search.isInitialized && search.isFocused

		when (key) {
			InputConstants.KEY_DOWN -> {
				if (focusZone == FocusZone.GRID) {
					moveCardFocus(0, 1)
				} else {
					moveNavFocus(1)
				}
				return true
			}
			InputConstants.KEY_UP -> {
				if (focusZone == FocusZone.GRID) {
					moveCardFocus(0, -1)
				} else {
					moveNavFocus(-1)
				}
				return true
			}
			InputConstants.KEY_LEFT -> {
				// Arrow keys drive card nav (issue #148). When the search box is focused, no
				// keyboard nav has started yet, and the user is editing text, keep left/right
				// for caret movement.
				if (searchFocused && focusZone == FocusZone.NONE && search.value.isNotEmpty()) return false
				if (focusZone == FocusZone.NAV) return true
				if (focusZone == FocusZone.GRID && focusedCard in visible.indices && focusedCard % columns() == 0) {
					focusSidebarFromGrid()
					return true
				}
				moveCardFocus(-1, 0)
				return true
			}
			InputConstants.KEY_RIGHT -> {
				if (searchFocused && focusZone == FocusZone.NONE && search.value.isNotEmpty()) return false
				moveCardFocus(1, 0)
				return true
			}
			InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
				if (focusZone == FocusZone.GRID || focusZone == FocusZone.NAV) {
					activateFocused()
					return true
				}
				return false
			}
			InputConstants.KEY_SPACE -> {
				if (focusZone == FocusZone.GRID && focusedCard in visible.indices) {
					toggleFocusedCard()
					return true
				}
				return false
			}
		}
		return false
	}

	override fun onClose() {
		minecraft!!.gui.setScreen(parent)
	}

	override fun isPauseScreen(): Boolean = false

	private fun stateName(section: SectionState<*>): String = when (section) {
		SectionState.Loading -> "loading"
		is SectionState.Ready -> "ready"
		SectionState.Empty -> "empty"
		is SectionState.Unavailable -> "unavailable:" + section.reason.name
	}

	private enum class CosmeticsRowKind { SECTION, GROUP, ROW, MESSAGE }

	private class CosmeticsDisplayRow(
		val kind: CosmeticsRowKind,
		val label: String,
		val rightText: String? = null,
		val color: Int,
		val rightColor: Int = color,
		val active: Boolean = false,
		val indent: Int = 0,
	)

	/** One row of the settings panel: either a sub-category header or an option with its widget. */
	private class SettingsRow(
		@JvmField val header: String?,
		@JvmField val option: Option<*>?,
		widget: AbstractWidget?,
		@JvmField val indent: Int
	) {
		@JvmField
		var widget: AbstractWidget? = widget

		/** v3: first of a half-width boolean pair (shares a band with the next row). */
		@JvmField
		var paired = false

		/** v3: second of a half-width boolean pair. */
		@JvmField
		var pairRight = false
	}

	companion object {
		/**
		 * Callback hook for the HUD editor v2's context menu: builds the menu with [parent] and
		 * flags [hud]'s settings panel to open as soon as the menu initialises.
		 */
		@JvmStatic
		fun openWithHudSettings(parent: Screen?, hud: HudEntry): ImperiumMenuScreen {
			val screen = ImperiumMenuScreen(parent)
			screen.pendingHudEntry = hud
			return screen
		}

		/** Title screen client-settings circle: the general options page, inside this shell. */
		@JvmStatic
		fun requestGeneralSettings(parent: Screen?): ImperiumMenuScreen {
			val screen = ImperiumMenuScreen(parent)
			screen.pendingGeneralSettings = true
			return screen
		}

		private const val HEADER_H = LegacyMenuLayout.HEADER_H
		private const val FOOTER_H = LegacyMenuLayout.FOOTER_H
		private const val SIDEBAR_W = 92
		private const val ROW_H = 18
		private const val CARD_H = 44
		private const val GAP = LegacyMenuLayout.GAP
		private const val GEAR_SIZE = 12
		private const val ICON_SIZE = 16

		// Inline settings panel metrics (all inside the content area, right of the sidebar).
		private const val SETTINGS_TITLE_H = 20
		private const val SETTINGS_ROW_H = V3SettingsLayout.ROW_H
		private const val PREVIEW_H = 40
		private const val PREVIEW_GAP = 6
		private const val SETTINGS_HEADER_H = 16
		private const val SETTINGS_WIDGET_W = 110
		private const val SETTINGS_WIDGET_H = 20
		private const val SETTINGS_INDENT = 8
		private const val SETTINGS_BACK_W = 46
		private const val SETTINGS_BACK_H = 14

		// v3 shell metrics: the spec's CSS sizes halved (mockups are 1920x1080 = GUI px at scale 2).
		private const val V3_SIDEBAR_W = 135        // 270 px sidebar
		private const val V3_PAD = 15               // 30 px sidebar padding
		private const val V3_HEADER_H = 28          // sidebar header block
		private const val V3_NAV_TOP = 12
		private const val V3_NAV_H = 24             // 48 px nav items, radius 26 -> 13
		private const val V3_NAV_GAP = 4
		private const val V3_PILL_H = 16            // 32 px footer pills
		private const val V3_PILL_GAP = 5
		private const val V3_PILL_TOP = 6
		private const val V3_PILL_COMPACT = 14
		private const val V3_FOOTER_PILLS = 9
		private const val V3_REFRESH_W = 56
		private const val COSMETICS_SECTION_H = 14
		private const val COSMETICS_GROUP_H = 16
		private const val COSMETICS_ROW_H = 18
		private const val COSMETICS_ROW_GAP = 2
		private const val COSMETICS_MESSAGE_H = 12
		private const val COSMETICS_SCROLL_STEP = 32.0
		private const val V3_CONTENT_PAD = 22       // 44 px content padding
		private const val V3_CONTENT_PAD_TOP = 4
		private const val V3_HEADER_Y = 15          // content header at 314/30 -> +22/+15
		private const val V3_CONTENT_Y = 50         // content from y 100
		private const val V3_SEG_H = 18             // 36 px category segments, radius 18 -> 9
		private const val V3_SEG_PAD = 8
		private const val V3_SEG_GAP = 2
		private const val V3_CARD_H = 39            // 78 px cards
		private const val V3_CARD_H_TAG_ROW = 50    // narrow cards: one extra line for the tag (issue #97)
		private const val V3_CARD_R = 8f            // 16 px cards (v4)
		private const val V3_CARD_GAP = 8           // 16 px grid gap
		private const val V3_WELL = 23              // 46 px icon well, radius 14 -> 7
		private const val V3_WELL_R = 7f
		private const val V3_NAV_R = 7f             // 14 px nav items (v4)
		private const val V3_CONTROL_R = 6f         // 12 px controls / buttons (v4)
		private const val V3_PANEL_R = 11f          // 22 px panels (v4)
		private const val V3_SEARCH_W = 150         // 300 px search pill, height 36 -> 18
		private const val V3_SEARCH_H = 18
		private const val V3_SEARCH_ICON_W = 9
		private const val V3_MIN_HEADER_W = 60      // narrowest header that still reads before hiding the search/badge (#57)
		private const val V3_BADGE_H = 16
		private const val V3_ROW_R = 7f             // 14 px rows (v4)
		private const val V3_SETTINGS_HEADER_H = 10 // 28x2 accent dash + 14 px label
		private const val V3_PAIR_GAP = 6
		private const val V3_CHECK_W = 36
		private const val V3_RESET_W = 12
		private const val V3_LIST_BOTTOM_PAD = 7
		private const val V3_PILL_MS = 125f         // nav indicator slide

		/** Menu entry ids of the server-gated modules, mapped to their protocol gate ids. */
		private val GATE_IDS = mapOf(
			"autofish" to ServerGating.AUTO_FISH,
			"autoclick" to ServerGating.AUTO_CLICK,
			"autowalk" to ServerGating.AUTO_WALK,
			"autoeat" to ServerGating.AUTO_EAT,
			"autotool" to ServerGating.AUTO_TOOL,
			"autoarmor" to ServerGating.AUTO_ARMOR,
			"autoreconnect" to ServerGating.AUTO_RECONNECT,
			"quickphrases" to ServerGating.QUICK_PHRASES
		)

		private var lastCategory = MenuCategory.ALL

		/** Pinned module ids (session-scoped): pinned cards sort first and show the pin glyph. */
		private val pinnedIds = HashSet<String>()

		private fun carved(): Boolean =
			AxolotlClient.config().menuTheme.get() == AxolotlClientConfigCommon.MenuTheme.CARVED
	}
}
