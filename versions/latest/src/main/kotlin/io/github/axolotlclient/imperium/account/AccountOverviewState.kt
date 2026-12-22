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

import java.util.Locale
import java.util.concurrent.CompletableFuture

import io.github.axolotlclient.imperium.online.ClientApi

/** One independently loading half of the account screen. */
sealed interface SectionState<out T> {
	object Loading : SectionState<Nothing>
	data class Ready<T>(val value: T) : SectionState<T>
	object Empty : SectionState<Nothing>
	data class Unavailable(val reason: UnavailableReason) : SectionState<Nothing>
}

/** Why a section has no data. [OFFLINE] is a normal state, never an exception. */
enum class UnavailableReason {
	OFFLINE,
	NETWORK,
	SERVER,
	MALFORMED,
}

/** The cosmetic slots the API can equip. [OTHER] collects ids no keyword identifies. */
enum class CosmeticKind {
	HAT,
	TRAIL,
	KILL_EFFECT,
	MINE_EFFECT,
	OTHER;

	fun translationKey(): String = "imperium.account.cosmetics." + name.lowercase(Locale.ROOT)
}

data class EquippedCosmetic(val kind: CosmeticKind, val id: String?)

data class CosmeticGroup(val kind: CosmeticKind, val ids: List<String>, val activeId: String?)

/**
 * What the cosmetics card shows: the four equipped slots plus owned ids grouped by
 * [CosmeticKind]. The API sends a flat id list, so grouping is an explicit, documented
 * inference: an id is put in the active slot's group when it is the active item, otherwise
 * the id's own words decide, and anything unrecognised stays visible under [CosmeticKind.OTHER].
 */
data class CosmeticsSummary(
	val equipped: List<EquippedCosmetic>,
	val groups: List<CosmeticGroup>,
) {

	val isEmpty: Boolean
		get() = equipped.all { it.id == null } && groups.isEmpty()

	companion object {

		private val HAT_WORDS = setOf("hat", "head", "crown", "helmet", "mask", "halo")
		private val TRAIL_WORDS = setOf("trail", "cape", "wing", "wings", "aura")
		private val KILL_WORDS = setOf("kill", "death", "victory")
		private val MINE_WORDS = setOf("mine", "mining", "break", "block")

		@JvmStatic
		fun of(snapshot: ClientApi.CosmeticsSnapshot): CosmeticsSummary {
			val active = linkedMapOf(
				CosmeticKind.HAT to snapshot.activeHat,
				CosmeticKind.TRAIL to snapshot.activeTrail,
				CosmeticKind.KILL_EFFECT to snapshot.activeKillEffect,
				CosmeticKind.MINE_EFFECT to snapshot.activeMineEffect,
			)
			val activeIds = active.values.filterNotNull().filter { it.isNotBlank() }
			val byKind = LinkedHashMap<CosmeticKind, MutableList<String>>()
			for (kind in CosmeticKind.entries) {
				byKind[kind] = ArrayList()
			}
			for (id in (snapshot.unlocked + activeIds).filter { it.isNotBlank() }.distinct()) {
				val kind = active.entries.firstOrNull { it.value == id }?.key ?: kindOf(id)
				byKind.getValue(kind).add(id)
			}
			val groups = CosmeticKind.entries.mapNotNull { kind ->
				val ids = byKind.getValue(kind).sorted()
				if (ids.isEmpty()) null else CosmeticGroup(kind, ids, active[kind])
			}
			return CosmeticsSummary(active.map { EquippedCosmetic(it.key, it.value) }, groups)
		}

		/** Keyword inference over separator-delimited words; unknown ids are [CosmeticKind.OTHER]. */
		@JvmStatic
		fun kindOf(id: String): CosmeticKind {
			val words = id.lowercase(Locale.ROOT).split('_', '-', ':', '.', ' ')
			return when {
				words.any { it in HAT_WORDS } -> CosmeticKind.HAT
				words.any { it in TRAIL_WORDS } -> CosmeticKind.TRAIL
				words.any { it in KILL_WORDS } -> CosmeticKind.KILL_EFFECT
				words.any { it in MINE_WORDS } -> CosmeticKind.MINE_EFFECT
				else -> CosmeticKind.OTHER
			}
		}

		/** "hat_crown" -> "Hat Crown"; ids stay recognisable, no backend display name exists. */
		@JvmStatic
		fun prettyId(id: String): String =
			id.replace('_', ' ').replace('-', ' ').replace(':', ' ').replace('.', ' ')
				.split(' ')
				.filter { it.isNotBlank() }
				.joinToString(" ") { word -> word.replaceFirstChar { it.titlecase(Locale.ROOT) } }
	}
}

