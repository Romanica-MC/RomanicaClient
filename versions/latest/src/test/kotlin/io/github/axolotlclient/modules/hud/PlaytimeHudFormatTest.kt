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
 */

package io.github.axolotlclient.modules.hud

import io.github.axolotlclient.modules.hud.gui.hud.simple.PlaytimeHud
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlaytimeHudFormatTest {
    @Test
    fun hMFormat() {
        assertEquals("1h 23m", PlaytimeHud.TimeFormat.H_M.formatted((1L * 3600 + 23 * 60 + 5) * 1000))
        assertEquals("5m", PlaytimeHud.TimeFormat.H_M.formatted(5 * 60_000L))
    }

    @Test
    fun hhMmSsFormat() {
        assertEquals("01:23:45", PlaytimeHud.TimeFormat.HH_MM_SS.formatted(((1 * 3600 + 23 * 60 + 45) * 1000L)))
    }

    @Test
    fun minutesFormat() {
        assertEquals("83m", PlaytimeHud.TimeFormat.MINUTES.formatted(((1 * 3600 + 23 * 60) * 1000L)))
    }
}
