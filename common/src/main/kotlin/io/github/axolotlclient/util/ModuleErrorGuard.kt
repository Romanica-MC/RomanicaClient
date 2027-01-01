/*
 * Copyright © 2024 moehreag <moehreag@gmail.com> & Contributors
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

import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/**
 * Guards module dispatch (tick/render/event handlers) so one broken module cannot
 * crash the game. On the first failure for a key it logs once, disables the module,
 * and notifies the user; later calls for that key are skipped. Never rethrows.
 */
object ModuleErrorGuard {
	private val failed: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())

	/** Visible for tests only. */
	fun resetForTests() {
		failed.clear()
	}

	/** Whether [key] has already failed and been disabled. */
	fun isFailed(key: String): Boolean = failed.contains(key)

	/**
	 * Runs [action] unless [key] has already failed. On the first thrown [Throwable],
	 * marks [key] as failed, logs once, then calls [disable] and [notify] (each
	 * guarded so a bad disable/notify never rethrows into the caller). Returns `true`
	 * when [action] ran to completion.
	 */
	fun runGuarded(
		key: String,
		moduleName: String,
		disable: () -> Unit,
		notify: (String) -> Unit,
		log: (String, Throwable) -> Unit,
		action: () -> Unit,
	): Boolean {
		if (failed.contains(key)) return false
		return try {
			action()
			true
		} catch (t: Throwable) {
			if (failed.add(key)) {
				try {
					log("Module \"$moduleName\" ($key) threw an error and was disabled", t)
				} catch (_: Throwable) {
					// Never rethrow into the render/tick thread.
				}
				try {
					disable()
				} catch (_: Throwable) {
					// Best-effort disable; the module is still skipped.
				}
				try {
					notify(moduleName)
				} catch (_: Throwable) {
					// Notification is best-effort.
				}
			}
			false
		}
	}
}
