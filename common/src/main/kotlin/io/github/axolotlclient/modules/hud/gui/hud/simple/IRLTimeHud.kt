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

import java.time.LocalDateTime
import java.time.Month
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.EnumOption
import io.github.axolotlclient.bridge.util.AxoIdentifier
import io.github.axolotlclient.modules.hud.gui.entry.SimpleTextHudEntry

/**
 * This implementation of Hud modules is based on KronHUD.
 * <a href="https://github.com/DarkKronicle/KronHUD">Github Link.</a>
 *
 * <p>License: GPL-3.0</p>
 */
class IRLTimeHud : SimpleTextHudEntry(true) {
    private val format: EnumOption<IrlTimeFormat> =
        EnumOption("irltimehud.format", IrlTimeFormat::class.java, IrlTimeFormat.H24_SECONDS)
    private val showDate: BooleanOption = BooleanOption("irltimehud.show_date", false)

    private var cachedFormatter: DateTimeFormatter? = null
    private var cachedFormat: IrlTimeFormat? = null
    private var cachedShowDate: Boolean? = null

    override fun getId(): AxoIdentifier = ID

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(format)
        options.add(showDate)
        return options
    }

    override fun getValue(): String = currentFormatter().format(ZonedDateTime.now())

    override fun getPlaceholderValue(): String =
        currentFormatter().format(LocalDateTime.of(2020, Month.AUGUST, 22, 14, 28, 32, 1595135))

    private fun currentFormatter(): DateTimeFormatter {
        val f = format.get()
        val d = showDate.get()
        val cached = cachedFormatter
        if (cached == null || cachedFormat != f || cachedShowDate != d) {
            val built = f.formatter(d)
            cachedFormat = f
            cachedShowDate = d
            cachedFormatter = built
            return built
        }
        return cached
    }

    companion object {
        @JvmField
        val ID: AxoIdentifier = AxoIdentifier.of("kronhud", "irltimehud")
    }
}
