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
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The in-shell Cosmetics page's state mapping over the existing [AccountOverviewState] model:
 * all four equipped slots, owned ids grouped by slot with the active marker, and every honest
 * failure state (offline/not signed in, unreachable network, server error, malformed payload,
 * exceptional future) proven through the fake [AccountOverviewApi]. The page loads only
 * cosmetics; balances are never fetched.
 */
class CosmeticsPageModelTest {

	@Test
	fun readyRendersFourEquippedSlotsAndOwnedGroups() {
		val state = load(
			ok(cosmetics(
				unlocked = listOf("hat_crown", "hat_halo", "trail_flame", "kill_boom", "mystery", "hat_crown"),
				hat = "hat_crown",
				trail = "trail_flame",
				kill = "kill_boom",
			)),
			ok(balances()),
		)
		val content = assertInstanceOf(CosmeticsPageContent.Ready::class.java, CosmeticsPageModel.map(state.cosmetics))
		assertEquals("ready", content.stateName)
		assertEquals(4, content.equippedRowCount)
		assertEquals(
			listOf(
				"imperium.account.cosmetics.hat",
				"imperium.account.cosmetics.trail",
				"imperium.account.cosmetics.kill_effect",
				"imperium.account.cosmetics.mine_effect",
			),
			content.equipped.map { it.slotKey },
		)
		assertEquals(listOf("Hat Crown", "Trail Flame", "Kill Boom", null), content.equipped.map { it.itemText })
		assertEquals(listOf(false, false, false, true), content.equipped.map { it.isNone })

		assertEquals(4, content.groupCount)
		assertEquals(
			listOf(
				"imperium.account.cosmetics.hat",
				"imperium.account.cosmetics.trail",
				"imperium.account.cosmetics.kill_effect",
				"imperium.account.cosmetics.other",
			),
			content.groups.map { it.slotKey },
		)
		assertEquals(listOf("hat_crown", "hat_halo"), content.groups[0].ids.map { it.id })
		assertEquals(listOf("Hat Crown", "Hat Halo"), content.groups[0].ids.map { it.label })
		assertEquals(listOf(true, false), content.groups[0].ids.map { it.active })
		assertEquals("hat_crown", content.groups[0].activeId)
		assertEquals("trail_flame", content.groups[1].activeId)
		assertEquals("kill_boom", content.groups[2].activeId)
		assertNull(content.groups[3].activeId)
		assertEquals(listOf("mystery"), content.groups[3].ids.map { it.id })
		assertFalse(content.groups[3].ids[0].active)
		assertEquals(listOf("hat_crown", "trail_flame", "kill_boom"), content.activeIds)
	}

	@Test
	fun loadingAndEmptyMapToTheirOwnStates() {
		val loading = assertInstanceOf(CosmeticsPageContent.Loading::class.java, CosmeticsPageModel.map(SectionState.Loading))
		assertEquals("loading", loading.stateName)
		assertEquals("loading", CosmeticsPageModel.stateName(SectionState.Loading))

		val state = load(ok(cosmetics()), ok(balances()))
		val empty = assertInstanceOf(CosmeticsPageContent.Empty::class.java, CosmeticsPageModel.map(state.cosmetics))
		assertEquals("empty", empty.stateName)
		assertEquals("empty", CosmeticsPageModel.stateName(SectionState.Empty))
	}

	@Test
	fun unavailableReasonsKeepTheirExistingHonestMessages() {
		for ((reason, key, error) in listOf(
			Triple(UnavailableReason.OFFLINE, CosmeticsPageModel.OFFLINE_KEY, false),
			Triple(UnavailableReason.NETWORK, CosmeticsPageModel.NETWORK_KEY, true),
			Triple(UnavailableReason.SERVER, CosmeticsPageModel.SERVER_KEY, true),
			Triple(UnavailableReason.MALFORMED, CosmeticsPageModel.MALFORMED_KEY, true),
		)) {
			val section: SectionState<CosmeticsSummary> = SectionState.Unavailable(reason)
			val content = assertInstanceOf(CosmeticsPageContent.Unavailable::class.java, CosmeticsPageModel.map(section))
			assertEquals(reason, content.reason)
			assertEquals(key, content.messageKey)
			assertEquals(error, content.error)
			assertEquals("unavailable:" + reason.name, content.stateName)
			assertEquals("unavailable:" + reason.name, CosmeticsPageModel.stateName(section))
		}
	}

