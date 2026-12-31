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

/**
 * Display content of the in-shell Cosmetics page, derived from [SectionState] over the
 * existing [CosmeticsSummary] model. Pure Kotlin (no Minecraft imports) so the mapping is
 * unit-testable without launching the game.
 */
sealed interface CosmeticsPageContent {
	object Loading : CosmeticsPageContent
	object Empty : CosmeticsPageContent
	data class Unavailable(val reason: UnavailableReason) : CosmeticsPageContent
	data class Ready(
		val equipped: List<CosmeticsSlotRow>,
		val owned: List<CosmeticsGroupRow>,
	) : CosmeticsPageContent
}

/** One of the four equipped cosmetic slots; always present, empty slots carry [emptyKey]. */
data class CosmeticsSlotRow(
	val kind: CosmeticKind,
	val slotKey: String,
	val id: String?,
	val display: String?,
	val emptyKey: String?,
)

/** One owned-cosmetics group with its ids and the active marker. */
data class CosmeticsGroupRow(
	val kind: CosmeticKind,
	val labelKey: String,
	val ids: List<String>,
	val activeId: String?,
	val items: List<CosmeticsItemRow>,
)

data class CosmeticsItemRow(
	val id: String,
	val display: String,
	val active: Boolean,
	val activeKey: String?,
)

object CosmeticsPageModel {

	const val KEY_TITLE = "imperium.cosmetics.title"
	const val KEY_DESCRIPTION = "imperium.cosmetics.description"
	const val KEY_LOADING = "imperium.cosmetics.loading"
	const val KEY_BACK = "imperium.cosmetics.back"
	const val KEY_REFRESH = "imperium.cosmetics.refresh"
	const val KEY_OFFLINE = "imperium.cosmetics.error.offline"
	const val KEY_NETWORK = "imperium.account.error.network"
	const val KEY_SERVER = "imperium.account.error.server"
	const val KEY_MALFORMED = "imperium.account.error.malformed"
	const val KEY_EMPTY = "imperium.account.cosmetics.empty"
	const val KEY_EQUIPPED = "imperium.account.cosmetics.equipped"
	const val KEY_OWNED = "imperium.account.cosmetics.owned"
	const val KEY_NONE = "imperium.account.cosmetics.none"
	const val KEY_ACTIVE = "imperium.account.cosmetics.active"

	/** The four slots the API can equip, in display order. */
	@JvmField
	val EQUIPPABLE_KINDS: List<CosmeticKind> = listOf(
		CosmeticKind.HAT,
		CosmeticKind.TRAIL,
		CosmeticKind.KILL_EFFECT,
		CosmeticKind.MINE_EFFECT,
	)

	@JvmStatic
	fun from(section: SectionState<CosmeticsSummary>): CosmeticsPageContent = when (section) {
		SectionState.Loading -> CosmeticsPageContent.Loading
		SectionState.Empty -> CosmeticsPageContent.Empty
		is SectionState.Unavailable -> CosmeticsPageContent.Unavailable(section.reason)
		is SectionState.Ready -> ready(section.value)
	}

	@JvmStatic
	fun ready(summary: CosmeticsSummary): CosmeticsPageContent.Ready {
		val equipped = EQUIPPABLE_KINDS.map { kind ->
			val id = summary.equipped.firstOrNull { it.kind == kind }?.id?.takeIf { it.isNotBlank() }
			CosmeticsSlotRow(
				kind = kind,
				slotKey = kind.translationKey(),
				id = id,
				display = id?.let { CosmeticsSummary.prettyId(it) },
				emptyKey = if (id == null) KEY_NONE else null,
			)
		}
		val owned = summary.groups.map { group ->
			CosmeticsGroupRow(
				kind = group.kind,
				labelKey = group.kind.translationKey(),
				ids = group.ids.toList(),
				activeId = group.activeId,
				items = group.ids.map { id ->
					val active = id == group.activeId
					CosmeticsItemRow(
						id = id,
						display = CosmeticsSummary.prettyId(id),
						active = active,
						activeKey = if (active) KEY_ACTIVE else null,
					)
				},
			)
		}
		return CosmeticsPageContent.Ready(equipped, owned)
	}

	@JvmStatic
	fun unavailableKey(reason: UnavailableReason): String = when (reason) {
		UnavailableReason.OFFLINE -> KEY_OFFLINE
		UnavailableReason.NETWORK -> KEY_NETWORK
		UnavailableReason.SERVER -> KEY_SERVER
		UnavailableReason.MALFORMED -> KEY_MALFORMED
	}
}
