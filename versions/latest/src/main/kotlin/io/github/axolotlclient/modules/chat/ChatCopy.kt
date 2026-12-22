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
 *
 * For more information, see the LICENSE file.
 */

package io.github.axolotlclient.modules.chat

import java.util.Locale
import java.util.Optional

import io.github.axolotlclient.util.chat.LegacyChatFormatter
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style

/**
 * The text half of the chat copy context menu (issue #8): plain text and `§`-formatted text
 * of a chat message, put on the clipboard. The image half lives in [ChatScreenshot].
 */
object ChatCopy {
    @JvmStatic
    fun plainText(component: Component): String = component.string

    @JvmStatic
    fun formattedText(component: Component): String {
        val segments = mutableListOf<LegacyChatFormatter.Segment>()
        component.visitUnbounded<Unit>({ style: Style, text: String ->
            segments += LegacyChatFormatter.Segment(
                text = text,
                colorCode = colorCode(style),
                bold = style.isBold,
                italic = style.isItalic,
                underlined = style.isUnderlined,
                strikethrough = style.isStrikethrough,
                obfuscated = style.isObfuscated
            )
            Optional.empty<Unit>()
        }, Style.EMPTY)
        return LegacyChatFormatter.format(segments)
    }

    @JvmStatic
    fun copyPlain(component: Component) {
        Minecraft.getInstance().keyboardHandler.setClipboard(plainText(component))
    }

    @JvmStatic
    fun copyFormatted(component: Component) {
        Minecraft.getInstance().keyboardHandler.setClipboard(formattedText(component))
    }

    private fun colorCode(style: Style): Char? {
        val color = style.color ?: return null
        // Named colours serialize by enum name ("gold"); raw "#RRGGBB" colours have no legacy
        // code and fall through to unstyled text.
        val formatting = runCatching { ChatFormatting.valueOf(color.serialize().uppercase(Locale.ROOT)) }
            .getOrNull() ?: return null
        return COLOR_CODES[formatting]
    }

    private val COLOR_CODES = mapOf(
        ChatFormatting.BLACK to '0',
        ChatFormatting.DARK_BLUE to '1',
        ChatFormatting.DARK_GREEN to '2',
        ChatFormatting.DARK_AQUA to '3',
        ChatFormatting.DARK_RED to '4',
        ChatFormatting.DARK_PURPLE to '5',
        ChatFormatting.GOLD to '6',
        ChatFormatting.GRAY to '7',
        ChatFormatting.DARK_GRAY to '8',
        ChatFormatting.BLUE to '9',
        ChatFormatting.GREEN to 'a',
        ChatFormatting.AQUA to 'b',
        ChatFormatting.RED to 'c',
        ChatFormatting.LIGHT_PURPLE to 'd',
        ChatFormatting.YELLOW to 'e',
        ChatFormatting.WHITE to 'f'
    )
}
