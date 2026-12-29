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

package io.github.axolotlclient.imperium.toasts

import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * ModuleToggleToast is pure key-selection logic (issue #156): it must pick the
 * enabled/disabled body key from the option's post-toggle state without a Minecraft client.
 */
class ModuleToggleToastTest {

	@Test
	fun bodyKeySelectsEnabledAndDisabled() {
		assertEquals(ModuleToggleToast.DISABLED_KEY, ModuleToggleToast.bodyKey(false))
		assertEquals(ModuleToggleToast.ENABLED_KEY, ModuleToggleToast.bodyKey(true))
	}

	@Test
	fun keysUseModuleNameAsTitleAndStateAsBody() {
		val disabled = ModuleToggleToast.keys("hitboxes", false)
		assertEquals("hitboxes", disabled.titleKey)
		assertEquals(ModuleToggleToast.DISABLED_KEY, disabled.bodyKey)

		val enabled = ModuleToggleToast.keys("hitboxes", true)
		assertEquals("hitboxes", enabled.titleKey)
		assertEquals(ModuleToggleToast.ENABLED_KEY, enabled.bodyKey)
	}

	@Test
	fun toggleReadsPostToggleStateAcrossTwoToggles() {
		val option = BooleanOption("hitboxes.enabled", false)

		val before = ModuleToggleToast.keys("hitboxes", option.get())
		assertEquals(ModuleToggleToast.DISABLED_KEY, before.bodyKey)

		val afterFirst = ModuleToggleToast.toggle("hitboxes", option)
		assertTrue(option.get(), "first toggle should enable the option")
		assertEquals("hitboxes", afterFirst.titleKey)
		assertEquals(ModuleToggleToast.ENABLED_KEY, afterFirst.bodyKey)

		val afterSecond = ModuleToggleToast.toggle("hitboxes", option)
		assertFalse(option.get(), "second toggle should disable the option")
		assertEquals("hitboxes", afterSecond.titleKey)
		assertEquals(ModuleToggleToast.DISABLED_KEY, afterSecond.bodyKey)
	}
}
