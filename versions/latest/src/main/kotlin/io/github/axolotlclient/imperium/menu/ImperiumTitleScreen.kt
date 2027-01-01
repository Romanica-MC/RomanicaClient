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
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.bridge.render.AxoRenderContext
import io.github.axolotlclient.imperium.changelog.ChangelogScreen
import io.github.axolotlclient.imperium.changelog.ChangelogService
import io.github.axolotlclient.imperium.mods.ModsScreen
import io.github.axolotlclient.imperium.theme.ImperiumFonts
import io.github.axolotlclient.imperium.theme.ImperiumTheme as Theme
import io.github.axolotlclient.imperium.theme.ImperiumIcons
import io.github.axolotlclient.modules.auth.Auth
import io.github.axolotlclient.util.ThreadExecuter
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.PlayerFaceExtractor
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.TitleScreen
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.gui.screens.options.OptionsScreen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth

/**
 * The v4 title screen (docs/design/romanica-ui.md, mockups/romanica/01-main-menu) over a
 * generated navy-gold backdrop: an account switcher top-left (player name over the account
 * type), a row of 40px icon circles top-right (Modules, the client's settings, romanica.net,
 * the store, Discord, the vanilla menu), then the centre column in spec order: the emblem,
 * the clean sans wordmark "Romanica Client" ("Client" in the accent token, no tracked-caps
 * serif), the tracked uppercase tagline, a gold-gradient Play button, and an Options/Quit
 * row. Singleplayer/Multiplayer are not on the v4 menu; the vanilla-menu circle stays as
 * their route in.
 *
 * The backdrop is the Romanica key art (issue #174) cover-cropped to the sky-and-fortress
 * band above the art's own baked-in wordmark, full-bleed; the code-drawn [TitleBackdrop]
 * navy vignette and button-column scrim draw over it so text keeps its contrast, and the
 * generated navy sky (bands, glow) remains as the fallback when the art cannot load. The
 * vanilla panorama underneath is kept for the transparent edges.
 *
 * Sizes are the mockup's CSS measurements halved, like the menu shell. [TitleScreenMixin] swaps
 * every vanilla [TitleScreen] for this screen unless the player asked for the vanilla menu via
 * the last icon circle (a one-shot flag, so returning to the title restores this layout).
 */
class ImperiumTitleScreen : TitleScreen(false) {

	// hover fades per hot element (150 ms colour, faster scale), like the menu cards
	private val hoverT = HashMap<String, Float>()

	// press fades (100 ms): the spec's 0.966 press scale on the hand-drawn buttons
	private val pressT = HashMap<String, Float>()
	private var pressedKey: String? = null
	private var focusIndex: Int = -1
	private val focusables: List<String> = TitleFocusOrder.of(CIRCLE_ACTIONS.size)
	private var lastFrameMs = 0L

	// the backdrop depends only on the window size, so it is generated once and reused
	private var backdropFrame: TitleBackdrop.Frame? = null
	private var backdropWidth = -1
	private var backdropHeight = -1

	init {
		fetchPlayerCount()
		ChangelogService.refresh() // powers the "What's new" unread dot; never throws
	}

	override fun init() {
		// no super.init(): the vanilla button layout (and its mixins) stays dormant; every
		// control here is drawn and hit-tested by hand in the spec's styling
	}

	// ── layout ───────────────────────────────────────────────────────────────────────────────

	private fun accountX(): Int = INSET

	private fun accountY(): Int = INSET

	private fun accountName(): String {
		val account = Auth.getInstance().getCurrent()
			?: return Component.translatable("imperium.title.offline").string
		return account.name
	}

	// mockup 04: player name over the account type; the pill itself (click + chevron)
	// stays the switch-account affordance
	private fun accountSubtitle(): String {
		val account = Auth.getInstance().getCurrent()
		val key = if (account == null || account.isOffline) {
			"imperium.title.account_offline"
		} else {
			"imperium.title.account_microsoft"
		}
		return Component.translatable(key).string
	}

	private fun accountW(): Int =
		maxOf(
			ImperiumFonts.width(font, accountName(), ImperiumFonts.BARLOW_SEMIBOLD),
			ImperiumFonts.width(font, accountSubtitle())
		) + HEAD + 5 + CHEVRON_W + 12

	// Short windows (e.g. GUI scale 3 on a small framebuffer) compress the column:
	// smaller wordmark/buttons/gaps, and the emblem shrinks so the stack ends above the footer.
	private fun tinyHeight(): Boolean = height < TINY_H

	/** The Play button: taller than the row buttons (the mockup's 56px vs 50px). */
	private fun playH(): Int = if (tinyHeight()) PLAY_H_TINY else PLAY_H

	/** The shared Options/Quit row height. */
	private fun rowH(): Int = if (tinyHeight()) ROW_H_TINY else ROW_H

	private fun emblemGap(): Int = if (tinyHeight()) 2 else 7

	/** Gap between the Play button and the Options/Quit row (the mockup's row2 gap). */
	private fun rowGap(): Int = if (tinyHeight()) 2 else 6

	/** Gap between the wordmark block and the Play button (the mockup's actions margin). */
	private fun actionsGap(): Int = if (tinyHeight()) 4 else 11

	private fun stackMinTop(): Int = if (tinyHeight()) 20 else 26

	/** The wordmark block: the headline plus the tracked tagline below it. */
	private fun wordmarkH(): Int = h1H() + taglineGap() + TAGLINE_H

