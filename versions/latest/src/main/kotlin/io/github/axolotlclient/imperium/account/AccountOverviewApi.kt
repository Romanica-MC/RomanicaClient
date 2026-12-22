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

package io.github.axolotlclient.imperium.account

import java.util.concurrent.CompletableFuture

import io.github.axolotlclient.imperium.online.ClientApi
import io.github.axolotlclient.imperium.online.ImperiumOnline

/**
 * The two read-only fetches the account screen needs, as one seam so the screen and its
 * state mapping can be driven by a fake in tests. No purchase, grant or mutation call is
 * part of this interface on purpose.
 */
interface AccountOverviewApi {

	fun fetchCosmetics(): CompletableFuture<ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>>

	fun fetchBalances(): CompletableFuture<ClientApi.FetchResult<ClientApi.BalancesSnapshot>>
}

/**
 * Production source over [ImperiumOnline]'s client API. Before online services initialise the
 * `api` lateinit is unset; that reads as "auth unavailable" (the same state an offline account
 * produces) instead of throwing out of a screen's init.
 */
object LiveAccountOverviewApi : AccountOverviewApi {

	override fun fetchCosmetics(): CompletableFuture<ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>> =
		online { it.fetchCosmetics() }

	override fun fetchBalances(): CompletableFuture<ClientApi.FetchResult<ClientApi.BalancesSnapshot>> =
		online { it.fetchBalances() }

	private fun <T> online(
		call: (ClientApi) -> CompletableFuture<ClientApi.FetchResult<T>>,
	): CompletableFuture<ClientApi.FetchResult<T>> =
		try {
			call(ImperiumOnline.api)
		} catch (uninitialized: UninitializedPropertyAccessException) {
			CompletableFuture.completedFuture<ClientApi.FetchResult<T>>(ClientApi.FetchResult.AuthUnavailable)
		}
}
