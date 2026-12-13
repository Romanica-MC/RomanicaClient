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

package io.github.axolotlclient.modules.legions

import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Breadcrumb scope keying (nitpick pass 2, item 1): a crumb's scope is part of its
 * persisted shape, and the scope key distinguishes servers and singleplayer worlds.
 * The manager-level isolation (legacy entries ignored, per-scope filtering) is
 * pinned by LegionsToolingGameTest, which has the game to save config against.
 */
class BreadcrumbScopeTest {

	@Test
	fun scopeRoundTripsThroughJson() {
		val crumb = Breadcrumb("7", 1.5, 64.0, -3.25, "minecraft:the_nether", 1234567890L, "server:play.example.net")
		val json = crumb.toJson()
		assertEquals("server:play.example.net", json.get("scope").asString)
		assertEquals(crumb, Breadcrumb.fromJson(JsonParser.parseString(json.toString()).asJsonObject))
	}

	@Test
	fun legacyJsonWithoutScopeParsesAsUnscoped() {
		// Pre-scope blobs have no "scope" member; "" is the marker the manager drops.
		val legacy = JsonParser.parseString(
			"""{"name":"1","x":10,"y":20,"z":30,"dimension":"minecraft:overworld","droppedAt":42}"""
		).asJsonObject
		assertEquals("", Breadcrumb.fromJson(legacy).scope)
	}

	@Test
	fun serverScopeLowercasesTheAddress() {
		assertEquals("server:play.example.net", Breadcrumb.scopeFor("Play.Example.NET", null))
		assertEquals("server:play.example.net:25565", Breadcrumb.scopeFor("play.example.net:25565", null))
	}

	@Test
	fun singleplayerWorldWinsOverServerAddress() {
		// LAN-hosted worlds have both; the world id is the stable identity there.
		assertEquals("singleplayer:My_World", Breadcrumb.scopeFor("127.0.0.1:25565", "My_World"))
		assertEquals("singleplayer:My_World", Breadcrumb.scopeFor(null, "My_World"))
	}

	@Test
	fun noConnectionFallsBackToUnknownBucket() {
		assertEquals("unknown", Breadcrumb.scopeFor(null, null))
		assertEquals("unknown", Breadcrumb.scopeFor("  ", ""))
	}
}
