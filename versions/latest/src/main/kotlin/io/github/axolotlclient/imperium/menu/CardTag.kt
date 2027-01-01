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
 * Which tag a module card draws on its bottom line. The pin glyph in the card's
 * action row is the pin indicator; this tag names a server block reason or the
 * setting a search matched, and only falls back to [Kind.PIN] when there is
 * nothing more specific to say. Kept free of Minecraft types (and allocation-free
 * for the render loop) so the precedence is unit-testable; [CardTagLayout] turns
 * the result into the truncated text that fits the card.
 */
object CardTag {

	enum class Kind {
		/** The server denies the module: the block reason always wins. */
		BLOCKED,

		/** A search hit on one of the module's settings, naming the matched setting. */
		SETTING,

		/** The card is pinned and there is no more specific tag to show. */
		PIN,

		/** No tag: the card shows only its name and state. */
		NONE,
	}

	/**
	 * Tag precedence for a card: blocked, then matched setting, then pin.
	 * Issue #93: a search hit that is also pinned must still name the setting;
	 * the pin stays visible through its glyph.
	 */
	fun kind(blocked: Boolean, matchedSettingLabel: String?, pinned: Boolean): Kind = when {
		blocked -> Kind.BLOCKED
		matchedSettingLabel != null -> Kind.SETTING
		pinned -> Kind.PIN
		else -> Kind.NONE
	}
}
