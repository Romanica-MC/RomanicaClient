/*
 * Copyright © 2025 moehreag <moehreag@gmail.com> & Contributors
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

package io.github.axolotlclient.util.options.rounded

import io.github.axolotlclient.AxolotlClientConfig.impl.ui.rounded.widgets.RoundedButtonWidget
import io.github.axolotlclient.util.options.GenericOption
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component

class GenericWidget(x: Int, y: Int, width: Int, height: Int, option: GenericOption) :
    RoundedButtonWidget(
        x, y, width, height, Component.translatable(option.label),
        { option.get()!!.onClick() }
    ) {

    // The config library is still the 26.3 build: its widgets implement the old
    // extractContents(graphics, mouseX, mouseY, delta). 26.4 made the 1-arg form abstract.
    override fun extractContents(graphics: GuiGraphicsExtractor) {
        super.extractContents(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks())
    }
}
