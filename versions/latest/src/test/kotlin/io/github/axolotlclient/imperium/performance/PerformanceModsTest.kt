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

package io.github.axolotlclient.imperium.performance

import io.github.axolotlclient.util.options.ForceableBooleanOption
import io.github.axolotlclient.util.options.ForceableIntegerOption
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Pins the detection surface (issue #187): every supported perf mod id is known with a
 * display name, the loader-driven detection works, an option is owned unless a loaded
 * mod provides the same effect, handled options force-off with the handled-by reason,
 * and the Iris state exposes the Iris mod when loaded.
 */
class PerformanceModsTest {

    @Test
    fun allSevenModIdsAreDetected() {
        assertEquals(
            setOf("sodium", "lithium", "entityculling", "immediatelyfast", "modernfix", "sodium-extra", "iris"),
            PerformanceMods.ALL_MOD_IDS.toSet()
        )
    }

    @Test
    fun eachKnownModHasADisplayName() {
        for (id in PerformanceMods.ALL_MOD_IDS) {
            assertTrue(id in PerformanceMods.DISPLAY_NAMES, "no display name for mod id $id")
        }
    }

    @Test
    fun detectUsesTheSuppliedLoader() {
        val detected = PerformanceMods.detect { id -> id == "sodium" || id == PerformanceMods.IRIS }
        assertEquals(setOf("sodium", PerformanceMods.IRIS), detected)
    }

    @Test
    fun optionIsOwnedWithoutDuplicates() {
        val own = PerformanceMods.ownership("hide_distant_entities", emptySet())
        assertTrue(own.owned)
        assertNull(own.handledByModId)
        val other = PerformanceMods.ownership("entity_render_distance", setOf("sodium"))
        assertTrue(other.owned)
        assertNull(other.handledByModId)
    }

    @Test
    fun optionIsHandledByTheDuplicateMod() {
        val own = PerformanceMods.ownership("hide_distant_entities", setOf(PerformanceMods.ENTITY_CULLING))
        assertFalse(own.owned)
        assertEquals(PerformanceMods.ENTITY_CULLING, own.handledByModId)
        val other = PerformanceMods.ownership("entity_render_distance", setOf(PerformanceMods.ENTITY_CULLING))
        assertFalse(other.owned)
        assertEquals(PerformanceMods.ENTITY_CULLING, other.handledByModId)
    }

    @Test
    fun unknownOptionIsOwned() {
        val own = PerformanceMods.ownership("not.a.option", setOf(PerformanceMods.ENTITY_CULLING))
        assertTrue(own.owned)
        assertNull(own.handledByModId)
    }

    @Test
    fun handableOptionsAreTheForceableBooleanAndIntegerOptions() {
        for ((key, modId) in PerformanceMods.HANDLED_OPTIONS) {
            val own = PerformanceMods.ownership(key, setOf(modId))
            assertFalse(own.owned)
            assertEquals(modId, own.handledByModId)
        }
    }

    @Test
    fun applyOwnershipDisablesTheBooleanOptionWithTheReason() {
        val option = ForceableBooleanOption("hide_distant_entities", false)
        PerformanceMods.applyOwnership(option, "hide_distant_entities", setOf(PerformanceMods.ENTITY_CULLING))
        assertTrue(option.isForceOff)
        assertFalse(option.get())
        assertEquals(PerformanceMods.HANDLED_BY_REASON, option.reason)
    }

    @Test
    fun applyOwnershipKeepsOwnedBooleanOptionsUsable() {
        val option = ForceableBooleanOption("hide_distant_entities", true)
        option.set(true)
        PerformanceMods.applyOwnership(option, "hide_distant_entities", emptySet())
        assertFalse(option.isForceOff)
        assertEquals(true, option.get())
    }

    @Test
    fun applyOwnershipDisablesTheIntegerOptionWithTheReason() {
        val option = ForceableIntegerOption("entity_render_distance", 64, 16, 128)
        PerformanceMods.applyOwnership(option, "entity_render_distance", setOf(PerformanceMods.ENTITY_CULLING))
        assertTrue(option.isForceOff)
        assertEquals(64, option.get())
        assertEquals(PerformanceMods.HANDLED_BY_REASON, option.reason)
    }

    @Test
    fun irisStateExposesIrisWhenLoaded() {
        PerformanceMods.setLoadedModsForTests(setOf(PerformanceMods.IRIS))
        assertTrue(PerformanceMods.isIrisLoaded())
        assertFalse(PerformanceMods.isShadersActive())
    }
}
