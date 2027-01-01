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

package io.github.axolotlclient.imperium

import java.util.Locale

import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory
import io.github.axolotlclient.AxolotlClientConfig.impl.options.StringOption
import net.minecraft.client.Minecraft

/**
 * The one-time "I will not AFK" acknowledgement for the gated automation modules
 * (auto_fish / auto_click), spec #10 §3 / docs/server-gated-features.md rule 4.
 *
 * The server grant alone is not enough: before either module can enable, the player
 * must accept the automation rules once per server address. The acknowledgement is
 * persisted in the client config ([acknowledgedServers], comma-separated normalized
 * server keys), so it survives restarts but never leaks across servers — a new
 * address means a fresh dialog. Singleplayer uses the [SINGLEPLAYER_KEY] sentinel,
 * matching rule 2's "singleplayer counts as granted" (the grant half); the
 * acknowledgement half still applies. When no server context exists yet the player
 * counts as NOT acknowledged (locked) — the safe default.
 *
 * Pure helpers ([normalizeServerKey], [parseAcknowledged], [serializeAcknowledged],
 * [isAcknowledged], [acknowledge]) carry no Minecraft state so the key round-trip
 * is unit-testable headless (the config option below is a plain data holder, like
 * EnforcementConfig's).
 */
object AfkAcknowledgement {

	/** Acknowledgement key for singleplayer worlds (rule 2's granted-by-default half). */
	const val SINGLEPLAYER_KEY = "singleplayer"

	private val SEPARATORS = Regex("[,\\s]+")

	/** Persisted comma-separated normalized server keys the player has acknowledged. */
	@JvmField
	val acknowledgedServers: StringOption = StringOption("acknowledged_servers", "")

	/** Config category holding [acknowledgedServers] (registered in AxolotlClientConfig). */
	@JvmField
	val category: OptionCategory = OptionCategory.create("automation_ack")

	init {
		category.add(acknowledgedServers)
	}

	/**
	 * Normalizes a raw server address into its acknowledgement key: trimmed,
	 * lowercased, `:port` and trailing dots stripped, IPv6 brackets removed.
	 * Returns null for blank input (no server context).
	 */
	@JvmStatic
	fun normalizeServerKey(raw: String?): String? {
		if (raw.isNullOrBlank()) {
			return null
		}
		var host = raw.trim().lowercase(Locale.ROOT)
		if (host.startsWith("[")) {
			val close = host.indexOf(']')
			host = if (close > 0) host.substring(1, close) else host.substring(1)
		} else {
			val colon = host.lastIndexOf(':')
			// Strip a trailing :port only when it is the only colon (otherwise it is IPv6).
			if (colon > 0 && host.indexOf(':') == colon) {
				host = host.substring(0, colon)
			}
		}
		while (host.endsWith(".")) {
			host = host.substring(0, host.length - 1)
		}
		return host.ifEmpty { null }
	}

	/** Parses the persisted value into its set of normalized keys. */
	@JvmStatic
	fun parseAcknowledged(raw: String?): MutableSet<String> {
		val out = LinkedHashSet<String>()
		if (!raw.isNullOrBlank()) {
			for (entry in raw.split(SEPARATORS)) {
				val key = entry.trim().lowercase(Locale.ROOT)
				if (key.isNotEmpty()) {
					out.add(key)
				}
			}
		}
		return out
	}

	/** Serializes acknowledgement keys back to the persisted comma-separated form. */
	@JvmStatic
	fun serializeAcknowledged(keys: Set<String>): String = keys.sorted().joinToString(",")

	/** True when [key] is in the acknowledged set carried by [raw]. */
	@JvmStatic
	fun isAcknowledged(key: String?, raw: String?): Boolean =
		key != null && parseAcknowledged(raw).contains(key)

	/** The persisted form with [key] added (pure twin of [acknowledgeCurrentServer]). */
	@JvmStatic
	fun acknowledge(key: String, raw: String?): String {
		val keys = parseAcknowledged(raw)
		keys.add(key)
		return serializeAcknowledged(keys)
	}

	/** True for the two modules the acknowledgement gates (spec #10 §3). */
	@JvmStatic
	fun requiresAcknowledgement(moduleId: String?): Boolean =
		moduleId == ServerGating.AUTO_FISH || moduleId == ServerGating.AUTO_CLICK

	/**
	 * The current server's acknowledgement key: the singleplayer sentinel in a
	 * singleplayer world, else the entered server address normalized; null when
	 * there is no server context (title screen, connecting).
	 */
	@JvmStatic
	fun currentServerKey(): String? {
		val mc = Minecraft.getInstance() ?: return null
		if (mc.hasSingleplayerServer()) {
			return SINGLEPLAYER_KEY
		}
		val server = mc.currentServer ?: return null
		return normalizeServerKey(server.ip)
	}

	/** True when the current server's rules have been acknowledged. */
	@JvmStatic
	fun isAcknowledgedForCurrentServer(): Boolean =
		isAcknowledged(currentServerKey(), acknowledgedServers.get())

	/**
	 * Records the acknowledgement for the current server and persists it.
	 * Returns false (recording nothing) when there is no server context.
	 */
	@JvmStatic
	fun acknowledgeCurrentServer(): Boolean {
		val key = currentServerKey() ?: return false
		acknowledgedServers.set(acknowledge(key, acknowledgedServers.get()))
		AxolotlClientCommon.getInstance().saveConfig()
		return true
	}
}
