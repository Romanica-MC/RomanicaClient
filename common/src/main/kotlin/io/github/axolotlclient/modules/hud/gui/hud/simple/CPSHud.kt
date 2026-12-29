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

import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.bridge.util.AxoIdentifier
import io.github.axolotlclient.modules.hud.ClickInputTracker
import io.github.axolotlclient.modules.hud.gui.entry.SimpleTextHudEntry

/**
 * This implementation of Hud modules is based on KronHUD.
 * <a href="https://github.com/DarkKronicle/KronHUD">Github Link.</a>
 *
 * <p>License: GPL-3.0</p>
 */
class CPSHud : SimpleTextHudEntry() {
    private val fromKeybindings = BooleanOption("cpskeybind", false)
    private val rmb = BooleanOption("rightcps", false)

    override fun getId(): AxoIdentifier = ID

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(fromKeybindings)
        options.add(rmb)
        return options
    }

    private fun render(left: Int, right: Int): String =
        if (rmb.get()) {
            "$left | $right"
        } else {
            left.toString()
        }

    override fun getValue(): String {
        val tracker = ClickInputTracker.getInstance()
        return if (fromKeybindings.get()) {
            render(tracker.leftBind.clicks(), tracker.rightBind.clicks())
        } else {
            render(tracker.leftMouse.clicks(), tracker.rightMouse.clicks())
        }
    }

    override fun getPlaceholderValue(): String = render(0, 0)

    override fun getLabel(): String = "CPS"

    companion object {
        @JvmField
        val ID: AxoIdentifier = AxoIdentifier.of("kronhud", "cpshud")
    }
}
