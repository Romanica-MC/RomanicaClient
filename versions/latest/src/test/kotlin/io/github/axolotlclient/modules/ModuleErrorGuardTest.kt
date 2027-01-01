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

package io.github.axolotlclient.modules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Module error isolation guard (issue #314 / #3 §1).
 *
 * The guard must catch a throwing module, log once with the stack trace, disable the module,
 * show a toast, skip later calls, and never rethrow into the caller (render/tick thread).
 */
class ModuleErrorGuardTest {

    @BeforeEach
    fun reset() {
        ModuleErrorGuard.resetForTests()
    }

    @Test
    fun firstFailureDisablesLogsOnceToastsAndSkipsLaterCalls() {
        val module = Any()
        val disabled = intArrayOf(0)
        val toasts = ArrayList<String>()
        val logs = ArrayList<String>()
        val calls = intArrayOf(0)

        val run = {
            ModuleErrorGuard.run(
                target = module,
                name = "FakeModule",
                phase = "tick",
                disable = { disabled[0]++ },
                notify = { name -> toasts.add(name) },
                log = { msg, t ->
                    logs.add(msg)
                    assertTrue(t is IllegalStateException)
                    assertEquals("boom", t.message)
                },
            ) {
                calls[0]++
                throw IllegalStateException("boom")
            }
        }

        run() // first failure
        run() // must be skipped
        run() // must be skipped

        assertEquals(1, calls[0], "module body must not run after the first failure")
        assertEquals(1, disabled[0], "module must be auto-disabled exactly once")
        assertEquals(listOf("FakeModule"), toasts, "one error toast for the failing module")
        assertEquals(1, logs.size, "stack-trace log must happen once per module")
        assertTrue(logs[0].contains("FakeModule"))
        assertTrue(logs[0].contains("tick"))
        assertTrue(ModuleErrorGuard.isFailed(module))
        assertTrue(ModuleErrorGuard.wasLogged(module))
    }

    @Test
    fun laterCallsAreSkippedWithoutLoggingWhenAlreadyFailed() {
        val module = Any()
        ModuleErrorGuard.markFailedForTests(module)
        val calls = intArrayOf(0)
        val logs = ArrayList<String>()

        ModuleErrorGuard.run(
            target = module,
            name = "FakeModule",
            phase = "render",
            disable = { error("disable must not run") },
            notify = { error("toast must not run") },
            log = { _, _ -> logs.add("logged") },
        ) {
            calls[0]++
        }

        assertEquals(0, calls[0], "failed module must be skipped")
        assertTrue(logs.isEmpty(), "no duplicate log for an already-failed module")
    }

    @Test
    fun exceptionNeverRethrows() {
        val module = Any()
        val result = runCatching {
            ModuleErrorGuard.run(
                target = module,
                name = "FakeModule",
                phase = "event",
                disable = { },
                notify = { },
                log = { _, _ -> },
            ) {
                throw RuntimeException("event handler exploded")
            }
        }

        assertTrue(result.isSuccess, "guard must never rethrow into the dispatch thread")
        assertTrue(ModuleErrorGuard.isFailed(module))
    }

    @Test
    fun independentModulesFailIndependently() {
        val a = Any()
        val b = Any()
        val disabled = ArrayList<String>()
        val toasts = ArrayList<String>()
        val bCalls = intArrayOf(0)

        ModuleErrorGuard.run(
            target = a,
            name = "ModuleA",
            phase = "tick",
            disable = { disabled.add("A") },
            notify = { toasts.add(it) },
            log = { _, _ -> },
        ) { throw IllegalArgumentException("a") }

        ModuleErrorGuard.run(
            target = b,
            name = "ModuleB",
            phase = "tick",
            disable = { disabled.add("B") },
            notify = { toasts.add(it) },
            log = { _, _ -> },
        ) { bCalls[0]++ }

        assertEquals(listOf("A"), disabled, "only the failing module is disabled")
        assertEquals(listOf("ModuleA"), toasts)
        assertEquals(1, bCalls[0], "healthy module keeps running")
        assertTrue(ModuleErrorGuard.isFailed(a))
        assertFalse(ModuleErrorGuard.isFailed(b))
    }

    @Test
    fun renderAndEventPhasesUseTheSameIsolation() {
        val renderModule = Any()
        val eventModule = Any()
        val phases = ArrayList<String>()

        ModuleErrorGuard.run(
            target = renderModule,
            name = "RenderModule",
            phase = "render",
            disable = { },
            notify = { },
            log = { msg, _ -> phases.add(msg) },
        ) { throw RuntimeException("render boom") }

        ModuleErrorGuard.run(
            target = eventModule,
            name = "EventModule",
            phase = "event",
            disable = { },
            notify = { },
            log = { msg, _ -> phases.add(msg) },
        ) { throw RuntimeException("event boom") }

        assertTrue(phases.any { it.contains("render") })
        assertTrue(phases.any { it.contains("event") })
        assertTrue(ModuleErrorGuard.isFailed(renderModule))
        assertTrue(ModuleErrorGuard.isFailed(eventModule))
    }

    @Test
    fun disableAndToastFailuresDoNotEscape() {
        val module = Any()
        val result = runCatching {
            ModuleErrorGuard.run(
                target = module,
                name = "BrokenModule",
                phase = "tick",
                disable = { throw RuntimeException("disable failed") },
                notify = { throw RuntimeException("toast failed") },
                log = { _, _ -> },
            ) { throw RuntimeException("original") }
        }

        assertTrue(result.isSuccess, "secondary failures must not escape the guard")
        assertTrue(ModuleErrorGuard.isFailed(module), "module still marked failed")
    }
}
