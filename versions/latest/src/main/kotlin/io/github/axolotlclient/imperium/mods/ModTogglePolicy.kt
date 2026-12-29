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

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

/**
 * Policy and file operations for the Mods screen toggle (issue #233).
 *
 * "Runtime toggle" means the user flips the toggle now and the target state is persisted now;
 * Fabric cannot hot-unload mods, so the actual load/unload happens on next restart. The jar is
 * moved between {@code mods/} and {@code mods-disabled/} (sibling dirs under the game dir) so
 * Fabric Loader ignores disabled jars on the next launch.
 */
object ModTogglePolicy {
    val PROTECTED_IDS: Set<String> = setOf(
        "minecraft",
        "java",
        "fabricloader",
        "imperiumclient",
        "axolotlclient",
        "axolotlclient-common",
        "axolotlclientconfig",
        "fabric-api",
        "fabric-language-kotlin",
    )

    fun isProtectedId(modId: String): Boolean {
        val id = modId.lowercase()
        return id in PROTECTED_IDS || id.startsWith("mixinextras") || id.startsWith("fabric-")
    }

    /** A mod is toggleable only when it is a real, managed jar and not a protected/builtin mod. */
    fun isToggleable(modId: String, builtin: Boolean, originJar: Path?, gameDir: Path): Boolean {
        if (builtin || isProtectedId(modId)) return false
        val jar = originJar ?: return false
        return isManagedJar(jar, gameDir)
    }

    fun modsDir(gameDir: Path): Path = gameDir.resolve("mods")

    fun disabledModsDir(gameDir: Path): Path = gameDir.resolve("mods-disabled")

    /**
     * A jar we manage: a top-level .jar file inside {@code mods/} or {@code mods-disabled/}.
     * Nested jars and jars outside these two dirs are never touched.
     */
    fun isManagedJar(jar: Path, gameDir: Path): Boolean {
        val normalized = jar.toAbsolutePath().normalize()
        if (!normalized.isRegularFile()) return false
        val name = normalized.name.lowercase()
        if (!name.endsWith(".jar")) return false
        val mods = modsDir(gameDir).toAbsolutePath().normalize()
        val disabled = disabledModsDir(gameDir).toAbsolutePath().normalize()
        val parent = normalized.parent ?: return false
        return parent == mods || parent == disabled
    }

    fun isInDisabledDir(jar: Path, gameDir: Path): Boolean {
        val normalized = jar.toAbsolutePath().normalize()
        val disabled = disabledModsDir(gameDir).toAbsolutePath().normalize()
        return normalized.parent == disabled
    }

    fun targetJarPath(jar: Path, gameDir: Path, enable: Boolean): Path {
        val normalized = jar.toAbsolutePath().normalize()
        val targetDir = if (enable) modsDir(gameDir) else disabledModsDir(gameDir)
        return targetDir.resolve(normalized.name).toAbsolutePath().normalize()
    }

    fun isSafeTarget(target: Path, gameDir: Path): Boolean {
        val normalized = target.toAbsolutePath().normalize()
        val mods = modsDir(gameDir).toAbsolutePath().normalize()
        val disabled = disabledModsDir(gameDir).toAbsolutePath().normalize()
        val parent = normalized.parent ?: return false
        return parent == mods || parent == disabled
    }

    /**
     * Move [source] into the enabled/disabled mods dir. Never moves outside the two managed dirs
     * and never overwrites an existing file.
     */
    fun moveJar(source: Path, enable: Boolean, gameDir: Path): MoveResult {
        val src = source.toAbsolutePath().normalize()
        if (!Files.exists(src)) return MoveResult.Missing
        if (!isManagedJar(src, gameDir)) return MoveResult.Unsafe
        val target = targetJarPath(src, gameDir, enable)
        if (src == target) return MoveResult.AlreadyThere(target)
        if (!isSafeTarget(target, gameDir)) return MoveResult.Unsafe
        return try {
            Files.createDirectories(target.parent)
            if (Files.exists(target)) return MoveResult.Conflict(target)
            Files.move(src, target, StandardCopyOption.ATOMIC_MOVE)
            MoveResult.Moved(target)
        } catch (_: Throwable) {
            try {
                if (Files.exists(target)) return MoveResult.Conflict(target)
                Files.move(src, target)
                MoveResult.Moved(target)
            } catch (t: Throwable) {
                MoveResult.Failed(t)
            }
        }
    }

