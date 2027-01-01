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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The in-shell Cosmetics page model: success renders four equipped slots plus owned groups
 * with the active marker, every failure kind maps to an honest key, and nothing throws.
 */
class CosmeticsPageModelTest {

	@Test
	fun readyRendersFourEquippedSlotsAndOwnedGroups() {
		val content = modelFor(
			ok(cosmetics(
				unlocked = listOf("hat_crown", "hat_halo", "trail_flame", "kill_boom", "mystery", "hat_crown"),
				hat = "hat_crown",
				trail = "trail_flame",
				kill = "kill_boom",
			))
		)
		val ready = assertInstanceOf(CosmeticsPageContent.Ready::class.java, content)

		assertEquals(
			listOf(CosmeticKind.HAT, CosmeticKind.TRAIL, CosmeticKind.KILL_EFFECT, CosmeticKind.MINE_EFFECT),
			ready.equipped.map { it.kind },
		)
		assertEquals(
			listOf(
				"imperium.account.cosmetics.hat",
				"imperium.account.cosmetics.trail",
				"imperium.account.cosmetics.kill_effect",
				"imperium.account.cosmetics.mine_effect",
			),
			ready.equipped.map { it.slotKey },
		)
		assertEquals(listOf("hat_crown", "trail_flame", "kill_boom", null), ready.equipped.map { it.id })
		assertEquals(listOf("Hat Crown", "Trail Flame", "Kill Boom", null), ready.equipped.map { it.display })
		assertNull(ready.equipped[0].emptyKey)
		assertEquals(CosmeticsPageModel.KEY_NONE, ready.equipped[3].emptyKey)

		assertEquals(
			listOf(CosmeticKind.HAT, CosmeticKind.TRAIL, CosmeticKind.KILL_EFFECT, CosmeticKind.OTHER),
			ready.owned.map { it.kind },
		)
		assertEquals(
			listOf(
				"imperium.account.cosmetics.hat",
				"imperium.account.cosmetics.trail",
				"imperium.account.cosmetics.kill_effect",
				"imperium.account.cosmetics.other",
			),
			ready.owned.map { it.labelKey },
		)
		val hats = ready.owned[0]
		assertEquals(listOf("hat_crown", "hat_halo"), hats.ids)
		assertEquals("hat_crown", hats.activeId)
		assertEquals(listOf(true, false), hats.items.map { it.active })
		assertEquals(listOf(CosmeticsPageModel.KEY_ACTIVE, null), hats.items.map { it.activeKey })
		assertEquals(listOf("Hat Crown", "Hat Halo"), hats.items.map { it.display })
		assertEquals(listOf("mystery"), ready.owned[3].ids)
	}

	@Test
	fun readyAlwaysShowsAllFourSlotsEvenWhenEmpty() {
		val summary = CosmeticsSummary(
			equipped = listOf(
				EquippedCosmetic(CosmeticKind.HAT, null),
				EquippedCosmetic(CosmeticKind.TRAIL, "   "),
			),
			groups = emptyList(),
		)
		val ready = assertInstanceOf(
			CosmeticsPageContent.Ready::class.java,
			CosmeticsPageModel.from(SectionState.Ready(summary)),
		)
		assertEquals(CosmeticsPageModel.EQUIPPABLE_KINDS, ready.equipped.map { it.kind })
		assertTrue(ready.equipped.all { it.id == null && it.display == null })
		assertTrue(ready.equipped.all { it.emptyKey == CosmeticsPageModel.KEY_NONE })
		assertTrue(ready.owned.isEmpty())
	}

	@Test
	fun emptyMapsToEmptyContent() {
		val state = AccountOverviewLoader.cosmeticsState(ok(cosmetics()))
		assertEquals(SectionState.Empty, state)
		assertEquals(CosmeticsPageContent.Empty, CosmeticsPageModel.from(state))
	}

	@Test
	fun loadingMapsToLoadingContent() {
		assertEquals(CosmeticsPageContent.Loading, CosmeticsPageModel.from(SectionState.Loading))
	}

