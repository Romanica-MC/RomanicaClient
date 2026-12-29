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

package io.github.axolotlclient.imperium.macros

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MacroDispatcherTest {
    @Test
    fun routesCommandAndChat() {
        val rl = MacroRateLimiter()
        var now = 1000L
        val d = MacroDispatcher(rl) { now }
        val commands = mutableListOf<String>()
        val chats = mutableListOf<String>()
        assertEquals(MacroDispatcher.Result.COMMAND, d.dispatch("/say hi", { commands += it }, { chats += it }))
        assertEquals(listOf("say hi"), commands)
        assertTrue(chats.isEmpty())
        // second within window blocked
        now = 1001L
        val commands2 = mutableListOf<String>()
        val chats2 = mutableListOf<String>()
        assertEquals(MacroDispatcher.Result.RATE_LIMITED, d.dispatch("gg", { commands2 += it }, { chats2 += it }))
        assertTrue(commands2.isEmpty() && chats2.isEmpty())
        // after 500
        now = 1500L
        val chats3 = mutableListOf<String>()
        assertEquals(MacroDispatcher.Result.CHAT, d.dispatch("gg", { }, { chats3 += it }))
        assertEquals(listOf("gg"), chats3)
    }

    @Test
    fun emptyCases() {
        val rl = MacroRateLimiter()
        var now = 1000L
        val d = MacroDispatcher(rl) { now }
        for (a in listOf("", "   ", "/")) {
            assertEquals(MacroDispatcher.Result.EMPTY, d.dispatch(a, { }, { }))
        }
        // window not consumed
        now = 1001L
        val chats = mutableListOf<String>()
        assertEquals(MacroDispatcher.Result.CHAT, d.dispatch("hi", { }, { chats += it }))
    }

    @Test
    fun trims() {
        val rl = MacroRateLimiter()
        val d = MacroDispatcher(rl) { 1L }
        val commands = mutableListOf<String>()
        d.dispatch("  /say hi  ", { commands += it }, { })
        assertEquals(listOf("say hi"), commands)
    }
}
