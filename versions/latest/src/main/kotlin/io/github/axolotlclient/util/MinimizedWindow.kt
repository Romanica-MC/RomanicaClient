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

package io.github.axolotlclient.util

import io.github.axolotlclient.AxolotlClient
import net.minecraft.client.Minecraft
import net.minecraft.sounds.SoundSource

/**
 * Frame limiter companions for a minimized window (issue #188): optional rendering skip,
 * optional sound mute and optional garbage collection while the window is minimized.
 *
 * Called from `MinecraftMinimizedMixin` at the head of `Minecraft.renderFrame`, before any
 * frame work starts. The transitions are edge-triggered: sound is muted once on becoming
 * minimized and restored (master gain back to 1 plus a volume refresh so already-playing
 * sounds come back) on restoring; the GC runs once per minimized session.
 */
object MinimizedWindow {

    private var muted = false
    private var gcRan = false

    /**
     * Applies the minimized-window companions for this frame. Returns true when the frame
     * should be skipped (only when the window is iconified and `skip_rendering_when_minimized`
     * is on); false to render normally.
     */
    @JvmStatic
    fun onFrame(mc: Minecraft): Boolean {
        val config = AxolotlClient.config() ?: return false
        val minimized = mc.getWindow().isIconified
        if (!minimized) {
            if (muted) {
                mc.getSoundManager().updateCategoryVolume(SoundSource.MASTER, 1.0f)
                mc.getSoundManager().refreshCategoryVolume(SoundSource.MASTER)
                muted = false
            }
            gcRan = false
            return false
        }
        if (config.muteSoundWhenMinimized.get()) {
            if (!muted) {
                mc.getSoundManager().updateCategoryVolume(SoundSource.MASTER, 0.0f)
                muted = true
            }
        } else if (muted) {
            mc.getSoundManager().updateCategoryVolume(SoundSource.MASTER, 1.0f)
            mc.getSoundManager().refreshCategoryVolume(SoundSource.MASTER)
            muted = false
        }
        if (config.gcWhenMinimized.get() && !gcRan) {
            gcRan = true
            System.gc()
        }
        return config.skipRenderingWhenMinimized.get()
    }
}
