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

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.util.PerformanceLayer
import net.minecraft.client.gui.Font
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.ModifyVariable

/**
 * disable_font_shadows (issue #9, #4 section 9): forces the drop-shadow flag of every
 * prepared text draw to false. Both `Font.prepareText` overloads take the shadow flag as
 * their first boolean parameter.
 */
@Mixin(Font::class)
abstract class FontShadowMixin {

    @ModifyVariable(
        method = ["prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font\$PreparedText;"],
        at = [At("HEAD")],
        argsOnly = true,
        ordinal = 0
    )
    private fun `axolotlclient$fontShadow`(dropShadow: Boolean): Boolean =
        PerformanceLayer.keepsShadow(dropShadow, AxolotlClient.config()?.disableFontShadows?.get() == true)

    @ModifyVariable(
        method = ["prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font\$PreparedText;"],
        at = [At("HEAD")],
        argsOnly = true,
        ordinal = 0
    )
    private fun `axolotlclient$fontShadowSequence`(dropShadow: Boolean): Boolean =
        PerformanceLayer.keepsShadow(dropShadow, AxolotlClient.config()?.disableFontShadows?.get() == true)
}
