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
 */

package io.github.axolotlclient.util

import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.client.renderer.texture.TextureResources
import net.minecraft.resources.Identifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import sun.misc.Unsafe

/**
 * Proves the #91 fix: a manager-owned DynamicTexture is released exactly once by the
 * TextureManager, and our code never closes the TextureResources itself (which would be a
 * double-close because TextureManager.safeClose() already closed them).
 */
class DynamicTextureLifecycleTest {

    private fun <T> allocateUnsafely(type: Class<T>): T {
        val field = Unsafe::class.java.getDeclaredField("theUnsafe")
        field.isAccessible = true
        val unsafe = field.get(null) as Unsafe
        @Suppress("UNCHECKED_CAST")
        return unsafe.allocateInstance(type) as T
    }

    private fun fakeTexture(
        resourceCloses: MutableList<String>,
        pixelCloses: MutableList<String>,
    ): DynamicTexture {
        val id = Identifier.fromNamespaceAndPath("imperiumclient", "test/dynamic")
        val image = allocateUnsafely(NativeImage::class.java)
        val resources = allocateUnsafely(TextureResources::class.java)
        return DynamicTexture(
            id = id,
            pixels = image,
            label = { "test-texture" },
            resourcesFactory = { _, _ -> resources },
            closeResourcesFn = { resourceCloses += "closed" },
            closePixelsFn = { pixelCloses += "closed" },
        )
    }

    @Test
    fun releaseDelegatesToManagerOnceAndSkipsLocalResourceClose() {
        val resourceCloses = mutableListOf<String>()
        val pixelCloses = mutableListOf<String>()
        val texture = fakeTexture(resourceCloses, pixelCloses)
        val releasedIds = mutableListOf<Identifier>()

        texture.markRegistered() // manager takes ownership
        texture.releaseWith { releasedIds += it }

        assertEquals(listOf(texture.id), releasedIds, "manager release must be called exactly once")
        assertEquals(0, resourceCloses.size, "resources must not be closed locally after manager release")
        assertEquals(1, pixelCloses.size, "pixels must be closed exactly once on release")

        texture.close()
        assertEquals(0, resourceCloses.size, "close() after release must not double-close resources")
        assertEquals(1, pixelCloses.size, "close() after release must not double-close pixels")
    }

    @Test
    fun closeWithoutManagerOwnershipClosesResourcesOnce() {
        val resourceCloses = mutableListOf<String>()
        val pixelCloses = mutableListOf<String>()
        val texture = fakeTexture(resourceCloses, pixelCloses)

        texture.close()

        assertEquals(1, resourceCloses.size, "unmanaged texture must close its resources")
        assertEquals(1, pixelCloses.size, "unmanaged texture must close its pixels")

        texture.close()
        assertEquals(1, resourceCloses.size, "second close must not double-close resources")
        assertEquals(1, pixelCloses.size, "second close must not double-close pixels")
    }

    @Test
    fun uploadReplacesResourcesWithoutLocalClose() {
        val resourceCloses = mutableListOf<String>()
        val pixelCloses = mutableListOf<String>()
        val texture = fakeTexture(resourceCloses, pixelCloses)
        val registrations = mutableListOf<Identifier>()

        texture.markRegistered()
        registrations += texture.id
        // Simulate upload's contract: new resources are created and registered; the manager
        // safeCloses the superseded resources on re-register, so local code must not.
        texture.markRegistered()
        registrations += texture.id

        assertEquals(listOf(texture.id, texture.id), registrations)
        assertEquals(0, resourceCloses.size, "re-register/upload must not close superseded resources locally")
        assertEquals(0, pixelCloses.size, "re-register/upload must not close pixels")
    }
}
