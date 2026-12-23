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

package io.github.axolotlclient.modules.hud.gui.hud.simple

import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.bridge.events.Events
import io.github.axolotlclient.bridge.render.AxoRenderContext
import io.github.axolotlclient.bridge.util.AxoI18n
import io.github.axolotlclient.imperium.ImperiumClientSession
import io.github.axolotlclient.modules.hud.gui.entry.TextHudEntry
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier

/**
 * Player rank HUD: the donor tier from the rank-perks packet
 * (`{"version":1,"rank":"<TIER>","perks":[...]}`) as one line, "Rank: EQUES".
 *
 * The rank is the only display field the plugin's payload carries today
 * (docs/server-gated-features.md); progress to the next rank and the Denarius balance are
 * not on the wire, so no row is invented for them. When the payload grows those fields,
 * [ImperiumClientSession] exposes them and this entry adds the rows here.
 *
 * With no rank known (singleplayer, another server, or before the packet) the entry
 * collapses to 0x0 and draws no pixels (CooldownsHud/BoostsHud shell pattern), so it is
 * invisible in the default setup. The translated line is cached per rank: HUD text entries
 * render every frame and must not re-translate (or re-measure) on each one.
 */
class RankHud : TextHudEntry(60, 11, true) {

	private val mc: Minecraft = super.client as Minecraft

	private var cachedRank: String? = null
	private var cachedLine: String? = null
	private var cachedWidth: Int = 0

	init {
		background = BooleanOption("background", false)
		// A language change must not leave the cached line in the old language until the
		// rank happens to change.
		Events.END_RESOURCE_RELOAD.register(Runnable { cachedRank = null })
	}

	override fun renderComponent(graphics: AxoRenderContext, delta: Float) {
		val rank = ImperiumClientSession.getRank()
		if (rank == null) {
			collapseToEmpty()
			return
		}
		if (rank != cachedRank) {
			cachedRank = rank
			cachedLine = AxoI18n.translate(RANK_KEY, rank)
			cachedWidth = mc.font.width(cachedLine!!)
		}
		val x = contentPos.x().toInt()
		val y = contentPos.y().toInt()
		graphics.`br$drawString`(cachedLine!!, x, y, textColor.get().toInt(), shadow.get())
		if (cachedWidth != getContentWidth() || mc.font.lineHeight != getContentHeight()) {
			setContentWidth(cachedWidth)
			setContentHeight(mc.font.lineHeight)
			onBoundsUpdate()
		}
	}

	override fun render(context: AxoRenderContext, delta: Float) {
		if (ImperiumClientSession.getRank() == null) {
			// Hidden while rank-less, even in a fixed-size layout - but collapse first, or
			// the last measured box keeps haunting the editor and hit-testing (#62).
			collapseToEmpty()
			return
		}
		super.render(context, delta)
	}

	private fun collapseToEmpty() {
		cachedRank = null
		cachedLine = null
		cachedWidth = 0
		if (getContentWidth() != 0 || getContentHeight() != 0) {
			setContentWidth(0)
			setContentHeight(0)
			onBoundsUpdate()
		}
	}

	override fun renderPlaceholderComponent(graphics: AxoRenderContext, delta: Float) {
		graphics.`br$drawString`(PLACEHOLDER, contentPos.x().toInt(), contentPos.y().toInt(), -1, false)
	}

	override fun getDefaultX(): Double = 0.0

	override fun getDefaultY(): Double = 0.72

	override fun getId(): Identifier = ID

	override fun getConfigurationOptions(): MutableList<Option<*>> {
		val options = super.getConfigurationOptions()
		options.add(hide)
		return options
	}

	companion object {
		@JvmField
		val ID: Identifier = Identifier.fromNamespaceAndPath("imperiumclient", "rankhud")
		private const val PLACEHOLDER = "Rank"
		private const val RANK_KEY = "rankhud.rank"
	}
}
