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

import java.io.Reader
import java.io.Writer
import java.nio.file.Files
import java.nio.file.Path
import java.util.function.Consumer

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.EnumOption
import io.github.axolotlclient.bridge.Platform
import io.github.axolotlclient.bridge.events.Events
import io.github.axolotlclient.bridge.util.AxoI18n
import io.github.axolotlclient.bridge.util.AxoIdentifier
import io.github.axolotlclient.modules.hud.gui.entry.SimpleTextHudEntry
import net.fabricmc.loader.api.FabricLoader

/**
 * Playtime (Alpine "playtime" module, parity spec M4): wall-clock time spent in the
 * current world session, formatted by the selected format. Optionally shows the total
 * time for the current server address (persisted in config across sessions).
 *
 * <p>The session timer starts when a world is joined (`Events.WORLD_LOAD_EVENT`, which
 * fires from `Minecraft.setLevel`, so singleplayer world switches re-start it) and
 * resets on disconnect. The per-server total is accumulated on disconnect.</p>
 */
class PlaytimeHud : SimpleTextHudEntry() {
    private val format: EnumOption<TimeFormat> = EnumOption("format", TimeFormat::class.java, TimeFormat.HH_MM_SS)
    private val showTotal: BooleanOption = BooleanOption("playtimehud.show_total", false)

    private var sessionStart = -1L
    private var serverKey: String? = null
    private var totalAtSessionStart = 0L

    override fun init() {
        Events.WORLD_LOAD_EVENT.register(Consumer {
            persistTotal()
            sessionStart = Platform.getMeasuringTimeMs()
            serverKey = resolveServerKey()
            totalAtSessionStart = serverKey?.let { PlaytimeStore.get(it) } ?: 0L
        })
        Events.DISCONNECT.register(Runnable {
            persistTotal()
            sessionStart = -1L
            serverKey = null
            totalAtSessionStart = 0L
        })
    }

    private fun resolveServerKey(): String? {
        return try {
            val address = client.`br$getServerAddress`()
            if (!address.isNullOrBlank()) {
                "server:" + address.lowercase(java.util.Locale.ROOT)
            } else if (client.`br$isLocalServer`()) {
                "singleplayer"
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun sessionElapsed(): Long {
        if (sessionStart < 0L) return 0L
        return Math.max(0L, Platform.getMeasuringTimeMs() - sessionStart)
    }

    private fun persistTotal() {
        val key = serverKey ?: return
        if (sessionStart < 0L) return
        PlaytimeStore.put(key, totalAtSessionStart + sessionElapsed())
    }

    override fun getValue(): String {
        if (client.`br$getWorld`() == null || sessionStart < 0) {
            return getPlaceholderValue()
        }

        val millis = if (showTotal.get()) totalAtSessionStart + sessionElapsed() else sessionElapsed()
        return format.get().formatted(millis)
    }

    override fun getPlaceholderValue(): String = format.get().placeholder()

    override fun getLabel(): String = AxoI18n.translate("playtimehud.playtime")

    override fun getId(): AxoIdentifier = ID

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(format)
        options.add(showTotal)
        return options
    }

    enum class TimeFormat(private val padHours: Boolean, private val placeholder: String) {
        HH_MM_SS(true, "00:07:24"),
        H_MM_SS(false, "0:07:24"),
        MM_SS(false, "07:24");

        fun placeholder(): String = placeholder

        fun formatted(millis: Long): String {
            val totalSeconds = Math.max(0L, millis) / 1000
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            if (this == MM_SS) {
                return String.format(java.util.Locale.ROOT, "%02d:%02d", hours * 60 + minutes, seconds)
            }
            return String.format(java.util.Locale.ROOT, (if (padHours) "%02d" else "%d") + ":%02d:%02d", hours, minutes, seconds)
        }

        override fun toString(): String = "playtimehud.format." + name.lowercase(java.util.Locale.ROOT)
    }

    companion object {
        @JvmField
        val ID: AxoIdentifier = AxoIdentifier.of("imperiumclient", "playtimehud")
    }
}

/** Per-server playtime totals persisted in the client config directory. */
internal object PlaytimeStore {
    private val gson: Gson = Gson()
    private val type = object : TypeToken<MutableMap<String, Long>>() {}.type
    private val totals: MutableMap<String, Long> by lazy { load() }

    private fun file(): Path =
        FabricLoader.getInstance().configDir.resolve("axolotlclient").resolve("playtime_totals.json")

    @Synchronized
    private fun load(): MutableMap<String, Long> {
        val f = file()
        if (!Files.exists(f)) return mutableMapOf()
        return try {
            Files.newBufferedReader(f).use { reader: Reader ->
                gson.fromJson<MutableMap<String, Long>>(reader, type) ?: mutableMapOf()
            }
        } catch (_: Throwable) {
            mutableMapOf()
        }
    }

    @Synchronized
    fun get(serverKey: String): Long = totals[serverKey] ?: 0L

    @Synchronized
    fun put(serverKey: String, millis: Long) {
        totals[serverKey] = Math.max(0L, millis)
        save()
    }

    @Synchronized
    private fun save() {
        val f = file()
        try {
            Files.createDirectories(f.parent)
            Files.newBufferedWriter(f).use { writer: Writer ->
                gson.toJson(totals, type, writer)
            }
        } catch (_: Throwable) {
            // best-effort persistence; never crash the HUD
        }
    }
}
