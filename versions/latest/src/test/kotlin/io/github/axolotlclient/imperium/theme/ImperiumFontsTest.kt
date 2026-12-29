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

package io.github.axolotlclient.imperium.theme

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientConfigCommon.UiFont
import net.minecraft.network.chat.FontDescription
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Issue #172: headings must resolve through the semibold (Barlow SemiBold) font,
 * and only when the "UI font: Minecraft" option is off; the font read is stubbed
 * because a plain unit test has no config instance.
 */
class ImperiumFontsTest {

	@AfterEach
	fun restoreProbe() {
		ImperiumFonts.uiFontProbe = { AxolotlClient.config().menuUiFont.get() == UiFont.MINECRAFT }
	}

	@Test
	fun semiboldResolvesThroughBarlowSemibold() {
		ImperiumFonts.uiFontProbe = { false }
		val font = ImperiumFonts.semibold("Heading").style.font
		assertEquals(FontDescription.Resource(ImperiumFonts.BARLOW_SEMIBOLD), font)
	}

	@Test
	fun labelResolvesThroughBarlowRegular() {
		ImperiumFonts.uiFontProbe = { false }
		val font = ImperiumFonts.label("Body").style.font
		assertEquals(FontDescription.Resource(ImperiumFonts.BARLOW), font)
	}

	@Test
	fun minecraftFontOptionRemovesTheFontOverride() {
		ImperiumFonts.uiFontProbe = { true }
		// With the option on, semibold and label resolve the same (default) font.
		assertEquals(ImperiumFonts.label("Body").style.font, ImperiumFonts.semibold("Heading").style.font)
	}
}
