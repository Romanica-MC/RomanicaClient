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

package io.github.axolotlclient.config.migration

import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import kotlin.io.path.deleteIfExists

/**
 * Stage B (#207): copy legacy config directories into the new Romanica config location
 * on first run so existing installs keep their settings, profiles and waypoints.
 *
 * Copy (not move) and never overwrite an existing target directory.
 */
object ConfigDirMigration {

    enum class Result {
        NO_OP_TARGET_EXISTS,
        NO_OP_NO_LEGACY,
        MIGRATED,
        FAILED,
    }

    @JvmStatic
    fun migrateIfNeeded(configRoot: Path, targetDirName: String, legacyDirNames: List<String>): Result {
        val target = configRoot.resolve(targetDirName)
        if (Files.exists(target)) {
            return Result.NO_OP_TARGET_EXISTS
        }

        val legacy = legacyDirNames
            .map { configRoot.resolve(it) }
            .firstOrNull { Files.isDirectory(it) }
            ?: return Result.NO_OP_NO_LEGACY

        return try {
            copyTree(legacy, target)
            Result.MIGRATED
        } catch (_: IOException) {
            try {
                deleteTree(target)
            } catch (_: IOException) {
                // best-effort cleanup; legacy dir is left intact
            }
            Result.FAILED
        }
    }

    @JvmStatic
    @Throws(IOException::class)
    fun copyTree(source: Path, target: Path) {
        Files.walkFileTree(source, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                Files.createDirectories(target.resolve(source.relativize(dir).toString()))
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                val dest = target.resolve(source.relativize(file).toString())
                Files.createDirectories(dest.parent)
                if (!Files.exists(dest)) {
                    Files.copy(file, dest, StandardCopyOption.COPY_ATTRIBUTES)
                }
                return FileVisitResult.CONTINUE
            }
        })
    }

    @JvmStatic
    @Throws(IOException::class)
    fun deleteTree(root: Path) {
        if (!Files.exists(root)) return
        Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                file.deleteIfExists()
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                if (exc != null) throw exc
                dir.deleteIfExists()
                return FileVisitResult.CONTINUE
            }
        })
    }
}
