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

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * Acceptance pins for issue #211: the v4 shell draws its widget colours from [ImperiumTheme]
 * tokens (no raw ARGB literals in the re-skinned screens), and no pixel-glyph patterns remain.
 */
class ShellTokenSourceTest {

	private fun shellSource(relative: String): String =
		Files.readString(Path.of("src/main/kotlin/io/github/axolotlclient/imperium/$relative"))

	private fun rawArgbLiterals(source: String): List<String> =
		Regex("""0x[0-9A-Fa-f]{6,8}""").findAll(source).map { it.value }.toList()

	@Test
	fun macrosScreenUsesThemeTokensForWidgetColours() {
		val literals = rawArgbLiterals(shellSource("macros/MacrosScreen.kt"))
		assertTrue(
			literals.isEmpty(),
			"MacrosScreen must take widget colours from ImperiumTheme tokens, found ${literals}"
		)
	}

	@Test
	fun colorPickerPresetsUseThemeTokens() {
		val literals = rawArgbLiterals(shellSource("menu/ImperiumColorPickerScreen.kt"))
		assertTrue(
			literals.isEmpty(),
			"ImperiumColorPickerScreen presets must come from ThemeTokens, found ${literals}"
		)
	}

	@Test
	fun noPixelGlyphPatternsRemainInShellSources() {
		val root = Path.of("src/main/kotlin/io/github/axolotlclient/imperium")
		val offenders = ArrayList<String>()
		Files.walk(root).use { paths ->
			paths.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".kt") }.forEach { file ->
				if (Files.readString(file).contains("GLYPH_")) {
					offenders.add(file.toString())
				}
			}
		}
		assertTrue(
			offenders.isEmpty(),
			"pixel-glyph patterns must not remain in the shell: ${offenders}"
		)
	}
}
