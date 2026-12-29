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

/**
 * In-memory [AccountOverviewApi] for the JUnit tests and the gametest: no network, every
 * outcome (including an exceptional future) selectable at construction.
 */
class FakeAccountOverviewApi @JvmOverloads constructor(
	private val cosmetics: ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>,
	private val balances: ClientApi.FetchResult<ClientApi.BalancesSnapshot>,
	private val fail: Boolean = false,
) : AccountOverviewApi {

	/** How many times each fetch was called; lets tests prove a consumer only uses one half. */
	@JvmField
	var cosmeticsCalls: Int = 0

	@JvmField
	var balancesCalls: Int = 0

	override fun fetchCosmetics(): CompletableFuture<ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>> {
		cosmeticsCalls++
		return if (fail) {
			CompletableFuture.failedFuture(IllegalStateException("fake cosmetics failure"))
		} else {
			CompletableFuture.completedFuture(cosmetics)
		}
	}

	override fun fetchBalances(): CompletableFuture<ClientApi.FetchResult<ClientApi.BalancesSnapshot>> {
		balancesCalls++
		return if (fail) {
			CompletableFuture.failedFuture(IllegalStateException("fake balances failure"))
		} else {
			CompletableFuture.completedFuture(balances)
		}
	}
}
