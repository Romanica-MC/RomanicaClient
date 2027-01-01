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

package io.github.axolotlclient;

import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption;
import io.github.axolotlclient.modules.AbstractModule;
import io.github.axolotlclient.modules.ModuleErrorGuard;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.ToastManager;

import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Issue #314 / #3 §1: a throwing module must never crash the game. The guard catches the
 * exception, logs once, auto-disables the module, shows a toast, and skips later calls.
 */
public class ModuleErrorIsolationGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return;
		GametestBookkeeping.executed(getClass().getSimpleName());
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			context.runOnClient(mc -> {
				ModuleErrorGuard.resetForTests();
				ThrowingModule module = new ThrowingModule();
				int toastsBefore = toastCount(mc);

				ModuleErrorGuard.runGuarded(module, module.moduleName(), "tick", (Runnable) module::tick);
				ModuleErrorGuard.runGuarded(module, module.moduleName(), "tick", (Runnable) module::tick);
				ModuleErrorGuard.runGuarded(module, module.moduleName(), "tick", (Runnable) module::tick);

				check(module.calls.get() == 1, "throwing module tick must run only once, was " + module.calls.get());
				check(!module.enabled.get(), "throwing module must be auto-disabled after the first failure");
				check(ModuleErrorGuard.isFailed(module), "guard must mark the module as failed");
				check(toastCount(mc) > toastsBefore, "an error toast must be shown for the failing module");

				ModuleErrorGuard.resetForTests();
			});

			// The game is still running after the module failure.
			context.waitTicks(5);
		}
	}

	public static class ThrowingModule extends AbstractModule {
		final BooleanOption enabled = new BooleanOption("enabled", true);
		final AtomicInteger calls = new AtomicInteger();

		@Override
		public void tick() {
			calls.incrementAndGet();
			throw new RuntimeException("boom");
		}

		@Override
		public void disableOnError() {
			enabled.set(false);
		}

		@Override
		public String moduleName() {
			return "ThrowingModule";
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static int toastCount(Minecraft mc) {
		ToastManager manager = mc.gui.toastManager();
		int count = 0;
		for (var field : ToastManager.class.getDeclaredFields()) {
			if (!List.class.isAssignableFrom(field.getType()) && !Deque.class.isAssignableFrom(field.getType())) {
				continue;
			}
			try {
				field.setAccessible(true);
				Object value = field.get(manager);
				if (value instanceof List<?> list) {
					count += list.size();
				} else if (value instanceof Deque<?> deque) {
					count += deque.size();
				}
			} catch (ReflectiveOperationException ignored) {
				// Skip inaccessible fields.
			}
		}
		return count;
	}
}
