/*
 * Copyright © 2024 moehreag <moehreag@gmail.com> & Contributors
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

import kotlin.math.max
import kotlin.math.min
import java.util.concurrent.ConcurrentHashMap

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Session state for the ImperiumMC server integration (docs/server-gated-features.md).
 *
 * Holds the current server's feature grants and denies. Grants reset on disconnect by
 * protocol rule — a gated module must never stay unlocked across servers. Cleared on
 * DISCONNECT by [ImperiumIntegration].
 *
 * Gated modules (M2/M5: auto_fish, auto_click) query [isAllowed] before
 * enabling: a module cannot be enabled unless the CURRENT server granted it this session.
 * [isDenied] applies to any module the server wants force-disabled for
 * fairness, gated or not.
 *
 * Protocol v2 adds the **limited tier**: an id listed in `limited` is
 * usable but rate-budgeted. The optional `limits` object carries per-id rate hints
 * ({"auto_walk":{"per_hour":N}}); each becomes a token bucket ([RateBudget]) that
 * limited-tier modules consume from per activation ([tryConsumeBudget]).
 * v1 payloads (no `limited`/`limits`) keep working unchanged.
 */
object ImperiumClientSession {

	/** The server's protocol version from the latest features packet (0 = none received). */
	@Volatile
	private var serverProtocolVersion = 0

	private val allowed = ConcurrentHashMap.newKeySet<String>()
	private val limited = ConcurrentHashMap.newKeySet<String>()
	private val denied = ConcurrentHashMap.newKeySet<String>()

	/** Token buckets for limited-tier ids, rebuilt from each features packet. */
	private val budgets = ConcurrentHashMap<String, RateBudget>()

	/** Donor rank name from the server's rank-perks packet, or null before one arrives. */
	@Volatile
	private var rank: String? = null

	/** Perk ids unlocked for [rank] (waypoint slots, menu themes, config priority). */
	private val perks = ConcurrentHashMap.newKeySet<String>()

	@JvmStatic
	fun getInstance(): ImperiumClientSession = this

	fun isAllowed(moduleId: String): Boolean = allowed.contains(moduleId)

	/** True when the id sits in the v2 `limited` tier (enabled, rate-budgeted). */
	fun isLimited(moduleId: String): Boolean = limited.contains(moduleId)

	fun isDenied(moduleId: String): Boolean = denied.contains(moduleId)

	/** True when any server sent a features packet this session (grants are meaningful). */
	fun serverResponded(): Boolean = serverProtocolVersion > 0

	fun getAllowed(): Set<String> = allowed.toSet()

	fun getLimited(): Set<String> = limited.toSet()

	fun getDenied(): Set<String> = denied.toSet()

	/** The donor rank from the rank-perks packet, or null when the server sent none. */
	fun getRank(): String? = rank

	/** A snapshot of the perk ids unlocked for [rank]. */
	fun getPerks(): Set<String> = perks.toSet()

	/** True when the server's rank-perks packet unlocked [perkId]. */
	fun hasPerk(perkId: String): Boolean = perks.contains(perkId)

	/**
	 * True when the limited-tier id may still act (refills lazily, does not consume). An id
	 * in `limited` without a `limits` entry has no server-set rate and counts as
	 * always within budget.
	 */
	fun hasBudget(moduleId: String): Boolean {
		val budget = budgets[moduleId]
		return budget == null || budget.hasBudget()
	}

	/**
	 * Consumes one activation token for the limited-tier id. Returns true when the action is
	 * within budget (including the no-limit case); false when the bucket is empty and the
	 * module must hold off. Called by the module itself, once per activation.
	 */
	fun tryConsumeBudget(moduleId: String): Boolean {
		val budget = budgets[moduleId]
		return budget == null || budget.tryConsume()
	}

	/** Current tokens for the id; [Double.POSITIVE_INFINITY] when unbounded. For tooltips/tests. */
	fun getBudgetTokens(moduleId: String): Double {
		val budget = budgets[moduleId]
		return budget?.tokens() ?: Double.POSITIVE_INFINITY
	}

