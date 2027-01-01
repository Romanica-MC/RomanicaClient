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
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.bridge.render.AxoRenderContext
import io.github.axolotlclient.modules.hud.gui.entry.TextHudEntry
import io.github.axolotlclient.modules.legions.CannonTrajectory
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier

/**
 * Cannon playback HUD (Alpine "factions cannon_playback" parity, reimplemented for Legions):
 * shows the cached frame line `Frame i/N - X TNT | Y falling blocks` while a recording exists,
 * and collapses to nothing after reset.
 */
class CannonPlaybackHud : TextHudEntry(80, 13, true) {

    private val mc: Minecraft = super.client as Minecraft

    init {
        background = BooleanOption("background", false)
    }

    /** Cached text only changes through discrete playback actions, so serve from the frame cache. */
    override fun dynamicContent(): Boolean = false

    override fun renderComponent(context: AxoRenderContext, delta: Float) {
        val text = CannonTrajectory.getInstance().getCachedHudLine()
        cachedText = text
        if (text.isEmpty()) {
            collapseToEmpty()
            return
        }
        val x = contentPos.x().toInt()
        val y = contentPos.y().toInt()
        val width = mc.font.width(text)
        context.`br$drawString`(text, x, y, textColor.get().toInt(), shadow.get())
        if (width != getContentWidth() || mc.font.lineHeight != getContentHeight()) {
            setContentWidth(width)
            setContentHeight(mc.font.lineHeight)
            onBoundsUpdate()
        }
    }

    override fun render(context: AxoRenderContext, delta: Float) {
        if (CannonTrajectory.getInstance().recorder.isEmpty) {
            collapseToEmpty()
            return
        }
        super.render(context, delta)
    }

    private fun collapseToEmpty() {
        if (getContentWidth() != 0 || getContentHeight() != 0) {
            setContentWidth(0)
            setContentHeight(0)
            onBoundsUpdate()
        }
    }

    override fun renderPlaceholderComponent(context: AxoRenderContext, delta: Float) {
        val x = contentPos.x().toInt()
        val y = contentPos.y().toInt()
        context.`br$drawString`(PLACEHOLDER, x, y, -1, false)
    }

    override fun getDefaultX(): Double = 0.0

    override fun getDefaultY(): Double = 0.35

    override fun getId(): Identifier = ID

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(hide)
        return options
    }

    /** Test/inspection access to the last rendered cached line. */
    var cachedText: String = ""
        private set

    fun getLastHudText(): String = cachedText

    fun getCachedHudLine(): String = cachedText

    fun getLastHudLine(): String = cachedText

    fun getCachedLine(): String = cachedText

    companion object {
        @JvmField
        val ID: Identifier = Identifier.fromNamespaceAndPath("imperiumclient", "cannonplaybackhud")

        private const val PLACEHOLDER = "Cannon Playback"
    }
}