data class BalanceRow(val key: String, val amount: Double) {
	val text: String get() = AccountFormat.amount(amount)
}

/** The four wallets the backend returns; zeros stay visible as real balances. */
data class BalancesSummary(
	val denarius: Double,
	val tokens: Double,
	val beacons: Double,
	val goldenCoins: Double,
) {

	fun rows(): List<BalanceRow> = listOf(
		BalanceRow("imperium.account.balance.denarius", denarius),
		BalanceRow("imperium.account.balance.tokens", tokens),
		BalanceRow("imperium.account.balance.beacons", beacons),
		BalanceRow("imperium.account.balance.goldenCoins", goldenCoins),
	)

	val isEmpty: Boolean
		get() = denarius == 0.0 && tokens == 0.0 && beacons == 0.0 && goldenCoins == 0.0

	companion object {
		@JvmStatic
		fun of(snapshot: ClientApi.BalancesSnapshot): BalancesSummary =
			BalancesSummary(snapshot.denarius, snapshot.tokens, snapshot.beacons, snapshot.goldenCoins)
	}
}

/** Locale-stable number text: the UI never depends on the JVM's default locale. */
object AccountFormat {

	@JvmStatic
	fun amount(value: Double): String {
		if (!value.isFinite() || value == 0.0) {
			return "0"
		}
		var text = String.format(Locale.ROOT, "%,.2f", value)
		if (text.contains('.')) {
			text = text.trimEnd('0').trimEnd('.')
		}
		return text
	}
}

/** Everything the screen shows after one load; both halves start in [SectionState.Loading]. */
data class AccountOverviewState(
	val cosmetics: SectionState<CosmeticsSummary> = SectionState.Loading,
	val balances: SectionState<BalancesSummary> = SectionState.Loading,
)

/**
 * Turns the two API futures into [AccountOverviewState]. A future that completes exceptionally
 * (or an API whose fetch throws before returning one) becomes [UnavailableReason.SERVER], so no
 * failure can escape into a screen callback.
 */
object AccountOverviewLoader {

	@JvmStatic
	fun load(api: AccountOverviewApi): CompletableFuture<AccountOverviewState> {
		val cosmetics: CompletableFuture<ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>> =
			try {
				api.fetchCosmetics()
			} catch (ignored: Exception) {
				CompletableFuture.completedFuture(ClientApi.FetchResult.NetworkError)
			}
		val balances: CompletableFuture<ClientApi.FetchResult<ClientApi.BalancesSnapshot>> =
			try {
				api.fetchBalances()
			} catch (ignored: Exception) {
				CompletableFuture.completedFuture(ClientApi.FetchResult.NetworkError)
			}
		return cosmetics.thenCombine(balances) { cosmeticsResult, balancesResult ->
			AccountOverviewState(cosmeticsState(cosmeticsResult), balancesState(balancesResult))
		}.exceptionally {
			AccountOverviewState(
				SectionState.Unavailable(UnavailableReason.SERVER),
				SectionState.Unavailable(UnavailableReason.SERVER),
			)
		}
	}

	@JvmStatic
	fun cosmeticsState(result: ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>): SectionState<CosmeticsSummary> =
		when (result) {
			is ClientApi.FetchResult.Ok -> CosmeticsSummary.of(result.value).let {
				if (it.isEmpty) SectionState.Empty else SectionState.Ready(it)
			}
			is ClientApi.FetchResult.HttpError -> SectionState.Unavailable(UnavailableReason.SERVER)
			ClientApi.FetchResult.NetworkError -> SectionState.Unavailable(UnavailableReason.NETWORK)
			ClientApi.FetchResult.AuthUnavailable -> SectionState.Unavailable(UnavailableReason.OFFLINE)
			ClientApi.FetchResult.Malformed -> SectionState.Unavailable(UnavailableReason.MALFORMED)
		}

	@JvmStatic
	fun balancesState(result: ClientApi.FetchResult<ClientApi.BalancesSnapshot>): SectionState<BalancesSummary> =
		when (result) {
			is ClientApi.FetchResult.Ok -> SectionState.Ready(BalancesSummary.of(result.value))
			is ClientApi.FetchResult.HttpError -> SectionState.Unavailable(UnavailableReason.SERVER)
			ClientApi.FetchResult.NetworkError -> SectionState.Unavailable(UnavailableReason.NETWORK)
			ClientApi.FetchResult.AuthUnavailable -> SectionState.Unavailable(UnavailableReason.OFFLINE)
			ClientApi.FetchResult.Malformed -> SectionState.Unavailable(UnavailableReason.MALFORMED)
		}
}
