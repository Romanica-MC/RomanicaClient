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

package io.github.axolotlclient.modules.hud

import io.github.axolotlclient.util.DistanceFormatter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class DistanceFormatterTest {

    @Test
    fun waypointsStyleCharacterisation() {
        val f = DistanceFormatter(kilometerSuffix = "m")
        assertEquals("42m", f.format(42.4))
        assertEquals("1000m", f.format(999.6))
        assertEquals("1.2km", f.format(1234.0))
        assertEquals("1.0km", f.format(1000.0))
        assertEquals("1.2km", f.format(1234.4))
    }

    @Test
    fun breadcrumbsStyleCharacterisation() {
        val f = DistanceFormatter(kilometerSuffix = "")
        assertEquals("42m", f.format(42.4))
        assertEquals("1.2k", f.format(1234.0))
        assertEquals("1.0k", f.format(1000.0))
    }

    @Test
    fun cacheReturnsSameInstanceWhenRoundedUnchanged() {
        val f = DistanceFormatter(kilometerSuffix = "m")
        val first = f.format(42.4)
        val second = f.format(42.1)
        assertSame(first, second)
        assertEquals(1, f.formatCount)
    }

    @Test
    fun cacheRebuildsWhenValueChanges() {
        val f = DistanceFormatter(kilometerSuffix = "m")
        val first = f.format(42.4)
        val second = f.format(43.0)
        assertNotSame(first, second)
        assertEquals(2, f.formatCount)
        assertEquals("43m", second)
    }

    @Test
    fun cacheRebuildsAcrossKilometreBoundary() {
        val f = DistanceFormatter(kilometerSuffix = "m")
        f.format(1234.0)
        val before = f.formatCount
        f.format(1234.4)
        assertEquals(before, f.formatCount)
        f.format(1260.0)
        assertEquals(before + 1, f.formatCount)
    }

    @Test
    fun `a jump from metres to kilometres is not served from the cache`() {
        val formatter = DistanceFormatter()
        assertEquals("12m", formatter.format(12.0))
        assertEquals("1.2km", formatter.format(1200.0))
        assertEquals("12m", formatter.format(12.0))
    }
}
