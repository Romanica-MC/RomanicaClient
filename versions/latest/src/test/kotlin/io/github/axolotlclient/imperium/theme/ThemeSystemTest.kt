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

package io.github.axolotlclient.imperium.theme

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class ThemeSystemTest {

    /** Every ImperiumTheme colour constant and the token that must source it. */
    private val IMPERIUM_THEME_TOKENS: Map<String, kotlin.reflect.KMutableProperty0<Int>> = mapOf(
        "imp-accent" to ImperiumTheme::ACCENT,
        "imp-accent-hot" to ImperiumTheme::ACCENT_HOT,
<<<<<<< HEAD
=======
        "imp-accent-deep" to ImperiumTheme::ACCENT_DEEP,
        "imp-accent-grad-top" to ImperiumTheme::ACCENT_GRAD_TOP,
        "imp-accent-grad-bottom" to ImperiumTheme::ACCENT_GRAD_BOTTOM,
>>>>>>> origin/main
        "color-surface" to ImperiumTheme::SURFACE,
        "color-layer" to ImperiumTheme::LAYER,
        "color-panel-base" to ImperiumTheme::PANEL_BASE,
        "color-panel-raised-base" to ImperiumTheme::PANEL_RAISED,
        "color-field-base" to ImperiumTheme::FIELD,
        "color-chip-base" to ImperiumTheme::CHIP,
<<<<<<< HEAD
=======
        "color-border" to ImperiumTheme::BORDER,
        "color-border-strong" to ImperiumTheme::BORDER_STRONG,
>>>>>>> origin/main
        "color-component-base" to ImperiumTheme::COMPONENT_BASE,
        "color-component" to ImperiumTheme::COMPONENT,
        "color-component-bg" to ImperiumTheme::COMPONENT_BG,
        "color-track" to ImperiumTheme::TRACK,
        "color-primary" to ImperiumTheme::PRIMARY,
        "color-primary-hover" to ImperiumTheme::PRIMARY_HOVER,
        "color-secondary" to ImperiumTheme::SECONDARY,
        "color-accent-soft" to ImperiumTheme::ACCENT_SOFT,
        "color-accent-half" to ImperiumTheme::ACCENT_HALF,
        "color-text" to ImperiumTheme::TEXT,
        "color-text-secondary" to ImperiumTheme::TEXT_SECONDARY,
        "color-text-tertiary" to ImperiumTheme::TEXT_TERTIARY,
        "color-text-disabled" to ImperiumTheme::TEXT_DISABLED,
        "color-text-accent" to ImperiumTheme::TEXT_ACCENT,
        "color-overlay-text" to ImperiumTheme::OVERLAY_TEXT,
        "color-overlay-text-secondary" to ImperiumTheme::OVERLAY_TEXT_SECONDARY,
        "color-overlay-control" to ImperiumTheme::OVERLAY_CONTROL,
        "color-overlay-control-hover" to ImperiumTheme::OVERLAY_CONTROL_HOVER,
        "color-overlay-border" to ImperiumTheme::OVERLAY_BORDER,
        "color-overlay-border-hover" to ImperiumTheme::OVERLAY_BORDER_HOVER,
        "color-overlay-glow" to ImperiumTheme::OVERLAY_GLOW,
        "color-overlay-shadow" to ImperiumTheme::OVERLAY_SHADOW,
        "color-success" to ImperiumTheme::SUCCESS,
        "color-error" to ImperiumTheme::ERROR,
        "card-bg" to ImperiumTheme::CARD_BG,
        "card-hover-bg" to ImperiumTheme::CARD_HOVER_BG,
        "card-on-bg" to ImperiumTheme::CARD_ON_BG,
        "card-on-border" to ImperiumTheme::CARD_ON_BORDER,
        "card-blocked-bg" to ImperiumTheme::CARD_BLOCKED_BG,
        "card-blocked-border" to ImperiumTheme::CARD_BLOCKED_BORDER,
        "card-border" to ImperiumTheme::CARD_BORDER,
        "icon-well" to ImperiumTheme::ICON_WELL,
        "icon-well-on" to ImperiumTheme::ICON_WELL_ON,
        "icon-well-blocked" to ImperiumTheme::ICON_WELL_BLOCKED,
        "blocked-tag" to ImperiumTheme::BLOCKED_TAG,
        "row-bg" to ImperiumTheme::ROW_BG,
        "row-hover-bg" to ImperiumTheme::ROW_HOVER_BG,
        "row-found-halo" to ImperiumTheme::ROW_FOUND_HALO
    )

    @Test
    fun imperialDefaultsCoverAllTokens() {
        for (id in ThemeTokens.IDS) {
            assertTrue(ThemeTokens.DEFAULTS.containsKey(id), "missing default for $id")
        }
    }

    @Test
    fun parseColorHandlesFormats() {
        assertEquals(0xFFFF0000.toInt(), ThemeTokens.parseColor("#FF0000"))
        assertEquals(0x80FF0000.toInt(), ThemeTokens.parseColor("#80FF0000"))
        assertEquals(0xFFFF0000.toInt(), ThemeTokens.parseColor("#F00"))
        assertEquals(0x80FF0000.toInt(), ThemeTokens.parseColor("rgba(255,0,0,0.5)"))
    }

    @Test
    fun formatColorRoundTrips() {
        val v = 0x40CCAF83.toInt()
        assertEquals(v, ThemeTokens.parseColor(ThemeTokens.formatColor(v)))
    }

    @Test
    fun themeDefinitionRoundTripsJson() {
        val def = ThemeDefinition("t", "T", LinkedHashMap(ThemeTokens.DEFAULTS), ThemeTokens.DEFAULTS)
        val parsed = ThemeDefinition.fromJson(def.toJson())
        assertNotNull(parsed)
        assertEquals("t", parsed!!.id)
        assertEquals(ThemeTokens.DEFAULTS.size, parsed.tokens.size)
        for ((k, v) in ThemeTokens.DEFAULTS) {
            assertEquals(v, parsed.value(k))
        }
    }

    @Test
    fun resetRestoresDefaults() {
        val def = ThemeDefinition("t", "T", LinkedHashMap(ThemeTokens.DEFAULTS), ThemeTokens.DEFAULTS)
        val edited = def.withToken("imp-accent", 0xFF000000.toInt())
        val reset = edited.resetToDefaults()
        assertEquals(ThemeTokens.DEFAULTS["imp-accent"], reset.value("imp-accent"))
    }

    @Test
    fun storeLoadsAndSavesThemes(@TempDir dir: Path) {
        val store = ThemeStore(dir.resolve("themes"))
        store.ensureDir()
        val def = ThemeDefinition("custom", "Custom", LinkedHashMap(ThemeTokens.DEFAULTS), ThemeTokens.DEFAULTS)
        store.save(def)
        val loaded = store.loadAll().firstOrNull { it.id == "custom" }
        assertNotNull(loaded)
        assertEquals("Custom", loaded!!.name)
        // selection persistence
        store.saveSelectedId("custom")
        assertEquals("custom", store.loadSelectedId())
    }

    @Test
    fun imperialDefaultsPinShippedPalette() {
<<<<<<< HEAD
        // The shipped, contrast-audited palette (#113/#23); a palette change must be deliberate.
        assertEquals(0xFFCCAF83.toInt(), ThemeTokens.DEFAULTS["imp-accent"])
        assertEquals(0xFFFCEEBF.toInt(), ThemeTokens.DEFAULTS["imp-accent-hot"])
        assertEquals(0xE0101B36.toInt(), ThemeTokens.DEFAULTS["color-surface"])
        assertEquals(0x6B1E2B4E.toInt(), ThemeTokens.DEFAULTS["color-layer"])
        assertEquals(0xFF182647.toInt(), ThemeTokens.DEFAULTS["color-panel-base"])
        assertEquals(0xFF24365F.toInt(), ThemeTokens.DEFAULTS["color-panel-raised-base"])
        assertEquals(0xFF0B1526.toInt(), ThemeTokens.DEFAULTS["color-field-base"])
        assertEquals(0xFF2A3C66.toInt(), ThemeTokens.DEFAULTS["color-chip-base"])
=======
        // The shipped, contrast-audited Romanica UI v4 ramp (#249, issues #113/#23/#172);
        // a palette change must be deliberate.
        assertEquals(0xFFE4C182.toInt(), ThemeTokens.DEFAULTS["imp-accent"])
        assertEquals(0xFFF4E3B8.toInt(), ThemeTokens.DEFAULTS["imp-accent-hot"])
        assertEquals(0xFFC9A45C.toInt(), ThemeTokens.DEFAULTS["imp-accent-deep"])
        assertEquals(0xFFEED9A4.toInt(), ThemeTokens.DEFAULTS["imp-accent-grad-top"])
        assertEquals(0xFFD9B473.toInt(), ThemeTokens.DEFAULTS["imp-accent-grad-bottom"])
        assertEquals(0xDB0B1121.toInt(), ThemeTokens.DEFAULTS["color-surface"])
        assertEquals(0x0BFFFFFF.toInt(), ThemeTokens.DEFAULTS["color-layer"])
        assertEquals(0xEB10192F.toInt(), ThemeTokens.DEFAULTS["color-panel-base"])
        assertEquals(0xEB1E2A46.toInt(), ThemeTokens.DEFAULTS["color-panel-raised-base"])
        assertEquals(0xA6040812.toInt(), ThemeTokens.DEFAULTS["color-field-base"])
        assertEquals(0x14FFFFFF.toInt(), ThemeTokens.DEFAULTS["color-chip-base"])
        assertEquals(0x14FFFFFF.toInt(), ThemeTokens.DEFAULTS["color-border"])
        assertEquals(0x24FFFFFF.toInt(), ThemeTokens.DEFAULTS["color-border-strong"])
>>>>>>> origin/main
        assertEquals(0xFF8E96A6.toInt(), ThemeTokens.DEFAULTS["color-component-base"])
        assertEquals(0x338E96A6.toInt(), ThemeTokens.DEFAULTS["color-component"])
        assertEquals(0x8C24365F.toInt(), ThemeTokens.DEFAULTS["color-component-bg"])
        assertEquals(0x99414E6E.toInt(), ThemeTokens.DEFAULTS["color-track"])
<<<<<<< HEAD
        assertEquals(0x40CCAF83.toInt(), ThemeTokens.DEFAULTS["color-primary"])
        assertEquals(0x59CCAF83.toInt(), ThemeTokens.DEFAULTS["color-primary-hover"])
        assertEquals(0x26CCAF83.toInt(), ThemeTokens.DEFAULTS["color-secondary"])
        assertEquals(0x4DCCAF83.toInt(), ThemeTokens.DEFAULTS["color-accent-soft"])
        assertEquals(0x80CCAF83.toInt(), ThemeTokens.DEFAULTS["color-accent"])
        assertEquals(0xFFD9C39A.toInt(), ThemeTokens.DEFAULTS["color-text-accent"])
        assertEquals(0xFFFAFBFD.toInt(), ThemeTokens.DEFAULTS["color-text"])
        assertEquals(0xC7D9DEE8.toInt(), ThemeTokens.DEFAULTS["color-text-secondary"])
        assertEquals(0xD9B8C2CE.toInt(), ThemeTokens.DEFAULTS["color-text-tertiary"])
        assertEquals(0xD99AA4B2.toInt(), ThemeTokens.DEFAULTS["color-text-disabled"])
        assertEquals(0xFFFFFFFF.toInt(), ThemeTokens.DEFAULTS["color-overlay-text"])
        assertEquals(0xC7DFE5EE.toInt(), ThemeTokens.DEFAULTS["color-overlay-text-secondary"])
        assertEquals(0x6B1E2B4E.toInt(), ThemeTokens.DEFAULTS["color-overlay-control"])
        assertEquals(0x40CCAF83.toInt(), ThemeTokens.DEFAULTS["color-overlay-control-hover"])
        assertEquals(0x29FCEEBF.toInt(), ThemeTokens.DEFAULTS["color-overlay-border"])
        assertEquals(0x73CCAF83.toInt(), ThemeTokens.DEFAULTS["color-overlay-border-hover"])
        assertEquals(0x59CCAF83.toInt(), ThemeTokens.DEFAULTS["color-overlay-glow"])
        assertEquals(0x80000000.toInt(), ThemeTokens.DEFAULTS["color-overlay-shadow"])
        assertEquals(0xFF5BD06E.toInt(), ThemeTokens.DEFAULTS["color-success"])
        assertEquals(0xFFE2603A.toInt(), ThemeTokens.DEFAULTS["color-error"])
        assertEquals(0x52182647.toInt(), ThemeTokens.DEFAULTS["card-bg"])
        assertEquals(0xA624365F.toInt(), ThemeTokens.DEFAULTS["card-hover-bg"])
        assertEquals(0x21CCAF83.toInt(), ThemeTokens.DEFAULTS["card-on-bg"])
        assertEquals(0x8CCCAF83.toInt(), ThemeTokens.DEFAULTS["card-on-border"])
        assertEquals(0x1AE2603A.toInt(), ThemeTokens.DEFAULTS["card-blocked-bg"])
        assertEquals(0x73E2603A.toInt(), ThemeTokens.DEFAULTS["card-blocked-border"])
        assertEquals(0x298E96A6.toInt(), ThemeTokens.DEFAULTS["card-border"])
        assertEquals(0x248E96A6.toInt(), ThemeTokens.DEFAULTS["icon-well"])
        assertEquals(0x38CCAF83.toInt(), ThemeTokens.DEFAULTS["icon-well-on"])
        assertEquals(0x29E2603A.toInt(), ThemeTokens.DEFAULTS["icon-well-blocked"])
        assertEquals(0xFFF0A088.toInt(), ThemeTokens.DEFAULTS["blocked-tag"])
        assertEquals(0x61182647.toInt(), ThemeTokens.DEFAULTS["row-bg"])
        assertEquals(0x9924365F.toInt(), ThemeTokens.DEFAULTS["row-hover-bg"])
        assertEquals(0x26CCAF83.toInt(), ThemeTokens.DEFAULTS["row-found-halo"])
=======
        assertEquals(0x40E4C182.toInt(), ThemeTokens.DEFAULTS["color-primary"])
        assertEquals(0x59E4C182.toInt(), ThemeTokens.DEFAULTS["color-primary-hover"])
        assertEquals(0x26E4C182.toInt(), ThemeTokens.DEFAULTS["color-secondary"])
        assertEquals(0x4DE4C182.toInt(), ThemeTokens.DEFAULTS["color-accent-soft"])
        assertEquals(0x80E4C182.toInt(), ThemeTokens.DEFAULTS["color-accent"])
        assertEquals(0xFFEFD9A4.toInt(), ThemeTokens.DEFAULTS["color-text-accent"])
        assertEquals(0xFFF2F5FB.toInt(), ThemeTokens.DEFAULTS["color-text"])
        assertEquals(0xB8E2E8F4.toInt(), ThemeTokens.DEFAULTS["color-text-secondary"])
        assertEquals(0x80E2E8F4.toInt(), ThemeTokens.DEFAULTS["color-text-tertiary"])
        assertEquals(0x73E2E8F4.toInt(), ThemeTokens.DEFAULTS["color-text-disabled"])
        assertEquals(0xFFFFFFFF.toInt(), ThemeTokens.DEFAULTS["color-overlay-text"])
        assertEquals(0xC7DFE5EE.toInt(), ThemeTokens.DEFAULTS["color-overlay-text-secondary"])
        assertEquals(0x6B1E2B4E.toInt(), ThemeTokens.DEFAULTS["color-overlay-control"])
        assertEquals(0x40E4C182.toInt(), ThemeTokens.DEFAULTS["color-overlay-control-hover"])
        assertEquals(0x29F4E3B8.toInt(), ThemeTokens.DEFAULTS["color-overlay-border"])
        assertEquals(0x73E4C182.toInt(), ThemeTokens.DEFAULTS["color-overlay-border-hover"])
        assertEquals(0x59E4C182.toInt(), ThemeTokens.DEFAULTS["color-overlay-glow"])
        assertEquals(0x80000000.toInt(), ThemeTokens.DEFAULTS["color-overlay-shadow"])
        assertEquals(0xFF62D98C.toInt(), ThemeTokens.DEFAULTS["color-success"])
        assertEquals(0xFFEF6A52.toInt(), ThemeTokens.DEFAULTS["color-error"])
        assertEquals(0x52182647.toInt(), ThemeTokens.DEFAULTS["card-bg"])
        assertEquals(0xA624365F.toInt(), ThemeTokens.DEFAULTS["card-hover-bg"])
        assertEquals(0x21E4C182.toInt(), ThemeTokens.DEFAULTS["card-on-bg"])
        assertEquals(0x8CE4C182.toInt(), ThemeTokens.DEFAULTS["card-on-border"])
        assertEquals(0x1AEF6A52.toInt(), ThemeTokens.DEFAULTS["card-blocked-bg"])
        assertEquals(0x73EF6A52.toInt(), ThemeTokens.DEFAULTS["card-blocked-border"])
        assertEquals(0x298E96A6.toInt(), ThemeTokens.DEFAULTS["card-border"])
        assertEquals(0x248E96A6.toInt(), ThemeTokens.DEFAULTS["icon-well"])
        assertEquals(0x38E4C182.toInt(), ThemeTokens.DEFAULTS["icon-well-on"])
        assertEquals(0x29EF6A52.toInt(), ThemeTokens.DEFAULTS["icon-well-blocked"])
        assertEquals(0xFFF0A088.toInt(), ThemeTokens.DEFAULTS["blocked-tag"])
        assertEquals(0x61182647.toInt(), ThemeTokens.DEFAULTS["row-bg"])
        assertEquals(0x9924365F.toInt(), ThemeTokens.DEFAULTS["row-hover-bg"])
        assertEquals(0x26E4C182.toInt(), ThemeTokens.DEFAULTS["row-found-halo"])
>>>>>>> origin/main
    }

    @Test
    fun imperiumThemeConstantsAreSourcedFromTokens() {
        // Every mapped ImperiumTheme constant must equal its token's default…
        for ((token, constant) in IMPERIUM_THEME_TOKENS) {
            assertEquals(
                ThemeTokens.DEFAULTS[token], constant.get(),
                "ImperiumTheme constant must come from ThemeTokens.DEFAULTS[$token]"
            )
        }
        // …and applying a theme's tokens must move the constants (theme switching).
        val shifted = ThemeTokens.DEFAULTS.mapValues { if (it.key == "color-surface") 0xFF00FF00.toInt() else it.value }
        ImperiumTheme.applyTokens(shifted)
        try {
            assertEquals(0xFF00FF00.toInt(), ImperiumTheme.SURFACE)
        } finally {
            ImperiumTheme.applyTokens(ThemeTokens.DEFAULTS)
        }
        assertEquals(ThemeTokens.DEFAULTS["color-surface"], ImperiumTheme.SURFACE)
    }

    @Test
    fun builtinsIncludeImperialDarkLight() {
        val ids = ThemeStore.builtins().map { it.id }
        assertTrue(ids.contains("imperial"))
        assertTrue(ids.contains("dark"))
        assertTrue(ids.contains("light"))
    }
}