	/** The wordmark headline's box: Barlow at 3x (the mockup's 58px), 2x when compressed. */
	private fun h1H(): Int = if (tinyHeight()) 18 else 28

	private fun taglineGap(): Int = if (tinyHeight()) 2 else 4

	private fun wordmarkScale(): Float = if (tinyHeight()) 2f else 3f

	/** Everything below the emblem: wordmark, Play, and the Options/Quit row. */
	private fun stackBelowEmblem(): Int =
		emblemGap() + wordmarkH() + actionsGap() + playH() + rowGap() + rowH()

	private fun emblemH(): Int {
		val tier = if (height >= EMBLEM_FULL_MIN_H) EMBLEM_H else EMBLEM_H_COMPACT
		val budget = height - FOOTER_H - stackBelowEmblem() - stackMinTop()
		return max(EMBLEM_MIN, min(tier, budget))
	}

	private fun stackHeight(): Int = emblemH() + stackBelowEmblem()

	private fun stackTop(): Int {
		val centred = (height - stackHeight()) / 2 - 10
		val maxTop = height - FOOTER_H - stackHeight()
		return centred.coerceIn(stackMinTop(), max(stackMinTop(), maxTop))
	}

	private fun emblemY(): Int = stackTop()

	private fun wordmarkY(): Int = emblemY() + emblemH() + emblemGap()

	private fun playY(): Int = wordmarkY() + wordmarkH() + actionsGap()

	private fun rowY(): Int = playY() + playH() + rowGap()

	/** Top of the footer text line: centred in the footer strip (the mockup's 46px strip). */
	private fun footerTextY(): Int = height - FOOTER_H + 7

	private fun playX(): Int = width / 2 - PLAY_W / 2

	private fun optionX(): Int = width / 2 - PLAY_W / 2

	private fun quitX(): Int = optionX() + ROW_BTN_W + ROW_GAP

	/** x of the idx-th top-right circle (0 = leftmost of the row). */
	private fun circleX(idx: Int): Int = width - INSET - CIRCLE_D - idx * (CIRCLE_D + CIRCLE_GAP)

	private fun circleY(): Int = INSET

	// ── rendering ─────────────────────────────────────────────────────────────────────────────

