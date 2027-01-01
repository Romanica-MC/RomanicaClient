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

import io.github.axolotlclient.AxolotlClientConfigCommon.FrameLimiterMode;
import io.github.axolotlclient.bridge.events.Events;
import io.github.axolotlclient.modules.hud.HudManager;
import io.github.axolotlclient.modules.hud.gui.hud.PackDisplayHud;
import io.github.axolotlclient.util.BlockOptimizations;
import io.github.axolotlclient.util.FrameLimiter;
import io.github.axolotlclient.util.PerformanceHides;
import io.github.axolotlclient.util.PerformanceStats;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Exercises the M3 performance slice end to end:
 *
 * <ul>
 * <li>the frame limiter's pure state machine ({@link FrameLimiter#capFor} and the
 * {@link FrameLimiter#applyCap} vanilla-deferral rule), including the AFK thresholds,</li>
 * <li>the live guard that the limiter never touches the framerate while a client gametest
 * runs (so screenshot-driven tests can never be slowed by it),</li>
 * <li>the render-hide toggles on real summoned entities: primed TNT with its flash
 * suppressed, hopper items and a hopper minecart hidden, a distant cow beyond the entity
 * render distance hidden while near entities, the TNT and the player stay visible.</li>
 * </ul>
 *
 * <p>Every frame rendered while a toggle is on runs the corresponding mixin path, so a
 * broken injection fails the test by crashing the render.
 */
public class PerformanceGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		GametestBookkeeping.executed(getClass().getSimpleName());
		testLimiterStateMachine();
		testPackDisplayMetadataCaching(context);
		testBlockOptimizationRules();

		// The world half summons entities and renders frames with the hide toggles on;
		// the headless "ci" subset keeps only the pure limiter math (see ImperiumGametestSubsets).
		if (ImperiumGametestSubsets.ci()) return;

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			testLimiterNeverThrottlesGameTests(context);
			testRenderHideToggles(context, world);
			testMinimalAndHiddenRendering(context, world);
			testEntityOptimizationOptions(context, world);
		} finally {
			context.runOnClient(mc -> {
				AxolotlClient.config().frameLimiter.set(FrameLimiterMode.OFF);
				AxolotlClient.config().disableTntFlash.set(false);
				AxolotlClient.config().hideLightningBolts.set(false);
				AxolotlClient.config().hideHoppers.set(false);
				AxolotlClient.config().hideDistantEntities.set(false);
				AxolotlClient.config().entityRenderDistance.set(64);
				AxolotlClient.config().hideTnt.set(false);
				AxolotlClient.config().hideSand.set(false);
				AxolotlClient.config().minimal.set(false);
				AxolotlClient.config().hideHolograms.set(false);
				AxolotlClient.config().hideMobs.set(false);
				AxolotlClient.config().optimizeHolograms.set(false);
				AxolotlClient.config().hideMobNametags.set(false);
				AxolotlClient.config().disableUpsideDownChecks.set(false);
				AxolotlClient.config().optimizeDisplayName.set(false);
				AxolotlClient.config().optimizeEntityCollisions.set(false);
			});
		}
	}

	private void testBlockOptimizationRules() {
		// Issue #191 options: the pure decision logic the block-entity and chunk-compile mixins call.
		check(BlockOptimizations.effectiveSignTextDistance(16, 0) == 16, "text_render_distance alone sets the sign limit");
		check(BlockOptimizations.effectiveSignTextDistance(16, 12) == 12, "the stricter sign distance wins");
		check(BlockOptimizations.isBeyondSignTextDistance(13, 0, 0, 16, 12), "signs past the stricter distance are skipped");
		check(!BlockOptimizations.isBeyondSignTextDistance(11, 0, 0, 16, 12), "signs inside the stricter distance render");
		check(BlockOptimizations.shouldCullOffScreenSignText(true, false), "off-screen sign text is culled when enabled");
		check(!BlockOptimizations.shouldCullOffScreenSignText(false, false), "off-screen culling needs its option");
		check(BlockOptimizations.shouldHideFluid(BlockOptimizations.FluidKind.WATER, true, false), "hide_water hides water");
		check(!BlockOptimizations.shouldHideFluid(BlockOptimizations.FluidKind.LAVA, true, false), "hide_water leaves lava alone");
		check(BlockOptimizations.shouldHideFluid(BlockOptimizations.FluidKind.LAVA, false, true), "hide_lava hides lava");
		check(BlockOptimizations.shouldHidePlacedHopper(true, true), "hide_hoppers hides placed hopper blocks");
		check(!BlockOptimizations.shouldHidePlacedHopper(false, true), "placed hoppers stay without hide_hoppers");
		check(BlockOptimizations.staticChestOpen(true, 0.5f) == 0f, "optimize_chests keeps closed chests shut");
		check(BlockOptimizations.staticChestOpen(true, 1f) == 1f, "an open chest keeps its lid pose");
	}

	private void testLimiterStateMachine() {
		// The mode gates everything: OFF never caps, MINIMIZED ignores a merely unfocused
		// window, UNFOCUSED ignores a focused one.
		check(FrameLimiter.capFor(FrameLimiterMode.OFF, true, false, Long.MAX_VALUE, 30, 15, 60, 5, 300) == FrameLimiter.NO_CAP,
			"OFF must never cap, not even minimized after ten minutes idle");
		check(FrameLimiter.capFor(FrameLimiterMode.MINIMIZED, false, false, 600_000L, 30, 15, 60, 5, 300) == FrameLimiter.NO_CAP,
			"MINIMIZED must not cap a window that is only unfocused");
		check(FrameLimiter.capFor(FrameLimiterMode.UNFOCUSED, false, true, 0L, 30, 15, 60, 5, 300) == FrameLimiter.NO_CAP,
			"UNFOCUSED must not cap a focused window with fresh input");
		// AFK tiers only escalate on top of the mode's window condition; a focused window
		// stays unlimited by us (vanilla's own inactivity option owns that case).
		check(FrameLimiter.capFor(FrameLimiterMode.UNFOCUSED, false, true, 600_000L, 30, 15, 60, 5, 300) == FrameLimiter.NO_CAP,
			"a focused window must stay uncapped by us even after ten minutes idle");

		// Background cap while the window condition holds (minimized counts as unfocused too).
		check(FrameLimiter.capFor(FrameLimiterMode.MINIMIZED, true, false, 0L, 30, 15, 60, 5, 300) == 30,
			"a minimized window takes the background cap");
		check(FrameLimiter.capFor(FrameLimiterMode.UNFOCUSED, false, false, 0L, 30, 15, 60, 5, 300) == 30,
			"an unfocused window takes the background cap");
		check(FrameLimiter.capFor(FrameLimiterMode.UNFOCUSED, true, true, 0L, 30, 15, 60, 5, 300) == 30,
			"a minimized-but-focused window still takes the background cap");

		// AFK thresholds are inclusive, and the long tier replaces the short one.
		check(FrameLimiter.capFor(FrameLimiterMode.UNFOCUSED, false, false, 59_999L, 30, 15, 60, 5, 300) == 30,
			"one tick before the AFK delay the background cap still applies");
		check(FrameLimiter.capFor(FrameLimiterMode.UNFOCUSED, false, false, 60_000L, 30, 15, 60, 5, 300) == 15,
			"exactly at the AFK delay the AFK cap applies");
		check(FrameLimiter.capFor(FrameLimiterMode.UNFOCUSED, true, false, 299_999L, 30, 15, 60, 5, 300) == 15,
			"one tick before the long AFK delay the AFK cap still applies");
		check(FrameLimiter.capFor(FrameLimiterMode.UNFOCUSED, true, false, 300_000L, 30, 15, 60, 5, 300) == 5,
			"exactly at the long AFK delay the long AFK cap applies");
		check(FrameLimiter.capFor(FrameLimiterMode.MINIMIZED, true, false, 600_000L, 30, 15, 60, 5, 300) == 5,
			"a minimized window escalates to the long AFK cap too");

		// The strictest applicable cap wins, not the latest tier.
		check(FrameLimiter.capFor(FrameLimiterMode.UNFOCUSED, false, false, 300_000L, 10, 30, 60, 20, 300) == 10,
			"a stricter background cap must beat a looser AFK cap");

		// The cap never drops below 1 FPS.
		check(FrameLimiter.capFor(FrameLimiterMode.MINIMIZED, true, false, 600_000L, 0, 0, 1, 0, 1) == 1,
			"even all-zero configured caps clamp to 1 FPS");

		// Vanilla deferral: ours applies only when stricter, and never raises a limit.
		check(FrameLimiter.applyCap(120, FrameLimiter.NO_CAP) == 120, "no own cap leaves the vanilla limit alone");
		check(FrameLimiter.applyCap(120, 30) == 30, "a stricter own cap applies");
		check(FrameLimiter.applyCap(120, 200) == 120, "a looser own cap must never raise the limit");
		check(FrameLimiter.applyCap(10, 30) == 10, "when vanilla throttles harder, vanilla wins");
		check(FrameLimiter.applyCap(10, 5) == 5, "when we throttle harder, we win");
		check(FrameLimiter.applyCap(0, 30) == 0, "an invalid vanilla limit passes through untouched");

		// Idle tracking is monotonic and clamped.
		FrameLimiter.noteInput(1_000L);
		check(FrameLimiter.idleMillis(1_500L) == 500L, "idle time is the distance to the last input");
		check(FrameLimiter.idleMillis(500L) == 0L, "idle time never goes negative");

		// The serialized enum form profiles will carry.
		AxolotlClient.config().frameLimiter.fromSerializedValue("limiter.unfocused");
		check(AxolotlClient.config().frameLimiter.get() == FrameLimiterMode.UNFOCUSED,
			"limiter must deserialize 'limiter.unfocused' to UNFOCUSED");
		AxolotlClient.config().frameLimiter.fromSerializedValue("limiter.minimized");
		check(AxolotlClient.config().frameLimiter.get() == FrameLimiterMode.MINIMIZED,
			"limiter must deserialize 'limiter.minimized' to MINIMIZED");
		AxolotlClient.config().frameLimiter.fromSerializedValue("limiter.afk");
		check(AxolotlClient.config().frameLimiter.get() == FrameLimiterMode.AFK,
			"limiter must deserialize 'limiter.afk' to AFK");
		AxolotlClient.config().frameLimiter.set(FrameLimiterMode.OFF);

		// Issue #188: AFK mode applies to a focused window and leaving AFK restores the
		// full rate on the next frame; the menu cap is a separate, combinable cap.
		check(FrameLimiter.capFor(FrameLimiterMode.AFK, false, true, 0L, 30, 15, 60, 5, 300) == FrameLimiter.NO_CAP,
			"AFK mode must not cap a focused window with fresh input");
		check(FrameLimiter.capFor(FrameLimiterMode.AFK, false, true, 60_000L, 30, 15, 60, 5, 300) == 15,
			"AFK mode must apply the AFK cap to a focused window after the delay");
		FrameLimiter.noteInput(200_000L);
		check(FrameLimiter.capFor(FrameLimiterMode.AFK, false, true, FrameLimiter.idleMillis(200_016L), 30, 15, 60, 5, 300)
			== FrameLimiter.NO_CAP, "leaving AFK must restore the full frame rate on the next frame");
		check(FrameLimiter.menuCap(true, 60) == 60 && FrameLimiter.menuCap(false, 60) == FrameLimiter.NO_CAP,
			"the menu cap applies only while a screen is open");
		check(AxolotlClient.config().hudFrameLimit.get() == 60,
			"hud_frame_limit must default to 60 FPS (issue #189)");
		check(FrameLimiter.strictest(FrameLimiter.NO_CAP, 60) == 60 && FrameLimiter.strictest(30, 60) == 30,
			"combining caps must keep the stricter one");
	}

	/**
	 * Issue #247: PackDisplayHud caches pack icons by pack id and parsed pack.mcmeta
	 * descriptions, and skips rebuilding when the selected-pack signature is unchanged.
	 * The resource reload event is driven directly (the same path vanilla reloads take)
	 * so the test does not need a full texture reload; option toggles pin the rebuild
	 * path, cache reuse and restored row heights/bounds.
	 */
	private void testPackDisplayMetadataCaching(ClientGameTestContext context) {
		boolean trimWas = context.computeOnClient(mc -> packDisplayHud().trimExtension.get());
		boolean descriptionWas = context.computeOnClient(mc -> packDisplayHud().displayDescription.get());
		try {
			// Known baseline: descriptions off, extension trimming on.
			context.runOnClient(mc -> {
				PackDisplayHud hud = packDisplayHud();
				hud.trimExtension.set(true);
				hud.displayDescription.set(false);
				hud.update();
			});
			int rebuilds = context.computeOnClient(mc -> packDisplayHud().rebuildCount());
			int iconLoads = context.computeOnClient(mc -> packDisplayHud().iconLoadCount());
			int descriptionParses = context.computeOnClient(mc -> packDisplayHud().descriptionParseCount());
			List<PackDisplayHud.PackWidget> widgets = context.computeOnClient(mc -> new ArrayList<>(packDisplayHud().widgets));
			check(!widgets.isEmpty(), "PackDisplayHud must build at least the vanilla pack widget in the gametest client");
			int[] bounds = context.computeOnClient(mc -> new int[]{
				packDisplayHud().getContentWidth(), packDisplayHud().getContentHeight()});
			StringBuilder widgetDump = new StringBuilder();
			for (PackDisplayHud.PackWidget widget : widgets) {
				widgetDump.append('[').append(widget.getName()).append(" h=").append(widget.height())
					.append(" d=").append(widget.description()).append(']');
			}
			check(bounds[1] == sumHeights(widgets) + 1,
				"content height must be the sum of widget heights + 1, got " + bounds[1]
					+ " expected " + (sumHeights(widgets) + 1) + " width=" + bounds[0]
					+ " widgets=" + widgets.size() + " " + widgetDump);

			// Unchanged selection and options: repeated reload events must not rebuild or
			// touch any pack resource / icon / description cache.
			context.runOnClient(mc -> {
				Events.END_RESOURCE_RELOAD.invoker().run();
				Events.END_RESOURCE_RELOAD.invoker().run();
			});
			context.waitTicks(1);
			check(context.computeOnClient(mc -> packDisplayHud().rebuildCount()) == rebuilds,
				"an unchanged selected-pack signature must skip rebuilding");
			check(context.computeOnClient(mc -> packDisplayHud().iconLoadCount()) == iconLoads,
				"a skipped reload must not reload any pack icon");
			check(context.computeOnClient(mc -> packDisplayHud().descriptionParseCount()) == descriptionParses,
				"a skipped reload must not parse any pack.mcmeta");
			check(context.computeOnClient(mc -> sameWidgets(packDisplayHud().widgets, widgets)),
				"a skipped reload must keep the exact same widget instances");
			check(context.computeOnClient(mc -> packDisplayHud().getContentWidth()) == bounds[0]
				&& context.computeOnClient(mc -> packDisplayHud().getContentHeight()) == bounds[1],
				"a skipped reload must leave content bounds unchanged");

			// Enabling descriptions changes the build key: widgets rebuild, icons stay cached,
			// and each pack id's pack.mcmeta is parsed for the first time.
			context.runOnClient(mc -> {
				packDisplayHud().displayDescription.set(true);
				packDisplayHud().update();
			});
			check(context.computeOnClient(mc -> packDisplayHud().rebuildCount()) == rebuilds + 1,
				"toggling display_description must rebuild the widgets on the next update");
			check(context.computeOnClient(mc -> packDisplayHud().iconLoadCount()) == iconLoads,
				"rebuilding for display_description must reuse cached icons");
			int parsesAfterEnable = context.computeOnClient(mc -> packDisplayHud().descriptionParseCount());
			check(parsesAfterEnable > descriptionParses && parsesAfterEnable <= descriptionParses + widgets.size(),
				"enabling descriptions must parse each pack id once: " + descriptionParses + " -> " + parsesAfterEnable
					+ " for " + widgets.size() + " widgets");
			List<PackDisplayHud.PackWidget> describedWidgets = context.computeOnClient(mc -> new ArrayList<>(packDisplayHud().widgets));
			check(!sameWidgets(describedWidgets, widgets), "a changed build key must create new widget instances");
			for (PackDisplayHud.PackWidget widget : describedWidgets) {
				check((widget.description() != null) == (widget.height() == 26),
					"description row height must be 26 only when a description exists for " + widget.getName());
			}
			int describedHeight = context.computeOnClient(mc -> packDisplayHud().getContentHeight());
			check(describedHeight == sumHeights(describedWidgets) + 1,
				"content height after enabling descriptions must follow row heights, got " + describedHeight);

			// Disable then re-enable descriptions: cache hits (including cached absence) mean
			// no pack.mcmeta is reopened, and icons are still reused.
			context.runOnClient(mc -> {
				packDisplayHud().displayDescription.set(false);
				packDisplayHud().update();
			});
			check(context.computeOnClient(mc -> packDisplayHud().rebuildCount()) == rebuilds + 2,
				"toggling display_description off must rebuild");
			check(context.computeOnClient(mc -> packDisplayHud().descriptionParseCount()) == parsesAfterEnable,
				"disabling descriptions must not parse pack.mcmeta");
			for (PackDisplayHud.PackWidget widget : context.computeOnClient(mc -> new ArrayList<>(packDisplayHud().widgets))) {
				check(widget.height() == 17, "description rows must collapse to 17 when descriptions are off");
			}

			context.runOnClient(mc -> {
				packDisplayHud().displayDescription.set(true);
				packDisplayHud().update();
			});
			check(context.computeOnClient(mc -> packDisplayHud().rebuildCount()) == rebuilds + 3,
				"re-enabling display_description must rebuild");
			check(context.computeOnClient(mc -> packDisplayHud().descriptionParseCount()) == parsesAfterEnable,
				"cached descriptions (including absent ones) must be reused when re-enabled");
			check(context.computeOnClient(mc -> packDisplayHud().iconLoadCount()) == iconLoads,
				"icon cache must be reused across every rebuild");
			check(context.computeOnClient(mc -> sameDescriptions(packDisplayHud().widgets, describedWidgets)),
				"re-enabling descriptions must show the same cached descriptions");

			// Toggling trim_extension also changes the build key and rebuilds with cached metadata.
			context.runOnClient(mc -> {
				packDisplayHud().trimExtension.set(false);
				packDisplayHud().update();
			});
			check(context.computeOnClient(mc -> packDisplayHud().rebuildCount()) == rebuilds + 4,
				"toggling trim_extension must rebuild the widgets on the next update");
			check(context.computeOnClient(mc -> packDisplayHud().iconLoadCount()) == iconLoads,
				"trim_extension rebuild must reuse cached icons");
			check(context.computeOnClient(mc -> packDisplayHud().descriptionParseCount()) == parsesAfterEnable,
				"trim_extension rebuild must reuse cached descriptions");
			check(context.computeOnClient(mc -> packDisplayHud().getContentHeight()) == sumHeights(describedWidgets) + 1,
				"trim_extension rebuild must keep the row-height bounds rule");
		} finally {
			context.runOnClient(mc -> {
				PackDisplayHud hud = packDisplayHud();
				hud.trimExtension.set(trimWas);
				hud.displayDescription.set(descriptionWas);
				hud.update();
			});
		}
	}

	private static PackDisplayHud packDisplayHud() {
		PackDisplayHud hud = (PackDisplayHud) HudManager.getInstance().get(PackDisplayHud.ID);
		if (hud == null) {
			throw new AssertionError("PackDisplayHud not registered");
		}
		return hud;
	}

	private static int sumHeights(List<PackDisplayHud.PackWidget> widgets) {
		int sum = 0;
		for (PackDisplayHud.PackWidget widget : widgets) {
			sum += widget.height();
		}
		return sum;
	}

	private static boolean sameWidgets(List<PackDisplayHud.PackWidget> current, List<PackDisplayHud.PackWidget> expected) {
		if (current.size() != expected.size()) return false;
		for (int i = 0; i < expected.size(); i++) {
			if (current.get(i) != expected.get(i)) return false;
		}
		return true;
	}

	private static boolean sameDescriptions(List<PackDisplayHud.PackWidget> current, List<PackDisplayHud.PackWidget> expected) {
		if (current.size() != expected.size()) return false;
		for (int i = 0; i < expected.size(); i++) {
			String a = current.get(i).description();
			String b = expected.get(i).description();
			if (a == null ? b != null : !a.equals(b)) return false;
		}
		return true;
	}

	/**
	 * While a client gametest runs, {@code FramerateLimitTrackerMixin} must leave the
	 * framerate limit completely alone, or every screenshot-driven test in this suite
	 * would suddenly render at the capped rate.
	 */
	private void testLimiterNeverThrottlesGameTests(ClientGameTestContext context) {
		// The property the mixin keys off must actually be set while gametests run;
		// otherwise the comparison below would pass vacuously on a focused window.
		check(System.getProperty("fabric.client.gametest") != null,
			"the client gametest launcher must set the fabric.client.gametest property the limiter checks");
		int before = context.computeOnClient(mc -> mc.getFramerateLimitTracker().getFramerateLimit());
		context.runOnClient(mc -> AxolotlClient.config().frameLimiter.set(FrameLimiterMode.UNFOCUSED));
		context.waitTicks(5);
		int during = context.computeOnClient(mc -> mc.getFramerateLimitTracker().getFramerateLimit());
		check(before == during, "the limiter must not touch the framerate during a client gametest ("
			+ before + " before, " + during + " with UNFOCUSED set)");
	}

	private void testRenderHideToggles(ClientGameTestContext context, TestSingleplayerContext world) {
		context.runOnClient(mc -> {
			AxolotlClient.config().disableTntFlash.set(true);
			AxolotlClient.config().hideLightningBolts.set(true);
			AxolotlClient.config().hideHoppers.set(true);
			AxolotlClient.config().hideDistantEntities.set(true);
			// A tight radius so the summoned cow (~40 blocks out) is clearly beyond it.
			AxolotlClient.config().entityRenderDistance.set(16);
		});

		// A matrix of entities around the player: near TNT (must stay visible), a dropped
		// hopper and a hopper minecart (hidden by hide_hoppers), a distant cow (hidden by
		// hide_distant_entities) and a lightning bolt (hidden by hide_lightning_bolts).
		world.getServer().runCommand("summon minecraft:tnt ~10 ~ ~10");
		world.getServer().runCommand("summon minecraft:item ~2 ~ ~2 {Item:{id:\"minecraft:hopper\",count:1}}");
		world.getServer().runCommand("summon minecraft:hopper_minecart ~4 ~ ~4");
		world.getServer().runCommand("summon minecraft:cow ~40 ~ ~40");
		// Lightning bolts only live a couple of ticks; assert on it if the client saw it at all.
		world.getServer().runCommand("summon minecraft:lightning_bolt ~20 ~ ~20");
		context.waitTicks(20);

		ItemEntity hopperItem = context.computeOnClient(this::findHopperItem);
		check(hopperItem != null, "the summoned hopper item should exist on the client");
		MinecartHopper hopperCart = context.computeOnClient(this::findHopperCart);
		check(hopperCart != null, "the summoned hopper minecart should exist on the client");
		Entity cow = context.computeOnClient(this::findCow);
		check(cow != null, "the summoned cow should exist on the client");
		PrimedTnt tnt = context.computeOnClient(this::findTnt);
		check(tnt != null, "the summoned TNT should still be primed on the client");

		check(context.computeOnClient(mc -> PerformanceHides.shouldSkipEntity(hopperItem, cameraX(mc), cameraZ(mc))),
			"a dropped hopper must be skipped while hide_hoppers is on");
		check(context.computeOnClient(mc -> PerformanceHides.shouldSkipEntity(hopperCart, cameraX(mc), cameraZ(mc))),
			"a hopper minecart must be skipped while hide_hoppers is on");
		check(context.computeOnClient(mc -> PerformanceHides.shouldSkipEntity(cow, cameraX(mc), cameraZ(mc))),
			"a cow beyond the entity render distance must be skipped");
		check(!context.computeOnClient(mc -> PerformanceHides.shouldSkipEntity(tnt, cameraX(mc), cameraZ(mc))),
			"nearby TNT must stay visible");
		check(context.computeOnClient(mc -> !PerformanceHides.shouldSkipEntity(mc.player, cameraX(mc), cameraZ(mc))),
			"the player must never be hidden from their own view");
		LightningBolt bolt = context.computeOnClient(this::findLightningBolt);
		if (bolt != null) {
			check(context.computeOnClient(mc -> PerformanceHides.shouldSkipEntity(bolt, cameraX(mc), cameraZ(mc))),
				"a lightning bolt must be skipped while hide_lightning_bolts is on");
		}

		// Render frames with everything enabled: mid-fuse TNT proves the flash-suppressed
		// submit path runs without crashing, and the hidden entities prove the visibility
		// gate holds up against real render states.
		context.waitTicks(10);
		context.takeScreenshot("performance-hide-toggles-on");

		// Disable and verify the guard restores everything.
		context.runOnClient(mc -> {
			AxolotlClient.config().hideHoppers.set(false);
			AxolotlClient.config().hideDistantEntities.set(false);
			AxolotlClient.config().hideLightningBolts.set(false);
			AxolotlClient.config().disableTntFlash.set(false);
		});
		context.waitTicks(10);
		check(!context.computeOnClient(mc -> PerformanceHides.shouldSkipEntity(hopperItem, cameraX(mc), cameraZ(mc))),
			"a dropped hopper must render again once hide_hoppers is off");
		Entity cowAgain = context.computeOnClient(this::findCow);
		check(cowAgain == null || !context.computeOnClient(mc -> PerformanceHides.shouldSkipEntity(cowAgain, cameraX(mc), cameraZ(mc))),
			"a distant cow must render again once hide_distant_entities is off");
		context.takeScreenshot("performance-hide-toggles-off");

		// Let the remaining fuse burn out away from anything the later tests need.
		context.waitTicks(60);
	}

	/**
	 * Issue #192: hide_tnt / hide_sand must skip the block-model submits while the entities
	 * keep existing (physics unchanged), and minimal must replace the submits with the flat
	 * cube; the counters prove each render path actually fired.
	 */
	private void testMinimalAndHiddenRendering(ClientGameTestContext context, TestSingleplayerContext world) {
		context.runOnClient(mc -> {
			AxolotlClient.config().hideTnt.set(true);
			AxolotlClient.config().hideSand.set(true);
			AxolotlClient.config().minimal.set(false);
		});
		world.getServer().runCommand("summon minecraft:tnt ~6 ~6 ~6 {fuse:400}");
		world.getServer().runCommand("summon minecraft:sand ~3 ~12 ~3");
		context.waitTicks(5);

		int tntHiddenBefore = context.computeOnClient(mc -> PerformanceStats.tntHiddenCount());
		int sandHiddenBefore = context.computeOnClient(mc -> PerformanceStats.fallingBlockHiddenCount());
		context.waitTicks(10);
		int tntHiddenAfter = context.computeOnClient(mc -> PerformanceStats.tntHiddenCount());
		int sandHiddenAfter = context.computeOnClient(mc -> PerformanceStats.fallingBlockHiddenCount());
		check(tntHiddenAfter > tntHiddenBefore, "hide_tnt must skip the TNT block-model submit every frame");
		check(sandHiddenAfter > sandHiddenBefore, "hide_sand must skip the falling-block submit every frame");
		check(context.computeOnClient(this::findTnt) != null, "hidden primed TNT must still exist as an entity");
		check(context.computeOnClient(this::findFallingSand) != null, "hidden falling sand must still exist as an entity");

		context.runOnClient(mc -> {
			AxolotlClient.config().hideTnt.set(false);
			AxolotlClient.config().hideSand.set(false);
			AxolotlClient.config().minimal.set(true);
		});
		world.getServer().runCommand("summon minecraft:sand ~-3 ~12 ~3");
		context.waitTicks(3);
		int tntMinimalBefore = context.computeOnClient(mc -> PerformanceStats.tntMinimalCount());
		int sandMinimalBefore = context.computeOnClient(mc -> PerformanceStats.fallingBlockMinimalCount());
		context.waitTicks(10);
		int tntMinimalAfter = context.computeOnClient(mc -> PerformanceStats.tntMinimalCount());
		int sandMinimalAfter = context.computeOnClient(mc -> PerformanceStats.fallingBlockMinimalCount());
		check(tntMinimalAfter > tntMinimalBefore, "minimal must draw the TNT cube instead of the block model");
		check(sandMinimalAfter > sandMinimalBefore, "minimal must draw the falling-block cube instead of the block model");
		context.takeScreenshot("performance-minimal-rendering");

		context.runOnClient(mc -> {
			AxolotlClient.config().minimal.set(false);
			AxolotlClient.config().hideTnt.set(false);
			AxolotlClient.config().hideSand.set(false);
		});
		context.waitTicks(5);
	}

	/**
	 * Issue #190 entity optimizations on real summoned entities: a custom-named armour stand
	 * hologram and a nearby cow, hidden by hide_holograms / hide_mobs, with the local player
	 * still exempt. The other options stay enabled while frames render so their injection
	 * points (display-name cache, mob name-tag hiding, upside-down check, hologram body,
	 * entity collisions) are all exercised.
	 */
	private void testEntityOptimizationOptions(ClientGameTestContext context, TestSingleplayerContext world) {
		world.getServer().runCommand("summon minecraft:armor_stand ~2 ~ ~2 {CustomName:'\"Hologram\"',CustomNameVisible:1b}");
		world.getServer().runCommand("summon minecraft:cow ~3 ~ ~3");
		context.waitTicks(20);

		ArmorStand stand = context.computeOnClient(this::findArmorStand);
		check(stand != null, "the summoned armour stand hologram should exist on the client");
		Entity nearCow = context.computeOnClient(this::findCow);
		check(nearCow != null, "the summoned cow should exist on the client");

		context.runOnClient(mc -> {
			AxolotlClient.config().hideHolograms.set(true);
			AxolotlClient.config().hideMobs.set(true);
			AxolotlClient.config().optimizeHolograms.set(true);
			AxolotlClient.config().hideMobNametags.set(true);
			AxolotlClient.config().disableUpsideDownChecks.set(true);
			AxolotlClient.config().optimizeDisplayName.set(true);
			AxolotlClient.config().optimizeEntityCollisions.set(true);
		});
		context.waitTicks(10);
		check(context.computeOnClient(mc -> PerformanceHides.shouldSkipEntity(stand, cameraX(mc), cameraZ(mc))),
			"a custom-named armour stand hologram must be skipped while hide_holograms is on");
		check(context.computeOnClient(mc -> PerformanceHides.shouldSkipEntity(nearCow, cameraX(mc), cameraZ(mc))),
			"a cow must be skipped while hide_mobs is on");
		check(context.computeOnClient(mc -> !PerformanceHides.shouldSkipEntity(mc.player, cameraX(mc), cameraZ(mc))),
			"the local player must stay visible while hide_mobs is on");
		context.takeScreenshot("performance-entity-optimizations-on");

		context.runOnClient(mc -> {
			AxolotlClient.config().hideHolograms.set(false);
			AxolotlClient.config().hideMobs.set(false);
			AxolotlClient.config().optimizeHolograms.set(false);
			AxolotlClient.config().hideMobNametags.set(false);
			AxolotlClient.config().disableUpsideDownChecks.set(false);
			AxolotlClient.config().optimizeDisplayName.set(false);
			AxolotlClient.config().optimizeEntityCollisions.set(false);
		});
		context.waitTicks(10);
		check(context.computeOnClient(mc -> !PerformanceHides.shouldSkipEntity(stand, cameraX(mc), cameraZ(mc))),
			"the armour stand hologram must render again once hide_holograms is off");
	}

	private ArmorStand findArmorStand(Minecraft mc) {
		if (mc.level == null) return null;
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity instanceof ArmorStand stand && stand.getCustomName() != null) {
				return stand;
			}
		}
		return null;
	}

	private double cameraX(Minecraft mc) {
		return mc.gameRenderer.mainCamera().position().x;
	}

	private double cameraZ(Minecraft mc) {
		return mc.gameRenderer.mainCamera().position().z;
	}

	private ItemEntity findHopperItem(Minecraft mc) {
		if (mc.level == null) return null;
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity instanceof ItemEntity item && item.getItem().is(Items.HOPPER)) {
				return item;
			}
		}
		return null;
	}

	private MinecartHopper findHopperCart(Minecraft mc) {
		if (mc.level == null) return null;
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity instanceof MinecartHopper cart) {
				return cart;
			}
		}
		return null;
	}

	private Entity findCow(Minecraft mc) {
		if (mc.level == null) return null;
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity instanceof Cow) {
				return entity;
			}
		}
		return null;
	}

	private PrimedTnt findTnt(Minecraft mc) {
		if (mc.level == null) return null;
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity instanceof PrimedTnt tnt) {
				return tnt;
			}
		}
		return null;
	}

	private FallingBlockEntity findFallingSand(Minecraft mc) {
		if (mc.level == null) return null;
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity instanceof FallingBlockEntity falling && falling.getBlockState().is(Blocks.SAND)) {
				return falling;
			}
		}
		return null;
	}

	private LightningBolt findLightningBolt(Minecraft mc) {
		if (mc.level == null) return null;
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity instanceof LightningBolt bolt) {
				return bolt;
			}
		}
		return null;
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
