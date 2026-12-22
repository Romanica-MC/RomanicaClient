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

package io.github.axolotlclient.imperium.onboarding

import java.util.Locale

import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.StringOption
import io.github.axolotlclient.util.options.GenericOption
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft

/**
 * The one-time first-join guidance overlay for the Romanica network (issue #85): key hints and a
 * short "what to do next" card, shown once per player name and server.
 *
 * Onboarding itself is the server's FTUE; this overlay is the client's own quiet companion and
 * carries no rank, reward or store logic - it only points at where those live. It never appears in
 * singleplayer or on another server: [isRomanicaHost] scopes it to `romanica.net` and its
 * subdomains, the same network boundary enforcement uses.
 *
 * The "seen" flag is persisted in the client config as a sorted comma-separated set of
 * `player|host` keys ([seen]), so it survives restarts, follows a renamed server entry, and never
 * leaks between two players sharing a client or between servers. Everything that can be decided
 * without Minecraft is a pure helper here ([normalizeHost], [seenKey], [shouldShow], ...) and is
 * unit-tested headless; [PendingShow] is the join-to-open delay state machine, also pure.
 */
object FirstJoinGuidance {

	/** The network the guidance is scoped to; subdomains (`play.`, `mc.`) qualify too. */
	const val ROMANICA_DOMAIN = "romanica.net"

	/** Ticks after join before the overlay may open (the world is still settling before that). */
	const val SHOW_DELAY_TICKS = 40

	/** Ticks after join after which a show that still could not open is dropped. */
	const val GIVE_UP_TICKS = 200

	private val SEPARATORS = Regex("[,\\s]+")
	private const val KEY_SEPARATOR = "|"

	/** Master switch; the overlay is a convenience, so players can turn it off. */
	@JvmField
	val enabled: BooleanOption = BooleanOption("first_join.enabled", true)

	/** Internal state: the sorted set of `player|host` pairs that already saw the overlay. */
	@JvmField
	val seen: StringOption = StringOption("first_join.seen", "")

	/** Clears this player's mark (or every mark off-server) and reopens the overlay in game. */
	@JvmField
	val showAgain: GenericOption = GenericOption(
		"first_join.show_again", "first_join.show_again.button",
		GenericOption.ActionListener { showAgain() }
	)

	/** Config category holding the switch and the "show it again" action. */
	@JvmField
	val category: OptionCategory = OptionCategory.create("first_join")

	init {
		category.add(enabled)
		category.add(showAgain)
	}

	private val pending = PendingShow()

	private var ticks = 0

	private var initialized = false

	/**
	 * Host the gametest pretends to be connected to. The harness only ever has a singleplayer
	 * world, so the real host check can never qualify there; production never sets this.
	 */
	@JvmField
	var hostOverrideForTest: String? = null

