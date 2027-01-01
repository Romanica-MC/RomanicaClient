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

import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.modules.hud.gui.component.HudEntry
import java.util.Collections
import java.util.IdentityHashMap

/**
 * Isolates module failures (issue #314 / #3 §1).
 *
 * A throwing module is caught, logged once with its stack trace, disabled, and reported via a
 * toast. Future dispatches to that module instance are skipped so one broken module never
 * crashes the game or spams logs.
 */
object ModuleErrorGuard {
    const val ERROR_TITLE_KEY = "imperium.toast.module_error"
    const val ERROR_BODY_KEY = "imperium.toast.module_error.desc"

    private val failed: MutableSet<Any> = Collections.newSetFromMap(IdentityHashMap())
    private val logged: MutableSet<Any> = Collections.newSetFromMap(IdentityHashMap())
    @Volatile
    private var hasFailures: Boolean = false

    @JvmStatic
    fun isFailed(target: Any): Boolean {
        if (!hasFailures) return false
        synchronized(failed) {
            return failed.contains(target)
        }
    }

    /** Test hook: clears failure state so unit tests can exercise the first-failure path. */
    @JvmStatic
    fun resetForTests() {
        synchronized(failed) {
            failed.clear()
            logged.clear()
            hasFailures = false
        }
    }

    @JvmStatic
    fun wasLogged(target: Any): Boolean = synchronized(failed) { logged.contains(target) }

    /** Test hook: mark a target as failed without running the disable/toast path. */
    @JvmStatic
    fun markFailedForTests(target: Any) {
        synchronized(failed) {
            failed.add(target)
            logged.add(target)
            hasFailures = true
        }
    }

    /**
     * Runs [action] unless [target] has already failed. On the first exception, logs once,
     * disables the target, shows an error toast, and swallows the throwable.
     */
    /**
     * Java-friendly entry point using default disable/notify/log behavior.
     */
    @JvmStatic
    fun runGuarded(target: Any, name: String, phase: String, action: Runnable) {
        run(target, name, phase, action = { action.run() })
    }

    @JvmStatic
    @JvmOverloads
    fun run(
        target: Any,
        name: String,
        phase: String,
        disable: () -> Unit = { disableTarget(target) },
        notify: (String) -> Unit = { moduleName -> notifyError(moduleName) },
        log: (String, Throwable) -> Unit = { msg, t -> logError(msg, t) },
        action: () -> Unit,
    ) {
        if (isFailed(target)) return
        try {
            action()
        } catch (t: Throwable) {
            val firstFailure: Boolean
            val shouldLog: Boolean
            synchronized(failed) {
                firstFailure = failed.add(target)
                shouldLog = logged.add(target)
                hasFailures = true
            }
            if (shouldLog) {
                log("Module \"$name\" failed during $phase; disabling it.", t)
            }
            if (firstFailure) {
                try {
                    disable()
                } catch (_: Throwable) {
                    // Never let a broken disable path crash the game.
                }
                try {
                    notify(name)
                } catch (_: Throwable) {
                    // Toast delivery is best-effort; the module stays disabled.
                }
            }
        }
    }

    @JvmStatic
    fun disableTarget(target: Any) {
        if (target is Module) {
            try {
                target.disableOnError()
            } catch (_: Throwable) {
                // Fall through to the reflective fallback below.
            }
        }
        if (target is HudEntry) {
            try {
                target.setEnabled(false)
            } catch (_: Throwable) {
                // Fall through to the reflective fallback below.
            }
        }
        tryDisableEnabledField(target)
    }

    /**
     * Best-effort fallback for modules that expose an `enabled` BooleanOption-like field but do
     * not override [Module.disableOnError]. Runs only on the error path.
     */
    @JvmStatic
    fun tryDisableEnabledField(target: Any) {
        var type: Class<*>? = target.javaClass
        while (type != null && type != Any::class.java) {
            for (fieldName in arrayOf("enabled", "enabledOption")) {
                try {
                    val field = type.getDeclaredField(fieldName)
                    field.isAccessible = true
                    val option = field.get(target) ?: continue
                    val setMethod = option.javaClass.methods.firstOrNull { m ->
                        m.name == "set" && m.parameterCount == 1 &&
                            (m.parameterTypes[0] == Boolean::class.javaPrimitiveType || m.parameterTypes[0] == java.lang.Boolean::class.java)
                    } ?: continue
                    setMethod.invoke(option, false)
                    return
                } catch (_: Throwable) {
                    // Try the next field / superclass.
                }
            }
            type = type.superclass
        }
    }

    @JvmStatic
    fun notifyError(moduleName: String) {
        val provider = getInstanceSafe()?.notificationProvider ?: return
        provider.addStatus(ERROR_TITLE_KEY, ERROR_BODY_KEY, moduleName)
    }

    @JvmStatic
    fun logError(message: String, t: Throwable) {
        val logger = getInstanceSafe()?.logger
        if (logger != null) {
            logger.error(message, t)
        } else {
            System.err.println("[ModuleErrorGuard] $message")
            t.printStackTrace(System.err)
        }
    }

    private fun getInstanceSafe(): AxolotlClientCommon? {
        return try {
            AxolotlClientCommon.getInstance()
        } catch (_: Throwable) {
            null
        }
    }
}
