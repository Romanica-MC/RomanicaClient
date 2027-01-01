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

import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.Identifier
import org.slf4j.LoggerFactory

/**
 * The title screen's key art (issue #174): the launcher's own 1600x901 background, shipped as
 * a single ~450 KB JPEG under `textures/gui/title/` — no 4K asset, no unbounded PNG.
 *
 * The image is decoded once per process, on the first title-screen frame, into a [DynamicTexture]
 * registered like any mod texture ([CarvedTheme.ensureBakedStone] is the same pattern). Minecraft's
 * `NativeImage.read` only parses PNG, so the JPEG goes through ImageIO (java.desktop, already used
 * by the client's screenshot copying) and the pixels are copied over once. A failure (missing
 * resource, corrupt image) is latched after one log line and the title screen falls back to the
 * code-generated [TitleBackdrop] sky for the session; the screen never crashes on a bad asset.
 */
object TitleArt {

	private val LOGGER = LoggerFactory.getLogger("ImperiumTitleArt")

	/** The jar resource holding the key art. */
	private val RESOURCE: Identifier =
		Identifier.fromNamespaceAndPath("imperiumclient", "textures/gui/title/background.jpg")

	/** The registered texture id the title screen blits. */
	val TEXTURE: Identifier = Identifier.fromNamespaceAndPath("imperiumclient", "title/background")

	/** Declared size of the art; the cover-crop math is unit-tested against it. */
	const val WIDTH: Int = 1600
	const val HEIGHT: Int = 901

	@Volatile
	private var loaded: Identifier? = null

	private var attempted = false

	/** The art texture id, or null when unavailable (fall back to the generated sky). */
	@JvmStatic
	fun texture(): Identifier? {
		loaded?.let { return it }
		if (attempted) return null
		attempted = true
		val client = Minecraft.getInstance() ?: return null
		return try {
			val image = decode(client)
			val texture = DynamicTexture({ TEXTURE.toString() }, image)
			client.textureManager.register(TEXTURE, texture)
			loaded = TEXTURE
			LOGGER.info("Title key art loaded ({}x{})", image.width, image.height)
			TEXTURE
		} catch (e: Exception) {
			LOGGER.warn("Title key art unavailable, falling back to the generated backdrop", e)
			null
		}
	}

	/** True once the art has been read and registered in this process (test hook). */
	@JvmStatic
	fun isLoaded(): Boolean = loaded != null

	/** Reads the JPEG resource and lifts it into an RGBA [DynamicTexture]; one-time. */
	private fun decode(client: Minecraft): com.mojang.blaze3d.platform.NativeImage {
		val buffered = client.resourceManager.open(RESOURCE).use { stream ->
			val img = ImageIO.read(stream)
				?: throw IllegalStateException("title key art could not be decoded from $RESOURCE")
			// JPEG has no alpha; normalize so the copy below sees a fixed layout.
			if (img.type == BufferedImage.TYPE_INT_RGB || img.type == BufferedImage.TYPE_INT_ARGB) {
				img
			} else {
				val rgb = BufferedImage(img.width, img.height, BufferedImage.TYPE_INT_RGB)
				rgb.graphics.drawImage(img, 0, 0, null)
				rgb
			}
		}
		val out = com.mojang.blaze3d.platform.NativeImage(buffered.width, buffered.height, false)
		// one bulk read, then a straight ARGB -> ABGR pack: the loader runs on the render
		// thread inside the first title frame, so it stays well inside the open-budget
		val pixels = buffered.getRGB(0, 0, buffered.width, buffered.height, IntArray(buffered.width * buffered.height), 0, buffered.width)
		for (y in 0 until buffered.height) {
			val row = y * buffered.width
			for (x in 0 until buffered.width) {
				val argb = pixels[row + x]
				val a = (argb ushr 24) and 0xFF
				val r = (argb ushr 16) and 0xFF
				val g = (argb ushr 8) and 0xFF
				val b = argb and 0xFF
				out.setPixelABGR(x, y, (a shl 24) or (b shl 16) or (g shl 8) or r)
			}
		}
		return out
	}
}
