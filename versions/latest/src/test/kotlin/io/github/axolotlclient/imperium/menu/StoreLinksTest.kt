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

package io.github.axolotlclient.imperium.menu

import java.net.URI
import java.util.concurrent.atomic.AtomicReference

import io.github.axolotlclient.imperium.UrlOpener
import io.github.axolotlclient.modules.auth.Account
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The store URL contract: the plain link unless a player-name parameter is documented,
 * an escaped name when one is, and the plain link for unknown/offline players. Opening
 * goes through the shared [UrlOpener] seam so no test needs a browser.
 */
class StoreLinksTest {

	private val uuid = "069a79f444e94726a5befca90e38aaf5"

	@Test
	fun noDocumentedParameterMeansThePlainLink() {
		// romanica-frontend's /store reads no player/IGN parameter (2026-12-22). When it
		// documents one, set StoreLinks.PLAYER_PARAM and replace this assertion with the
		// expected `?<param>=<name>` form - the escaping test below already covers the rest.
		assertNull(StoreLinks.PLAYER_PARAM, "the store documents no player parameter yet")
		assertEquals(StoreLinks.BASE_URL, StoreLinks.url("Notch"))
		assertEquals(StoreLinks.BASE_URL, StoreLinks.url("Notch", null))
	}

	@Test
	fun blankAndUnknownNamesFallBackToThePlainLink() {
		assertEquals(StoreLinks.BASE_URL, StoreLinks.url(null as String?))
		assertEquals(StoreLinks.BASE_URL, StoreLinks.url(""))
		assertEquals(StoreLinks.BASE_URL, StoreLinks.url("   "))
		assertEquals(StoreLinks.BASE_URL, StoreLinks.url(null as Account?))
	}

	@Test
	fun offlineAccountsFallBackToThePlainLink() {
		val offline = Account("Notch", uuid, Account.OFFLINE_TOKEN)
		assertTrue(offline.isOffline)
		assertEquals(StoreLinks.BASE_URL, StoreLinks.url(offline))
		assertEquals(
			StoreLinks.BASE_URL,
			StoreLinks.url(offline, "ign"),
			"offline accounts must stay on the plain link even when a parameter exists"
		)
	}

	@Test
	fun signedInAccountNameIsUsedWhenAParameterIsDocumented() {
		// A real Microsoft token is long; the offline marker is the short one above.
		val signedIn = Account("Notch", uuid, "x".repeat(400))
		assertTrue(!signedIn.isOffline)
		assertEquals(StoreLinks.BASE_URL + "?ign=Notch", StoreLinks.url(signedIn, "ign"))
	}

	@Test
	fun documentedParameterGetsAnEscapedName() {
		assertEquals(
			StoreLinks.BASE_URL + "?ign=A+B%26c%3Dd%2F%C3%A9",
			StoreLinks.url(" A B&c=d/é ", "ign"),
			"spaces, &, =, / and non-ASCII must be percent-encoded, never concatenated raw"
		)
	}

	@Test
	fun openGoesThroughTheUrlOpenerSeam() {
		val opened = AtomicReference<URI>()
		val original = UrlOpener.opener
		UrlOpener.opener = { _, uri -> opened.set(uri) }
		try {
			StoreLinks.open(null, Account("Notch", uuid, Account.OFFLINE_TOKEN))
			assertEquals(URI.create(StoreLinks.BASE_URL), opened.get())
		} finally {
			UrlOpener.opener = original
		}
	}
}
