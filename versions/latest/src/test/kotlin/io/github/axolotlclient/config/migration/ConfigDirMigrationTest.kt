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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Stage B (#207): legacy Imperium config must be carried over to the new Romanica
 * config directory on first run, without overwriting an existing target.
 */
class ConfigDirMigrationTest {

	@TempDir
	lateinit var configRoot: Path

	@Test
	fun copiesLegacyImperiumConfigToNewLocation() {
		val legacy = configRoot.resolve("imperiumclient")
		Files.createDirectories(legacy.resolve("profiles").resolve("abc"))
		Files.writeString(legacy.resolve("axolotlclient.json"), "{\"configVersion\":11}")
		Files.writeString(legacy.resolve("profiles").resolve("profiles.json"), "{\"current\":\"abc\"}")
		Files.writeString(legacy.resolve("profiles").resolve("abc").resolve("axolotlclient.json"), "{\"waypoints\":[]}")

		val result = ConfigDirMigration.migrateIfNeeded(configRoot, "romanicaclient", listOf("imperiumclient"))

		assertEquals(ConfigDirMigration.Result.MIGRATED, result)
		val target = configRoot.resolve("romanicaclient")
		assertTrue(Files.isDirectory(target))
		assertEquals("{\"configVersion\":11}", Files.readString(target.resolve("axolotlclient.json")))
		assertEquals("{\"current\":\"abc\"}", Files.readString(target.resolve("profiles").resolve("profiles.json")))
		assertEquals(
			"{\"waypoints\":[]}",
			Files.readString(target.resolve("profiles").resolve("abc").resolve("axolotlclient.json")),
			"nested profile/waypoint data must be preserved",
		)
		// Copy, not move: legacy dir is left intact for downgrade/compat safety.
		assertTrue(Files.isDirectory(legacy), "legacy config dir must be left intact")
		assertEquals("{\"configVersion\":11}", Files.readString(legacy.resolve("axolotlclient.json")))
	}

	@Test
	fun doesNotOverwriteExistingTarget() {
		val legacy = configRoot.resolve("imperiumclient")
		Files.createDirectories(legacy)
		Files.writeString(legacy.resolve("axolotlclient.json"), "{\"old\":true}")

		val target = configRoot.resolve("romanicaclient")
		Files.createDirectories(target)
		Files.writeString(target.resolve("axolotlclient.json"), "{\"new\":true}")

		val result = ConfigDirMigration.migrateIfNeeded(configRoot, "romanicaclient", listOf("imperiumclient"))

		assertEquals(ConfigDirMigration.Result.NO_OP_TARGET_EXISTS, result)
		assertEquals("{\"new\":true}", Files.readString(target.resolve("axolotlclient.json")), "existing target must not be overwritten")
	}

	@Test
	fun noOpWhenNoLegacyDirExists() {
		val result = ConfigDirMigration.migrateIfNeeded(configRoot, "romanicaclient", listOf("imperiumclient"))

		assertEquals(ConfigDirMigration.Result.NO_OP_NO_LEGACY, result)
		assertFalse(Files.exists(configRoot.resolve("romanicaclient")))
	}

	@Test
	fun usesFirstExistingLegacyDir() {
		val second = configRoot.resolve("oldclient")
		Files.createDirectories(second)
		Files.writeString(second.resolve("axolotlclient.json"), "{\"from\":\"second\"}")

		val result = ConfigDirMigration.migrateIfNeeded(configRoot, "romanicaclient", listOf("imperiumclient", "oldclient"))

		assertEquals(ConfigDirMigration.Result.MIGRATED, result)
		assertEquals("{\"from\":\"second\"}", Files.readString(configRoot.resolve("romanicaclient").resolve("axolotlclient.json")))
	}
}
