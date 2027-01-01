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

package io.github.axolotlclient.imperium.grants

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.github.axolotlclient.imperium.account.AccountScreen
import io.github.axolotlclient.util.notifications.Notifications
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

/**
 * Client half of purchase-grant delivery (issue #98).
 *
 * <p>The plugin is the owner of the grant; when it delivers a purchased grant it will push a
 * small JSON payload on {@code imperiumclient:grant} (proposed, see docs/purchase-grants.md).
 * This receiver parses that payload leniently, de-duplicates by grant id, and shows a
 * "your purchase arrived" toast naming the item. State is session-scoped: [reset] clears the
 * seen ids on disconnect so a reconnect never replays old toasts, while still de-duping within
 * a session.</p>
 *
 * <p>Parsing/dedup ([parse], [accept]/[handle], [reset]) are pure/testable without Minecraft
 * classes; [show] and [openAccountScreen] are the thin runtime bridge.</p>
 */
object PurchaseGrantReceiver {

	/** Channel path (namespace {@code imperiumclient}); full id is {@code imperiumclient:grant}. */
	const val CHANNEL_PATH = "grant"

	const val TITLE_KEY = "imperium.grant.toast.title"
	const val BODY_KEY = "imperium.grant.toast.body"

	/** A parsed, valid grant delivery. */
	data class Grant(val id: String, val item: String)

	private val seenIds: MutableSet<String> = LinkedHashSet()

	/** Parses [json] into a [Grant], or returns null when malformed / missing required fields. */
	@JvmStatic
	fun parse(json: String): Grant? {
		return try {
			val parsed = JsonParser.parseString(json)
			if (!parsed.isJsonObject) return null
			parse(parsed.asJsonObject)
		} catch (_: Exception) {
			null
		}
	}

	/**
	 * Parses an already-decoded [obj]. Required: a non-blank {@code id} and a non-blank item name
	 * ({@code item}, or {@code name} as an alias). Unknown fields are ignored. If a {@code type}
	 * field is present it must be {@code "grant"}; other types are ignored (return null).
	 */
	@JvmStatic
	fun parse(obj: JsonObject): Grant? {
		val type = string(obj, "type")
		if (type != null && type != "grant") return null
		val id = string(obj, "id")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
		val item = (string(obj, "item") ?: string(obj, "name"))?.trim()?.takeIf { it.isNotEmpty() } ?: return null
		return Grant(id, item)
	}

	/**
	 * Parses [json] and, when it is a new (not previously seen) grant, records its id and returns
	 * it. Returns null for malformed/missing/unknown-type payloads and for duplicates. Synchronized
	 * so disconnect/reset and receives cannot race on the seen-id set.
	 */
	@JvmStatic
	@Synchronized
	fun accept(json: String): Grant? {
		val grant = parse(json) ?: return null
		if (!seenIds.add(grant.id)) return null
		return grant
	}

	/**
	 * Alias for [accept] (named for the issue's suggested shape). [nowMillis] is accepted for
	 * forward-compatibility with a future expiry/ordering scheme and is currently unused.
	 */
	@JvmStatic
	fun handle(json: String, @Suppress("UNUSED_PARAMETER") nowMillis: Long = System.currentTimeMillis()): Grant? = accept(json)

	/** Clears seen grant ids. Called on disconnect so a reconnect does not repeat old toasts. */
	@JvmStatic
	@Synchronized
	fun reset() {
		seenIds.clear()
	}

	/** Visible for tests: whether [id] has been seen (and therefore would be deduped). */
	@JvmStatic
	@Synchronized
	fun hasSeen(id: String): Boolean = seenIds.contains(id)

	/** Visible for tests: snapshot of seen ids. */
	@JvmStatic
	@Synchronized
	fun seenIds(): Set<String> = LinkedHashSet(seenIds)

	/** Shows the "your purchase arrived" toast for [grant]. Runtime-only (client thread). */
	@JvmStatic
	fun show(grant: Grant) {
		Notifications.getInstance().addStatus(
			Component.translatable(TITLE_KEY),
			Component.translatable(BODY_KEY, grant.item),
		)
	}

	/**
	 * Opens the Account screen (issue #87) so the player can view their account/purchases.
	 * Runtime-only; safe no-op when there is no Minecraft client.
	 */
	@JvmStatic
	fun openAccountScreen() {
		val mc = Minecraft.getInstance() ?: return
		mc.gui.setScreen(AccountScreen(mc.gui.screen()))
	}

	private fun string(obj: JsonObject, key: String): String? {
		val el = obj.get(key) ?: return null
		if (!el.isJsonPrimitive) return null
		val prim = el.asJsonPrimitive
		return if (prim.isString) prim.asString else null
	}
}
