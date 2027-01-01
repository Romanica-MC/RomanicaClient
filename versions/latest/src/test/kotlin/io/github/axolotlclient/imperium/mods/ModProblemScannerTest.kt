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
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class ModProblemScannerTest {

	@TempDir
	lateinit var tempDir: Path

	private val modsDir: Path
		get() = tempDir.resolve("mods")

	@Test
	fun missingOrEmptyDirectoryHasNoProblems() {
		assertTrue(ModProblemScanner.scan(tempDir.resolve("absent"), emptySet(), emptySet()).isEmpty())
		Files.createDirectories(modsDir)
		assertTrue(ModProblemScanner.scan(modsDir, emptySet(), emptySet()).isEmpty())
	}

	@Test
	fun loadedJarRootsAreSkipped() {
		val loadedJar = modsDir.resolve("loaded.jar")
		writeJar(loadedJar, mapOf("META-INF/neoforge.mods.toml" to "modLoader=\"javafml\""))
		val loadedFabric = modsDir.resolve("loadedfabric.jar")
		writeJar(loadedFabric, mapOf("fabric.mod.json" to fabricJson("loadedfabric", depends = """{"absent":"*"}""")))
		val roots = setOf(
			loadedJar.toAbsolutePath().normalize(),
			loadedFabric.toAbsolutePath().normalize(),
		)
		assertTrue(ModProblemScanner.scan(modsDir, roots, emptySet()).isEmpty())
	}

	@Test
	fun wrongLoaderJarsAreReported() {
		writeJar(modsDir.resolve("neoforge.jar"), mapOf("META-INF/neoforge.mods.toml" to "modLoader=\"javafml\""))
		writeJar(modsDir.resolve("quilt.jar"), mapOf("quilt.mod.json" to "{}"))
		writeJar(modsDir.resolve("plain.jar"), mapOf("readme.txt" to "not a Fabric mod"))
		val problems = ModProblemScanner.scan(modsDir, emptySet(), emptySet())
		assertEquals(
			listOf(
				ModProblem(ModProblem.Kind.WRONG_LOADER, "neoforge.jar"),
				ModProblem(ModProblem.Kind.WRONG_LOADER, "plain.jar"),
				ModProblem(ModProblem.Kind.WRONG_LOADER, "quilt.jar"),
			),
			problems,
		)
	}

	@Test
	fun missingDependencyIsReportedAndPlatformIdsAreSatisfied() {
		writeJar(modsDir.resolve("a.jar"), mapOf("fabric.mod.json" to fabricJson("a", depends = """{"b":"*","minecraft":"*","fabricloader":"*"}""")))
		val problems = ModProblemScanner.scan(modsDir, emptySet(), emptySet())
		assertEquals(
			listOf(ModProblem(ModProblem.Kind.MISSING_DEPENDENCY, "a.jar", modId = "a", missingId = "b")),
			problems,
		)
	}

	@Test
	fun missingDependenciesAreSatisfiedByLoadedIdsOrOtherFolderJarsOrProvides() {
		writeJar(modsDir.resolve("a.jar"), mapOf("fabric.mod.json" to fabricJson("a", depends = """{"b":"*"}""")))
		assertTrue(ModProblemScanner.scan(modsDir, emptySet(), setOf("b")).isEmpty())

		writeJar(modsDir.resolve("b.jar"), mapOf("fabric.mod.json" to fabricJson("b")))
		assertTrue(ModProblemScanner.scan(modsDir, emptySet(), emptySet()).isEmpty())

		Files.delete(modsDir.resolve("b.jar"))
		writeJar(modsDir.resolve("provider.jar"), mapOf("fabric.mod.json" to fabricJson("provider", provides = """["b"]""")))
		assertTrue(ModProblemScanner.scan(modsDir, emptySet(), emptySet()).isEmpty())
	}

	@Test
	fun eachMissingDependencyIsCounted() {
		writeJar(modsDir.resolve("a.jar"), mapOf("fabric.mod.json" to fabricJson("a", depends = """{"b":"*","c":">=1"}""")))
		val problems = ModProblemScanner.scan(modsDir, emptySet(), emptySet())
		assertEquals(2, problems.size)
		assertEquals(setOf("b", "c"), problems.map { it.missingId }.toSet())
		assertTrue(problems.all { it.kind == ModProblem.Kind.MISSING_DEPENDENCY && it.file == "a.jar" && it.modId == "a" })
	}

	@Test
	fun unreadableAndMalformedJarsAreInvalidAndDoNotStopTheScan() {
		Files.createDirectories(modsDir)
		Files.write(modsDir.resolve("broken.jar"), byteArrayOf(1, 2, 3, 4))
		writeJar(modsDir.resolve("badjson.jar"), mapOf("fabric.mod.json" to "{"))
		writeJar(modsDir.resolve("badid.jar"), mapOf("fabric.mod.json" to """{"schemaVersion":1}"""))
		writeJar(modsDir.resolve("baddepends.jar"), mapOf("fabric.mod.json" to """{"schemaVersion":1,"id":"baddepends","depends":"nope"}"""))
		writeJar(modsDir.resolve("badprovides.jar"), mapOf("fabric.mod.json" to """{"schemaVersion":1,"id":"badprovides","provides":"nope"}"""))
		writeJar(modsDir.resolve("ok.jar"), mapOf("fabric.mod.json" to fabricJson("ok")))

		val problems = ModProblemScanner.scan(modsDir, emptySet(), emptySet())
		assertEquals(
			listOf("baddepends.jar", "badid.jar", "badjson.jar", "badprovides.jar", "broken.jar"),
			problems.map { it.file },
		)
		assertTrue(problems.all { it.kind == ModProblem.Kind.INVALID })
	}

	@Test
	fun disabledFilesDirectoriesAndSubdirectoriesAreIgnored() {
		writeJar(modsDir.resolve("off.jar.disabled"), mapOf("fabric.mod.json" to fabricJson("off", depends = """{"missing":"*"}""")))
		writeJar(modsDir.resolve("sub").resolve("nested.jar"), mapOf("fabric.mod.json" to fabricJson("nested", depends = """{"missing":"*"}""")))
		Files.createDirectories(modsDir.resolve("folder.jar"))
		Files.writeString(modsDir.resolve("notes.txt"), "not a jar")
		assertTrue(ModProblemScanner.scan(modsDir, emptySet(), emptySet()).isEmpty())
	}

	@Test
	fun validateDropAcceptsValidFabricJarWithSatisfiedDependencies() {
		val jar = modsDir.resolve("addon.jar")
		writeJar(
			jar,
			mapOf(
				"fabric.mod.json" to fabricJson(
					"addon",
					depends = """{"minecraft":"*","fabricloader":"*","loadeddep":"*","siblingdep":"*"}""",
				),
			),
		)

		assertNull(ModProblemScanner.validateDrop(jar, setOf("loadeddep"), setOf("siblingdep")))
	}

	@Test
	fun validateDropReportsWrongLoaderJar() {
		val jar = modsDir.resolve("neoforge.jar")
		writeJar(jar, mapOf("META-INF/neoforge.mods.toml" to "modLoader=\"javafml\""))

		assertEquals(
			ModProblem(ModProblem.Kind.WRONG_LOADER, "neoforge.jar"),
			ModProblemScanner.validateDrop(jar, emptySet(), emptySet()),
		)
	}

	@Test
	fun validateDropReportsMissingDependency() {
		val jar = modsDir.resolve("needsdep.jar")
		writeJar(jar, mapOf("fabric.mod.json" to fabricJson("needsdep", depends = """{"missingdep":"*"}""")))

		assertEquals(
			ModProblem(ModProblem.Kind.MISSING_DEPENDENCY, "needsdep.jar", modId = "needsdep", missingId = "missingdep"),
			ModProblemScanner.validateDrop(jar, emptySet(), emptySet()),
		)
	}

	@Test
	fun validateDropReportsInvalidJar() {
		val jar = modsDir.resolve("broken.jar")
		Files.createDirectories(modsDir)
		Files.write(jar, byteArrayOf(1, 2, 3, 4))

		assertEquals(
			ModProblem(ModProblem.Kind.INVALID, "broken.jar"),
			ModProblemScanner.validateDrop(jar, emptySet(), emptySet()),
		)
	}

	private fun fabricJson(id: String, depends: String = "{}", provides: String = "[]") =
		"""{"schemaVersion":1,"id":"$id","version":"1.0.0","depends":$depends,"provides":$provides}"""

	private fun writeJar(file: Path, entries: Map<String, String>) {
		Files.createDirectories(file.parent)
		ZipOutputStream(Files.newOutputStream(file)).use { zip ->
			for ((name, content) in entries) {
				zip.putNextEntry(ZipEntry(name))
				zip.write(content.toByteArray(Charsets.UTF_8))
				zip.closeEntry()
			}
		}
	}
}
