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

import java.util.function.Consumer

import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.impl.options.EnumOption
import io.github.axolotlclient.bridge.Platform
import io.github.axolotlclient.bridge.events.Events
import io.github.axolotlclient.bridge.util.AxoI18n
import io.github.axolotlclient.bridge.util.AxoIdentifier
import io.github.axolotlclient.modules.hud.gui.entry.SimpleTextHudEntry

/**
 * Session playtime (Alpine "playtime" module, parity spec M4): wall-clock time spent
 * in the current world session, formatted HH:MM:SS by default.
 *
 * <p>The timer starts when a world is joined (`Events.WORLD_LOAD_EVENT`, which
 * fires from `Minecraft.setLevel`, so singleplayer world switches re-start it)
 * and resets on disconnect — reconnecting or loading another world begins a fresh
 * count, matching Alpine's per-session semantics.</p>
 */
class PlaytimeHud : SimpleTextHudEntry() {
    private val format: EnumOption<TimeFormat> = EnumOption("format", TimeFormat::class.java, TimeFormat.HH_MM_SS)

    private var sessionStart = -1L

    override fun init() {
        Events.WORLD_LOAD_EVENT.register(Consumer { sessionStart = Platform.getMeasuringTimeMs() })
        Events.DISCONNECT.register(Runnable { sessionStart = -1 })
    }

    override fun getValue(): String {
        if (client.`br$getWorld`() == null || sessionStart < 0) {
            return getPlaceholderValue()
        }

        return format.get().formatted(Math.max(0, Platform.getMeasuringTimeMs() - sessionStart))
    }

    override fun getPlaceholderValue(): String = format.get().placeholder()

    override fun getLabel(): String = AxoI18n.translate("playtimehud.playtime")

    override fun getId(): AxoIdentifier = ID

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(format)
        return options
    }

    enum class TimeFormat(private val placeholder: String) {
        /** Spec #5: `1h 23m` */
        H_M("1h 23m"),
        /** Spec #5: `01:23:45` */
        HH_MM_SS("01:23:45"),
        /** Spec #5: `83m` */
        MINUTES("83m"),
        // Legacy values kept so existing configs deserialize.
        H_MM_SS("0:07:24"),
        MM_SS("07:24");

        fun placeholder(): String = placeholder

        fun formatted(millis: Long): String = formatMillis(millis)

        override fun toString(): String = "playtimehud.format." + name.lowercase(java.util.Locale.ROOT)

        private fun formatMillis(millis: Long): String {
            val totalSeconds = millis.coerceAtLeast(0) / 1000
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            return when (this) {
                H_M -> if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
                HH_MM_SS -> String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
                MINUTES -> "${hours * 60 + minutes}m"
                H_MM_SS -> String.format(java.util.Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
                MM_SS -> String.format(java.util.Locale.ROOT, "%02d:%02d", hours * 60 + minutes, seconds)
            }
        }

        companion object {
            @JvmStatic
            fun format(millis: Long, format: TimeFormat): String = format.formatMillis(millis)
        }
    }

    companion object {
        @JvmField
        val ID: AxoIdentifier = AxoIdentifier.of("imperiumclient", "playtimehud")
    }
}
