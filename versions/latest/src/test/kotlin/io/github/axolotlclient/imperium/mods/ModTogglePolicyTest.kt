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

import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ModTogglePolicyTest {

	@TempDir
	lateinit var temp: Path

	private fun gameDir(): Path = temp.resolve("game").also { it.createDirectories() }

	private fun modsDir(gameDir: Path): Path = ModTogglePolicy.modsDir(gameDir).also { it.createDirectories() }

	private fun disabledDir(gameDir: Path): Path = ModTogglePolicy.disabledModsDir(gameDir).also { it.createDirectories() }

	private fun jar(dir: Path, name: String): Path = dir.resolve(name).also { Files.writeString(it, "jar") }

	@Test
	fun protectedIdsCoverClientAndInfrastructure() {
		val protected = listOf(
			"minecraft", "java", "fabricloader",
			"imperiumclient", "axolotlclient", "axolotlclient-common", "axolotlclientconfig",
			"fabric-api", "fabric-language-kotlin", "fabric-resource-loader-v0",
			"mixinextras", "mixinextras.fabric",
		)
		for (id in protected) {
			assertTrue(ModTogglePolicy.isProtectedId(id), "$id should be protected")
		}
	}

	@Test
	fun normalThirdPartyModsAreNotProtected() {
		for (id in listOf("sodium", "litematica", "replaymod", "iris", "modmenu")) {
			assertFalse(ModTogglePolicy.isProtectedId(id), "$id should not be protected")
		}
	}

	@Test
	fun toggleableOnlyForManagedNonBuiltinNonProtectedJar() {
		val gameDir = gameDir()
		val mods = modsDir(gameDir)
		val modJar = jar(mods, "sodium.jar")

		assertTrue(ModTogglePolicy.isToggleable("sodium", builtin = false, originJar = modJar, gameDir = gameDir))
		assertFalse(ModTogglePolicy.isToggleable("sodium", builtin = true, originJar = modJar, gameDir = gameDir))
		assertFalse(ModTogglePolicy.isToggleable("imperiumclient", builtin = false, originJar = modJar, gameDir = gameDir))
		assertFalse(ModTogglePolicy.isToggleable("minecraft", builtin = true, originJar = modJar, gameDir = gameDir))
		assertFalse(ModTogglePolicy.isToggleable("sodium", builtin = false, originJar = null, gameDir = gameDir))

		val outside = jar(temp.resolve("elsewhere").also { it.createDirectories() }, "sodium.jar")
		assertFalse(ModTogglePolicy.isToggleable("sodium", builtin = false, originJar = outside, gameDir = gameDir))
	}

	@Test
	fun enablingDisabledJarMovesItToModsDir() {
		val gameDir = gameDir()
		modsDir(gameDir)
		val disabled = disabledDir(gameDir)
		val source = jar(disabled, "litematica.jar")

		val result = ModTogglePolicy.moveJar(source, enable = true, gameDir = gameDir)

		assertTrue(result is ModTogglePolicy.MoveResult.Moved)
		val moved = (result as ModTogglePolicy.MoveResult.Moved).path
		assertEquals(modsDir(gameDir).resolve("litematica.jar").toAbsolutePath().normalize(), moved)
		assertTrue(moved.exists())
		assertFalse(source.exists())
	}

	@Test
	fun disablingEnabledJarMovesItToDisabledDir() {
		val gameDir = gameDir()
		val mods = modsDir(gameDir)
		disabledDir(gameDir)
		val source = jar(mods, "replaymod.jar")

		val result = ModTogglePolicy.moveJar(source, enable = false, gameDir = gameDir)

		assertTrue(result is ModTogglePolicy.MoveResult.Moved)
		val moved = (result as ModTogglePolicy.MoveResult.Moved).path
		assertEquals(disabledDir(gameDir).resolve("replaymod.jar").toAbsolutePath().normalize(), moved)
		assertTrue(moved.exists())
		assertFalse(source.exists())
	}

	@Test
	fun moveRefusesConflictMissingAndUnsafeTargets() {
		val gameDir = gameDir()
		val mods = modsDir(gameDir)
		val disabled = disabledDir(gameDir)
		val source = jar(mods, "sodium.jar")
		jar(disabled, "sodium.jar") // conflict

		val conflict = ModTogglePolicy.moveJar(source, enable = false, gameDir = gameDir)
		assertTrue(conflict is ModTogglePolicy.MoveResult.Conflict)
		assertTrue(source.exists(), "source jar must not be removed on conflict")

		val missing = ModTogglePolicy.moveJar(mods.resolve("nope.jar"), enable = false, gameDir = gameDir)
		assertTrue(missing is ModTogglePolicy.MoveResult.Missing)

		val outside = jar(temp.resolve("other").also { it.createDirectories() }, "other.jar")
		val unsafe = ModTogglePolicy.moveJar(outside, enable = false, gameDir = gameDir)
		assertTrue(unsafe is ModTogglePolicy.MoveResult.Unsafe)
		assertTrue(outside.exists(), "unsafe source must not be moved")
	}

	@Test
	fun pendingMovesPersistAndRoundTrip() {
		val gameDir = gameDir()
		disabledDir(gameDir)

		ModTogglePolicy.addPendingMove(gameDir, "sodium.jar", enable = false)
		ModTogglePolicy.addPendingMove(gameDir, "litematica.jar", enable = true)

		val moves = ModTogglePolicy.readPendingMoves(gameDir)
		assertEquals(2, moves.size)
		assertEquals(ModTogglePolicy.PendingMove("sodium.jar", false), moves[0])
		assertEquals(ModTogglePolicy.PendingMove("litematica.jar", true), moves[1])

		ModTogglePolicy.removePendingMove(gameDir, "sodium.jar")
		val after = ModTogglePolicy.readPendingMoves(gameDir)
		assertEquals(listOf(ModTogglePolicy.PendingMove("litematica.jar", true)), after)
	}

	@Test
	fun schedulePostExitMoveRejectsUnsafePath() {
		val gameDir = gameDir()
		modsDir(gameDir)
		disabledDir(gameDir)
		val outside = jar(temp.resolve("outside").also { it.createDirectories() }, "bad.jar")

		val scheduled = ModTogglePolicy.schedulePostExitMove(outside, enable = false, gameDir = gameDir)

		assertFalse(scheduled)
		assertTrue(outside.exists(), "unsafe file must not be touched")
	}

	@Test
	fun lockedJarMoveDoesNotCorruptSourceAndPersistsPendingIntent() {
		val gameDir = gameDir()
		val mods = modsDir(gameDir)
		disabledDir(gameDir)
		val source = jar(mods, "locked.jar")
		val original = Files.readAllBytes(source)

		RandomAccessFile(source.toFile(), "rw").use { raf ->
			// Hold the file open so the move fails on Windows (locked jar case).
			raf.fd.sync()
			val result = ModTogglePolicy.moveJar(source, enable = false, gameDir = gameDir)

			// On Windows this is Failed (locked). On some platforms rename of an open file may succeed.
			// Either way the jar must not be corrupted.
			when (result) {
				is ModTogglePolicy.MoveResult.Failed -> {
					assertTrue(source.exists(), "locked source jar must remain in place")
					assertEquals(original.toList(), Files.readAllBytes(source).toList(), "locked source jar must not be corrupted")
					ModTogglePolicy.addPendingMove(gameDir, source.fileName.toString(), enable = false)
					val pending = ModTogglePolicy.readPendingMoves(gameDir)
					assertTrue(pending.any { it.jarName == "locked.jar" && !it.enable }, "pending disable must be persisted")
				}
				is ModTogglePolicy.MoveResult.Moved -> {
					assertTrue(result.path.exists(), "moved jar must exist")
					assertEquals(original.toList(), Files.readAllBytes(result.path).toList(), "moved jar content must be intact")
				}
				else -> {
					// Acceptable only if the platform reported a non-destructive outcome; jar must still be intact.
					val bytes = if (source.exists()) Files.readAllBytes(source) else Files.readAllBytes(disabledDir(gameDir).resolve("locked.jar"))
					assertEquals(original.toList(), bytes.toList(), "jar content must be intact")
				}
			}
		}
	}
}
