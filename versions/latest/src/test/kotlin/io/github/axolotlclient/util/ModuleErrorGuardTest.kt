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

package io.github.axolotlclient.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ModuleErrorGuardTest {

	@BeforeEach
	fun reset() {
		ModuleErrorGuard.resetForTests()
	}

	@Test
	fun firstFailureDisablesNotifiesAndLogsOnce() {
		var disables = 0
		var notifies = 0
		var logs = 0
		val notifiedNames = mutableListOf<String>()

		val ok = ModuleErrorGuard.runGuarded(
			key = "hud/test",
			moduleName = "Test HUD",
			disable = { disables++ },
			notify = { name -> notifies++; notifiedNames += name },
			log = { _, _ -> logs++ },
		) { throw RuntimeException("boom") }

		assertFalse(ok)
		assertTrue(ModuleErrorGuard.isFailed("hud/test"))
		assertEquals(1, disables)
		assertEquals(1, notifies)
		assertEquals(1, logs)
		assertEquals(listOf("Test HUD"), notifiedNames)
	}

	@Test
	fun laterCallsAreSkippedWithoutRerunningAction() {
		var disables = 0
		var notifies = 0
		var logs = 0
		var actionRuns = 0

		val guard = {
			ModuleErrorGuard.runGuarded(
				key = "hud/test",
				moduleName = "Test HUD",
				disable = { disables++ },
				notify = { notifies++ },
				log = { _, _ -> logs++ },
			) {
				actionRuns++
				throw RuntimeException("boom")
			}
		}

		assertFalse(guard())
		assertFalse(guard())
		assertFalse(guard())

		assertEquals(1, actionRuns, "action must not run again after the module was disabled")
		assertEquals(1, disables)
		assertEquals(1, notifies)
		assertEquals(1, logs)
	}

	@Test
	fun successfulRunDoesNotMarkFailed() {
		var ran = 0
		val ok = ModuleErrorGuard.runGuarded(
			key = "module/ok",
			moduleName = "Ok",
			disable = { error("must not disable") },
			notify = { error("must not notify") },
			log = { _, _ -> error("must not log") },
		) { ran++ }

		assertTrue(ok)
		assertEquals(1, ran)
		assertFalse(ModuleErrorGuard.isFailed("module/ok"))
	}

	@Test
	fun failureInOneModuleDoesNotAffectOthers() {
		ModuleErrorGuard.runGuarded(
			key = "module/bad",
			moduleName = "Bad",
			disable = {},
			notify = {},
			log = { _, _ -> },
		) { throw RuntimeException("boom") }

		var goodRan = 0
		val ok = ModuleErrorGuard.runGuarded(
			key = "module/good",
			moduleName = "Good",
			disable = { error("must not disable good module") },
			notify = { error("must not notify good module") },
			log = { _, _ -> error("must not log good module") },
		) { goodRan++ }

		assertTrue(ok)
		assertEquals(1, goodRan)
		assertTrue(ModuleErrorGuard.isFailed("module/bad"))
		assertFalse(ModuleErrorGuard.isFailed("module/good"))
	}

	@Test
	fun disableAndNotifyFailuresNeverRethrow() {
		val ok = ModuleErrorGuard.runGuarded(
			key = "module/messy",
			moduleName = "Messy",
			disable = { throw RuntimeException("disable failed") },
			notify = { throw RuntimeException("notify failed") },
			log = { _, _ -> throw RuntimeException("log failed") },
		) { throw RuntimeException("original") }

		assertFalse(ok)
		assertTrue(ModuleErrorGuard.isFailed("module/messy"))
	}
}