	@Test
	fun notSignedInMapsToOfflinePromptWithoutFetchingBalances() {
		val api = FakeAccountOverviewApi(
			ClientApi.FetchResult.AuthUnavailable, ClientApi.FetchResult.AuthUnavailable)
		val section = CosmeticsPageModel.load(api).join()
		val content = assertInstanceOf(CosmeticsPageContent.Unavailable::class.java, CosmeticsPageModel.map(section))
		assertEquals(UnavailableReason.OFFLINE, content.reason)
		assertEquals(CosmeticsPageModel.OFFLINE_KEY, content.messageKey)
		assertFalse(content.error)
		assertEquals(1, api.cosmeticsCalls)
		assertEquals(0, api.balancesCalls)
	}

	@Test
	fun unreachableNetworkMapsToNetworkMessage() {
		val api = FakeAccountOverviewApi(ClientApi.FetchResult.NetworkError, ClientApi.FetchResult.NetworkError)
		val content = assertInstanceOf(
			CosmeticsPageContent.Unavailable::class.java, CosmeticsPageModel.map(CosmeticsPageModel.load(api).join()))
		assertEquals(UnavailableReason.NETWORK, content.reason)
		assertEquals(CosmeticsPageModel.NETWORK_KEY, content.messageKey)
		assertTrue(content.error)
		assertEquals(0, api.balancesCalls)
	}

	@Test
	fun serverErrorMapsToServerMessage() {
		val api = FakeAccountOverviewApi(ClientApi.FetchResult.HttpError(503), ClientApi.FetchResult.HttpError(503))
		val content = assertInstanceOf(
			CosmeticsPageContent.Unavailable::class.java, CosmeticsPageModel.map(CosmeticsPageModel.load(api).join()))
		assertEquals(UnavailableReason.SERVER, content.reason)
		assertEquals(CosmeticsPageModel.SERVER_KEY, content.messageKey)
		assertTrue(content.error)
		assertEquals(0, api.balancesCalls)
	}

	@Test
	fun malformedPayloadMapsToMalformedMessage() {
		val api = FakeAccountOverviewApi(ClientApi.FetchResult.Malformed, ClientApi.FetchResult.Malformed)
		val content = assertInstanceOf(
			CosmeticsPageContent.Unavailable::class.java, CosmeticsPageModel.map(CosmeticsPageModel.load(api).join()))
		assertEquals(UnavailableReason.MALFORMED, content.reason)
		assertEquals(CosmeticsPageModel.MALFORMED_KEY, content.messageKey)
		assertTrue(content.error)
		assertEquals(0, api.balancesCalls)
	}

	@Test
	fun exceptionalFutureBecomesServerUnavailableInsteadOfThrowing() {
		val api = FakeAccountOverviewApi(ok(cosmetics()), ok(balances()), fail = true)
		val content = assertInstanceOf(
			CosmeticsPageContent.Unavailable::class.java, CosmeticsPageModel.map(CosmeticsPageModel.load(api).join()))
		assertEquals(UnavailableReason.SERVER, content.reason)
		assertEquals(CosmeticsPageModel.SERVER_KEY, content.messageKey)
		assertTrue(content.error)
		assertEquals(1, api.cosmeticsCalls)
		assertEquals(0, api.balancesCalls)
	}

	@Test
	fun throwingFetchCosmeticsIsGuardedAndNeverFetchesBalances() {
		val api = object : AccountOverviewApi {
			override fun fetchCosmetics(): CompletableFuture<ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>> =
				throw IllegalStateException("boom")

			override fun fetchBalances(): CompletableFuture<ClientApi.FetchResult<ClientApi.BalancesSnapshot>> =
				throw AssertionError("the Cosmetics page must not fetch balances")
		}
		val content = assertInstanceOf(
			CosmeticsPageContent.Unavailable::class.java, CosmeticsPageModel.map(CosmeticsPageModel.load(api).join()))
		assertEquals(UnavailableReason.NETWORK, content.reason)
		assertEquals(CosmeticsPageModel.NETWORK_KEY, content.messageKey)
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

	private fun balances(): ClientApi.BalancesSnapshot =
		ClientApi.BalancesSnapshot(0.0, 0.0, 0.0, 0.0)
}
