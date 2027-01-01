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
import io.github.axolotlclient.modules.hud.util.RollingFpsStats

/**
 * This implementation of Hud modules is based on KronHUD.
 * <a href="https://github.com/DarkKronicle/KronHUD">Github Link.</a>
 *
 * <p>License: GPL-3.0</p>
 */
class FPSHud : SimpleTextHudEntry() {
    private val showMinMax = BooleanOption("fpshud.show_min_max", false)
    private val stats = RollingFpsStats(windowMs = 5000)
    private var displayValue: String = "0"
    private var lastRefreshMs: Long = 0L

    override fun getId(): AxoIdentifier = ID

    override fun tickable(): Boolean = true

    override fun tick() {
        val now = System.currentTimeMillis()
        val fps = AxoMinecraftClient.getCurrentFps()
        stats.sample(now, fps)
        if (now - lastRefreshMs >= 1000L || lastRefreshMs == 0L) {
            lastRefreshMs = now
            displayValue = if (showMinMax.get()) {
                val snap = stats.snapshot(now)
                "$fps (${snap.onePercentLow} 1% low / ${snap.max} max)"
            } else {
                fps.toString()
            }
        }
    }

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(showMinMax)
        return options
    }

    override fun getValue(): String = displayValue

    override fun getPlaceholderValue(): String =
        if (showMinMax.get()) "60 (45 1% low / 75 max)" else "60"

    override fun getLabel(): String = "FPS"

    companion object {
        @JvmField
        val ID: AxoIdentifier = AxoIdentifier.of("kronhud", "fpshud")
    }
}