	override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		// panorama + blur + menu background, unchanged
		super.extractBackground(graphics, mouseX, mouseY, delta)
	}

	override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
		advanceFades(mouseX, mouseY)

		drawBackdrop(graphics)

		drawAccountSwitcher(graphics, mouseX, mouseY)
		drawCircles(graphics, mouseX, mouseY)

		// centre column: emblem (with a soft drop shadow), wordmark, tagline
		val eh = emblemH()
		val ey = emblemY()
		// the mockup's drop-shadow(0 14px 34px rgba(0,0,0,.55)) around a round emblem: a
		// translucent circle behind and below the sprite (two layers for softness)
		val shadow = Theme.OVERLAY_SHADOW
		Theme.roundRect(graphics, width / 2 - eh / 2 - 2, ey + 5, eh + 4, eh + 4, (shadow and 0x00FFFFFF) or ((((shadow ushr 24) * 30) / 100) shl 24), (eh + 4) / 2f)
		Theme.roundRect(graphics, width / 2 - eh / 2, ey + 2, eh, eh, (shadow and 0x00FFFFFF) or ((((shadow ushr 24) * 55) / 100) shl 24), eh / 2f)
		graphics.blit(RenderPipelines.GUI_TEXTURED, Theme.EMBLEM, width / 2 - eh / 2, ey, 0f, 0f, eh, eh, 256, 256, 256, 256)
		drawWordmark(graphics, width / 2, wordmarkY())
		drawTagline(graphics, width / 2, wordmarkY() + h1H() + taglineGap())

		drawPlayButton(graphics, mouseX, mouseY)
		drawBigButton(
			graphics, mouseX, mouseY, optionX(), rowY(), ROW_BTN_W, rowH(), "options",
			Component.translatable("options.title").string
		)
		drawBigButton(
			graphics, mouseX, mouseY, quitX(), rowY(), ROW_BTN_W, rowH(), "quit",
			Component.translatable("menu.quit").string
		)

		// footer: client version left, the Mojang disclaimer centred, romanica.net right; the
		// version truncates so it never runs into the centred line on narrow windows
		val layout = footerLayout()
		val textY = footerTextY()
		graphics.text(
			font, ImperiumFonts.label(layout.version), INSET, textY,
			Theme.TEXT_TERTIARY, false
		)
		graphics.text(
			font, ImperiumFonts.label(layout.disclaimer), layout.disclaimerX, textY,
			Theme.TEXT_TERTIARY, false
		)
		layout.site?.let {
			graphics.text(font, ImperiumFonts.label(it), layout.siteX, textY, Theme.TEXT_TERTIARY, false)
		}

		// "What's new" (issue #28): opens the client changelog, dot while unread. The entry
		// claims up to half the left budget and the version truncates around it, so both
		// stay on the line and never run into the centred disclaimer.
		val t = fade("whatsnew", hit(layout.whatsNewX - DOT_CLEARANCE, whatsNewY(), layout.whatsNewW + DOT_CLEARANCE, FOOTER_H + 4, mouseX, mouseY))
		graphics.text(
			font, ImperiumFonts.label(layout.whatsNew), layout.whatsNewX, textY,
			lerpColor(Theme.TEXT_TERTIARY, Theme.TEXT, t), false
		)
		if (ChangelogService.hasUnread()) {
			graphics.fill(layout.whatsNewX - DOT_CLEARANCE, textY + 2, layout.whatsNewX - DOT_CLEARANCE + 4, textY + 6, Theme.TEXT_ACCENT)
		}

		drawFocusRing(graphics)
	}

	/** The 2 px accent-hot ring around whichever control keyboard focus currently sits on. */
	private fun drawFocusRing(graphics: GuiGraphicsExtractor) {
		val key = focusables.getOrNull(focusIndex) ?: return
		val ctx = graphics as AxoRenderContext
		when {
			key == "account" -> focusRing(ctx, accountX(), accountY(), accountW(), ACCOUNT_H, ACCOUNT_H / 2f)
			key.startsWith("circle") -> {
				val i = key.removePrefix("circle").toIntOrNull() ?: return
				if (i !in CIRCLE_ACTIONS.indices) return
				val x = circleX(CIRCLE_ACTIONS.size - 1 - i)
				focusRing(ctx, x, circleY(), CIRCLE_D, CIRCLE_D, CIRCLE_D / 2f)
			}
			key == "play" -> focusRing(ctx, playX(), playY(), PLAY_W, playH(), PLAY_RADIUS_F)
			key == "options" -> focusRing(ctx, optionX(), rowY(), ROW_BTN_W, rowH(), ROW_RADIUS_F)
			key == "quit" -> focusRing(ctx, quitX(), rowY(), ROW_BTN_W, rowH(), ROW_RADIUS_F)
			key == "whatsnew" -> focusRing(ctx, whatsNewX() - DOT_CLEARANCE, whatsNewY() - 1, whatsNewW(), font.lineHeight + 2, 3f)
		}
	}

	private fun focusRing(ctx: AxoRenderContext, x: Int, y: Int, w: Int, h: Int, radius: Float) {
		val rw = ButtonVisualState.FOCUS_RING_WIDTH
		val r = radius + rw
		ctx.`br$outlineRectRoundVarying`(
			x - rw, y - rw, w + rw * 2, h + rw * 2, Theme.ACCENT_HOT, r, r, r, r, rw.toFloat()
		)
	}

	/**
	 * Full-bleed navy-gold backdrop (issue #114) in place of the flat overlay on the vanilla
	 * panorama: the Romanica key art (issue #174) cover-cropped to the window when it loads,
	 * otherwise the generated banded navy sky with its warm horizon glow; then an edge
	 * vignette and a navy scrim behind the button column so its labels stay readable on any
	 * frame. [backdrop] caches the sky per window size.
	 */
	private fun drawBackdrop(graphics: GuiGraphicsExtractor) {
		val frame = backdrop()
		val art = TitleArt.texture()
		if (art != null) {
			// the art replaces the generated sky entirely: bands and glow are opaque and
			// would hide it, only the darkening layers below still draw over it
			val crop = TitleBackdrop.coverCrop(width, height, TitleArt.WIDTH, TitleArt.HEIGHT)
			if (crop != null) {
				graphics.blit(
					RenderPipelines.GUI_TEXTURED, art,
					0, 0,
					crop.x.toFloat(), crop.y.toFloat(),
					width, height,
					crop.w, crop.h,
					TitleArt.WIDTH, TitleArt.HEIGHT,
					-1
				)
			}
		} else {
			for (band in frame.bands) {
				graphics.fillGradient(0, band.y, width, band.y + band.height, band.top, band.bottom)
			}
			for (glow in frame.glows) {
				Theme.roundGradient(graphics, glow.x, glow.y, glow.w, glow.h, glow.topLeft, glow.bottomLeft, glow.bottomRight, glow.topRight, 0f)
			}
		}
		for (q in frame.vignette) {
			Theme.roundGradient(graphics, q.x, q.y, q.w, q.h, q.topLeft, q.bottomLeft, q.bottomRight, q.topRight, 0f)
		}

		val panel = TitleBackdrop.columnPanel(width, height, playY(), rowY() + rowH(), PLAY_W, height - FOOTER_H)
		if (panel.w > 0 && panel.h > 0) {
			Theme.roundGradient(
				graphics, panel.x, panel.y, panel.w, panel.h,
				TitleBackdrop.PANEL_TOP, TitleBackdrop.PANEL_BOTTOM,
				TitleBackdrop.PANEL_BOTTOM, TitleBackdrop.PANEL_TOP, TitleBackdrop.PANEL_RADIUS
			)
		}
	}

	private fun backdrop(): TitleBackdrop.Frame {
		val cached = backdropFrame
		if (cached != null && backdropWidth == width && backdropHeight == height) return cached
		return TitleBackdrop.frame(width, height).also {
			backdropFrame = it
			backdropWidth = width
			backdropHeight = height
		}
	}

	private fun drawAccountSwitcher(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val x = accountX()
		val y = accountY()
		val w = accountW()
		val hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + ACCOUNT_H
		val t = fade("account", hovered)
		Theme.roundRect(graphics, x, y, w, ACCOUNT_H, lerpColor(Theme.OVERLAY_CONTROL, Theme.OVERLAY_CONTROL_HOVER, t), ACCOUNT_H / 2f)
		Theme.roundOutline(graphics, x, y, w, ACCOUNT_H, lerpColor(Theme.OVERLAY_BORDER, Theme.OVERLAY_BORDER_HOVER, t), ACCOUNT_H / 2f)

		// the player's head: Auth serves the default skin for this UUID until the real one loads
		val account = Auth.getInstance().getCurrent()
		val uuid = AccountHead.uuidOf(account?.uuid)
		val texture = if (account != null && uuid != null) {
			Auth.getInstance().getSkinTexture(account)
		} else {
			DefaultPlayerSkin.get(UUID(0L, 0L)).body().texturePath()
		}
		PlayerFaceExtractor.extractRenderState(graphics, texture, x + 2, y + 1, HEAD, true, false, -1)

		graphics.text(font, ImperiumFonts.semibold(accountName()), x + HEAD + 5, y + 2, Theme.OVERLAY_TEXT, false)
		graphics.text(font, ImperiumFonts.label(accountSubtitle()), x + HEAD + 5, y + 11, Theme.OVERLAY_TEXT_SECONDARY, false)
		ImperiumIcons.draw(graphics, ImperiumIcons.Icon.CHEVRON, x + w - CHEVRON_W - 6, y + (ACCOUNT_H - ImperiumIcons.iconSize()) / 2, Theme.OVERLAY_TEXT_SECONDARY)
	}

	/**
	 * The v4 wordmark (mockup: "Romanica **Client**"): clean sans in Barlow SemiBold — the
	 * heaviest weight we ship — with "Client" in the accent token. No tracked-caps serif.
	 */
	private fun drawWordmark(graphics: GuiGraphicsExtractor, cx: Int, y: Int) {
		val first = "Romanica"
		val second = "Client"
		val w1 = ImperiumFonts.width(font, first, ImperiumFonts.BARLOW_SEMIBOLD)
		val w2 = ImperiumFonts.width(font, second, ImperiumFonts.BARLOW_SEMIBOLD)
		val spaceW = ImperiumFonts.width(font, " ", ImperiumFonts.BARLOW_SEMIBOLD)
		val scale = wordmarkScale()
		val total = ((w1 + spaceW + w2).toFloat()) * scale
		val pose = graphics.pose()
		pose.pushMatrix()
		pose.translate((cx - total / 2).toFloat(), y.toFloat())
		pose.scale(scale, scale)
		graphics.text(font, ImperiumFonts.semibold(first), 0, 0, Theme.TEXT, false)
		graphics.text(font, ImperiumFonts.semibold(second), w1 + spaceW, 0, Theme.ACCENT, false)
		pose.popMatrix()
	}

	/** The tracked uppercase tagline below the wordmark (the mockup's 0.44em letter-spacing). */
	private fun drawTagline(graphics: GuiGraphicsExtractor, cx: Int, y: Int) {
		val tagline = Component.translatable("imperium.title.tagline").string.uppercase()
		val tracking = 3
		val w = trackedBarlowWidth(font, tagline, tracking)
		drawTrackedBarlow(graphics, tagline, cx - w / 2, y, Theme.TEXT_SECONDARY, tracking)
	}

	/** Letter-tracked text in the Barlow SemiBold metrics (per glyph, so tracking is exact). */
	private fun drawTrackedBarlow(graphics: GuiGraphicsExtractor, text: String, x: Int, y: Int, color: Int, tracking: Int) {
		var cx = x
		for (c in text) {
			val s = c.toString()
			if (c != ' ') {
				graphics.text(font, ImperiumFonts.semibold(s), cx, y, color, false)
			}
			cx += ImperiumFonts.width(font, s, ImperiumFonts.BARLOW_SEMIBOLD) + tracking
		}
	}

	/** Width of [drawTrackedBarlow] output, for centring. */
	private fun trackedBarlowWidth(font: net.minecraft.client.gui.Font, text: String, tracking: Int): Int {
		var w = 0
		for (c in text) {
			w += ImperiumFonts.width(font, c.toString(), ImperiumFonts.BARLOW_SEMIBOLD) + tracking
		}
		return max(0, w - tracking)
	}

	private fun drawCircles(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		for (i in CIRCLE_ACTIONS.indices) {
			val action = CIRCLE_ACTIONS[i]
			val x = circleX(CIRCLE_ACTIONS.size - 1 - i)
			val y = circleY()
			val hovered = mouseX >= x && mouseX < x + CIRCLE_D && mouseY >= y && mouseY < y + CIRCLE_D
			val t = fade("circle$i", hovered)
			val scale = (1f + 0.1f * easeOut(t)) - 0.134f * easeOut(pressFade("circle$i"))
			val pose = graphics.pose()
			pose.pushMatrix()
			pose.translate((x + CIRCLE_D / 2).toFloat(), (y + CIRCLE_D / 2).toFloat())
			pose.scale(scale, scale)
			pose.translate(-(x + CIRCLE_D / 2).toFloat(), -(y + CIRCLE_D / 2).toFloat())
			Theme.roundRect(graphics, x, y, CIRCLE_D, CIRCLE_D, lerpColor(Theme.OVERLAY_CONTROL, Theme.OVERLAY_CONTROL_HOVER, t), CIRCLE_D / 2f)
			Theme.roundOutline(graphics, x, y, CIRCLE_D, CIRCLE_D, lerpColor(Theme.OVERLAY_BORDER, Theme.OVERLAY_BORDER_HOVER, t), CIRCLE_D / 2f)
			ImperiumIcons.draw(
				graphics, action.second, x + (CIRCLE_D - ImperiumIcons.iconSize()) / 2,
				y + (CIRCLE_D - ImperiumIcons.iconSize()) / 2,
				if (t > 0.5f) Theme.TEXT else Theme.OVERLAY_TEXT_SECONDARY
			)
			pose.popMatrix()
			// hover label under the circle
			if (t > 0.05f) {
				val label = Component.translatable(action.first).string.uppercase()
				graphics.text(
					font, ImperiumFonts.semibold(label), x + CIRCLE_D / 2 - ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD) / 2, y + CIRCLE_D + 3,
					lerpColor(0x00000000.toInt(), Theme.OVERLAY_TEXT, t), false
				)
			}
		}
	}

	/**
	 * The Play button: the mockup's `.btn.primary` — vertical gold gradient fill, hairline
	 * light border, dark text, hover glow; optionally the live player-count line under the
	 * label (it does not fit the compressed tiny-height button).
	 */
	private fun drawPlayButton(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
		val x = playX()
		val y = playY()
		val h = playH()
		val hovered = mouseX >= x && mouseX < x + PLAY_W && mouseY >= y && mouseY < y + h
		val t = fade("play", hovered)
		val scale = (1f + 0.033f * easeOut(t)) - 0.067f * easeOut(pressFade("play"))
		val pose = graphics.pose()
		pose.pushMatrix()
		pose.translate((x + PLAY_W / 2).toFloat(), (y + h / 2).toFloat())
		pose.scale(scale, scale)
		pose.translate(-(x + PLAY_W / 2).toFloat(), -(y + h / 2).toFloat())
		// hover glow just outside the fill (the mockup's gold box-shadow)
		Theme.roundRect(graphics, x - 2, y - 2, PLAY_W + 4, h + 4, lerpColor(0x00000000.toInt(), Theme.OVERLAY_GLOW, t), (h + 4) / 2f)
		Theme.roundGradient(
			graphics, x, y, PLAY_W, h,
			Theme.ACCENT_GRAD_TOP, Theme.ACCENT_GRAD_BOTTOM, Theme.ACCENT_GRAD_BOTTOM, Theme.ACCENT_GRAD_TOP,
			PLAY_RADIUS_F
		)
		Theme.roundOutline(graphics, x, y, PLAY_W, h, lerpColor(Theme.BORDER_STRONG, Theme.ACCENT_HOT, t), PLAY_RADIUS_F)
		val label = Component.translatable("imperium.title.play").string
		val labelW = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD)
		val sub = if (tinyHeight()) null else playerCountLine()
		if (sub == null) {
			graphics.text(font, ImperiumFonts.semibold(label), x + PLAY_W / 2 - labelW / 2, y + (h - font.lineHeight + 1) / 2, Theme.TEXT_ON_ACCENT, false)
		} else {
			graphics.text(font, ImperiumFonts.semibold(label), x + PLAY_W / 2 - labelW / 2, y + 4, Theme.TEXT_ON_ACCENT, false)
			graphics.text(font, ImperiumFonts.label(sub), x + PLAY_W / 2 - ImperiumFonts.width(font, sub) / 2, y + h - 11, Theme.TEXT_ON_ACCENT, false)
		}
		pose.popMatrix()
	}

	/**
	 * A ghost row button (the mockup's `.btn`): translucent layer fill, hairline border,
	 * white label. Only Options/Quit use it; Play draws its own gradient fill.
	 */
	private fun drawBigButton(
		graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int,
		x: Int, y: Int, w: Int, h: Int, id: String, label: String
	) {
		val hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h
		val t = fade(id, hovered)
		val scale = (1f + 0.033f * easeOut(t)) - 0.067f * easeOut(pressFade(id))
		val pose = graphics.pose()
		pose.pushMatrix()
		pose.translate((x + w / 2).toFloat(), (y + h / 2).toFloat())
		pose.scale(scale, scale)
		pose.translate(-(x + w / 2).toFloat(), -(y + h / 2).toFloat())
		// soft v4 shadow behind the control
		Theme.roundRect(graphics, x, y + 1, w, h, Theme.withAlpha(Theme.OVERLAY_SHADOW, 0.3f), ROW_RADIUS_F)
		Theme.roundRect(graphics, x, y, w, h, lerpColor(Theme.LAYER, Theme.LAYER_HOVER, t), ROW_RADIUS_F)
		Theme.roundOutline(graphics, x, y, w, h, lerpColor(Theme.BORDER, Theme.BORDER_STRONG, t), ROW_RADIUS_F)
		val labelW = ImperiumFonts.width(font, label, ImperiumFonts.BARLOW_SEMIBOLD)
		graphics.text(font, ImperiumFonts.semibold(label), x + w / 2 - labelW / 2, y + (h - font.lineHeight + 1) / 2, Theme.TEXT, false)
		pose.popMatrix()
	}

	// ── input ────────────────────────────────────────────────────────────────────────────────

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		val mx = event.x().toInt()
		val my = event.y().toInt()
		focusIndex = -1

		if (mx >= accountX() && mx < accountX() + accountW() && my >= accountY() && my < accountY() + ACCOUNT_H) {
			pressedKey = "account"
			activate("account")
			pressedKey = null
			return true
		}

		for (i in CIRCLE_ACTIONS.indices) {
			val action = CIRCLE_ACTIONS[i]
			val x = circleX(CIRCLE_ACTIONS.size - 1 - i)
			val y = circleY()
			if (mx >= x - 2 && mx < x + CIRCLE_D + 2 && my >= y - 2 && my < y + CIRCLE_D + 2) {
				pressedKey = "circle$i"
				activate("circle$i")
				pressedKey = null
				return true
			}
		}

		if (my >= playY() && my < playY() + playH() && mx >= playX() && mx < playX() + PLAY_W) {
			pressedKey = "play"
			activate("play")
			pressedKey = null
			return true
		}
		if (hit(whatsNewX() - 9, whatsNewY(), whatsNewW() + 9, FOOTER_H + 4, mx, my)) {
			pressedKey = "whatsnew"
			activate("whatsnew")
			pressedKey = null
			return true
		}
		if (my >= rowY() && my < rowY() + rowH()) {
			if (mx >= optionX() && mx < optionX() + ROW_BTN_W) {
				pressedKey = "options"
				activate("options")
				pressedKey = null
				return true
			}
			if (mx >= quitX() && mx < quitX() + ROW_BTN_W) {
				pressedKey = "quit"
				activate("quit")
				pressedKey = null
				return true
			}
		}
		return super.mouseClicked(event, doubleClick)
	}

	override fun mouseReleased(event: MouseButtonEvent): Boolean {
		// the press scale (0.966) holds only while the control is held
		pressedKey = null
		return super.mouseReleased(event)
	}

	@JvmSuppressWildcards
	private fun activate(key: String) {
		when (key) {
			"account" -> minecraft!!.gui.setScreen(io.github.axolotlclient.modules.auth.AccountsScreen(this))
			"play" -> {
				val server = ServerData("Romanica", SERVER_ADDRESS, ServerData.Type.OTHER)
				ConnectScreen.startConnecting(this, minecraft!!, ServerAddress.parseString(SERVER_ADDRESS), server, false, null)
			}
			"whatsnew" -> openWhatsNew()
			"options" -> minecraft!!.gui.setScreen(OptionsScreen(this, minecraft!!.options))
			"quit" -> minecraft!!.stop()
			else -> if (key.startsWith("circle")) {
				val i = key.removePrefix("circle").toIntOrNull() ?: return
				when (CIRCLE_ACTIONS[i].third) {
					Action.MODULES -> minecraft!!.gui.setScreen(ImperiumMenuScreen(this))
					Action.MODS -> minecraft!!.gui.setScreen(ModsScreen(this))
					Action.SITE -> openLink(SITE_URL)
					Action.DISCORD -> openLink(DISCORD_URL)
					Action.VANILLA -> {
						showVanillaMenu = true
						minecraft!!.gui.setScreen(TitleScreen(false))
					}
				}
			}
		}
	}

	override fun keyPressed(event: KeyEvent): Boolean {
		when (event.key()) {
			InputConstants.KEY_TAB -> {
				val shift = event.hasShiftDown() || minecraft.hasShiftDown()
				focusIndex = TitleFocusOrder.step(focusIndex, if (shift) -1 else 1, focusables.size)
				return true
			}
			InputConstants.KEY_RETURN, InputConstants.KEY_SPACE -> {
				val focused = focusables.getOrNull(focusIndex) ?: return super.keyPressed(event)
				pressedKey = focused
				activate(focused)
				pressedKey = null
				return true
			}
		}
		return super.keyPressed(event)
	}

	private fun openLink(url: String) {
		ConfirmLinkScreen.confirmLinkNow(this, URI.create(url))
	}

	private fun hit(x: Int, y: Int, w: Int, h: Int, mx: Int, my: Int): Boolean =
		mx >= x && mx < x + w && my >= y && my < y + h

	// ── gametest hooks (issue #59, like the What's new accessors below) ──────────────────────

	fun playCenter(): IntArray = intArrayOf(playX() + PLAY_W / 2, playY() + playH() / 2)

	fun optionsCenter(): IntArray = intArrayOf(optionX() + ROW_BTN_W / 2, rowY() + rowH() / 2)

	fun quitCenter(): IntArray = intArrayOf(quitX() + ROW_BTN_W / 2, rowY() + rowH() / 2)

	/** Bottom edge of the centre column (Options/Quit row), for footer-clearance checks. */
	fun titleStackBottom(): Int = rowY() + rowH()

	/** The tagline line drawn under the wordmark (the mockup's "Every feature. One install."). */
	fun taglineText(): String = Component.translatable("imperium.title.tagline").string

	/** The footer's left label (possibly truncated on narrow windows). */
	fun footerVersionText(): String = footerLayout().version

	/** The footer's centred Mojang disclaimer (possibly truncated on narrow windows). */
	fun footerDisclaimerText(): String = footerLayout().disclaimer

	/** The disclaimer's horizontal centre, for the centred-in-the-footer assertion. */
	fun footerDisclaimerCenterX(): Int {
		val layout = footerLayout()
		return layout.disclaimerX + ImperiumFonts.width(font, layout.disclaimer) / 2
	}

	/** Footer strip height, for clearance assertions that must not drift from the layout. */
	fun footerHeight(): Int = FOOTER_H

	/** The vanilla-menu circle (last action, drawn leftmost), the route to Singleplayer/Multiplayer. */
	fun vanillaCircleCenter(): IntArray {
		val idx = CIRCLE_ACTIONS.indexOfFirst { it.third == Action.VANILLA }
		val x = circleX(CIRCLE_ACTIONS.size - 1 - idx)
		return intArrayOf(x + CIRCLE_D / 2, circleY() + CIRCLE_D / 2)
	}

	fun accountSubtitleText(): String = accountSubtitle()

	fun accountCenter(): IntArray = intArrayOf(accountX() + accountW() / 2, accountY() + ACCOUNT_H / 2)

	/** Number of top-right quick action circles (issue #228). */
	fun quickCircleCount(): Int = CIRCLE_ACTIONS.size

	/** Circle diameter in GUI px: the mockup's 44 px circle at the half-scale convention. */
	fun quickCircleDiameter(): Int = CIRCLE_D

	/** Centre of the index-th quick circle in [CIRCLE_ACTIONS] order (0 Modules … 4 Vanilla). */
	fun quickCircleCenter(index: Int): IntArray {
		val x = circleX(CIRCLE_ACTIONS.size - 1 - index)
		return intArrayOf(x + CIRCLE_D / 2, circleY() + CIRCLE_D / 2)
	}

	/** The focusable key keyboard focus currently sits on, or null when nothing is focused. */
	fun focusedControl(): String? = focusables.getOrNull(focusIndex)

	/** The keyboard focus order: account chip, the five quick circles, Play, Options, Quit, What's new. */
	fun focusOrder(): List<String> = focusables

	// ── What's new (issue #28) ───────────────────────────────────────────────────────────────

	fun whatsNewX(): Int = footerLayout().whatsNewX

	fun whatsNewY(): Int = footerTextY()

	fun whatsNewW(): Int = footerLayout().whatsNewW + DOT_CLEARANCE

	/**
	 * The footer, laid out in one place so the drawn text and the click regions can never
	 * drift apart: the version and the What's new entry own the left edge, the Mojang
	 * disclaimer is centred on the window within the span that remains, and romanica.net
	 * sits on the right edge when the window is wide enough to keep it clear of the
	 * disclaimer. The version truncates around the entry, the disclaimer around the two of them.
	 */
	private fun footerLayout(): FooterLayout {
		val siteLabel = Component.translatable("imperium.title.circle.site").string
		val siteW = ImperiumFonts.width(font, siteLabel)
		val disclaimerLabel = Component.translatable("imperium.title.disclaimer").string
		val pad = 13
		val gap = 8

		// left group at natural size, capped at 45% of the window; the entry claims up to
		// 30% and the version truncates around it
		val whatsNewLabel = Component.translatable("imperium.changelog.whats_new").string
		val whatsNewW = min(ImperiumFonts.width(font, whatsNewLabel), width * 30 / 100)
		val whatsNew = ImperiumFonts.truncate(font, whatsNewLabel, whatsNewW)
		val whatsNewFitW = ImperiumFonts.width(font, whatsNew)
		val versionW = min(
			ImperiumFonts.width(font, "Romanica Client " + AxolotlClientCommon.VERSION),
			max(0, width * 45 / 100 - whatsNewFitW - 10 - DOT_CLEARANCE)
		)
		val version = ImperiumFonts.truncate(
			font, "Romanica Client " + AxolotlClientCommon.VERSION, versionW
		)
		val leftW = ImperiumFonts.width(font, version) + 10 + whatsNewFitW

		// the middle span between the left group and (when it fits) the romanica.net label
		// bounds the disclaimer; it is centred on the window (clamped so it never slides
		// under the left group or over the site label) and truncates before anything else
		val siteShown = width >= 640
		val siteX = width - pad - siteW
		val spanX = INSET + leftW + gap
		val spanEnd = if (siteShown) siteX - gap else width - pad
		val spanW = max(0, spanEnd - spanX)
		val disclaimer = ImperiumFonts.truncate(font, disclaimerLabel, spanW)
		val disW = ImperiumFonts.width(font, disclaimer)
		var disX = width / 2 - disW / 2
		if (disX < spanX) disX = spanX
		if (disX + disW > spanEnd) disX = max(spanX, spanEnd - disW)

		return FooterLayout(version, INSET + ImperiumFonts.width(font, version) + 10, whatsNew, whatsNewFitW, disclaimer, disX, if (siteShown) siteLabel else null, siteX)
	}

	private class FooterLayout(
		val version: String, val whatsNewX: Int, val whatsNew: String, val whatsNewW: Int,
		val disclaimer: String, val disclaimerX: Int,
		val site: String?, val siteX: Int
	)

	/**
	 * Loaded changelog opens the in-client view; anything else (offline, slow, the
	 * endpoint not carrying client entries yet) falls back to the website. API errors
	 * must never take the title screen down with them.
	 */
	private fun openWhatsNew() {
		if (ChangelogService.state == ChangelogService.State.LOADED && ChangelogService.entries.isNotEmpty()) {
			minecraft!!.gui.setScreen(ChangelogScreen(this))
		} else {
			ChangelogService.openWebsiteChangelog(this)
		}
	}

	// ── animation helpers (same voice as the menu shell) ─────────────────────────────────────

	private fun fade(id: String, hovered: Boolean): Float {
		if (AxolotlClient.config().menuReduceMotion.get()) {
			return if (hovered) 1f else 0f
		}
		return hoverT[id] ?: 0f
	}

	private fun pressFade(id: String): Float {
		if (AxolotlClient.config().menuReduceMotion.get()) {
			return if (pressedKey == id) 1f else 0f
		}
		return pressT[id] ?: 0f
	}

	private fun advanceFades(mouseX: Int, mouseY: Int) {
		val now = System.currentTimeMillis()
		val dt = if (lastFrameMs == 0L) 0f else Mth.clamp((now - lastFrameMs) / 1000f, 0f, 0.1f)
		lastFrameMs = now
		if (AxolotlClient.config().menuReduceMotion.get()) {
			return
		}
		fun hit(x: Int, y: Int, w: Int, h: Int): Boolean =
			mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h

		val targets = HashMap<String, Boolean>()
		targets["account"] = hit(accountX(), accountY(), accountW(), ACCOUNT_H)
		for (i in CIRCLE_ACTIONS.indices) {
			val x = circleX(CIRCLE_ACTIONS.size - 1 - i)
			targets["circle$i"] = hit(x, circleY(), CIRCLE_D, CIRCLE_D)
		}
		targets["play"] = hit(playX(), playY(), PLAY_W, playH())
		targets["whatsnew"] = hit(whatsNewX(), whatsNewY(), whatsNewW(), FOOTER_H + 4, mouseX, mouseY)
		targets["options"] = hit(optionX(), rowY(), ROW_BTN_W, rowH())
		targets["quit"] = hit(quitX(), rowY(), ROW_BTN_W, rowH())
		for ((id, hovered) in targets) {
			val t = hoverT[id] ?: 0f
			val target = if (hovered) 1f else 0f
			val next = if (t < target) min(target, t + dt / 0.15f) else max(target, t - dt / 0.15f)
			if (next <= 0f) hoverT.remove(id) else hoverT[id] = next
		}
		// press fades: 100 ms toward whichever control is held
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

	private enum class Action { MODULES, MODS, SITE, DISCORD, VANILLA }

	companion object {
		private const val INSET = 10

		// Reuse one client across title-screen opens to avoid selector-thread growth.
		private val HTTP_CLIENT: HttpClient = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(4)).build()
		private const val ACCOUNT_H = 22
		private const val HEAD = 18
		private const val CHEVRON_W = 12
		private const val CIRCLE_D = 22
		private const val CIRCLE_GAP = 5
		// the mockup's 172px emblem, halved; compact below ~720p windows
		private const val EMBLEM_H = 86
		private const val EMBLEM_H_COMPACT = 64
		// full emblem only when the taller column fits it comfortably
		private const val EMBLEM_FULL_MIN_H = 340
		private const val EMBLEM_MIN = 10
		private const val TINY_H = 240
		private const val TAGLINE_H = 9
		// the mockup's 420px actions column, halved; Play (56px) taller than the row (50px)
		private const val PLAY_W = 210
		private const val PLAY_H = 28
		private const val PLAY_H_TINY = 20
		private const val ROW_H = 25
		private const val ROW_H_TINY = 18
		private const val ROW_GAP = 6
		private const val ROW_BTN_W = (PLAY_W - ROW_GAP) / 2
		// v4 radii, halved from the mockup (Play 14px, controls 12px)
		private const val PLAY_RADIUS_F = 7f
		private const val ROW_RADIUS_F = 6f
		// the mockup's 46px footer strip, halved
		private const val FOOTER_H = 23

		/** Gap the unread dot hangs in, left of the "What's new" label. */
		private const val DOT_CLEARANCE = 7
		private const val SERVER_ADDRESS = "play.romanica.net"
		private const val SITE_URL = "https://romanica.net"
		private const val DISCORD_URL = "https://romanica.net/discord"

		/** One-shot: the last click asked for the vanilla menu; the next title swap skips. */
		@JvmStatic
		@Volatile
		var showVanillaMenu = false

		private val CIRCLE_ACTIONS = listOf(
			Triple("imperium.title.circle.modules", ImperiumIcons.Icon.ALL, Action.MODULES),
			Triple("imperium.title.circle.mods", ImperiumIcons.Icon.BLOCK, Action.MODS),
			Triple("imperium.title.circle.site", ImperiumIcons.Icon.WORLD, Action.SITE),
			Triple("imperium.title.circle.discord", ImperiumIcons.Icon.CHAT, Action.DISCORD),
			Triple("imperium.title.circle.vanilla", ImperiumIcons.Icon.MENU, Action.VANILLA)
		)

		// live player count, fetched once per process; null until (and unless) it arrives
		@Volatile
		private var playerCount: String? = null

		@Volatile
		private var fetchedCount = false

		private fun playerCountLine(): String? {
			val count = playerCount ?: return null
			return Component.translatable("imperium.title.players", count).string
		}

		private fun fetchPlayerCount() {
			if (fetchedCount) {
				return
			}
			fetchedCount = true
			ThreadExecuter.scheduleTask {
				try {
					val request = HttpRequest.newBuilder(URI.create("https://romanica.net/api/server/status"))
						.timeout(java.time.Duration.ofSeconds(4))
						.GET()
						.build()
					val response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString())
					playerCount = parsePlayerCount(response.body())
				} catch (e: Exception) {
					// offline / slow / malformed: the play button simply carries no count
					playerCount = null
				}
			}
		}

		/** Reads players.online / players.max out of the status JSON without a JSON dependency. */
		@JvmStatic
		fun parsePlayerCount(body: String): String? {
			val online = regexGroup(body, """"online"\s*:\s*(\d+)""") ?: return null
			val max = regexGroup(body, """"max"\s*:\s*(\d+)""")
			return if (max == null) online else "$online / $max"
		}

		private fun regexGroup(body: String, pattern: String): String? {
			val m = java.util.regex.Pattern.compile(pattern).matcher(body)
			return if (m.find()) m.group(1) else null
		}
	}
}

/** The title screen's keyboard focus order and Tab cycling, kept free of Minecraft types. */
internal object TitleFocusOrder {

	fun of(circleCount: Int): List<String> = buildList {
		add("account")
		for (i in 0 until circleCount) add("circle$i")
		add("play")
		add("options")
		add("quit")
		add("whatsnew")
	}

	/** Next focus index for a Tab ([delta] 1) or Shift+Tab ([delta] -1); wraps both ways. */
	fun step(current: Int, delta: Int, size: Int): Int {
		if (size <= 0) return -1
		if (current !in 0 until size) return if (delta < 0) size - 1 else 0
		return (current + delta).mod(size)
	}
}
