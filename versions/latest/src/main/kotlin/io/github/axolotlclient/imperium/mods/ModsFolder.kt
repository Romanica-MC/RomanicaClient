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
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Resolves the profile's mods directory and opens it in the OS file manager (issue #234).
 *
 * Fabric Loader uses the `fabric.modsFolder` system property when set, else `<gameDir>/mods`
 * (FabricLoaderImpl.getModsDirectory0). Platforms without a known file manager command return
 * [Result.UNSUPPORTED]; process or directory failures return [Result.FAILED]. Callers turn a
 * non-[Result.OPENED] result into a toast and do nothing else. Never throws into the UI thread.
 */
object ModsFolder {
	const val MODS_FOLDER_PROPERTY = "fabric.modsFolder"

	enum class Result { OPENED, UNSUPPORTED, FAILED }

	/** The profile mods folder: `fabric.modsFolder` when set, else `gameDir/mods`. */
	@JvmStatic
	fun modsDir(gameDir: Path, property: String?): Path {
		if (!property.isNullOrBlank()) {
			try {
				return Paths.get(property)
			} catch (_: InvalidPathException) {
				// A malformed launcher property falls back to the profile default.
			}
		}
		return gameDir.resolve("mods")
	}

	/** The OS command that opens [dir] in the file manager, or null where unsupported. */
	@JvmStatic
	fun commandFor(os: OSUtil.OperatingSystem, dir: Path): List<String>? {
		val path = dir.toAbsolutePath().normalize().toString()
		return when (os) {
			OSUtil.OperatingSystem.WINDOWS -> listOf("explorer.exe", path)
			OSUtil.OperatingSystem.MAC -> listOf("open", path)
			OSUtil.OperatingSystem.LINUX -> listOf("xdg-open", path)
			OSUtil.OperatingSystem.OTHER -> null
		}
	}

	/**
	 * Ensures [dir] exists and starts the file manager for [os], without waiting for the
	 * process. [launch] and [ensureDir] are seams for tests; production uses ProcessBuilder
	 * with discarded streams and Files.createDirectories.
	 */
	@JvmStatic
	@JvmOverloads
	fun open(
		dir: Path,
		os: OSUtil.OperatingSystem = OSUtil.getOS(),
		launch: (List<String>) -> Unit = ::launchProcess,
		ensureDir: (Path) -> Unit = { Files.createDirectories(it) },
	): Result {
		val command = commandFor(os, dir) ?: return Result.UNSUPPORTED
		return try {
			ensureDir(dir)
			launch(command)
			Result.OPENED
		} catch (_: Exception) {
			Result.FAILED
		}
	}

	/** Runs [onFailure] with [dir] for anything other than [Result.OPENED]; returns [result]. */
	@JvmStatic
	fun notifyIfFailed(result: Result, dir: Path, onFailure: (Path) -> Unit): Result {
		if (result != Result.OPENED) onFailure(dir)
		return result
	}
}

private fun launchProcess(command: List<String>) {
	ProcessBuilder(command)
		.redirectOutput(ProcessBuilder.Redirect.DISCARD)
		.redirectError(ProcessBuilder.Redirect.DISCARD)
		.start()
}

/**
 * The one seam for opening the mods folder, like [io.github.axolotlclient.imperium.UrlOpener]:
 * a gametest can record what would have been opened without launching a real file manager.
 * Production code never reassigns [opener].
 */
object ModsFolderOpener {
	@Volatile
	@JvmStatic
	var opener: (Path) -> ModsFolder.Result = { dir -> ModsFolder.open(dir) }

	@JvmStatic
	fun open(dir: Path): ModsFolder.Result = opener(dir)
}
