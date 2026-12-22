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

import io.github.axolotlclient.imperium.online.ClientApi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The account screen's state mapping, driven through a fake [AccountOverviewApi]: a success
 * groups cosmetics and shows balances, every failure kind maps to its own state, an empty
 * account stays usable, and nothing ever escapes as an exception.
 */
class AccountOverviewLoaderTest {

	@Test
	fun successGroupsCosmeticsAndShowsBalances() {
		val state = load(
			ok(cosmetics(
				unlocked = listOf("hat_crown", "hat_halo", "trail_flame", "kill_boom", "mystery", "hat_crown"),
				hat = "hat_crown",
				trail = "trail_flame",
				mine = "mine_spark",
			)),
			ok(balances(1234.5, 20.0, 0.0, 3.25)),
		)

		val cosmetics = ready(state.cosmetics)
		assertEquals(
			listOf(
				CosmeticKind.HAT,
				CosmeticKind.TRAIL,
				CosmeticKind.KILL_EFFECT,
				CosmeticKind.MINE_EFFECT,
				CosmeticKind.OTHER,
			),
			cosmetics.groups.map { it.kind },
		)
		assertEquals(listOf("hat_crown", "hat_halo"), cosmetics.groups[0].ids)
		assertEquals("hat_crown", cosmetics.groups[0].activeId)
		assertEquals(listOf("mine_spark"), cosmetics.groups[3].ids)
		assertEquals(listOf("hat_crown", "trail_flame", null, "mine_spark"), cosmetics.equipped.map { it.id })

		val wallets = ready(state.balances)
		assertEquals(
			listOf("1,234.5", "20", "0", "3.25"),
			wallets.rows().map { it.text },
		)
	}

	@Test
	fun httpErrorMapsToServerUnavailable() {
		val state = load(ok(cosmetics()), ClientApi.FetchResult.HttpError(503))
		assertEquals(SectionState.Unavailable(UnavailableReason.SERVER), state.balances)
	}

	@Test
	fun networkErrorMapsToNetworkUnavailable() {
		val state = load(ClientApi.FetchResult.NetworkError, ClientApi.FetchResult.NetworkError)
		assertEquals(SectionState.Unavailable(UnavailableReason.NETWORK), state.cosmetics)
		assertEquals(SectionState.Unavailable(UnavailableReason.NETWORK), state.balances)
	}

	@Test
	fun malformedMapsToMalformedUnavailable() {
		val state = load(ClientApi.FetchResult.Malformed, ok(balances()))
		assertEquals(SectionState.Unavailable(UnavailableReason.MALFORMED), state.cosmetics)
	}

	@Test
	fun offlineSessionMapsToOfflineAndNeverThrows() {
		val state = load(ClientApi.FetchResult.AuthUnavailable, ClientApi.FetchResult.AuthUnavailable)
		assertEquals(SectionState.Unavailable(UnavailableReason.OFFLINE), state.cosmetics)
		assertEquals(SectionState.Unavailable(UnavailableReason.OFFLINE), state.balances)
	}

	@Test
	fun emptyCosmeticsStayEmptyAndZeroBalancesStayVisible() {
		val state = load(ok(cosmetics()), ok(balances()))
		assertEquals(SectionState.Empty, state.cosmetics)
		val wallets = ready(state.balances)
		assertTrue(wallets.isEmpty)
		assertEquals(4, wallets.rows().size)
		assertEquals(listOf("0", "0", "0", "0"), wallets.rows().map { it.text })
	}

	@Test
	fun exceptionalFutureBecomesServerUnavailableInsteadOfThrowing() {
		val state = AccountOverviewLoader.load(
			FakeAccountOverviewApi(ok(cosmetics()), ok(balances()), fail = true)
		).join()
		assertEquals(SectionState.Unavailable(UnavailableReason.SERVER), state.cosmetics)
		assertEquals(SectionState.Unavailable(UnavailableReason.SERVER), state.balances)
	}

	@Test
	fun cosmeticKindsUseWordsAndFallBackToOther() {
		assertEquals(CosmeticKind.HAT, CosmeticsSummary.kindOf("crown_hat"))
		assertEquals(CosmeticKind.TRAIL, CosmeticsSummary.kindOf("flame_trail"))
		assertEquals(CosmeticKind.KILL_EFFECT, CosmeticsSummary.kindOf("boom_kill"))
		assertEquals(CosmeticKind.MINE_EFFECT, CosmeticsSummary.kindOf("spark_mine"))
		assertEquals(CosmeticKind.OTHER, CosmeticsSummary.kindOf("mystery_box"))
		assertEquals("Hat Crown", CosmeticsSummary.prettyId("hat_crown"))
	}

	@Test
	fun amountsAreLocaleStableAndFinite() {
		assertEquals("0", AccountFormat.amount(0.0))
		assertEquals("0", AccountFormat.amount(-0.0))
		assertEquals("0", AccountFormat.amount(Double.NaN))
		assertEquals("0", AccountFormat.amount(Double.POSITIVE_INFINITY))
		assertEquals("1,234.5", AccountFormat.amount(1234.5))
		assertEquals("1,000", AccountFormat.amount(1000.0))
		assertEquals("3.25", AccountFormat.amount(3.25))
		assertEquals("-5", AccountFormat.amount(-5.0))
	}

	// ── helpers ─────────────────────────────────────────────────────────────────────────────

	private fun load(
		cosmetics: ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>,
		balances: ClientApi.FetchResult<ClientApi.BalancesSnapshot>,
	): AccountOverviewState = AccountOverviewLoader.load(FakeAccountOverviewApi(cosmetics, balances)).join()

	private fun ok(value: ClientApi.CosmeticsSnapshot): ClientApi.FetchResult<ClientApi.CosmeticsSnapshot> =
		ClientApi.FetchResult.Ok(value)

	private fun ok(value: ClientApi.BalancesSnapshot): ClientApi.FetchResult<ClientApi.BalancesSnapshot> =
		ClientApi.FetchResult.Ok(value)

	private fun cosmetics(
		unlocked: List<String> = emptyList(),
		hat: String? = null,
		trail: String? = null,
		kill: String? = null,
		mine: String? = null,
	): ClientApi.CosmeticsSnapshot =
		ClientApi.CosmeticsSnapshot(
			unlocked = unlocked,
			activeTrail = trail,
			activeHat = hat,
			activeKillEffect = kill,
			activeMineEffect = mine,
		)

	private fun balances(
		denarius: Double = 0.0,
		tokens: Double = 0.0,
		beacons: Double = 0.0,
		goldenCoins: Double = 0.0,
	): ClientApi.BalancesSnapshot =
		ClientApi.BalancesSnapshot(
			denarius = denarius,
			tokens = tokens,
			beacons = beacons,
			goldenCoins = goldenCoins,
		)

	private fun <T> ready(section: SectionState<T>): T {
		val ready = assertInstanceOf(SectionState.Ready::class.java, section)
		@Suppress("UNCHECKED_CAST")
		return (ready as SectionState.Ready<T>).value
	}
}
