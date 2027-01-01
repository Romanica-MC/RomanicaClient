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

package io.github.axolotlclient.mixin

import com.mojang.blaze3d.platform.Window
import io.github.axolotlclient.util.FrameLimiter
import net.minecraft.util.Util
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/**
 * Frame limiter activity tracking (issue #188): regaining window focus counts as activity
 * just like a key press or mouse move, so leaving an unfocused/AFK state restores the full
 * framerate on the very next frame instead of waiting for another input event. Focus loss
 * also starts a fresh idle count at the moment the window is left.
 */
@Mixin(Window::class)
abstract class WindowFocusMixin {

    @Inject(method = ["onFocus"], at = [At("HEAD")])
    private fun `axolotlclient$noteFocusChange`(focused: Boolean, ci: CallbackInfo) {
        FrameLimiter.noteInput(Util.getMillis())
    }
}
