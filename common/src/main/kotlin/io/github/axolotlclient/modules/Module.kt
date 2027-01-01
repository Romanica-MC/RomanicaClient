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

    /** Human-readable name used in logs/toasts when this module fails (issue #314). */
    fun moduleName(): String = javaClass.simpleName

    /** Disables this module after a fatal error (issue #314). No-op by default. */
    fun disableOnError() {
    }
}
