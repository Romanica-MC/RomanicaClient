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

import java.util.concurrent.atomic.AtomicInteger

/**
 * Counters the M3 performance mixins bump when they actually suppress work, so the gametest
 * and the benchmark can prove a toggle did something instead of passing vacuously. Render
 * thread only.
 */
object PerformanceStats {

    private var signTextSkipped = 0
    private var nameTagsSkipped = 0
    private var nameTagDisplaysSeen = 0
    private var tntSwellSuppressed = 0
    private var spawnerEntitiesSkipped = 0
    private var enchantBooksSkipped = 0
    private var signTextHidden = 0
    private var signTextOffScreenSkipped = 0
    private var signTextGlowDisabled = 0
    private var signTextOutlineDisabled = 0
    private var chestStaticPose = 0
    // chunk-section compile runs on the chunk-build worker threads, so these three are atomic.
    private val waterSkipped = AtomicInteger(0)
    private val lavaSkipped = AtomicInteger(0)
    private val hopperBlockSkipped = AtomicInteger(0)

    @JvmStatic
    fun signTextSkipped() {
        signTextSkipped++
    }

    @JvmStatic
    fun signTextSkippedCount(): Int = signTextSkipped

    @JvmStatic
    fun nameTagSkipped() {
        nameTagsSkipped++
    }

    @JvmStatic
    fun nameTagsSkippedCount(): Int = nameTagsSkipped

    @JvmStatic
    fun nameTagDisplaySeen() {
        nameTagDisplaysSeen++
    }

    @JvmStatic
    fun nameTagDisplaysSeenCount(): Int = nameTagDisplaysSeen

    @JvmStatic
    fun tntSwellSuppressed() {
        tntSwellSuppressed++
    }

    @JvmStatic
    fun tntSwellSuppressedCount(): Int = tntSwellSuppressed

    @JvmStatic
    fun spawnerEntitySkipped() {
        spawnerEntitiesSkipped++
    }

    @JvmStatic
    fun spawnerEntitiesSkippedCount(): Int = spawnerEntitiesSkipped

    @JvmStatic
    fun enchantBookSkipped() {
        enchantBooksSkipped++
    }

    @JvmStatic
    fun enchantBooksSkippedCount(): Int = enchantBooksSkipped

    @JvmStatic
    fun signTextHidden() {
        signTextHidden++
    }

    @JvmStatic
    fun signTextHiddenCount(): Int = signTextHidden

    @JvmStatic
    fun signTextOffScreenSkipped() {
        signTextOffScreenSkipped++
    }

    @JvmStatic
    fun signTextOffScreenSkippedCount(): Int = signTextOffScreenSkipped

    @JvmStatic
    fun signTextGlowDisabled() {
        signTextGlowDisabled++
    }

    @JvmStatic
    fun signTextGlowDisabledCount(): Int = signTextGlowDisabled

    @JvmStatic
    fun signTextOutlineDisabled() {
        signTextOutlineDisabled++
    }

    @JvmStatic
    fun signTextOutlineDisabledCount(): Int = signTextOutlineDisabled

    @JvmStatic
    fun chestStaticPose() {
        chestStaticPose++
    }

    @JvmStatic
    fun chestStaticPoseCount(): Int = chestStaticPose

    @JvmStatic
    fun waterSkipped() {
        waterSkipped.incrementAndGet()
    }

    @JvmStatic
    fun waterSkippedCount(): Int = waterSkipped.get()

    @JvmStatic
    fun lavaSkipped() {
        lavaSkipped.incrementAndGet()
    }

    @JvmStatic
    fun lavaSkippedCount(): Int = lavaSkipped.get()

    @JvmStatic
    fun hopperBlockSkipped() {
        hopperBlockSkipped.incrementAndGet()
    }

    @JvmStatic
    fun hopperBlockSkippedCount(): Int = hopperBlockSkipped.get()

    @JvmStatic
    fun reset() {
        signTextSkipped = 0
        nameTagsSkipped = 0
        nameTagDisplaysSeen = 0
        tntSwellSuppressed = 0
        spawnerEntitiesSkipped = 0
        enchantBooksSkipped = 0
        signTextHidden = 0
        signTextOffScreenSkipped = 0
        signTextGlowDisabled = 0
        signTextOutlineDisabled = 0
        chestStaticPose = 0
        waterSkipped.set(0)
        lavaSkipped.set(0)
        hopperBlockSkipped.set(0)
    }
}