	@Synchronized
	@JvmStatic
	fun init() {
		if (initialized) {
			return
		}
		initialized = true
		ClientPlayConnectionEvents.JOIN.register { _, _, _ -> begin() }
		ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> pending.cancel() }
		ClientTickEvents.END_CLIENT_TICK.register { _ -> tick() }
	}

	/** Starts the join-to-open delay; the overlay opens once the world is ready and no screen is up. */
	@JvmStatic
	fun begin() {
		pending.onJoin(ticks)
	}

	/** One client tick of the delay state machine; opens the overlay at most once per join. */
	@JvmStatic
	fun tick() {
		ticks++
		val mc = Minecraft.getInstance() ?: return
		val ready = mc.gui.screen() == null && mc.player != null && mc.level != null
		if (!pending.shouldOpen(ticks, ready)) {
			return
		}
		if (shouldPrompt(enabled.get(), currentHost(), currentPlayerName(), seen.get())) {
			mc.gui.setScreen(FirstJoinGuidanceScreen(null))
		}
	}

	/** Drops the pending show and the test host override (gametest cleanup). */
	@JvmStatic
	fun resetForTest() {
		hostOverrideForTest = null
		pending.cancel()
	}

	/**
	 * The joined server's host, normalized, or null when there is no qualifying context:
	 * singleplayer (including LAN worlds) and the title screen have none.
	 */
	@JvmStatic
	fun currentHost(): String? {
		val override = hostOverrideForTest
		if (override != null) {
			return normalizeHost(override)
		}
		val mc = Minecraft.getInstance() ?: return null
		if (mc.hasSingleplayerServer()) {
			return null
		}
		return normalizeHost(mc.currentServer?.ip)
	}

	/** The local player name, normalized, or null before a player exists. */
	@JvmStatic
	fun currentPlayerName(): String? = normalizePlayer(Minecraft.getInstance()?.user?.name)

	/** The `player|host` key for the current session, or null without a player/server context. */
	@JvmStatic
	fun currentKey(): String? = seenKey(currentPlayerName(), currentHost())

	/** Persists the current pair as seen; false (recording nothing) without a context. */
	@JvmStatic
	fun markCurrentSeen(): Boolean {
		val key = currentKey() ?: return false
		val updated = markSeen(key, seen.get())
		if (updated != seen.get()) {
			seen.set(updated)
			AxolotlClientCommon.getInstance().saveConfig()
		}
		return true
	}

	/**
	 * "Show it again": turns the switch back on, forgets this player+server pair (every pair when
	 * there is no server context, so the next join shows it) and reopens the overlay when the
	 * current server is on the Romanica network.
	 */
	@JvmStatic
	fun showAgain() {
		enabled.set(true)
		val key = currentKey()
		if (key == null) {
			seen.set("")
		} else {
			seen.set(clearSeen(key, seen.get()))
		}
		AxolotlClientCommon.getInstance().saveConfig()
		val mc = Minecraft.getInstance()
		if (key != null && mc != null && isRomanicaHost(currentHost())) {
			mc.gui.setScreen(FirstJoinGuidanceScreen(null))
		}
	}

	/**
	 * Normalizes a raw server address into its host: trimmed, lowercased, `:port` and trailing
	 * dots stripped, IPv6 brackets removed (the same rule as the AFK acknowledgement keys).
	 * Returns null for blank input.
	 */
	@JvmStatic
	fun normalizeHost(raw: String?): String? {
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

	/** True for romanica.net and its subdomains (dot-boundary match, so not evilromanica.net). */
	@JvmStatic
	fun isRomanicaHost(rawHost: String?): Boolean {
		val host = normalizeHost(rawHost) ?: return false
		return host == ROMANICA_DOMAIN || host.endsWith(".$ROMANICA_DOMAIN")
	}

	/** Trims and lowercases a player name; null when blank. */
	@JvmStatic
	fun normalizePlayer(raw: String?): String? {
		val name = raw?.trim()?.lowercase(Locale.ROOT)
		return if (name.isNullOrEmpty()) null else name
	}

	/** The persisted key for one player on one server, or null when either half is missing. */
	@JvmStatic
	fun seenKey(playerName: String?, rawHost: String?): String? {
		val player = normalizePlayer(playerName) ?: return null
		val host = normalizeHost(rawHost) ?: return null
		return player + KEY_SEPARATOR + host
	}

	/** Parses the persisted value into its set of keys. */
	@JvmStatic
	fun parseSeen(raw: String?): MutableSet<String> {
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

	/** Serializes keys back to the persisted form: sorted and comma-separated. */
	@JvmStatic
	fun serializeSeen(keys: Set<String>): String = keys.sorted().joinToString(",")

	/** True when [key] is in the persisted set carried by [raw]. */
	@JvmStatic
	fun hasSeen(key: String?, raw: String?): Boolean = key != null && parseSeen(raw).contains(key)

	/** The persisted form with [key] added. */
	@JvmStatic
	fun markSeen(key: String, raw: String?): String {
		val keys = parseSeen(raw)
		keys.add(key)
		return serializeSeen(keys)
	}

	/** The persisted form with [key] removed; other pairs stay untouched. */
	@JvmStatic
	fun clearSeen(key: String, raw: String?): String {
		val keys = parseSeen(raw)
		keys.remove(key)
		return serializeSeen(keys)
	}

	/** The show-once rule: the switch is on, there is a pair, and that pair has not seen it. */
	@JvmStatic
	fun shouldShow(enabled: Boolean, key: String?, raw: String?): Boolean =
		enabled && key != null && !hasSeen(key, raw)

	/**
	 * The full prompt rule for one join: only on the Romanica network (never singleplayer or another
	 * server), with a player name, the switch on and this pair unseen.
	 */
	@JvmStatic
	fun shouldPrompt(enabled: Boolean, rawHost: String?, playerName: String?, rawSeen: String?): Boolean =
		isRomanicaHost(rawHost) && shouldShow(enabled, seenKey(playerName, rawHost), rawSeen)

	/**
	 * The join-to-open delay: after [onJoin] the overlay may open once [SHOW_DELAY_TICKS] have
	 * passed and the world is ready, and the pending show is consumed on that open. It is dropped
	 * after [GIVE_UP_TICKS] or by [cancel] (disconnect), so a stale join never opens a screen later.
	 * Pure state, so the timing rules are unit-testable without Minecraft.
	 */
	class PendingShow(
		private val delayTicks: Int = SHOW_DELAY_TICKS,
		private val giveUpTicks: Int = GIVE_UP_TICKS
	) {

		private var joinedAt = -1

		val isPending: Boolean
			get() = joinedAt >= 0

		fun onJoin(tick: Int) {
			joinedAt = tick
		}

		fun cancel() {
			joinedAt = -1
		}

		/** True exactly once per join: on the first ready tick inside the delay window. */
		fun shouldOpen(tick: Int, canOpen: Boolean): Boolean {
			if (joinedAt < 0) {
				return false
			}
			val waited = tick - joinedAt
			if (waited < delayTicks) {
				return false
			}
			if (waited > giveUpTicks) {
				joinedAt = -1
				return false
			}
			if (!canOpen) {
				return false
			}
			joinedAt = -1
			return true
		}
	}
}