    /**
     * Best-effort fallback for Windows locked jars: schedule the move to happen after this JVM exits.
     * Only moves between the two managed dirs.
     */
    fun schedulePostExitMove(source: Path, enable: Boolean, gameDir: Path): Boolean {
        val src = source.toAbsolutePath().normalize()
        if (!Files.exists(src) || !isManagedJar(src, gameDir)) return false
        val dst = targetJarPath(src, gameDir, enable)
        if (src == dst) return true
        if (!isSafeTarget(dst, gameDir)) return false
        return try {
            Files.createDirectories(dst.parent)
            if (Files.exists(dst)) return false
            val pid = ProcessHandle.current().pid()
            val isWindows = System.getProperty("os.name", "").lowercase().contains("windows")
            if (isWindows) {
                val script = Files.createTempFile("imperium-mod-move-", ".cmd")
                val content = buildString {
                    append("@echo off\r\n")
                    append(":wait\r\n")
                    append("tasklist /FI \"PID eq ").append(pid).append("\" /NH 2>nul | find /I \"").append(pid).append("\" >nul\r\n")
                    append("if not errorlevel 1 (\r\n")
                    append("  ping -n 2 127.0.0.1 >nul\r\n")
                    append("  goto wait\r\n")
                    append(")\r\n")
                    append("if not exist \"").append(dst).append("\" move /Y \"").append(src).append("\" \"").append(dst).append("\" >nul\r\n")
                    append("del \"%~f0\" >nul 2>nul\r\n")
                }
                Files.writeString(script, content)
                val pb = ProcessBuilder("cmd", "/c", "start", "\"\"", "/b", "cmd", "/c", script.toString())
                pb.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD)
                pb.start()
            } else {
                val script = Files.createTempFile("imperium-mod-move-", ".sh")
                val qSrc = src.toString().replace("'", "'\\''")
                val qDst = dst.toString().replace("'", "'\\''")
                val qScript = script.toString().replace("'", "'\\''")
                val content = buildString {
                    append("#!/bin/sh\n")
                    append("while kill -0 ").append(pid).append(" 2>/dev/null; do sleep 1; done\n")
                    append("if [ ! -e '").append(qDst).append("' ]; then mv -f -- '").append(qSrc).append("' '").append(qDst).append("'; fi\n")
                    append("rm -f -- '").append(qScript).append("'\n")
                }
                Files.writeString(script, content)
                script.toFile().setExecutable(true)
                val pb = ProcessBuilder("sh", script.toString())
                pb.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD)
                pb.start()
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun pendingFile(gameDir: Path): Path =
        disabledModsDir(gameDir).toAbsolutePath().normalize().resolve(".pending-mod-toggles")

    /** Read pending post-exit moves as (jarName, enable) pairs. */
    fun readPendingMoves(gameDir: Path): List<PendingMove> {
        val file = pendingFile(gameDir)
        if (!Files.isRegularFile(file)) return emptyList()
        return try {
            Files.readAllLines(file).mapNotNull { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) return@mapNotNull null
                val sep = trimmed.indexOf('\t')
                if (sep <= 0) return@mapNotNull null
                val action = trimmed.substring(0, sep)
                val name = trimmed.substring(sep + 1).trim()
                if (name.isEmpty() || name.contains('/') || name.contains('\\') || name.contains("..")) return@mapNotNull null
                when (action) {
                    "disable" -> PendingMove(name, enable = false)
                    "enable" -> PendingMove(name, enable = true)
                    else -> null
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun writePendingMoves(gameDir: Path, moves: List<PendingMove>) {
        val file = pendingFile(gameDir)
        try {
            Files.createDirectories(file.parent)
            if (moves.isEmpty()) {
                Files.deleteIfExists(file)
                return
            }
            val text = buildString {
                for (m in moves) {
                    append(if (m.enable) "enable" else "disable")
                    append('\t')
                    append(m.jarName)
                    append('\n')
                }
            }
            Files.writeString(file, text)
        } catch (_: Throwable) {
            // Best-effort; the toggle state is still reflected in memory for this session.
        }
    }

    fun addPendingMove(gameDir: Path, jarName: String, enable: Boolean) {
        val current = readPendingMoves(gameDir).filterNot { it.jarName == jarName }
        writePendingMoves(gameDir, current + PendingMove(jarName, enable))
    }

    fun removePendingMove(gameDir: Path, jarName: String) {
        val current = readPendingMoves(gameDir)
        val next = current.filterNot { it.jarName == jarName }
        if (next.size != current.size) writePendingMoves(gameDir, next)
    }

    data class PendingMove(val jarName: String, val enable: Boolean)

    sealed class MoveResult {
        data class Moved(val path: Path) : MoveResult()
        data class AlreadyThere(val path: Path) : MoveResult()
        data class Conflict(val path: Path) : MoveResult()
        data class Failed(val error: Throwable) : MoveResult()
        data object Missing : MoveResult()
        data object Unsafe : MoveResult()
    }
}
