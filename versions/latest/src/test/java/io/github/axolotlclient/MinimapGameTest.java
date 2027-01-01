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

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import io.github.axolotlclient.modules.hud.HudManager;
import io.github.axolotlclient.modules.minimap.MinimapHud;
import io.github.axolotlclient.modules.waypoints.Waypoint;
import io.github.axolotlclient.modules.waypoints.WaypointManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;

/**
 * Exercises the minimap end to end in a real singleplayer world: the chunk-colour grid
 * actually samples terrain (MapColor pipeline + client chunk access), the anchor tracks
 * the player with zoom-quantised recentering, movement shifts content instead of blanking
 * it, zoom changes trigger a full resample, grid sizing follows shape/rotation, the render
 * path registers the dynamic texture, and waypoints + the circle mask render without
 * throwing.
 */
public class MinimapGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // headless "ci" subset: this suite is render-heavy, see ImperiumGametestSubsets
		GametestBookkeeping.executed(getClass().getSimpleName());
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			MinimapHud hud = hud();
			context.runOnClient(mc -> {
				hud.setEnabled(true);
				hud.zoom.set(1);
				hud.mapSize.set(128);
				hud.shape.set(MinimapHud.Shape.SQUARE);
				hud.rotation.set(MinimapHud.Rotation.NORTH_LOCK);
				hud.onBoundsUpdate();
			});

			testGridFillsFromRealTerrain(context);
			testAnchorTracksPlayer(context);
			testMovementShiftsContent(context, world);
			testZoomChangeResamples(context);
			testGridSizingFollowsShapeAndRotation(context);
			testGridShrinkBelowSweepCursor(context);
			testRenderPathAndWaypoints(context);
			testWaypointClampGateAndZoomKeys(context);
			testTextureIdsReleased(context);
			testDisconnectClearsLevel(context);
		} finally {
			context.runOnClient(mc -> {
				MinimapHud hud = hud();
				hud.setEnabled(false);
				hud.zoom.set(2);
				hud.mapSize.set(128);
				hud.shape.set(MinimapHud.Shape.SQUARE);
				hud.rotation.set(MinimapHud.Rotation.NORTH_LOCK);
				hud.indicatorSize.set(1);
				hud.showPlayers.set(false);
				WaypointManager.getInstance().getWaypoints().removeIf(w -> w.name().equals("minimap-test")
					|| w.name().equals("minimap-far-test"));
				WaypointManager.getInstance().save();
			});
		}
	}

	private void testGridFillsFromRealTerrain(ClientGameTestContext context) {
		context.waitTicks(30); // full 128x128 grid at 8192 texels/tick fills in ~2 ticks
		int sampled = context.computeOnClient(mc -> hud().getTexture().sampledTexels());
		check(sampled > 128 * 128 / 2,
			"minimap grid must sample real terrain, got " + sampled + "/16384 texels");
		check(!context.computeOnClient(mc -> hud().getTexture().hasPendingWork()),
			"grid should finish sampling within the tick budget");
	}

	private void testAnchorTracksPlayer(ClientGameTestContext context) {
		double playerX = context.computeOnClient(mc -> mc.player.getX());
		long anchorX = context.computeOnClient(mc -> hud().getTexture().getAnchorX());
		check(Math.abs(anchorX - playerX) <= 0.5,
			"anchor must sit on the zoom-quantised player position (anchor=" + anchorX + ", player=" + playerX + ")");
	}

	private void testMovementShiftsContent(ClientGameTestContext context, TestSingleplayerContext world) {
		long anchorBefore = context.computeOnClient(mc -> hud().getTexture().getAnchorX());
		int sampledBefore = context.computeOnClient(mc -> hud().getTexture().sampledTexels());
		int[] texel = context.computeOnClient(mc -> new int[]{
			hud().getTexture().getGridSize() / 2 + 10, hud().getTexture().getGridSize() / 2});
		int texelBefore = context.computeOnClient(mc -> hud().getTexture().texelColor(texel[0], texel[1]));
		world.getServer().runCommand("tp @p ~16 ~ ~");
		context.waitFor(mc -> mc.player.getX() - 0.5 > anchorBefore + 8);
		context.waitTicks(3);
		long anchorAfter = context.computeOnClient(mc -> hud().getTexture().getAnchorX());
		int sampledAfter = context.computeOnClient(mc -> hud().getTexture().sampledTexels());
		check(anchorAfter - anchorBefore >= 15 && anchorAfter - anchorBefore <= 17,
			"16-block teleport must shift the anchor by ~16 (got " + (anchorAfter - anchorBefore) + ")");
		check(sampledAfter >= sampledBefore - 256,
			"shifting must reuse sampled content, not blank the map (before=" + sampledBefore + ", after=" + sampledAfter + ")");
		int texelAfter = context.computeOnClient(mc -> hud().getTexture().texelColor(texel[0] - 16, texel[1]));
		check(texelBefore != 0 && texelAfter == texelBefore,
			"the in-place shift must move the same world column's texel with the anchor (before="
				+ Integer.toHexString(texelBefore) + ", after=" + Integer.toHexString(texelAfter) + ")");
	}

	private void testZoomChangeResamples(ClientGameTestContext context) {
		context.runOnClient(mc -> hud().zoom.set(2));
		context.waitTicks(12); // zoom change invalidates every texel; 16384 texels at 8192/tick
		int sampled = context.computeOnClient(mc -> hud().getTexture().sampledTexels());
		check(sampled > 128 * 128 * 3 / 10,
			"zoom change must trigger a full resample (got " + sampled + " texels)");
		check(!context.computeOnClient(mc -> hud().getTexture().hasPendingWork()),
			"resample must complete within the waited ticks");
		long anchorX = context.computeOnClient(mc -> hud().getTexture().getAnchorX());
		check(anchorX % 2 == 0, "anchor must quantise to the zoom grid at zoom 2 (got " + anchorX + ")");
		context.runOnClient(mc -> hud().zoom.set(1));
		context.waitTicks(12);
	}

	private void testGridSizingFollowsShapeAndRotation(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			hud().shape.set(MinimapHud.Shape.SQUARE);
			hud().rotation.set(MinimapHud.Rotation.FOLLOW_CAMERA);
		});
		context.waitTicks(2);
		check(context.computeOnClient(mc -> hud().getTexture().getGridSize()) == 192,
			"square + follow-camera needs the oversize grid (128*1.5)");
		context.runOnClient(mc -> hud().shape.set(MinimapHud.Shape.CIRCLE));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> hud().getTexture().getGridSize()) == 128,
			"circle never needs the oversize grid");
	}

	/**
	 * Regression (#42): on the oversize 192 grid the rolling sweep cursor advances past
	 * 128*128=16384; shrinking the grid back to 128 must not leave the cursor indexing the
	 * smaller arrays. Waits for one full sweep wrap (cursor back near 0), then runs 40
	 * steady-state ticks (512 texels/tick, sweep only) so the cursor sits past 16384,
	 * then switches CIRCLE. Old code throws ArrayIndexOutOfBoundsException in tick pass 2
	 * once the post-shrink dirty fill drains its budget; fixed code resamples cleanly.
	 */
	private void testGridShrinkBelowSweepCursor(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			hud().shape.set(MinimapHud.Shape.SQUARE);
			hud().rotation.set(MinimapHud.Rotation.FOLLOW_CAMERA);
		});
		context.waitTicks(2);
		check(context.computeOnClient(mc -> hud().getTexture().getGridSize()) == 192,
			"precondition: square + follow-camera grid is 192");
		context.waitFor(mc -> !hud().getTexture().hasPendingWork());
		long wrapsBefore = context.computeOnClient(mc -> hud().getTexture().sweepCompletions());
		context.waitFor(mc -> hud().getTexture().sweepCompletions() > wrapsBefore);
		context.waitTicks(40); // steady sweep: cursor now ~20480, past the 128 grid size 16384
		context.runOnClient(mc -> hud().shape.set(MinimapHud.Shape.CIRCLE));
		context.waitTicks(12); // shrink + dirty fill (8192/tick) + first sweep ticks on the new grid
		check(context.computeOnClient(mc -> hud().getTexture().getGridSize()) == 128,
			"circle shrink must rebuild at 128");
		check(context.computeOnClient(mc -> hud().isEnabled()),
			"minimap must stay enabled after shrinking below the sweep cursor");
		int sampled = context.computeOnClient(mc -> hud().getTexture().sampledTexels());
		check(sampled > 128 * 128 / 2,
			"shrunk grid must resample terrain, got " + sampled + "/16384 texels");
		check(!context.computeOnClient(mc -> hud().getTexture().hasPendingWork()),
			"shrunk grid resample must complete within the waited ticks");
	}

	private void testRenderPathAndWaypoints(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			Minecraft client = Minecraft.getInstance();
			WaypointManager.getInstance().add(new Waypoint("minimap-test", client.player.getX() + 10,
				client.player.getY(), client.player.getZ(), client.player.level().dimension().identifier().toString(),
				0xFF55FF55, true, false));
		});
		context.waitTicks(10); // frames render with the HUD enabled: blit, dots, label, mask, arrow, north
		check(context.computeOnClient(mc -> hud().isRegistered()),
			"the render path must have registered the map texture with the texture manager");
	}

	private void testWaypointClampGateAndZoomKeys(ClientGameTestContext context) {
		double[] square = MinimapHud.clampWaypoint(1000, -1000, 62, false);
		check(square[0] == 62 && square[1] == -62,
			"square clamp must pin an offscreen waypoint to the edge (got " + square[0] + "," + square[1] + ")");
		double[] circle = MinimapHud.clampWaypoint(300, 400, 50, true);
		check(Math.abs(Math.hypot(circle[0], circle[1]) - 50) < 0.001,
			"circle clamp must pin radially to the rim (got " + circle[0] + "," + circle[1] + ")");
		double[] inside = MinimapHud.clampWaypoint(3, -4, 62, true);
		check(inside[0] == 3 && inside[1] == -4, "inside waypoints must pass the clamp unchanged");

		context.runOnClient(mc -> {
			WaypointManager.getInstance().add(new Waypoint("minimap-far-test", mc.player.getX() + 10000,
				mc.player.getY(), mc.player.getZ(), mc.player.level().dimension().identifier().toString(),
				0xFFFF5555, true, false));
			hud().showPlayers.set(true);
			hud().indicatorSize.set(3);
		});
		context.waitTicks(10);
		check(context.computeOnClient(mc -> hud().getDrawnWaypointDots()) >= 2,
			"the far waypoint must draw clamped to the edge, not vanish (drawn="
				+ context.computeOnClient(mc -> hud().getDrawnWaypointDots()) + ")");
		check(context.computeOnClient(mc -> hud().otherPlayersAllowed()),
			"singleplayer counts as granted for the minimap_players gate");
		check(context.computeOnClient(mc -> hud().getDrawnOtherPlayers()) == 0,
			"the local player must never draw as an other-player dot in singleplayer");
		check(context.computeOnClient(mc -> hud().indicatorSize.get()) == 3,
			"the indicator size option must apply");

		// Zoom keybinds step the blocks-per-texel zoom (testZoomChangeResamples left it at 1).
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_MINUS);
		context.waitTicks(4);
		check(context.computeOnClient(mc -> hud().zoom.get()) == 2,
			"the zoom-out keybind must step zoom to 2 (got " + context.computeOnClient(mc -> hud().zoom.get()) + ")");
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_EQUALS);
		context.waitTicks(4);
		check(context.computeOnClient(mc -> hud().zoom.get()) == 1,
			"the zoom-in keybind must step zoom back to 1 (got " + context.computeOnClient(mc -> hud().zoom.get()) + ")");
	}

	private void testTextureIdsReleased(ClientGameTestContext context) {
		String oldMapId = context.computeOnClient(mc -> hud().getTexture().textureId().toString());
		check(context.computeOnClient(mc -> textureIds(mc).contains(oldMapId)),
			"the live map texture id must be registered before the size change (" + oldMapId + ")");
		context.runOnClient(mc -> hud().mapSize.set(160));
		context.waitTicks(8);
		check(!context.computeOnClient(mc -> textureIds(mc).contains(oldMapId)),
			"rebuild must release the superseded map id " + oldMapId);
		check(context.computeOnClient(mc -> hud().isRegistered()),
			"the new map texture must register after the size change");

		// Circle mask: each rebake must leave exactly one live mask id.
		context.runOnClient(mc -> {
			hud().shape.set(MinimapHud.Shape.CIRCLE);
			hud().mapSize.set(128);
		});
		context.waitTicks(8);
		long masksBefore = context.computeOnClient(mc -> maskIdCount(mc));
		context.runOnClient(mc -> hud().mapSize.set(160));
		context.waitTicks(8);
		long masksAfter = context.computeOnClient(mc -> maskIdCount(mc));
		check(masksBefore == 1 && masksAfter == 1,
			"exactly one mask texture id may live across rebakes (before=" + masksBefore + ", after=" + masksAfter + ")");
		context.runOnClient(mc -> hud().mapSize.set(128));
		context.waitTicks(4);
	}

	private void testDisconnectClearsLevel(ClientGameTestContext context) {
		check(context.computeOnClient(mc -> hud().getTexture().getLevel() != null),
			"the level must be attached while in a world");
		boolean clearedByNullTick = context.computeOnClient(mc -> {
			hud().getTexture().tick(null, 0, 0);
			return hud().getTexture().getLevel() == null;
		});
		check(clearedByNullTick, "tick(null) must drop the retained ClientLevel");
		boolean clearedByDisconnect = context.computeOnClient(mc -> {
			hud().getTexture().tick(mc.level, mc.player.getX(), mc.player.getZ());
			if (hud().getTexture().getLevel() == null) {
				return false;
			}
			hud().onDisconnected();
			return hud().getTexture().getLevel() == null;
		});
		check(clearedByDisconnect, "the DISCONNECT path must drop the retained ClientLevel");
	}

	private static long maskIdCount(Minecraft mc) {
		return textureIds(mc).stream().filter(id -> id.startsWith("imperiumclient:minimap/mask/")).count();
	}

	private static Set<String> textureIds(Minecraft mc) {
		try {
			Field byPath = TextureManager.class.getDeclaredField("byPath");
			byPath.setAccessible(true);
			Map<?, ?> textures = (Map<?, ?>) byPath.get(mc.getTextureManager());
			Set<String> ids = new HashSet<>();
			for (Object id : textures.keySet()) {
				ids.add(id.toString());
			}
			return ids;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("TextureManager.byPath unavailable on this Minecraft build", e);
		}
	}

	private static MinimapHud hud() {
		return (MinimapHud) HudManager.getInstance().get(MinimapHud.ID);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
