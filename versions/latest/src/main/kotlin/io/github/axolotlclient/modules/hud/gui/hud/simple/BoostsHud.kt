/*
 * Copyright © 2024 moehreag <moehreag@gmail.com> & Contributors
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
import io.github.axolotlclient.AxolotlClientConfig.api.util.Color
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.ColorOption
import io.github.axolotlclient.bridge.render.AxoRenderContext
import io.github.axolotlclient.imperium.BoostRegistry
import io.github.axolotlclient.modules.hud.gui.entry.TextHudEntry
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import kotlin.math.max

/**
 * Boosts HUD (Alpine "enchantedmc / boosts" parity) — server-specific. Lists the active
 * entries of [BoostRegistry] (name + remaining time), one line each; with no boosts
 * running the entry auto-sizes to nothing and draws no pixels (CooldownsHud pattern), so
 * the shell is invisible until the future ImperiumMC boost channel populates it.
 */
class BoostsHud : TextHudEntry(80, 11, true) {

    /** Show the remaining time after each boost name. */
    @JvmField
    val showRemaining = BooleanOption("show_remaining", true)

    // Alpine profile settings (M6): the remaining-time text gets its own colour when
    // override_color is on (off = the entry's regular text colour).
    @JvmField
    val overrideColor = BooleanOption("boosts.override_color", false)

    @JvmField
    val durationColor = ColorOption("boosts.duration_color", Color(232, 197, 99).immutable())

    private val mc: Minecraft = super.client as Minecraft

    /** Formatted remaining-time text per boost id, keyed by the whole-second value it was formatted for. */
    private val remainingCache = HashMap<String, Pair<Long, String>>()

    init {
        background = BooleanOption("background", false)
    }

    override fun renderComponent(graphics: AxoRenderContext, delta: Float) {
        val boosts = BoostRegistry.active()
        if (boosts.isEmpty()) {
            collapseToEmpty()
            return
        }

        var x = contentPos.x().toInt()
        var y = contentPos.y().toInt()
        val lineHeight = mc.font.lineHeight + 1
        val textColorInt = textColor.get().toInt()
        val shadowValue = shadow.get()
        val showRemainingValue = showRemaining.get()
        val secondsColor = if (overrideColor.get()) durationColor.get().toInt() else textColorInt
        val now = System.currentTimeMillis()
        var width = 0
        for (boost in boosts) {
            val cursor = graphics.`br$drawString`(boost.name(), x, y, textColorInt, shadowValue)
            var end = cursor
            if (showRemainingValue) {
                end = graphics.`br$drawString`(
                    " " + formatRemaining(boost.id(), boost.endsAtEpochMs() - now),
                    cursor, y, secondsColor, shadowValue
                )
            }
            width = max(width, end - x)
            y += lineHeight
        }
        if (width != getContentWidth() || boosts.size * lineHeight != getContentHeight()) {
            setContentWidth(width)
            setContentHeight(boosts.size * lineHeight)
            onBoundsUpdate()
        }
    }

    override fun render(context: AxoRenderContext, delta: Float) {
        if (BoostRegistry.active().isEmpty()) {
            // Hidden when idle, even in a fixed-size layout — but collapse first, or the
            // last measured box keeps haunting the editor and hit-testing (issue #62).
            collapseToEmpty()
            return
        }
        super.render(context, delta)
    }

    private fun collapseToEmpty() {
        remainingCache.clear()
        if (getContentWidth() != 0 || getContentHeight() != 0) {
            setContentWidth(0)
            setContentHeight(0)
            onBoundsUpdate()
        }
    }

    override fun renderPlaceholderComponent(graphics: AxoRenderContext, delta: Float) {
        val x = contentPos.x().toInt()
        val y = contentPos.y().toInt()
        graphics.`br$drawString`(PLACEHOLDER, x, y, -1, false)
    }

    override fun getDefaultX(): Double = 0.0

    override fun getDefaultY(): Double = 0.36

    override fun getId(): Identifier = ID

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(hide)
        options.add(showRemaining)
        options.add(overrideColor)
        options.add(durationColor)
        return options
    }

    /**
     * Remaining-time text for [ms], memoized per boost id per whole second: the text only
     * changes once a second, so formatting (and its string allocation) runs at most once
     * per reported second per boost instead of every frame. Stale ids are dropped when
     * the registry empties (see [collapseToEmpty]).
     */
    private fun formatRemaining(id: String, ms: Long): String {
        val seconds = max(0, (ms + 999) / 1000)
        val hit = remainingCache[id]
        if (hit != null && hit.first == seconds) {
            return hit.second
        }
        val text = when {
            seconds < 60 -> "${seconds}s"
            else -> {
                val minutes = seconds / 60
                if (minutes < 60) "${minutes}m${seconds % 60}s" else "${minutes / 60}h${minutes % 60}m"
            }
        }
        remainingCache[id] = Pair(seconds, text)
        return text
    }

    companion object {
        @JvmField
        val ID: Identifier = Identifier.fromNamespaceAndPath("imperiumclient", "boostshud")
        private const val PLACEHOLDER = "Boosts"
    }
}
