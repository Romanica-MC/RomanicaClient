/*
 * Copyright © 2025 moehreag <moehreag@gmail.com> & Contributors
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

package io.github.axolotlclient.util

import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.ExternalTextureProvider
import net.minecraft.client.renderer.texture.TextureManager
import net.minecraft.client.renderer.texture.TextureResources
import net.minecraft.resources.Identifier

/**
 * 26.4 replacement for vanilla's removed `DynamicTexture`: an owned [NativeImage] plus the GPU
 * texture registered from it. Vanilla now models GUI textures as immutable provider snapshots
 * (`FaviconTexture` is the reference), so a pixel change re-creates the [TextureResources] and
 * re-registers the provider instead of mutating the old GPU texture in place.
 */
class DynamicTexture(
    val id: Identifier,
    val pixels: NativeImage,
    private val label: () -> String = { id.toString() }
) : AutoCloseable {
    private var resources: TextureResources = TextureResources.from2dImage(label, pixels)

    fun register(textureManager: TextureManager = Minecraft.getInstance().textureManager) {
        textureManager.registerProvider(id, ExternalTextureProvider(resources))
    }

    fun upload(textureManager: TextureManager = Minecraft.getInstance().textureManager) {
        // Let the manager own the handle: re-registering safeCloses the superseded
        // TextureResources, so we must not close it here (that would double-close).
        resources = TextureResources.from2dImage(label, pixels)
        register(textureManager)
    }

    override fun close() {
        resources.close()
        pixels.close()
    }
}
