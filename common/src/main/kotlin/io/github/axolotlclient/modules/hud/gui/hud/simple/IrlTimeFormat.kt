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

package io.github.axolotlclient.modules.hud.gui.hud.simple

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale

enum class IrlTimeFormat(private val pattern: String) {
	H24("HH:mm"),
	H12("hh:mm a"),
	H12_SECONDS("hh:mm:ss a"),
	H24_SECONDS("HH:mm:ss");

	fun formatter(showDate: Boolean): DateTimeFormatter {
		val datePattern = if (showDate) "dd/MM/yyyy " else ""
		return DateTimeFormatter.ofPattern(datePattern + pattern, Locale.ROOT)
	}

	fun format(showDate: Boolean, time: TemporalAccessor): String = formatter(showDate).format(time)

	override fun toString(): String = "irltimehud.format." + name.lowercase(Locale.ROOT)

	companion object {
		@JvmStatic
		fun formatTime(format: IrlTimeFormat, showDate: Boolean, time: LocalDateTime): String =
			format.format(showDate, time)
	}
}
