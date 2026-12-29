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

package io.github.axolotlclient.imperium.menu

import io.github.axolotlclient.imperium.theme.ImperiumFonts
import net.minecraft.resources.Identifier

/**
 * Pure v3 settings-page metrics (issue #172): row height and the font used for
 * section headings. Kept free of Minecraft types so the readability guarantees
 * are unit-testable without launching the game.
 */
object V3SettingsLayout {
	/**
	 * Height of one v3 settings row in GUI pixels (spec: at least 20 at scale 2). Sourced from
	 * [MenuMetrics] so the readability floor is pinned by a unit test (#172, MenuMetricsTest);
	 * ImperiumMenuScreen binds its SETTINGS_ROW_H to this.
	 */
	const val ROW_H: Int = MenuMetrics.SETTINGS_ROW_HEIGHT_PX

	/** Font id section headings resolve through (semibold). */
	val SECTION_HEADING_FONT: Identifier = ImperiumFonts.BARLOW_SEMIBOLD
}
