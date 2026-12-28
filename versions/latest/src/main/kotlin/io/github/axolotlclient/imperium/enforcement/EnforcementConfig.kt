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

package io.github.axolotlclient.imperium.enforcement

import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory
import io.github.axolotlclient.AxolotlClientConfig.impl.options.StringOption

/**
 * Config surface of the local rules enforcement layer (docs/wave4-roadmap.md W4-C). One
 * category, no player-facing options:
 *
 *  Enforcement is server policy, never a player switch (review #15): there is no `enabled`
 *  toggle, so the layer cannot be switched off from the config UI or the config file. The
 *  scope allowlist is likewise pinned in code to [DEFAULT_ALLOWLIST] — comma-separated
 *  hostnames matched on the dot boundary — which is what makes the layer scope to
 *  romanica.net. Out of scope, the layer is completely inert and the client behaves like
 *  any other modded client; the server's normal anticheat applies. That is the honest
 *  fallback.
 *
 * [serverAllowlist] is retained only as the migration target for values saved by older
 * builds: it is deliberately NOT added to [category], so it never renders as an editable
 * setting, and [allowlist] rewrites any non-default saved value (the exact pre-cutover
 * defaults older builds wrote, or a hand-edited/cleared value) back to [DEFAULT_ALLOWLIST]
 * on first use.
 */
object EnforcementConfig {

	@JvmField
	val category = OptionCategory.create("enforcement")

	const val DEFAULT_ALLOWLIST = "romanica.net,play.romanica.net"

	@JvmField
	val serverAllowlist = StringOption("server_allowlist", DEFAULT_ALLOWLIST)

	// NOTE: serverAllowlist is intentionally not added to the category — see the class doc.
	// Enforcement scope is pinned server policy (#15), not a player switch.

	/**
	 * The scope entries, always parsed from the pinned [DEFAULT_ALLOWLIST]. Any other saved
	 * option value is rewritten to the current default first (the legacy-default migration):
	 * a config written before the romanica.net cutover still holds one of the exact old
	 * defaults, and honouring it would leave enforcement silently inert on the new domain.
	 */
	@JvmStatic
	fun allowlist(): MutableList<String> {
		if (serverAllowlist.get() != DEFAULT_ALLOWLIST) {
			serverAllowlist.set(DEFAULT_ALLOWLIST)
		}
		return parseAllowlist(DEFAULT_ALLOWLIST)
	}

	/** Parses a comma/whitespace-separated allowlist into trimmed, lowercase entries. */
	private fun parseAllowlist(raw: String?): MutableList<String> {
		val entries = ArrayList<String>()
		if (raw != null) {
			for (entry in raw.split(Regex("[,\\s]+"))) {
				val trimmed = entry.trim().lowercase()
				if (trimmed.isNotEmpty()) {
					entries.add(trimmed)
				}
			}
		}
		return entries
	}
}
