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

/** One line of the in-shell Cosmetics page; translation keys resolve in the renderer. */
enum class CosmeticsRowTone {
	BODY,
	SECTION,
	MUTED,
	ACTIVE,
	ERROR,
}

/** One equipped slot: the slot label key plus the equipped id's display text, or none. */
data class CosmeticsSlotRow(
	val slotKey: String,
	val itemText: String?,
	val isNone: Boolean,
)

/** One owned cosmetic id, already turned into its display label, with its active flag. */
data class CosmeticsOwnedItem(
	val id: String,
	val label: String,
	val active: Boolean,
)

/** One slot's owned cosmetics group: the slot label key and its sorted owned items. */
data class CosmeticsOwnedGroup(
	val slotKey: String,
	val ids: List<CosmeticsOwnedItem>,
) {
	val activeId: String?
		get() = ids.firstOrNull { it.active }?.id
}

/**
 * Everything the in-shell Cosmetics page shows for one [AccountOverviewState] half. This is a
 * view model over [SectionState]<[CosmeticsSummary]>: it never defines a second cosmetics data
 * model and never touches Minecraft classes, so every state is unit-testable.
 */
sealed interface CosmeticsPageContent {
	val stateName: String

	data class Loading(override val stateName: String = "loading") : CosmeticsPageContent

	data class Empty(override val stateName: String = "empty") : CosmeticsPageContent

	data class Unavailable(
		val reason: UnavailableReason,
		val messageKey: String,
		val error: Boolean,
	) : CosmeticsPageContent {
		override val stateName: String = "unavailable:" + reason.name
	}

	data class Ready(
		val equipped: List<CosmeticsSlotRow>,
		val groups: List<CosmeticsOwnedGroup>,
	) : CosmeticsPageContent {
		override val stateName: String = "ready"

		val equippedRowCount: Int
			get() = equipped.size

		val groupCount: Int
			get() = groups.size

		val activeIds: List<String>
			get() = groups.flatMap { group -> group.ids.filter { it.active }.map { it.id } }
	}
}

/**
 * Turns the existing account overview state into the Cosmetics page's display model and
 * translation keys. Every unavailable reason keeps one of the existing honest messages; the
 * not-signed-in/offline state gets a cosmetics-scoped prompt because this page shows no
 * balances.
 */
object CosmeticsPageModel {

	const val TITLE_KEY = "imperium.cosmetics.title"
	const val DESCRIPTION_KEY = "imperium.cosmetics.description"
	const val BACK_KEY = "imperium.cosmetics.back"
	const val REFRESH_KEY = "imperium.cosmetics.refresh"
	const val LOADING_KEY = "imperium.cosmetics.loading"
	const val OFFLINE_KEY = "imperium.cosmetics.error.offline"

	const val EMPTY_KEY = "imperium.account.cosmetics.empty"
	const val EQUIPPED_KEY = "imperium.account.cosmetics.equipped"
	const val OWNED_KEY = "imperium.account.cosmetics.owned"
	const val NONE_KEY = "imperium.account.cosmetics.none"
	const val ACTIVE_KEY = "imperium.account.cosmetics.active"

	const val NETWORK_KEY = "imperium.account.error.network"
	const val SERVER_KEY = "imperium.account.error.server"
	const val MALFORMED_KEY = "imperium.account.error.malformed"

	@JvmStatic
	fun stateName(section: SectionState<*>): String = when (section) {
		SectionState.Loading -> "loading"
		is SectionState.Ready -> "ready"
		SectionState.Empty -> "empty"
		is SectionState.Unavailable -> "unavailable:" + section.reason.name
	}

	@JvmStatic
	fun messageKey(reason: UnavailableReason): String = when (reason) {
		UnavailableReason.OFFLINE -> OFFLINE_KEY
		UnavailableReason.NETWORK -> NETWORK_KEY
		UnavailableReason.SERVER -> SERVER_KEY
		UnavailableReason.MALFORMED -> MALFORMED_KEY
	}

	@JvmStatic
	fun map(section: SectionState<CosmeticsSummary>): CosmeticsPageContent = when (section) {
		SectionState.Loading -> CosmeticsPageContent.Loading()
		SectionState.Empty -> CosmeticsPageContent.Empty()
		is SectionState.Unavailable -> CosmeticsPageContent.Unavailable(
			section.reason,
			messageKey(section.reason),
			section.reason != UnavailableReason.OFFLINE,
		)
		is SectionState.Ready -> {
			val summary = section.value
			val equipped = summary.equipped.map { equipped ->
				CosmeticsSlotRow(
					equipped.kind.translationKey(),
					equipped.id?.let { CosmeticsSummary.prettyId(it) },
					equipped.id == null,
				)
			}
			val groups = summary.groups.map { group ->
				CosmeticsOwnedGroup(
					group.kind.translationKey(),
					group.ids.map { id ->
						CosmeticsOwnedItem(id, CosmeticsSummary.prettyId(id), id == group.activeId)
					},
				)
			}
			CosmeticsPageContent.Ready(equipped, groups)
		}
	}

	/**
	 * Loads only the cosmetics half through the existing [AccountOverviewApi.fetchCosmetics]
	 * and maps it with [AccountOverviewLoader.cosmeticsState]. The Cosmetics page shows no
	 * balances, so [AccountOverviewApi.fetchBalances] is never called. Failures (including a
	 * fetch that throws or a future that completes exceptionally) become honest states and
	 * never escape as exceptions.
	 */
	@JvmStatic
	fun load(api: AccountOverviewApi): CompletableFuture<SectionState<CosmeticsSummary>> {
		val future: CompletableFuture<ClientApi.FetchResult<ClientApi.CosmeticsSnapshot>> =
			try {
				api.fetchCosmetics()
			} catch (ignored: Exception) {
				CompletableFuture.completedFuture(ClientApi.FetchResult.NetworkError)
			}
		return future
			.thenApply { result -> AccountOverviewLoader.cosmeticsState(result) }
			.exceptionally { SectionState.Unavailable(UnavailableReason.SERVER) }
	}
}
