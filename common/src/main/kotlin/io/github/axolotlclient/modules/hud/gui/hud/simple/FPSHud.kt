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
import io.github.axolotlclient.bridge.AxoMinecraftClient
import io.github.axolotlclient.bridge.util.AxoIdentifier
import io.github.axolotlclient.modules.hud.gui.entry.SimpleTextHudEntry

/**
 * This implementation of Hud modules is based on KronHUD.
 * <a href="https://github.com/DarkKronicle/KronHUD">Github Link.</a>
 *
 * <p>License: GPL-3.0</p>
 */
class FPSHud : SimpleTextHudEntry() {
    private val showMinMax = BooleanOption("fpshud.show_min_max", false)

    private val windowSeconds = 5
    private val samples = IntArray(windowSeconds)
    private var sampleCount = 0
    private var sampleIndex = 0
    private var ticks = 0

    private var displayFps = 0
    private var cachedShowMinMax = false
    private var cachedValue = "0 FPS"

    override fun getId(): AxoIdentifier = ID

    override fun tickable(): Boolean = true

    override fun tick() {
        ticks++
        if (ticks < 20 && sampleCount > 0) {
            return
        }
        ticks = 0
        val fps = AxoMinecraftClient.getCurrentFps()
        displayFps = fps
        samples[sampleIndex] = fps
        sampleIndex = (sampleIndex + 1) % windowSeconds
        if (sampleCount < windowSeconds) {
            sampleCount++
        }
        cachedShowMinMax = showMinMax.get()
        cachedValue = FpsFormatter.format(displayFps, samples, sampleCount, cachedShowMinMax)
    }

    override fun getValue(): String {
        if (sampleCount == 0) {
            // First render before first tick sample.
            val fps = AxoMinecraftClient.getCurrentFps()
            displayFps = fps
            samples[0] = fps
            sampleIndex = 1
            sampleCount = 1
            cachedShowMinMax = showMinMax.get()
            cachedValue = FpsFormatter.format(displayFps, samples, sampleCount, cachedShowMinMax)
            return cachedValue
        }
        val wantMinMax = showMinMax.get()
        if (wantMinMax != cachedShowMinMax) {
            cachedShowMinMax = wantMinMax
            cachedValue = FpsFormatter.format(displayFps, samples, sampleCount, wantMinMax)
        }
        return cachedValue
    }

    override fun getPlaceholderValue(): String =
        if (showMinMax.get()) "60 FPS (58 1% low / 120 max)" else "60 FPS"

    override fun getLabel(): String = ""

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(showMinMax)
        return options
    }

    companion object {
        @JvmField
        val ID: AxoIdentifier = AxoIdentifier.of("kronhud", "fpshud")
    }
}
