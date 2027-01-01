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

package io.github.axolotlclient.imperium.mods

import io.github.axolotlclient.util.OSUtil
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ModsFolderTest {

	@TempDir
	lateinit var tempDir: Path

	@Test
	fun modsDirUsesFabricFolderPropertyWhenSet() {
		val custom = tempDir.resolve("custom-mods")
		assertEquals(custom, ModsFolder.modsDir(tempDir, custom.toString()))
	}

	@Test
	fun modsDirFallsBackToGameDirMods() {
		assertEquals(tempDir.resolve("mods"), ModsFolder.modsDir(tempDir, null))
		assertEquals(tempDir.resolve("mods"), ModsFolder.modsDir(tempDir, ""))
		assertEquals(tempDir.resolve("mods"), ModsFolder.modsDir(tempDir, "   "))
	}

	@Test
	fun windowsCommandUsesExplorerWithAbsolutePath() {
		val dir = tempDir.resolve("mods")
		assertEquals(
			listOf("explorer.exe", dir.toAbsolutePath().normalize().toString()),
			ModsFolder.commandFor(OSUtil.OperatingSystem.WINDOWS, dir),
		)
	}

	@Test
	fun macAndLinuxCommandsUseOpenAndXdgOpen() {
		val dir = tempDir.resolve("mods")
		val path = dir.toAbsolutePath().normalize().toString()
		assertEquals(listOf("open", path), ModsFolder.commandFor(OSUtil.OperatingSystem.MAC, dir))
		assertEquals(listOf("xdg-open", path), ModsFolder.commandFor(OSUtil.OperatingSystem.LINUX, dir))
	}

	@Test
	fun unsupportedOsDoesNotLaunchOrCreateDirectory() {
		val dir = tempDir.resolve("mods")
		var launched = false
		var ensured = false
		val result = ModsFolder.open(
			dir,
			OSUtil.OperatingSystem.OTHER,
			launch = { launched = true },
			ensureDir = { ensured = true },
		)
		assertEquals(ModsFolder.Result.UNSUPPORTED, result)
		assertFalse(launched)
		assertFalse(ensured)
		assertFalse(Files.exists(dir))
	}

	@Test
	fun windowsOpenCreatesMissingDirectoryAndLaunchesExplorer() {
		val dir = tempDir.resolve("mods")
		assertFalse(Files.exists(dir))
		val launched = ArrayList<List<String>>()
		val result = ModsFolder.open(dir, OSUtil.OperatingSystem.WINDOWS, launch = { launched.add(it) })
		assertEquals(ModsFolder.Result.OPENED, result)
		assertTrue(Files.isDirectory(dir))
		assertEquals(1, launched.size)
		assertEquals(
			listOf("explorer.exe", dir.toAbsolutePath().normalize().toString()),
			launched[0],
		)
	}

	@Test
	fun launchFailureReturnsFailedWithoutThrowing() {
		val dir = tempDir.resolve("mods")
		val result = ModsFolder.open(
			dir,
			OSUtil.OperatingSystem.WINDOWS,
			launch = { throw IOException("no explorer") },
		)
		assertEquals(ModsFolder.Result.FAILED, result)
	}

	@Test
	fun ensureDirectoryFailureDoesNotLaunch() {
		val dir = tempDir.resolve("mods")
		var launched = false
		val result = ModsFolder.open(
			dir,
			OSUtil.OperatingSystem.LINUX,
			launch = { launched = true },
			ensureDir = { throw IOException("denied") },
		)
		assertEquals(ModsFolder.Result.FAILED, result)
		assertFalse(launched)
	}

	@Test
	fun notifyIfFailedReportsOnlyFailures() {
		val dir = tempDir.resolve("mods")
		for (result in ModsFolder.Result.entries) {
			var calls = 0
			val returned = ModsFolder.notifyIfFailed(result, dir) { calls++ }
			assertEquals(result, returned)
			assertEquals(if (result == ModsFolder.Result.OPENED) 0 else 1, calls, "result=$result")
		}
	}

	@Test
	fun openerSeamReceivesTheModsDirectory() {
		val original = ModsFolderOpener.opener
		try {
			val captured = ArrayList<Path>()
			ModsFolderOpener.opener = { dir ->
				captured.add(dir)
				ModsFolder.Result.OPENED
			}
			val dir = tempDir.resolve("mods")
			assertEquals(ModsFolder.Result.OPENED, ModsFolderOpener.open(dir))
			assertEquals(listOf(dir), captured)
		} finally {
			ModsFolderOpener.opener = original
		}
	}
}
