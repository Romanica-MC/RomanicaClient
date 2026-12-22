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

package io.github.axolotlclient.util.chat

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientConfigCommon.ChatPingSound
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.Holder
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents

/**
 * The IGN-ping sound (issue #8): separable from name highlighting, with a selectable sound
 * and volume. The counter exists so gametests can assert a ping fired without a speaker.
 */
object ChatNamePing {
    @JvmField
    var pingCountForTests: Int = 0

    @JvmStatic
    fun resetPingCountForTests() {
        pingCountForTests = 0
    }

    @JvmStatic
    fun playPing() {
        pingCountForTests++
        val config = AxolotlClient.config()
        val sound = soundFor(config.chatPingSound.get())
        Minecraft.getInstance().soundManager.play(
            SimpleSoundInstance.forUI(sound, 1.0F, config.chatPingVolume.get())
        )
    }

    private fun soundFor(choice: ChatPingSound): Holder<SoundEvent> = when (choice) {
        ChatPingSound.PLING -> SoundEvents.NOTE_BLOCK_PLING
        ChatPingSound.LEVELUP -> Holder.direct(SoundEvents.PLAYER_LEVELUP)
        ChatPingSound.ORB -> Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP)
        ChatPingSound.CLICK -> SoundEvents.UI_BUTTON_CLICK
    }
}