	/**
	 * Apply one message from the `imperiumclient:features` channel. Two payload shapes share
	 * it: the feature grant ({"version":..,"allow":..,"limited":..,"deny":..,"limits":..})
	 * and the rank-perks packet the plugin sends before it
	 * ({"version":1,"rank":"<TIER>","perks":[ids]}). Dispatch is by shape: a payload with a
	 * string `rank` updates the rank/perks only and never touches the grants, because the
	 * rank packet carries no allow/limited/deny arrays and reading it as a grant would
	 * replace the session's grants with an empty set.
	 *
	 * A payload may also carry an explicit string `type`: `"features"` or `"perks"`. Any
	 * other type, or an object with none of the grant fields (`allow`/`limited`/`deny`/
	 * `limits`) and no `rank`, is an unknown payload and is ignored as a no-op — it must
	 * never wipe the current grants (issue #15).
	 *
	 * A feature payload (v1 {"version":1,"allow":[...],"deny":[...]}) or v2
	 * {"version":2,"allow":[...],"limited":[...],"deny":[...],"limits":{id:{"per_hour":N}}}
	 * applies as a replacement set. Unknown ids are ignored by protocol; unknown keys are
	 * ignored for forward compatibility.
	 */
	fun applyFeatures(json: String) {
		try {
			val parsed = JsonParser.parseString(json)
			if (!parsed.isJsonObject) {
				return
			}
			val obj = parsed.asJsonObject
			val typeElement = obj.get("type")
			val payloadType = when {
				typeElement == null -> null
				typeElement.isJsonPrimitive && typeElement.asJsonPrimitive.isString -> typeElement.asString
				else -> return
			}
			if (payloadType != null && payloadType != "features" && payloadType != "perks") {
				return
			}
			if (payloadType == "perks" || obj.has("rank")) {
				applyRankPerks(obj)
				return
			}
			if (!obj.has("allow") && !obj.has("limited") && !obj.has("deny") && !obj.has("limits")) {
				return
			}
			// Parse into locals and commit only on success: a malformed or structurally
			// wrong payload must leave the current grants and budgets intact, not wipe
			// them mid-session (everything would demote to LOCKED until the next push).
			val newVersion: Int? = if (obj.has("version")) {
				val version = obj.get("version")
				if (!version.isJsonPrimitive || !version.asJsonPrimitive.isNumber) {
					return
				}
				try {
					version.asInt
				} catch (ignored: Exception) {
					return
				}
			} else {
				null
			}
			val newAllowed = readStringArrayStrict(obj, "allow") ?: return
			val newLimited = readStringArrayStrict(obj, "limited") ?: return
			val newDenied = readStringArrayStrict(obj, "deny") ?: return
			val newBudgets = readLimitsStrict(obj) ?: return
			if (newVersion != null) {
				serverProtocolVersion = newVersion
			}
			allowed.clear()
			allowed.addAll(newAllowed)
			limited.clear()
			limited.addAll(newLimited)
			denied.clear()
			denied.addAll(newDenied)
			budgets.clear()
			budgets.putAll(newBudgets)
		} catch (ignored: Exception) {
			// Malformed payload: keep the current grants (never commit a partial parse).
		}
	}

	/** Grants and rank perk state reset on disconnect — rule 2 of the protocol. */
	fun reset() {
		serverProtocolVersion = 0
		allowed.clear()
		limited.clear()
		denied.clear()
		budgets.clear()
		rank = null
		perks.clear()
	}

	/**
	 * Applies the rank-perks shape ({"version":1,"rank":"EQUES","perks":[...]}) without
	 * touching the module grants. Validated into locals and committed only when the whole
	 * packet is well formed: a malformed rank packet leaves the previous rank, perks and
	 * grants intact, exactly like a malformed feature grant does.
	 */
	private fun applyRankPerks(obj: JsonObject) {
		if (obj.has("version")) {
			val version = obj.get("version")
			if (!version.isJsonPrimitive || !version.asJsonPrimitive.isNumber) {
				return
			}
		}
		val rankElement = obj.get("rank")
		if (!rankElement.isJsonPrimitive || !rankElement.asJsonPrimitive.isString) {
			return
		}
		val newRank = rankElement.asString
		if (newRank.isBlank()) {
			return
		}
		val newPerks = readStringArrayStrict(obj, "perks") ?: return
		rank = newRank
		perks.clear()
		perks.addAll(newPerks)
	}

