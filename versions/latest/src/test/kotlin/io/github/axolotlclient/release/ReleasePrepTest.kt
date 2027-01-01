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

package io.github.axolotlclient.release

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test

/**
 * Release prep for 0.2.0-beta.28 (issue #106). docs/release.md requires the version bump
 * and the matching `### <version>` changelog section on `main` before the build and tag,
 * with the Unreleased bullets moved into the release section. A release section must
 * start with `- ` bullets directly under its heading (CHANGELOG.md header).
 */
class ReleasePrepTest {

	private val releaseVersion = "0.2.0-beta.28"

	private val root: File = run {
		var dir = File("").absoluteFile
		while (true) {
			if (File(dir, "gradle.properties").isFile && File(dir, "CHANGELOG.md").isFile) break
			dir = dir.parentFile ?: error("cannot find the repository root from ${File("").absolutePath}")
		}
		dir
	}

	private fun configuredVersion(): String {
		val line = File(root, "gradle.properties").readLines(Charsets.UTF_8)
			.firstOrNull { it.startsWith("version=") }
			?: fail("gradle.properties has no version= line")
		return line.removePrefix("version=").trim()
	}

	private fun changelogLines(): List<String> = File(root, "CHANGELOG.md").readLines(Charsets.UTF_8)

	private val releaseHeading = Regex("""^###\s+(\d+\.\d+\.\d+\S*)\s*$""")

	/** The non-blank lines directly under `### <version>`, up to the next heading. */
	private fun releaseSection(version: String): List<String>? {
		val lines = changelogLines()
		val start = lines.indexOfFirst { it.trim() == "### $version" }
		if (start < 0) return null
		val end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("##") } ?: lines.size
		return lines.subList(start + 1, end).filter { it.isNotBlank() }
	}

	/** Non-blank lines between `## Unreleased` and the next release heading. */
	private fun unreleasedLines(): List<String> {
		val lines = changelogLines()
		val start = lines.indexOfFirst { it.trim() == "## Unreleased" }
		if (start < 0) return emptyList()
		val end = (start + 1 until lines.size)
			.firstOrNull { lines[it].trim().startsWith("## ") || releaseHeading.matches(lines[it].trim()) }
			?: lines.size
		return lines.subList(start + 1, end).filter { it.isNotBlank() }
	}

	private fun releaseHeadings(): List<String> =
		changelogLines().mapNotNull { releaseHeading.find(it.trim())?.groupValues?.get(1) }

	@Test
	fun gradlePropertiesCarriesTheBeta28Version() {
		assertEquals(
			releaseVersion, configuredVersion(),
			"gradle.properties still reports ${configuredVersion()}; release prep must bump it to $releaseVersion"
		)
	}

	@Test
	fun changelogHasBeta28SectionWithBulletsUnderTheHeading() {
		val section = releaseSection(releaseVersion)
			?: fail("CHANGELOG.md has no `### $releaseVersion` release section")
		assertTrue(section.isNotEmpty(), "CHANGELOG.md `### $releaseVersion` section has no bullets")
		assertTrue(
			section.all { it.startsWith("- ") },
			"`### $releaseVersion` must contain only `- ` bullets directly under the heading, " +
				"found non-bullet line(s): ${section.filterNot { it.startsWith("- ") }}"
		)
	}

	@Test
	fun unreleasedBulletsWereMovedIntoTheReleaseSection() {
		val left = unreleasedLines()
		assertTrue(
			left.isEmpty(),
			"CHANGELOG.md still has ${left.size} line(s) under `## Unreleased` after release prep " +
				"(docs/release.md: move the relevant Unreleased bullets into the release section): $left"
		)
	}

	@Test
	fun newestReleaseHeadingMatchesConfiguredVersion() {
		val headings = releaseHeadings()
		assertTrue(headings.isNotEmpty(), "CHANGELOG.md has no `### <version>` release heading")
		assertEquals(
			configuredVersion(), headings.first(),
			"newest CHANGELOG.md release heading must equal the version in gradle.properties"
		)
	}
}
