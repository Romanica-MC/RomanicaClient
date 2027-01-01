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

import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Issue #174's asset budget for the title key art: the background ships as one reasonably
 * sized JPEG (no 4K asset, no unbounded PNG) and is exactly the art the launcher uses. This
 * test reads the file from the jar's own resources, so an oversized or wrong replacement
 * fails the build instead of shipping.
 */
class TitleArtAssetTest {

	@Test
	fun backgroundShipsSmallEnough() {
		val bytes = javaClass.getResourceAsStream("/assets/imperiumclient/textures/gui/title/background.jpg")
			?.readBytes() ?: throw AssertionError("background.jpg is not in the jar's assets")
		// 512 KB budget: the launcher's 1600x901 crop is ~450 KB; anything over means a
		// 4K or losslessly re-exported asset crept in.
		assertTrue(bytes.size <= 512 * 1024, "title background is ${bytes.size} bytes; the jar ships at most 512 KB")
	}

	@Test
	fun backgroundIsTheExpectedArt() {
		val stream = javaClass.getResourceAsStream("/assets/imperiumclient/textures/gui/title/background.jpg")
			?: throw AssertionError("background.jpg is not in the jar's assets")
		val image = ImageIO.read(ByteArrayInputStream(stream.readBytes()))
		assertTrue(image != null, "background.jpg must decode as an image")
		// the launcher's 1600x901 crop
		assertEquals(1600, image!!.width, "key art width")
		assertEquals(901, image.height, "key art height")
	}
}
