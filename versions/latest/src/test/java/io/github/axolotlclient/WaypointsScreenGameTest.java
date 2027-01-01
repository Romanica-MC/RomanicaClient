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

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.axolotlclient.modules.hud.gui.hud.simple.WaypointsHud;
import io.github.axolotlclient.modules.waypoints.Waypoint;
import io.github.axolotlclient.modules.waypoints.WaypointEditScreen;
import io.github.axolotlclient.modules.waypoints.WaypointManager;
import io.github.axolotlclient.modules.waypoints.WaypointsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Issue #141: add/edit waypoint form. Proves create and edit modes, the
 * "Use current position" fill, that editing updates the stored waypoint via
 * {@link WaypointManager#replace}, and that the existing quick-add helper
 * still works.
 */
public class WaypointsScreenGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return;
		GametestBookkeeping.executed(getClass().getSimpleName());

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			// Isolate from any waypoints left by other runs in this directory.
			context.runOnClient(mc -> {
				WaypointManager mgr = WaypointManager.getInstance();
				mgr.getWaypoints().clear();
				mgr.save();
			});

			editExistingWaypoint(context);
			createWaypointFromForm(context);
			useCurrentPositionFillsCoords(context);
			addWaypointAtCurrentPositionStillWorks(context);

			context.setScreen(() -> null);
			context.waitTicks(2);
		} finally {
			context.setScreen(() -> null);
			context.runOnClient(mc -> {
				WaypointManager mgr = WaypointManager.getInstance();
				mgr.getWaypoints().clear();
				mgr.save();
			});
		}
	}

	/**
	 * Open the form for an existing waypoint, change fields, submit, and assert the
	 * stored Waypoint is replaced (not duplicated) with the new values.
	 */
	private void editExistingWaypoint(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			WaypointManager mgr = WaypointManager.getInstance();
			mgr.getWaypoints().clear();
			mgr.add(new Waypoint("Home", 100.0, 64.0, -200.0, "minecraft:overworld", 0xFF55FF55, true, false));
		});

		context.setScreen(() -> new WaypointsScreen(null));
		context.waitForScreen(WaypointsScreen.class);
		context.waitTicks(5);
		context.takeScreenshot("waypoints-screen-list");

		// Open the edit form directly for the stored waypoint (the Edit button wires
		// to the same constructor; this proves the form's edit mode).
		Waypoint target = context.computeOnClient(mc -> WaypointManager.getInstance().getWaypoints().get(0));
		context.setScreen(() -> new WaypointEditScreen(new WaypointsScreen(null), target));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof WaypointEditScreen),
			"edit form should be open, got " + context.computeOnClient(mc -> String.valueOf(mc.gui.screen())));

		// Prefilled values match the existing waypoint.
		context.runOnClient(mc -> {
			WaypointEditScreen screen = (WaypointEditScreen) mc.gui.screen();
			List<EditBox> boxes = editBoxes(screen);
			check(boxes.size() == 5, "expected 5 edit boxes (name,x,y,z,dimension), got " + boxes.size());
			check("Home".equals(boxes.get(0).getValue()), "name should be prefilled, got " + boxes.get(0).getValue());
			check("100".equals(boxes.get(1).getValue()), "x should be prefilled, got " + boxes.get(1).getValue());
			check("64".equals(boxes.get(2).getValue()), "y should be prefilled, got " + boxes.get(2).getValue());
			check("-200".equals(boxes.get(3).getValue()), "z should be prefilled, got " + boxes.get(3).getValue());
			check("minecraft:overworld".equals(boxes.get(4).getValue()),
				"dimension should be prefilled, got " + boxes.get(4).getValue());
		});
		context.takeScreenshot("waypoints-form-edit");

		// Change fields and submit.
		context.runOnClient(mc -> {
			WaypointEditScreen screen = (WaypointEditScreen) mc.gui.screen();
			List<EditBox> boxes = editBoxes(screen);
			boxes.get(0).setValue("Base");
			boxes.get(1).setValue("12");
			boxes.get(2).setValue("80");
			boxes.get(3).setValue("-34");
			boxes.get(4).setValue("minecraft:the_nether");
		});
		// Toggle enabled off via the real button.
		clickButtonByLabel(context, Component.translatable("waypoints.form.enabled").getString() + ":");
		context.waitTicks(2);
		clickButtonByLabel(context, Component.translatable("gui.done").getString());
		context.waitTicks(5);

		context.runOnClient(mc -> {
			WaypointManager mgr = WaypointManager.getInstance();
			check(mgr.getWaypoints().size() == 1, "edit must replace, not duplicate (size=" + mgr.getWaypoints().size() + ")");
			Waypoint wp = mgr.getWaypoints().get(0);
			check("Base".equals(wp.name()), "name not updated: " + wp.name());
			check(wp.x() == 12.0 && wp.y() == 80.0 && wp.z() == -34.0,
				"coords not updated: " + wp.x() + "," + wp.y() + "," + wp.z());
			check("minecraft:the_nether".equals(wp.dimension()), "dimension not updated: " + wp.dimension());
			check(!wp.enabled(), "enabled toggle not updated: " + wp.enabled());
			check(wp.color() == 0xFF55FF55, "colour should be preserved: " + Integer.toHexString(wp.color()));
			check(!wp.death(), "death flag must be preserved");
		});
	}

	/** Create mode: fill the form, submit, and assert a waypoint is added. */
	private void createWaypointFromForm(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			WaypointManager mgr = WaypointManager.getInstance();
			mgr.getWaypoints().clear();
			mgr.save();
		});

		context.setScreen(() -> new WaypointEditScreen(new WaypointsScreen(null), null));
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof WaypointEditScreen),
			"create form should be open");
		context.takeScreenshot("waypoints-form-create");

		context.runOnClient(mc -> {
			WaypointEditScreen screen = (WaypointEditScreen) mc.gui.screen();
			List<EditBox> boxes = editBoxes(screen);
			boxes.get(0).setValue("Spawn");
			boxes.get(1).setValue("1");
			boxes.get(2).setValue("65");
			boxes.get(3).setValue("-2");
			boxes.get(4).setValue("minecraft:overworld");
		});
		context.waitTicks(2);
		clickButtonByLabel(context, Component.translatable("gui.done").getString());
		context.waitTicks(5);

		context.runOnClient(mc -> {
			WaypointManager mgr = WaypointManager.getInstance();
			check(mgr.getWaypoints().size() == 1, "create should add one waypoint, got " + mgr.getWaypoints().size());
			Waypoint wp = mgr.getWaypoints().get(0);
			check("Spawn".equals(wp.name()), "name mismatch: " + wp.name());
			check(wp.x() == 1.0 && wp.y() == 65.0 && wp.z() == -2.0,
				"coords mismatch: " + wp.x() + "," + wp.y() + "," + wp.z());
			check("minecraft:overworld".equals(wp.dimension()), "dimension mismatch: " + wp.dimension());
			check(wp.enabled(), "new waypoint should be enabled");
			check(!wp.death(), "new waypoint should not be a death point");
		});
	}

	/** The "Use current position" button fills x/y/z from the player. */
	private void useCurrentPositionFillsCoords(ClientGameTestContext context) {
		double[] playerPos = context.computeOnClient(mc -> {
			var p = mc.player;
			return p == null ? null : new double[]{p.getX(), p.getY(), p.getZ()};
		});
		check(playerPos != null, "test requires a player in the world");

		context.runOnClient(mc -> {
			WaypointManager mgr = WaypointManager.getInstance();
			mgr.getWaypoints().clear();
			mgr.save();
		});

		context.setScreen(() -> new WaypointEditScreen(new WaypointsScreen(null), null));
		context.waitTicks(5);

		context.runOnClient(mc -> {
			WaypointEditScreen screen = (WaypointEditScreen) mc.gui.screen();
			List<EditBox> boxes = editBoxes(screen);
			// make coords obviously wrong first
			boxes.get(1).setValue("99999");
			boxes.get(2).setValue("99999");
			boxes.get(3).setValue("99999");
		});
		context.waitTicks(2);
		clickButtonByLabel(context, Component.translatable("waypoints.form.use_current").getString());
		context.waitTicks(2);

		context.runOnClient(mc -> {
			WaypointEditScreen screen = (WaypointEditScreen) mc.gui.screen();
			List<EditBox> boxes = editBoxes(screen);
			double x = Double.parseDouble(boxes.get(1).getValue());
			double y = Double.parseDouble(boxes.get(2).getValue());
			double z = Double.parseDouble(boxes.get(3).getValue());
			double px = mc.player.getX();
			double py = mc.player.getY();
			double pz = mc.player.getZ();
			check(Math.abs(x - px) < 0.01, "x not filled from player: " + x + " vs " + px);
			check(Math.abs(y - py) < 0.01, "y not filled from player: " + y + " vs " + py);
			check(Math.abs(z - pz) < 0.01, "z not filled from player: " + z + " vs " + pz);
		});

		context.setScreen(() -> null);
		context.waitTicks(2);
	}

	/** Existing quick-add API (used by keybind and legacy flows) still works. */
	private void addWaypointAtCurrentPositionStillWorks(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			WaypointManager mgr = WaypointManager.getInstance();
			mgr.getWaypoints().clear();
			mgr.save();
			WaypointsHud.addWaypointAtCurrentPosition("Quick");
			check(mgr.getWaypoints().size() == 1, "quick-add should add a waypoint");
			Waypoint wp = mgr.getWaypoints().get(0);
			check("Quick".equals(wp.name()), "quick-add name mismatch: " + wp.name());
			check(wp.enabled(), "quick-add waypoint should be enabled");
			check(Math.abs(wp.x() - mc.player.getX()) < 0.01, "quick-add x should match player");
			check(Math.abs(wp.z() - mc.player.getZ()) < 0.01, "quick-add z should match player");
		});
	}

	private static List<EditBox> editBoxes(Screen screen) {
		List<EditBox> boxes = new ArrayList<>();
		for (GuiEventListener child : screen.children()) {
			if (child instanceof EditBox box) {
				boxes.add(box);
			}
		}
		return boxes;
	}

	private static void clickButtonByLabel(ClientGameTestContext context, String labelPrefix) {
		int[] pos = context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			for (GuiEventListener child : screen.children()) {
				if (child instanceof AbstractWidget widget) {
					String msg = widget.getMessage().getString();
					if (msg.equals(labelPrefix) || msg.startsWith(labelPrefix)) {
						return new int[]{widget.getX() + widget.getWidth() / 2, widget.getY() + widget.getHeight() / 2};
					}
				}
			}
			throw new AssertionError("button not found: " + labelPrefix + " on " + screen);
		});
		double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.getInput().setCursorPos(pos[0] * scale, pos[1] * scale);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