	@Test
	fun unavailableReasonsMapToHonestKeys() {
		assertEquals(
			CosmeticsPageContent.Unavailable(UnavailableReason.OFFLINE),
			CosmeticsPageModel.from(SectionState.Unavailable(UnavailableReason.OFFLINE)),
		)
		assertEquals(CosmeticsPageModel.KEY_OFFLINE, CosmeticsPageModel.unavailableKey(UnavailableReason.OFFLINE))
		assertEquals(CosmeticsPageModel.KEY_NETWORK, CosmeticsPageModel.unavailableKey(UnavailableReason.NETWORK))
		assertEquals(CosmeticsPageModel.KEY_SERVER, CosmeticsPageModel.unavailableKey(UnavailableReason.SERVER))
		assertEquals(CosmeticsPageModel.KEY_MALFORMED, CosmeticsPageModel.unavailableKey(UnavailableReason.MALFORMED))
	}

	@Test
	fun notSignedInMapsToOffline() {
		val state = load(ClientApi.FetchResult.AuthUnavailable, ok(balances()))
		assertEquals(CosmeticsPageContent.Unavailable(UnavailableReason.OFFLINE), CosmeticsPageModel.from(state.cosmetics))
	}

	@Test
	fun unreachableAndServerFailuresMapToTheirStates() {
		assertEquals(
			CosmeticsPageContent.Unavailable(UnavailableReason.NETWORK),
			CosmeticsPageModel.from(load(ClientApi.FetchResult.NetworkError, ok(balances())).cosmetics),
		)
		assertEquals(
			CosmeticsPageContent.Unavailable(UnavailableReason.SERVER),
			CosmeticsPageModel.from(load(ClientApi.FetchResult.HttpError(503), ok(balances())).cosmetics),
		)
		assertEquals(
			CosmeticsPageContent.Unavailable(UnavailableReason.MALFORMED),
			CosmeticsPageModel.from(load(ClientApi.FetchResult.Malformed, ok(balances())).cosmetics),
		)
	}

	@Test
	fun exceptionalFutureBecomesServerUnavailableWithoutThrowing() {
		val state = AccountOverviewLoader.load(
			FakeAccountOverviewApi(ok(cosmetics()), ok(balances()), fail = true)
		).join()
		assertEquals(
			CosmeticsPageContent.Unavailable(UnavailableReason.SERVER),
			CosmeticsPageModel.from(state.cosmetics),
		)
	}

	@Test
	fun unknownIdsStayUnderOther() {
		val content = modelFor(ok(ClientApi.CosmeticsSnapshot(listOf("mystery_box"), null, null, null, null)))
		val ready = assertInstanceOf(CosmeticsPageContent.Ready::class.java, content)
		assertEquals(listOf(CosmeticKind.OTHER), ready.owned.map { it.kind })
		assertEquals(listOf("mystery_box"), ready.owned[0].ids)
		assertNull(ready.owned[0].activeId)
		assertTrue(ready.owned[0].items.none { it.active })
	}

	private fun modelFor(
		cosmetics: ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>,
	): CosmeticsPageContent =
		CosmeticsPageModel.from(AccountOverviewLoader.cosmeticsState(cosmetics))

	private fun load(
		cosmetics: ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>,
		balances: ClientApi.FetchResult<ClientApi.BalancesSnapshot>,
	): AccountOverviewState = AccountOverviewLoader.load(FakeAccountOverviewApi(cosmetics, balances)).join()

	private fun ok(value: ClientApi.CosmeticsSnapshot): ClientApi.FetchResult<ClientApi.CosmeticsSnapshot> =
		ClientApi.FetchResult.Ok(value)

	private fun ok(value: ClientApi.BalancesSnapshot): ClientApi.FetchResult<ClientApi.BalancesSnapshot> =
		ClientApi.FetchResult.Ok(value)

	private fun balances(): ClientApi.BalancesSnapshot =
		ClientApi.BalancesSnapshot(0.0, 0.0, 0.0, 0.0)

	private fun cosmetics(
		unlocked: List<String> = emptyList(),
		hat: String? = null,
		trail: String? = null,
		kill: String? = null,
		mine: String? = null,
	): ClientApi.CosmeticsSnapshot = ClientApi.CosmeticsSnapshot(unlocked, trail, hat, kill, mine)
}
