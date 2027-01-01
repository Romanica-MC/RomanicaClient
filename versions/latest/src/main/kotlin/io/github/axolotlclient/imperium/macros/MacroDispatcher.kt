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

/**
 * Pure, Minecraft-independent dispatcher for macro actions. Trims the action, routes a
 * leading-`/` action through the command path (slash stripped) and any other non-blank
 * action through the chat path, while enforcing [MacroRateLimiter] so repeated sends
 * inside the window are dropped.
 */
class MacroDispatcher @JvmOverloads constructor(
    val rateLimiter: MacroRateLimiter,
    val clock: () -> Long = { System.currentTimeMillis() }
) {

    enum class Result {
        COMMAND,
        CHAT,
        RATE_LIMITED,
        EMPTY
    }

    typealias DispatchResult = Result

    fun dispatch(
        action: String,
        commandPath: (String) -> Unit,
        chatPath: (String) -> Unit
    ): Result {
        val trimmed = action.trim()
        if (trimmed.isEmpty() || trimmed == "/") {
            return Result.EMPTY
        }
        if (!rateLimiter.tryAcquire(clock())) {
            return Result.RATE_LIMITED
        }
        return if (trimmed.startsWith("/")) {
            commandPath(trimmed.substring(1))
            Result.COMMAND
        } else {
            chatPath(trimmed)
            Result.CHAT
        }
    }
}

typealias MacroDispatchResult = MacroDispatcher.Result