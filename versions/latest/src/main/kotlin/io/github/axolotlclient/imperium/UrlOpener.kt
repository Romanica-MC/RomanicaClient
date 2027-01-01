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

package io.github.axolotlclient.imperium

import java.net.URI

import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.gui.screens.Screen

/**
 * The one seam for opening a link outside the game, anchored to the screen that asked
 * for it (MC's own confirm-link dialog, the same voice as the title screen's links).
 *
 * <p>It is a mutable function so a gametest can record what would have been opened
 * without a desktop browser; production code never reassigns it. It used to live on
 * [io.github.axolotlclient.imperium.changelog.ChangelogService], and that object's
 * `urlOpener` still delegates here so existing callers/tests keep working.</p>
 */
object UrlOpener {

	@Volatile
	@JvmStatic
	var opener: (Screen?, URI) -> Unit =
		{ screen, uri ->
			if (screen != null) {
				ConfirmLinkScreen.confirmLinkNow(screen, uri)
			}
		}

	@JvmStatic
	fun open(screen: Screen?, uri: URI) {
		opener(screen, uri)
	}
}
