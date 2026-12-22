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

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

import io.github.axolotlclient.imperium.UrlOpener
import io.github.axolotlclient.modules.auth.Account
import net.minecraft.client.gui.screens.Screen

/**
 * The single source of the store URL the client opens, from the title-screen icon and
 * the in-game menu alike. Centralised so the IGN handoff is one decision, not one per
 * call site.
 *
 * <p>No purchase, checkout or grant logic lives here: the client only opens the web
 * store in the browser.</p>
 */
object StoreLinks {

	const val BASE_URL = "https://romanica.net/store"

	/**
	 * The store's player-name query parameter, or null while none is documented.
	 *
	 * <p>Checked 2026-12-22: this repo documents no store handoff, and romanica-frontend's
	 * `/store` reads no player/IGN query parameter (its cart drawer asks for the Minecraft
	 * username itself). Inventing `?ign=` would silently do nothing, so the plain link is
	 * opened until the store documents a parameter. When it does, set it here: [url]
	 * already escapes the name.</p>
	 */
	val PLAYER_PARAM: String? = null

	/**
	 * The store URL for [playerName]. Falls back to the plain [BASE_URL] when no parameter
	 * is documented, or the name is missing/blank. A documented parameter gets the name
	 * percent-encoded, so spaces, `&`, `=` and non-ASCII names cannot break the URL.
	 */
	@JvmStatic
	@JvmOverloads
	fun url(playerName: String?, playerParam: String? = PLAYER_PARAM): String {
		val name = playerName?.trim()
		if (playerParam.isNullOrBlank() || name.isNullOrEmpty()) {
			return BASE_URL
		}
		return BASE_URL + "?" + playerParam + "=" + URLEncoder.encode(name, StandardCharsets.UTF_8)
	}

	/**
	 * The store URL for [account]. Offline or unknown accounts fall back to the plain
	 * link: the store can only identify a real signed-in player name.
	 */
	@JvmStatic
	@JvmOverloads
	fun url(account: Account?, playerParam: String? = PLAYER_PARAM): String =
		url(if (account == null || account.isOffline) null else account.name, playerParam)

	/** Opens the store through the shared [UrlOpener] seam (testable without a browser). */
	@JvmStatic
	fun open(screen: Screen?, account: Account?) {
		UrlOpener.open(screen, URI.create(url(account)))
	}
}