	/**
	 * Parses the v2 `limits` object into fresh token buckets: id → {"per_hour":N} or
	 * {"per_minute":N} (per_minute wins when both are present — the finer window). Each
	 * entry becomes a fresh, full token bucket sized to the window. A present-but-non-object
	 * `limits` is structurally wrong and yields null (caller preserves current grants);
	 * individual bad entries stay lenient (skipped / no budget), as before.
	 */
	private fun readLimitsStrict(obj: JsonObject): Map<String, RateBudget>? {
		if (!obj.has("limits")) {
			return mapOf()
		}
		val limitsElement = obj.get("limits")
		if (!limitsElement.isJsonObject) {
			return null
		}
		val out = HashMap<String, RateBudget>()
		for (entry in limitsElement.asJsonObject.entrySet()) {
			if (!entry.value.isJsonObject) {
				continue
			}
			val budget = RateBudget.fromJson(entry.value.asJsonObject)
			if (budget != null) {
				out.put(entry.key, budget)
			}
		}
		return out
	}

	/**
	 * Reads a string-array field (`allow`/`limited`/`deny`) strictly: absent is an empty
	 * list (v1 payloads carry no `limited`), but a present non-array or a non-string
	 * element is structurally wrong and yields null (caller preserves current grants).
	 */
	private fun readStringArrayStrict(obj: JsonObject, key: String): List<String>? {
		if (!obj.has(key)) {
			return listOf()
		}
		val element = obj.get(key)
		if (!element.isJsonArray) {
			return null
		}
		val array = element.asJsonArray
		val out = ArrayList<String>(array.size())
		for (entry in array) {
			if (!entry.isJsonPrimitive || !entry.asJsonPrimitive.isString) {
				return null
			}
			out.add(entry.asString)
		}
		return out
	}

	/**
	 * Simple token bucket backing the v2 limited tier. Capacity equals the server's rate
	 * amount per window; tokens refill continuously at amount/window so long sessions
	 * converge on the advertised rate. A fresh bucket starts full (a new session gets its
	 * window's worth up front — servers wanting strict pacing set a small amount). Buckets
	 * are created and consumed on the client thread only; the synchronized blocks are
	 * tick-scoped and never shared with virtual-thread executors.
	 */
	class RateBudget private constructor(
		private val capacity: Double,
		private val tokensPerMs: Double,
		nowMs: Long
	) {

		private var tokens: Double
		private var lastRefillMs: Long

		init {
			tokens = capacity
			lastRefillMs = nowMs
		}

		fun hasBudget(): Boolean = synchronized(this) {
			refill()
			tokens >= 1.0
		}

		fun tryConsume(): Boolean = synchronized(this) {
			refill()
			if (tokens < 1.0) {
				false
			} else {
				tokens -= 1.0
				true
			}
		}

		fun tokens(): Double = synchronized(this) {
			refill()
			tokens
		}

		internal fun capacity(): Double = capacity

		private fun refill() {
			val now = System.currentTimeMillis()
			if (now <= lastRefillMs) {
				return
			}
			tokens = min(capacity, tokens + (now - lastRefillMs) * tokensPerMs)
			lastRefillMs = now
		}

		companion object {

			private const val MINUTE_MS = 60_000L
			private const val HOUR_MS = 3_600_000L

			internal fun fromJson(obj: JsonObject): RateBudget? {
				val perMinute = readAmount(obj, "per_minute")
				if (perMinute > 0) {
					return RateBudget(perMinute, perMinute / MINUTE_MS, System.currentTimeMillis())
				}
				val perHour = readAmount(obj, "per_hour")
				if (perHour > 0) {
					return RateBudget(perHour, perHour / HOUR_MS, System.currentTimeMillis())
				}
				return null
			}

			private fun readAmount(obj: JsonObject, key: String): Double {
				if (obj.has(key) && obj.get(key).isJsonPrimitive) {
					try {
						return max(0.0, obj.get(key).asDouble)
					} catch (ignored: NumberFormatException) {
					}
				}
				return 0.0
			}
		}
	}
}
