/*
 * Copyright © 2023 moehreag <moehreag@gmail.com> & Contributors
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

interface Module {
    /**
     * Initialize this module.
     * This method is called exactly once on game startup.
     */
    fun init() {
    }

    /**
     * Run tasks that require the config to be loaded.
     * Unlike the `init()V` method this method may and
     * **will** be called multiple times.
     */
    fun lateInit() {
    }

    fun tick() {
    }

    /** Stable key used by [io.github.axolotlclient.util.ModuleErrorGuard]. */
    fun getErrorKey(): String = this::class.java.name

    /** Display name used in error logs/toasts. Defaults to the class simple name. */
    fun getErrorName(): String = this::class.simpleName ?: getErrorKey()

    /**
     * Best-effort disable hook called after a guarded failure. Implementations that
     * own an enabled option should turn it off here; the guard also skips future calls.
     */
    fun disableOnError() {
    }
}
