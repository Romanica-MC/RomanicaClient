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
class DynamicTexture : AutoCloseable {
    val id: Identifier
    val pixels: NativeImage

    private val label: () -> String
    private val resourcesFactory: (() -> String, NativeImage) -> TextureResources
    private val closeResourcesFn: (TextureResources) -> Unit
    private val closePixelsFn: (NativeImage) -> Unit

    internal var resources: TextureResources
        private set
    private var managerOwnsResources = false
    private var resourcesReleasedByManager = false
    private var resourcesClosed = false
    private var pixelsClosed = false

    @JvmOverloads
    constructor(
        id: Identifier,
        pixels: NativeImage,
        label: () -> String = { id.toString() }
    ) : this(
        id = id,
        pixels = pixels,
        label = label,
        resourcesFactory = { l, img -> TextureResources.from2dImage(l, img) },
        closeResourcesFn = { it.close() },
        closePixelsFn = { it.close() },
    )

    internal constructor(
        id: Identifier,
        pixels: NativeImage,
        label: () -> String,
        resourcesFactory: (() -> String, NativeImage) -> TextureResources,
        closeResourcesFn: (TextureResources) -> Unit,
        closePixelsFn: (NativeImage) -> Unit,
    ) {
        this.id = id
        this.pixels = pixels
        this.label = label
        this.resourcesFactory = resourcesFactory
        this.closeResourcesFn = closeResourcesFn
        this.closePixelsFn = closePixelsFn
        this.resources = resourcesFactory(label, pixels)
    }

    fun register(textureManager: TextureManager = Minecraft.getInstance().textureManager) {
        textureManager.registerProvider(id, ExternalTextureProvider(resources))
        markRegistered()
    }

    internal fun markRegistered() {
        managerOwnsResources = true
        resourcesReleasedByManager = false
    }

    fun upload(textureManager: TextureManager = Minecraft.getInstance().textureManager) {
        // Let the manager own the handle: re-registering safeCloses the superseded
        // TextureResources, so we must not close it here (that would double-close).
        resources = resourcesFactory(label, pixels)
        register(textureManager)
    }

    /**
     * Releases this texture from [textureManager]. The manager safe-closes the GPU
     * resources it owns; this then closes only the client-owned pixels.
     */
    fun release(textureManager: TextureManager) {
        releaseWith { textureManager.release(it) }
    }

    internal fun releaseWith(release: (Identifier) -> Unit) {
        release(id)
        // Manager safe-closed the GPU resources; only pixels remain ours.
        managerOwnsResources = false
        resourcesReleasedByManager = true
        closePixels()
    }

    override fun close() {
        if (!managerOwnsResources && !resourcesReleasedByManager && !resourcesClosed) {
            closeResourcesFn(resources)
            resourcesClosed = true
        }
        closePixels()
    }

    private fun closePixels() {
        if (!pixelsClosed) {
            closePixelsFn(pixels)
            pixelsClosed = true
        }
    }
}
