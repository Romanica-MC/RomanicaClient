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

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.axolotlclient.modules.waypoints.Waypoint;
import io.github.axolotlclient.modules.waypoints.WaypointEditScreen;
import io.github.axolotlclient.modules.waypoints.WaypointManager;
import io.github.axolotlclient.modules.waypoints.WaypointsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The waypoints screen row redesign (#140): each row shows a colour swatch, name, coordinates and
 * distance from the player, and exposes per-row visibility, edit and delete actions. Also proves
 * the edit screen opens and that editing updates the stored waypoint.
 */
public class WaypointsGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // headless "ci" subset: this suite needs rendering
		GametestBookkeeping.executed(getClass().getSimpleName());

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			clearWaypoints(context);
			try {
				seedWaypoints(context);
				openScreen(context);
				assertRows(context);
				filterChips(context);
				toggleVisibility(context);
				editActionOpensEditor(context);
				deleteAction(context);
				screenshots(context);
			} finally {
				clearWaypoints(context);
				context.setScreen(() -> null);
				context.waitTicks(2);
			}
		}
	}

	private void seedWaypoints(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			WaypointManager mgr = WaypointManager.getInstance();
			mgr.add(new Waypoint("Base", 100.0, 64.0, -200.0, "minecraft:overworld", 0xFF55FF55, true, false));
			mgr.add(new Waypoint("Mine", -32.0, 16.0, 48.0, "minecraft:overworld", 0xFFFFAA00, true, false));
			mgr.add(new Waypoint("Nether Base", 8.0, 64.0, 8.0, "minecraft:the_nether", 0xFFFF5555, true, false));
		});
	}

	private void openScreen(ClientGameTestContext context) {
		context.setScreen(() -> new WaypointsScreen(null));
		context.waitForScreen(WaypointsScreen.class);
		context.waitTicks(5);
	}

	private void assertRows(ClientGameTestContext context) {
		List<WaypointsScreen.WaypointEntry> entries = context.computeOnClient(mc -> screen(mc).waypointEntries());
		check(entries.size() == 2, "expected 2 waypoint rows in This world, got " + entries.size());
		for (WaypointsScreen.WaypointEntry entry : entries) {
			check(!"Nether Base".equals(entry.getWaypoint().name()),
				"This world must hide the waypoint from another dimension, got " + entry.getWaypoint().name());
		}

		WaypointsScreen.WaypointEntry first = entries.get(0);
		check("Base".equals(first.getWaypoint().name()), "first row name should be Base, got " + first.getWaypoint().name());
		check("100 / 64 / -200".equals(first.coordsText()), "first row coords should match, got " + first.coordsText());
		check(first.getWaypoint().color() == 0xFF55FF55, "first row should keep its colour swatch value");
		check(first.getWaypoint().enabled(), "first row should start visible");

		String distance = context.computeOnClient(mc -> screen(mc).waypointEntries().get(0).distanceText());
		check(distance != null && !distance.isEmpty(), "first row should show a distance from the player");
		check(!"—".equals(distance), "overworld waypoint should show a real distance in an overworld world, got " + distance);

		WaypointsScreen.WaypointEntry second = entries.get(1);
		check("Mine".equals(second.getWaypoint().name()), "second row name should be Mine, got " + second.getWaypoint().name());
		check("-32 / 16 / 48".equals(second.coordsText()), "second row coords should match, got " + second.coordsText());
	}

	/** #130 filter chips: All lists the other dimension's waypoint, This world hides it again. */
	private void filterChips(ClientGameTestContext context) {
		clickWidgetByLabel(context, Component.translatable("waypoints.filter.all").getString());
		context.waitTicks(3);
		List<WaypointsScreen.WaypointEntry> all = context.computeOnClient(mc -> screen(mc).waypointEntries());
		check(all.size() == 3, "All should list every waypoint, got " + all.size());
		boolean hasNether = false;
		for (WaypointsScreen.WaypointEntry entry : all) {
			if ("Nether Base".equals(entry.getWaypoint().name())) hasNether = true;
		}
		check(hasNether, "All should include the waypoint from another dimension");

		clickWidgetByLabel(context, Component.translatable("waypoints.filter.this_world").getString());
		context.waitTicks(3);
		List<WaypointsScreen.WaypointEntry> thisWorld = context.computeOnClient(mc -> screen(mc).waypointEntries());
		check(thisWorld.size() == 2, "This world should hide the other dimension again, got " + thisWorld.size());
		for (WaypointsScreen.WaypointEntry entry : thisWorld) {
			check(!"Nether Base".equals(entry.getWaypoint().name()),
				"This world must hide the waypoint from another dimension after switching back");
		}
	}

	private void toggleVisibility(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			WaypointsScreen s = screen(mc);
			s.toggleVisibility(s.waypointEntries().get(0).getWaypoint());
		});
		context.waitTicks(2);
		boolean enabled = context.computeOnClient(mc -> screen(mc).waypointEntries().get(0).getWaypoint().enabled());
		check(!enabled, "visibility toggle should disable the waypoint");

		// toggle back so screenshots show the normal state
		context.runOnClient(mc -> {
			WaypointsScreen s = screen(mc);
			s.toggleVisibility(s.waypointEntries().get(0).getWaypoint());
		});
		context.waitTicks(2);
		boolean enabledAgain = context.computeOnClient(mc -> screen(mc).waypointEntries().get(0).getWaypoint().enabled());
		check(enabledAgain, "visibility toggle should re-enable the waypoint");
	}

	private void editActionOpensEditor(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			WaypointsScreen s = screen(mc);
			s.openEdit(s.waypointEntries().get(0).getWaypoint());
		});
		context.waitTicks(2);
		check(context.computeOnClient(mc -> mc.gui.screen()) instanceof WaypointEditScreen,
			"edit action should open the waypoint editor");

		// Simulate saving an edit (same operation the editor performs) and return to the list.
		context.runOnClient(mc -> {
			Waypoint original = WaypointManager.getInstance().getWaypoints().get(0);
			WaypointManager.getInstance().replace(original,
				new Waypoint("Base Camp", 101.0, 65.0, -201.0, original.dimension(), original.color(), original.enabled(), original.death()));
			mc.gui.setScreen(new WaypointsScreen(null));
		});
		context.waitForScreen(WaypointsScreen.class);
		context.waitTicks(2);

		WaypointsScreen.WaypointEntry first = context.computeOnClient(mc -> screen(mc).waypointEntries().get(0));
		check("Base Camp".equals(first.getWaypoint().name()), "edited waypoint name should be saved, got " + first.getWaypoint().name());
		check("101 / 65 / -201".equals(first.coordsText()), "edited waypoint coords should be saved, got " + first.coordsText());
	}

	private void deleteAction(ClientGameTestContext context) {
		int before = context.computeOnClient(mc -> screen(mc).waypointEntries().size());
		context.runOnClient(mc -> {
			WaypointsScreen s = screen(mc);
			s.deleteWaypoint(s.waypointEntries().get(1).getWaypoint());
		});
		context.waitTicks(2);
		int after = context.computeOnClient(mc -> screen(mc).waypointEntries().size());
		check(after == before - 1, "delete action should remove one row, before=" + before + " after=" + after);
	}

	private void screenshots(ClientGameTestContext context) {
		// Ensure a predictable state for screenshots: two rows, one disabled to show the toggle state.
		clearWaypoints(context);
		context.runOnClient(mc -> {
			WaypointManager mgr = WaypointManager.getInstance();
			mgr.add(new Waypoint("Base Camp", 101.0, 65.0, -201.0, "minecraft:overworld", 0xFF55FF55, true, false));
			mgr.add(new Waypoint("Mine", -32.0, 16.0, 48.0, "minecraft:overworld", 0xFFFFAA00, false, false));
		});
		context.setScreen(() -> new WaypointsScreen(null));
		context.waitForScreen(WaypointsScreen.class);
		context.waitTicks(5);

		for (int guiScale : new int[]{2, 3}) {
			withGuiScale(context, guiScale, () -> {
				context.waitTicks(5);
				context.takeScreenshot("waypoints-screen-scale" + guiScale);
			});
		}
	}

	private static void clearWaypoints(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			WaypointManager mgr = WaypointManager.getInstance();
			// copy to avoid concurrent modification issues
			for (Waypoint wp : List.copyOf(mgr.getWaypoints())) {
				mgr.remove(wp);
			}
		});
	}

	private static void withGuiScale(ClientGameTestContext context, int scale, Runnable body) {
		int previous = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		applyGuiScale(context, scale);
		context.waitTicks(5);
		try {
			body.run();
		} finally {
			applyGuiScale(context, previous);
			context.waitTicks(3);
		}
	}

	private static void applyGuiScale(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> {
			mc.getWindow().setGuiScale(scale);
			if (mc.gui.screen() != null) {
				mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
			}
		});
	}

	private static void clickWidgetByLabel(ClientGameTestContext context, String label) {
		int[] pos = context.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			for (GuiEventListener child : screen.children()) {
				if (child instanceof AbstractWidget widget && label.equals(widget.getMessage().getString())) {
					return new int[]{widget.getX() + widget.getWidth() / 2, widget.getY() + widget.getHeight() / 2};
				}
			}
			throw new AssertionError("widget not found: " + label + " on " + screen);
		});
		double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.getInput().setCursorPos(pos[0] * scale, pos[1] * scale);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static WaypointsScreen screen(Minecraft mc) {
		if (mc.gui.screen() instanceof WaypointsScreen s) {
			return s;
		}
		throw new AssertionError("expected WaypointsScreen, got " + mc.gui.screen());
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
