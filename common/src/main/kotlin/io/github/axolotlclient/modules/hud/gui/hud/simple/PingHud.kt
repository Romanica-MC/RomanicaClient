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
import io.github.axolotlclient.AxolotlClientConfig.impl.options.IntegerOption
import io.github.axolotlclient.bridge.PlatformDispatch
import io.github.axolotlclient.bridge.render.AxoRenderContext
import io.github.axolotlclient.bridge.util.AxoIdentifier
import io.github.axolotlclient.modules.hud.gui.entry.SimpleTextHudEntry
import io.github.axolotlclient.util.ThreadExecuter
import org.apache.commons.lang3.mutable.MutableInt

/**
 * This implementation of Hud modules is based on KronHUD.
 * <a href="https://github.com/DarkKronicle/KronHUD">Github Link.</a>
 *
 * <p>License: GPL-3.0</p>
 */

// TODO: figure out how to implement this logic without exposing everything to bridge
class PingHud : SimpleTextHudEntry() {
    private val refreshDelay = IntegerOption("refreshTime", 1, 1, 15)
    private val hideInSingleplayer = BooleanOption("pinghud.hide_in_singleplayer", true)
    private val colorTiers = BooleanOption("pinghud.color_tiers", false)
    private val lowPingColor = ColorOption("pinghud.low_color", Color(0xFF55FF55.toInt()))
    private val mediumPingColor = ColorOption("pinghud.medium_color", Color(0xFFFFFF55.toInt()))
    private val highPingColor = ColorOption("pinghud.high_color", Color(0xFFFFAA00.toInt()))
    private val veryHighPingColor = ColorOption("pinghud.very_high_color", Color(0xFFFF5555.toInt()))
    private val currentServerPing = MutableInt()
    private var second = 0

    override fun getId(): AxoIdentifier = ID

    override fun tickable(): Boolean = true

    override fun tick() {
        if (second >= refreshDelay.get() * 20) {
            second = 0
            ThreadExecuter.scheduleTask {
                PlatformDispatch.`pingHud$updatePing`(currentServerPing)
            }
        } else {
            second++
        }
    }

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(refreshDelay)
        options.add(hideInSingleplayer)
        options.add(colorTiers)
        options.add(lowPingColor)
        options.add(mediumPingColor)
        options.add(highPingColor)
        options.add(veryHighPingColor)
        return options
    }

    override fun getValue(): String = "Ping: ${currentServerPing.getValue()} ms"

    override fun getPlaceholderValue(): String = "Ping: 42 ms"

    override fun getLabel(): String = ""

    override fun getTextColor(): Color {
        if (!colorTiers.get()) {
            return super.getTextColor()
        }
        return PingTier.color(
            currentServerPing.getValue(),
            lowPingColor.get(),
            mediumPingColor.get(),
            highPingColor.get(),
            veryHighPingColor.get(),
        )
    }

    override fun render(ctx: AxoRenderContext, delta: Float) {
        if (hideInSingleplayer.get() && client.`br$isLocalServer`()) {
            return
        }
        super.render(ctx, delta)
    }

    companion object {
        @JvmField
        val ID: AxoIdentifier = AxoIdentifier.of("kronhud", "pinghud")
    }
}
