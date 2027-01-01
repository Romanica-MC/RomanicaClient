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

import com.mojang.blaze3d.platform.InputConstants;
import io.github.axolotlclient.AxolotlClient;
import io.github.axolotlclient.AxolotlClientConfigCommon.MenuTheme;
import io.github.axolotlclient.imperium.hud.HudEditorAnchors;
import io.github.axolotlclient.imperium.hud.ImperiumHudEditScreen;
import io.github.axolotlclient.imperium.menu.ImperiumMenuScreen;
import io.github.axolotlclient.modules.hud.HudManager;
import io.github.axolotlclient.modules.hud.gui.component.HudEntry;
import io.github.axolotlclient.modules.hud.gui.layout.AnchorPoint;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/**
 * The HUD editor v2 acceptance run (docs/design/README.md, "HUD editor"): selects an element
 * through the new selection model, drives the keyboard nudging and the bounded undo/redo
 * stack, exercises the context menu (anchor picker, reset, settings-through-the-menu), and
 * screenshots the editor with the snap guides, toolbar and help panel visible.
 */
public class HudEditorGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // headless "ci" subset: this suite needs rendering
		GametestBookkeeping.executed(getClass().getSimpleName());
		romanicaHudDefaultsAreDistinct(context);
		setTheme(context, MenuTheme.IMPERIUM);
		double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			// Park the FPS HUD at a known quiet spot so every click target is deterministic.
			context.runOnClient(mc -> {
				HudEntry fps = fpsHud();
				fps.setEnabled(true);
				fps.clearBoundsDependencies();
				fps.setPos((int) (mc.getWindow().getGuiScaledWidth() * 0.3), (int) (mc.getWindow().getGuiScaledHeight() * 0.3));
				fps.setScale(1f);
				HudEditorAnchors.apply(fps, AnchorPoint.TOP_LEFT);
				fps.onBoundsUpdate();
				// The run directory keeps config between runs; the snap-guides step needs snapping on.
				if (!HudManager.getInstance().isSnappingEnabled()) {
					HudManager.getInstance().toggleSnapping();
				}
			});

			context.setScreen(() -> new ImperiumHudEditScreen(null));
			context.waitTicks(5);
			context.takeScreenshot("hud-editor-v2-toolbar");

			helpPanelToggles(context);

			snappingChipToggles(context);

			selectAndNudge(context, scale);

			dragWithGuides(context, scale);

			dragWithAltSkipsSnap(context, scale);

			edgeHandlesResizeOneAxis(context, scale);

			hoverChrome(context, scale);

			toolbarControls(context, scale);

			contextMenu(context, scale);
		}
	}

	/** The circular "?" button opens the shortcut panel; the H key toggles it too. */
	private void helpPanelToggles(ClientGameTestContext context) {
		int[] help = context.computeOnClient(mc -> editor(mc).helpButtonCenter());
		clickGui(context, scale(context), help);
		context.waitTicks(3);
		check(context.computeOnClient(mc -> editor(mc).isHelpOpen()), "the ? button should open the help panel");
		context.takeScreenshot("hud-editor-v2-help");

		clickGui(context, scale(context), help);
		context.waitTicks(2);
		check(!context.computeOnClient(mc -> editor(mc).isHelpOpen()), "clicking ? again should close the help panel");

		context.getInput().pressKey(InputConstants.KEY_H);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> editor(mc).isHelpOpen()), "H should toggle the help panel back on");
		context.getInput().pressKey(InputConstants.KEY_H);
		context.waitTicks(2);
		check(!context.computeOnClient(mc -> editor(mc).isHelpOpen()), "H should close it again");
	}

	/** The Snapping chip flips the global snapping option (and back). */
	private void snappingChipToggles(ClientGameTestContext context) {
		boolean before = context.computeOnClient(mc -> HudManager.getInstance().isSnappingEnabled());
		clickGui(context, scale(context), context.computeOnClient(mc -> editor(mc).chipCenter("snapping")));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> HudManager.getInstance().isSnappingEnabled()) != before,
			"the Snapping chip should flip snapping");
		clickGui(context, scale(context), context.computeOnClient(mc -> editor(mc).chipCenter("snapping")));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> HudManager.getInstance().isSnappingEnabled()) == before,
			"the Snapping chip should flip snapping back");
	}

	/** Click-select, arrow nudges (1px / Shift 10px), coalescing undo, redo, Delete-hides. */
	private void selectAndNudge(ClientGameTestContext context, double scale) {
		clickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
		String selected = context.computeOnClient(mc -> editor(mc).selectedEntryId());
		check(selected != null && selected.endsWith("fpshud"), "clicking an element should select it, got " + selected);
		check(context.computeOnClient(mc -> editor(mc).undoDepth()) == 0,
			"selecting an element without moving it must not record history");

		int x0 = context.computeOnClient(mc -> fpsHud().getTrueBounds().x());
		context.getInput().pressKey(InputConstants.KEY_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> fpsHud().getTrueBounds().x()) == x0 - 1, "an arrow should nudge one pixel");
		context.getInput().pressKey(InputConstants.KEY_LEFT);
		context.waitTicks(1);
		context.getInput().pressKey(InputConstants.KEY_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> fpsHud().getTrueBounds().x()) == x0 - 3, "three left arrows should move three pixels");
		check(context.computeOnClient(mc -> editor(mc).undoDepth()) == 1,
			"a nudge burst should coalesce into one undo entry, got " + context.computeOnClient(mc -> editor(mc).undoDepth()));
		context.takeScreenshot("hud-editor-v2-selected");

		undo(context);
		check(context.computeOnClient(mc -> fpsHud().getTrueBounds().x()) == x0, "Ctrl+Z should undo the whole nudge burst");
		check(context.computeOnClient(mc -> editor(mc).redoDepth()) == 1, "undo should feed the redo stack");
		redo(context);
		check(context.computeOnClient(mc -> fpsHud().getTrueBounds().x()) == x0 - 3, "Ctrl+Y should redo the nudge burst");

		context.getInput().holdShift();
		context.getInput().pressKey(InputConstants.KEY_RIGHT);
		context.getInput().releaseShift();
		context.waitTicks(2);
		check(context.computeOnClient(mc -> fpsHud().getTrueBounds().x()) == x0 + 7, "Shift+Arrow should nudge ten pixels");

		undo(context);
		check(context.computeOnClient(mc -> fpsHud().getTrueBounds().x()) == x0, "undo should cover the shifted nudge too");

		// Delete hides the selected element; undo brings it back.
		context.getInput().pressKey(InputConstants.KEY_DELETE);
		context.waitTicks(2);
		check(!context.computeOnClient(mc -> fpsHud().isEnabled()), "Delete should disable the selected element");
		undo(context);
		check(context.computeOnClient(mc -> fpsHud().isEnabled()), "undo should re-enable the hidden element");

		// Re-select for the drag below (hide cleared the selection).
		clickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> editor(mc).selectedEntryId()) != null, "the element should be selectable again");
	}

	/**
	 * Drag the element to the exact screen centre with the help panel open (H): the screenshot
	 * shows the accent snap guides, the snap hint pill, the selection handles, the toolbar and
	 * the help panel together.
	 */
	private void dragWithGuides(ClientGameTestContext context, double scale) {
		int[] start = fpsCenter(context);
		int[] centre = context.computeOnClient(mc -> new int[]{
			mc.getWindow().getGuiScaledWidth() / 2, mc.getWindow().getGuiScaledHeight() / 2
		});
		context.getInput().setCursorPos(start[0] * scale, start[1] * scale);
		context.waitTicks(2); // the editor picks move/resize from the hovered element while rendering
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.KEY_H); // help stays reachable mid-drag
		context.getInput().setCursorPos(centre[0] * scale, centre[1] * scale);
		context.waitTicks(3);
		int[] landed = context.computeOnClient(mc -> {
			var b = fpsHud().getTrueBounds();
			return new int[]{b.x() + b.width() / 2, b.y() + b.height() / 2};
		});
		check(Math.abs(landed[0] - centre[0]) <= 4 && Math.abs(landed[1] - centre[1]) <= 4,
			"dragging to the centre should snap the element's centre to it, landed " + landed[0] + "," + landed[1]);
		check(context.computeOnClient(mc -> editor(mc).isHelpOpen()), "H should keep the help panel open mid-drag");
		context.takeScreenshot("hud-editor-v2-guides");
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.KEY_H); // close the panel so later left clicks pass through
		context.waitTicks(2);
		check(context.computeOnClient(mc -> editor(mc).undoDepth()) == 1, "a real drag should record one undo entry");

		// Step off the centre so later right-clicks cannot hit the crosshair instead.
		context.getInput().holdShift();
		context.getInput().pressKey(InputConstants.KEY_DOWN);
		context.waitTicks(1);
		context.getInput().pressKey(InputConstants.KEY_RIGHT);
		context.waitTicks(1);
		context.getInput().pressKey(InputConstants.KEY_RIGHT);
		context.getInput().releaseShift();
		context.waitTicks(2);
	}

	/**
	 * Holding Alt while dragging disables snapping (docs/design/README.md, "HUD editor"):
	 * drag the element's centre to 3 px off the screen centre — inside the snap threshold —
	 * and it must land off-centre, where the same drag without Alt snaps dead-on (covered by
	 * dragWithGuides above).
	 */
	private void dragWithAltSkipsSnap(ClientGameTestContext context, double scale) {
		clickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> editor(mc).selectedEntryId()) != null,
			"the element should be selected before the Alt drag");
		int[] start = fpsCenter(context);
		int[] centre = context.computeOnClient(mc -> new int[]{
			mc.getWindow().getGuiScaledWidth() / 2, mc.getWindow().getGuiScaledHeight() / 2
		});
		int[] target = new int[]{centre[0] + 3, centre[1]};
		context.getInput().setCursorPos(start[0] * scale, start[1] * scale);
		context.waitTicks(2); // the editor picks move/resize from the hovered element while rendering
		context.getInput().holdAlt();
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(target[0] * scale, target[1] * scale);
		context.waitTicks(3);
		int[] landed = context.computeOnClient(mc -> {
			var b = fpsHud().getTrueBounds();
			return new int[]{b.x() + b.width() / 2, b.y() + b.height() / 2};
		});
		context.getInput().releaseAlt();
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		check(landed[0] != centre[0],
			"an Alt-drag 3px off centre must not snap onto the centre line, landed x=" + landed[0]);
		check(Math.abs(landed[0] - target[0]) <= 4 && Math.abs(landed[1] - target[1]) <= 4,
			"the Alt-drag should land at the raw cursor target, landed " + landed[0] + "," + landed[1]
				+ " target " + target[0] + "," + target[1]);
		context.takeScreenshot("hud-editor-v2-alt-drag");

		// Undo the drag so the context-menu steps start from the parked position again.
		undo(context);
		clickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
	}

	/**
	 * The four edge-midpoint handles resize on their own axis only: dragging across the edge
	 * changes the scale, dragging along it must not, and the opposite edge stays pinned for
	 * the top/left handles. Shrinking the right edge also has to work (a max() of both axis
	 * ratios would ignore it because the untouched axis ratio is 1).
	 */
	private void edgeHandlesResizeOneAxis(ClientGameTestContext context, double scale) {
		// Park the element at the quiet spot again so every handle target is deterministic.
		context.runOnClient(mc -> {
			HudEntry fps = fpsHud();
			fps.clearBoundsDependencies();
			fps.setPos((int) (mc.getWindow().getGuiScaledWidth() * 0.3), (int) (mc.getWindow().getGuiScaledHeight() * 0.3));
			fps.setScale(1f);
			fps.onBoundsUpdate();
		});
		context.waitTicks(2);
		clickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
		float base = context.computeOnClient(mc -> fpsHud().getScale());

		// right-mid: horizontal drag grows the scale by the width ratio, vertical movement does nothing
		int[] b = fpsBounds(context);
		int handleY = b[1] + b[3] / 2;
		int left = b[0];
		float grown = dragHandle(context, scale, b[0] + b[2], handleY, b[0] + b[2] + 10, handleY);
		check(grown > base + 0.01f, "the right-mid handle should grow the scale, " + base + " -> " + grown);
		float expected = base * (b[2] + 10f) / b[2];
		check(Math.abs(grown - expected) < 0.05f,
			"the right-mid handle should scale by width only: expected ~" + expected + ", got " + grown);
		check(Math.abs(fpsBounds(context)[0] - left) <= 1,
			"the right-mid handle should keep the left edge fixed");
		context.getInput().setCursorPos((b[0] + b[2] + 10) * scale, (handleY + 10) * scale);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> fpsHud().getScale()) == grown,
			"vertical movement must not change the scale while dragging the right-mid handle");
		releaseDrag(context);
		undo(context);
		check(context.computeOnClient(mc -> fpsHud().getScale()) == base, "undo should restore the base scale");

		// right-mid inward: shrinking must resize too
		b = fpsBounds(context);
		handleY = b[1] + b[3] / 2;
		left = b[0];
		float shrunk = dragHandle(context, scale, b[0] + b[2], handleY, b[0] + b[2] - 10, handleY);
		check(shrunk < base - 0.01f, "dragging the right-mid handle inward should shrink, " + base + " -> " + shrunk);
		check(Math.abs(fpsBounds(context)[0] - left) <= 1,
			"shrinking from the right-mid handle should keep the left edge fixed");
		releaseDrag(context);
		undo(context);

		// top-mid: vertical drag grows the scale, horizontal movement does nothing, bottom edge pinned
		b = fpsBounds(context);
		int handleX = b[0] + b[2] / 2;
		int bottom = b[1] + b[3];
		float taller = dragHandle(context, scale, handleX, b[1], handleX, b[1] - 6);
		check(taller > base + 0.01f, "the top-mid handle should grow the scale, " + base + " -> " + taller);
		context.getInput().setCursorPos((handleX + 10) * scale, (b[1] - 6) * scale);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> fpsHud().getScale()) == taller,
			"horizontal movement must not change the scale while dragging the top-mid handle");
		check(Math.abs(context.computeOnClient(mc -> fpsHud().getTrueBounds().yEnd()) - bottom) <= 1,
			"the top-mid handle should keep the bottom edge fixed");
		releaseDrag(context);
		undo(context);

		// left-mid: horizontal drag grows the scale, vertical movement does nothing, right edge pinned
		b = fpsBounds(context);
		handleY = b[1] + b[3] / 2;
		int right = b[0] + b[2];
		float wider = dragHandle(context, scale, b[0], handleY, b[0] - 8, handleY);
		check(wider > base + 0.01f, "the left-mid handle should grow the scale, " + base + " -> " + wider);
		context.getInput().setCursorPos((b[0] - 8) * scale, (handleY + 10) * scale);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> fpsHud().getScale()) == wider,
			"vertical movement must not change the scale while dragging the left-mid handle");
		check(Math.abs(context.computeOnClient(mc -> fpsHud().getTrueBounds().xEnd()) - right) <= 1,
			"the left-mid handle should keep the right edge fixed");
		releaseDrag(context);
		undo(context);

		// bottom-mid: vertical drag grows the scale, horizontal movement does nothing
		b = fpsBounds(context);
		handleX = b[0] + b[2] / 2;
		int top = b[1];
		float deeper = dragHandle(context, scale, handleX, b[1] + b[3], handleX, b[1] + b[3] + 6);
		check(deeper > base + 0.01f, "the bottom-mid handle should grow the scale, " + base + " -> " + deeper);
		context.getInput().setCursorPos((handleX + 10) * scale, (b[1] + b[3] + 6) * scale);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> fpsHud().getScale()) == deeper,
			"horizontal movement must not change the scale while dragging the bottom-mid handle");
		check(Math.abs(fpsBounds(context)[1] - top) <= 1,
			"the bottom-mid handle should keep the top edge fixed");
		releaseDrag(context);
		undo(context);

		check(context.computeOnClient(mc -> fpsHud().getScale()) == base,
			"every edge drag should undo back to the base scale");

		handleChromeScreenshots(context);
	}

	/**
	 * The selection chrome (2px bronze outline plus 10px handles on the corners and edge
	 * midpoints) at GUI scales 2 and 3, next to the hover screenshots and mockup 03.
	 */
	private void handleChromeScreenshots(ClientGameTestContext context) {
		for (int guiScale : new int[]{2, 3}) {
			withGuiScale(context, guiScale, () -> {
				clickGui(context, guiScale, fpsCenter(context));
				context.waitTicks(2);
				check(context.computeOnClient(mc -> editor(mc).selectedEntryId()) != null,
					"the element should be selected at GUI scale " + guiScale);
				context.takeScreenshot("hud-editor-v2-handles-scale" + guiScale);
			});
		}
	}

	/**
	 * Hovering an unselected element draws the 1px bronze outline and the name tag above it
	 * (mockup 03); the screenshots pin the look at GUI scales 2 and 3 next to the mockup.
	 */
	private void hoverChrome(ClientGameTestContext context, double scale) {
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> editor(mc).selectedEntryId()) == null, "ESC should clear the selection");

		withGuiScale(context, 2, () -> {
			checkHoverChrome(context, 2, "2");
			context.takeScreenshot("hud-editor-v2-hover-scale2");
		});
		withGuiScale(context, 3, () -> {
			checkHoverChrome(context, 3, "3");
			context.takeScreenshot("hud-editor-v2-hover-scale3");
		});

		clickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> editor(mc).hoverChromeEntryId()) == null,
			"the selected element should show handles, not the hover chrome");
	}

	private void checkHoverChrome(ClientGameTestContext context, int guiScale, String label) {
		int[] centre = fpsCenter(context);
		context.getInput().setCursorPos(centre[0] * (double) guiScale, centre[1] * (double) guiScale);
		context.waitTicks(2);
		String expected = context.computeOnClient(mc -> HudManager.getInstance()
			.getEntryXY(centre[0], centre[1]).map(e -> e.getId().toString()).orElse(null));
		String hovered = context.computeOnClient(mc -> editor(mc).hoverChromeEntryId());
		check(expected != null, "the cursor should be over a HUD entry at GUI scale " + label);
		check(expected.equals(hovered),
			"hovering an unselected element at GUI scale " + label + " should draw its outline and name tag: expected "
				+ expected + ", got " + hovered);
	}

	/**
	 * Toolbar controls (issue #275): the Add element picker creates/selects a custom HUD entry and
	 * re-enables hidden entries, the −/+ scale stepper steps by 0.1, clamps at 0.1 and shows the
	 * real scale, and the mouse wheel scales the selected element.
	 */
	private void toolbarControls(ClientGameTestContext context, double scale) {
		// Park the element so the stepper start scale is deterministic.
		context.runOnClient(mc -> {
			HudEntry fps = fpsHud();
			fps.clearBoundsDependencies();
			fps.setPos((int) (mc.getWindow().getGuiScaledWidth() * 0.3), (int) (mc.getWindow().getGuiScaledHeight() * 0.3));
			fps.setScale(1f);
			fps.onBoundsUpdate();
		});
		context.waitTicks(2);
		clickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> editor(mc).selectedEntryId()) != null,
			"an element should be selected for the stepper checks");

		check("1.0\u00d7".equals(context.computeOnClient(mc -> editor(mc).displayedScale())),
			"the stepper label should show the selected element's real scale, got "
				+ context.computeOnClient(mc -> editor(mc).displayedScale()));
		int undoBefore = context.computeOnClient(mc -> editor(mc).undoDepth());
		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).stepperButtonCenter("plus")));
		context.waitTicks(2);
		check(Math.abs(context.computeOnClient(mc -> fpsHud().getScale()) - 1.1f) < 0.001f,
			"the + button should scale by 0.1, got " + context.computeOnClient(mc -> fpsHud().getScale()));
		check("1.1\u00d7".equals(context.computeOnClient(mc -> editor(mc).displayedScale())),
			"the label should follow the scale, got " + context.computeOnClient(mc -> editor(mc).displayedScale()));
		check(context.computeOnClient(mc -> editor(mc).undoDepth()) == undoBefore + 1,
			"a stepper click should record one undo entry");
		undo(context);
		check(Math.abs(context.computeOnClient(mc -> fpsHud().getScale()) - 1.0f) < 0.001f,
			"undo should restore the scale after a stepper click");

		// The − button clamps at 0.1.
		context.runOnClient(mc -> {
			fpsHud().setScale(0.15f);
			fpsHud().onBoundsUpdate();
		});
		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).stepperButtonCenter("minus")));
		context.waitTicks(2);
		check(Math.abs(context.computeOnClient(mc -> fpsHud().getScale()) - 0.1f) < 0.001f,
			"the \u2212 button should clamp at 0.1, got " + context.computeOnClient(mc -> fpsHud().getScale()));
		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).stepperButtonCenter("minus")));
		context.waitTicks(2);
		check(Math.abs(context.computeOnClient(mc -> fpsHud().getScale()) - 0.1f) < 0.001f,
			"the \u2212 button should stay clamped at 0.1");
		check("0.1\u00d7".equals(context.computeOnClient(mc -> editor(mc).displayedScale())),
			"the label should show the clamped scale, got " + context.computeOnClient(mc -> editor(mc).displayedScale()));

		// Wheel over the editor scales the selected element up and down.
		context.runOnClient(mc -> {
			fpsHud().setScale(1f);
			fpsHud().onBoundsUpdate();
		});
		context.waitTicks(2);
		int[] centre = context.computeOnClient(mc -> new int[]{
			mc.getWindow().getGuiScaledWidth() / 2, mc.getWindow().getGuiScaledHeight() / 2
		});
		context.getInput().setCursorPos(centre[0] * scale, centre[1] * scale);
		context.getInput().scroll(1.0D);
		context.waitTicks(2);
		check(Math.abs(context.computeOnClient(mc -> fpsHud().getScale()) - 1.1f) < 0.001f,
			"scrolling up should scale the selected element by 0.1, got "
				+ context.computeOnClient(mc -> fpsHud().getScale()));
		context.getInput().scroll(-1.0D);
		context.waitTicks(2);
		check(Math.abs(context.computeOnClient(mc -> fpsHud().getScale()) - 1.0f) < 0.001f,
			"scrolling down should scale the selected element back by 0.1, got "
				+ context.computeOnClient(mc -> fpsHud().getScale()));

		// Nothing selected: the stepper is disabled and the wheel must not scale anything.
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(2);
		check(!context.computeOnClient(mc -> editor(mc).isStepperEnabled()),
			"the scale stepper should be disabled with nothing selected");
		context.getInput().scroll(1.0D);
		context.waitTicks(2);
		check(Math.abs(context.computeOnClient(mc -> fpsHud().getScale()) - 1.0f) < 0.001f,
			"scrolling with nothing selected must not scale the element");
		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).stepperButtonCenter("plus")));
		context.waitTicks(2);
		check(Math.abs(context.computeOnClient(mc -> fpsHud().getScale()) - 1.0f) < 0.001f,
			"clicking a disabled stepper must not scale anything");

		// Add element opens the picker; clicking outside or pressing Escape dismisses it.
		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).chipCenter("add")));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> editor(mc).isPickerOpen()), "the Add element chip should open the picker");
		context.takeScreenshot("hud-editor-v2-picker");
		clickGui(context, scale, new int[]{2, 2});
		context.waitTicks(2);
		check(!context.computeOnClient(mc -> editor(mc).isPickerOpen()), "clicking outside should dismiss the picker");

		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).chipCenter("add")));
		context.waitTicks(2);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(2);
		check(!context.computeOnClient(mc -> editor(mc).isPickerOpen()), "Escape should dismiss the picker");

		// The custom text row creates a CustomHudEntry, enables it and selects it.
		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).chipCenter("add")));
		context.waitTicks(2);
		int[] customRow = context.computeOnClient(mc -> editor(mc).pickerCustomRowCenter());
		check(customRow != null, "the picker should offer a custom text row");
		clickGui(context, scale, customRow);
		context.waitTicks(2);
		check(!context.computeOnClient(mc -> editor(mc).isPickerOpen()),
			"adding a custom text element should close the picker");
		String customId = context.computeOnClient(mc -> editor(mc).selectedEntryId());
		check(customId != null && customId.contains("custom_hud/"),
			"the new custom element should be selected, got " + customId);
		check(context.computeOnClient(mc -> HudManager.getInstance().getEntries().stream()
				.anyMatch(e -> e.getId().toString().equals(customId) && e.isEnabled())),
			"the new custom element should be registered and enabled");

		// A disabled HUD entry is listed in the picker and re-enabled by clicking its row.
		context.runOnClient(mc -> {
			boolean anyHidden = HudManager.getInstance().getEntries().stream()
				.anyMatch(e -> !e.isEnabled() && e.movable());
			if (!anyHidden) {
				HudManager.getInstance().getEntries().stream().filter(HudEntry::movable).findFirst().orElseThrow()
					.setEnabled(false);
			}
		});
		context.waitTicks(2);
		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).chipCenter("add")));
		context.waitTicks(2);
		java.util.List<String> rowIds = context.computeOnClient(mc -> editor(mc).pickerRowIds());
		check(!rowIds.isEmpty(), "the picker should list disabled HUD entries");
		String hiddenId = rowIds.get(0);
		int[] hiddenRow = context.computeOnClient(mc -> editor(mc).pickerEntryRowCenter(hiddenId));
		check(hiddenRow != null, "the hidden entry " + hiddenId + " should have a clickable row");
		clickGui(context, scale, hiddenRow);
		context.waitTicks(2);
		check(!context.computeOnClient(mc -> editor(mc).isPickerOpen()),
			"picking a hidden entry should close the picker");
		check(hiddenId.equals(context.computeOnClient(mc -> editor(mc).selectedEntryId())),
			"the re-enabled entry should be selected, expected " + hiddenId + " got "
				+ context.computeOnClient(mc -> editor(mc).selectedEntryId()));
		check(context.computeOnClient(mc -> HudManager.getInstance().getEntries().stream()
				.anyMatch(e -> e.getId().toString().equals(hiddenId) && e.isEnabled())),
			"the picked hidden entry should be enabled");

		// Leave the FPS HUD selected for the context-menu step.
		clickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
		String selected = context.computeOnClient(mc -> editor(mc).selectedEntryId());
		check(selected != null && selected.endsWith("fpshud"),
			"the FPS element should be selectable before the context menu step, got " + selected);
	}

	/** Context menu: anchor picker, reset, settings through the menu, done chip. */
	private void contextMenu(ClientGameTestContext context, double scale) {
		rightClickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> editor(mc).isContextMenuOpen()), "right-clicking an element should open the context menu");
		String menuTarget = context.computeOnClient(mc -> editor(mc).contextMenuEntryId());
		check(menuTarget != null && menuTarget.endsWith("fpshud"),
			"the context menu should target the clicked element, got " + menuTarget);
		context.takeScreenshot("hud-editor-v2-context");

		// 3x3 anchor picker: pick the centre cell; the anchor option changes, undo restores it.
		int[] cell = context.computeOnClient(mc -> editor(mc).contextMenuAnchorCenter(AnchorPoint.MIDDLE_MIDDLE));
		clickGui(context, scale, cell);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> HudEditorAnchors.current(fpsHud())) == AnchorPoint.MIDDLE_MIDDLE,
			"the anchor picker should set the anchor");
		check(context.computeOnClient(mc -> editor(mc).isContextMenuOpen()),
			"picking an anchor should keep the menu open for comparison");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(2);
		check(!context.computeOnClient(mc -> editor(mc).isContextMenuOpen()), "ESC should close the context menu");
		undo(context);
		check(context.computeOnClient(mc -> HudEditorAnchors.current(fpsHud())) == AnchorPoint.TOP_LEFT,
			"undo should restore the previous anchor");

		// Reset returns the element to its configured default bounds; undo brings it back.
		rightClickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
		int beforeReset = context.computeOnClient(mc -> fpsHud().getTrueBounds().x());
		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).contextMenuActionCenter("reset")));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> fpsHud().getTrueBounds().x()) <= 1
				&& context.computeOnClient(mc -> fpsHud().getTrueBounds().y()) <= 1,
			"Reset should return the element to its default bounds");
		undo(context);
		check(context.computeOnClient(mc -> fpsHud().getTrueBounds().x()) == beforeReset,
			"undo should restore the pre-reset position");

		// Settings opens the menu's inline settings page for this element (callback hook).
		rightClickGui(context, scale, fpsCenter(context));
		context.waitTicks(2);
		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).contextMenuActionCenter("settings")));
		context.waitTicks(3);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof ImperiumMenuScreen),
			"Settings should open the Imperium menu");
		check(context.computeOnClient(mc -> ((ImperiumMenuScreen) mc.gui.screen()).isSettingsPanelOpen()),
			"the menu should open with the element's settings panel showing");
		context.takeScreenshot("hud-editor-v2-menu-settings");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> !((ImperiumMenuScreen) mc.gui.screen()).isSettingsPanelOpen()),
			"the first ESC should close the settings panel");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(2);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof ImperiumHudEditScreen),
			"the second ESC should return to the editor");

		// Done closes the editor.
		clickGui(context, scale, context.computeOnClient(mc -> editor(mc).chipCenter("done")));
		context.waitTicks(2);
		check(context.computeOnClient(mc -> mc.gui.screen() == null), "the Done chip should close the editor");
	}

	// ── helpers ────────────────────────────────────────────────────────────────────────────────

	private static void undo(ClientGameTestContext context) {
		context.getInput().holdControl();
		context.getInput().pressKey(InputConstants.KEY_Z);
		context.getInput().releaseControl();
		context.waitTicks(2);
	}

	private static void redo(ClientGameTestContext context) {
		context.getInput().holdControl();
		context.getInput().pressKey(InputConstants.KEY_Y);
		context.getInput().releaseControl();
		context.waitTicks(2);
	}

	private static int[] fpsCenter(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			var b = fpsHud().getTrueBounds();
			return new int[]{b.x() + b.width() / 2, b.y() + b.height() / 2};
		});
	}

	private static int[] fpsBounds(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			var b = fpsHud().getTrueBounds();
			return new int[]{b.x(), b.y(), b.width(), b.height()};
		});
	}

	/** Presses a handle, drags to the target and leaves the button held for the caller's checks. */
	private static float dragHandle(
		ClientGameTestContext context, double scale, int fromX, int fromY, int toX, int toY
	) {
		context.getInput().setCursorPos(fromX * scale, fromY * scale);
		context.waitTicks(2); // rendering picks the pending resize mode from the hovered handle
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(1);
		context.getInput().setCursorPos(toX * scale, toY * scale);
		context.waitTicks(2);
		return context.computeOnClient(mc -> fpsHud().getScale());
	}

	private static void releaseDrag(ClientGameTestContext context) {
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	/**
	 * The nine Romanica-added HUDs must not all default to (0, 0): turning several on
	 * used to stack them on the same pixel (nitpick pass 2, item 4).
	 */
	private static void romanicaHudDefaultsAreDistinct(ClientGameTestContext context) {
		java.util.List<String> defaults = context.computeOnClient(mc -> {
			String[] ids = {"legionhud", "boostshud", "cooldownshud", "entitycounthud",
				"blockcoordinateshud", "breadcrumbshud", "waypointshud", "nowplayinghud", "rankhud"};
			java.util.List<String> out = new java.util.ArrayList<>();
			for (String id : ids) {
				HudEntry entry = HudManager.getInstance().getEntries().stream()
					.filter(e -> e.getId().toString().endsWith(id))
					.findFirst().orElseThrow(() -> new AssertionError(id + " not registered"));
				out.add(entry.getDefaultX() + "/" + entry.getDefaultY());
			}
			return out;
		});
		check(defaults.size() == 9, "expected nine Romanica HUD defaults, got " + defaults);
		check(!defaults.contains("0.0/0.0"), "no Romanica HUD may default to (0, 0): " + defaults);
		check(new java.util.HashSet<>(defaults).size() == defaults.size(),
			"Romanica HUD default slots must all differ: " + defaults);
	}

	private static HudEntry fpsHud() {
		return HudManager.getInstance().getEntries().stream()
			.filter(e -> e.getId().toString().endsWith("fpshud"))
			.findFirst().orElseThrow(() -> new AssertionError("FPS HUD not registered"));
	}

	private static ImperiumHudEditScreen editor(Minecraft mc) {
		if (mc.gui.screen() instanceof ImperiumHudEditScreen screen) return screen;
		throw new AssertionError("expected the HUD editor, got " + mc.gui.screen());
	}

	// TestInput positions the cursor in window pixels; the editor layout is GUI-scaled.
	private static void clickGui(ClientGameTestContext context, double scale, int[] guiPos) {
		context.getInput().setCursorPos(guiPos[0] * scale, guiPos[1] * scale);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void rightClickGui(ClientGameTestContext context, double scale, int[] guiPos) {
		context.getInput().setCursorPos(guiPos[0] * scale, guiPos[1] * scale);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
	}

	private static double scale(ClientGameTestContext context) {
		return context.computeOnClient(mc -> mc.getWindow().getGuiScale());
	}

	private static void setTheme(ClientGameTestContext context, MenuTheme theme) {
		context.runOnClient(mc -> AxolotlClient.config().menuTheme.set(theme));
	}

	/**
	 * Runs [body] with the window at a different GUI scale, then restores the original. The real
	 * window resize drops the player out of the world here, so the open screen is relaid out via
	 * [net.minecraft.client.gui.screens.Screen.resize] instead (the same route a real scale change
	 * takes through Minecraft.resizeDisplay); HUD entry bounds are derived from the scaled window,
	 * so they are refreshed too.
	 */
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
			HudManager.getInstance().getEntries().forEach(HudEntry::onBoundsUpdate);
		});
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
