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

package io.github.axolotlclient.imperium.menu

/**
 * Vertical layout rule of the legacy Imperium menu (the CLASSIC and CARVED fallback themes,
 * the non-v3 branch of [ImperiumMenuScreen]): the centred panel's header, card list viewport
 * and footer action rows.
 *
 * The footer stacks three action rows: the footer row (Edit HUD / Profiles / All settings),
 * row 1 above it (Store / Account / Legion) and row 2 above that (Cosmetics). Widgets render
 * before the card grid, so an action row that reaches into the list viewport is painted over
 * by the cards (issue #103). This rule is the single source for the viewport height and the
 * action-row positions, keeping every row below the viewport.
 *
 * Pure arithmetic, no Minecraft types, so the rule is unit-testable without launching the
 * game ([LegacyMenuLayoutTest]).
 */
object LegacyMenuLayout {
	const val HEADER_H = 30
	const val FOOTER_H = 28
	const val GAP = 6
	const val BUTTON_H = 20

	/** Gap above a footer action row; also the gap between two action rows. */
	const val ACTION_ROW_GAP = 4

	/** Action rows stacked above the footer row (row 0): row 1 and row 2. */
	const val ACTION_ROWS_ABOVE = 2

	/** One footer action row plus the gap above it. */
	private const val ACTION_ROW_H = BUTTON_H + ACTION_ROW_GAP

	/** Top of the card list viewport, panel-relative. */
	fun contentTop(): Int = HEADER_H + GAP

	/**
	 * Height of the card list viewport; it ends above every footer action row. The footer
	 * itself holds row 0, so [ACTION_ROWS_ABOVE] rows are reserved above it.
	 */
	fun contentHeight(panelH: Int): Int = panelH - HEADER_H - FOOTER_H - GAP - ACTION_ROWS_ABOVE * ACTION_ROW_H

	/** Panel-relative y of a footer action row: 0 is the footer row, 1..[ACTION_ROWS_ABOVE] above it. */
	fun actionY(panelH: Int, row: Int): Int =
		panelH - FOOTER_H + ACTION_ROW_GAP - row * (BUTTON_H + ACTION_ROW_GAP)
}
