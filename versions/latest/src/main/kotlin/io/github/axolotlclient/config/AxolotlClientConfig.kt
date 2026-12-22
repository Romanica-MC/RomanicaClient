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

package io.github.axolotlclient.config

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.api.ui.ConfigUI
import io.github.axolotlclient.AxolotlClientConfig.api.util.Color
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.ColorOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.EnumOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.FloatOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.OptionBase
import io.github.axolotlclient.AxolotlClientConfig.impl.options.StringArrayOption
import io.github.axolotlclient.AxolotlClientConfig.impl.ui.RecreatableScreen
import io.github.axolotlclient.AxolotlClientConfigCommon
import io.github.axolotlclient.bridge.AxoMinecraftClient
import io.github.axolotlclient.bridge.events.Events
import io.github.axolotlclient.config.screen.CreditsScreen
import io.github.axolotlclient.config.screen.ProfilesScreen
import io.github.axolotlclient.imperium.AfkAcknowledgement
import io.github.axolotlclient.imperium.emotes.EmoteWheelConfig
import io.github.axolotlclient.imperium.enforcement.EnforcementConfig
import io.github.axolotlclient.imperium.media.MediaConfig
import io.github.axolotlclient.mixin.OverlayTextureAccessor
import io.github.axolotlclient.util.ClientColors
import io.github.axolotlclient.util.FarmingProtections
import io.github.axolotlclient.util.options.GenericOption
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.util.ARGB
import java.util.Locale

class AxolotlClientConfig : AxolotlClientConfigCommon() {

    enum class TitleScreenFriendsButtonMode(val isIcon: Boolean) {
        ICON(true),
        BUTTON(false);

        override fun toString(): String {
            return "title_screen_friends_button_mode." + super.toString().lowercase(Locale.ROOT)
        }
    }

    @JvmField
    val lowShield = BooleanOption("lowShield", false)

    // shield_height (Alpine client grab-bag, wave 3): how far the first-person shield is
    // nudged down while lowShield is on, in blocks (0.2 was the old fixed offset).
    @JvmField
    val shieldHeight = FloatOption("shield_height", 0.2F, 0.0F, 1.0F)

    @JvmField
    val customLoadingScreenColor = BooleanOption("custom_loading_bg_color", false)

    @JvmField
    val loadingScreenColor = ColorOption("loadingBgColor", Color(239, 50, 61, 255))

    @JvmField
    val openCredits = GenericOption(
        "Credits", "Open Credits",
        GenericOption.ActionListener {
            Minecraft.getInstance().gui.setScreen(CreditsScreen(Minecraft.getInstance().gui.screen()))
        }
    )

    @JvmField
    val titleScreenFriendsButtonMode: EnumOption<TitleScreenFriendsButtonMode> =
        EnumOption("title_screen_friends_button_mode", TitleScreenFriendsButtonMode::class.java, TitleScreenFriendsButtonMode.ICON)

    val options: MutableList<Option<*>> = ArrayList()

    init {
        // farming render-hides (wave 3): drain pending re-meshes on the client thread.
        Events.TICK.register { FarmingProtections.tick() }
        general.add(customLoadingScreenColor)
        general.add(loadingScreenColor)
        general.add(titleScreenFriendsButtonMode)
        general.add(openCredits)

        ConfigUI.getInstance().runWhenLoaded {
            general.options.removeIf { o: Option<*> -> o.name == "configStyle" }
            // Note: kept the original order (prefix first, then the "rounded" filter, which can
            // never match on the prefixed string) to stay behavior-identical to the Java code.
            val themes = ConfigUI.getInstance().styleNames
                .map { s -> "configStyle." + s }
                .filter { s -> AxolotlClientCommon.SHADERS_SUPPORTED || !s.startsWith("rounded") }
                .toTypedArray()
            if (themes.size > 1) {
                general.add(
                    object : StringArrayOption(
                        "configStyle", themes,
                        "configStyle." + ConfigUI.getInstance().currentStyle.name,
                        OptionBase.ChangeListener { s: String ->
                            ConfigUI.getInstance().setStyle(s.split(".")[1])

                            AxoMinecraftClient.getInstance().execute(Runnable {
                                val newScreen: Screen? = RecreatableScreen.tryRecreate(Minecraft.getInstance().gui.screen())
                                if (newScreen != null) {
                                    Minecraft.getInstance().gui.setScreen(newScreen)
                                }
                            })
                        }
                    ) {
                        override fun fromSerializedValue(value: String) {
                            super.fromSerializedValue(value)
                            changeListener.onChange(get())
                        }
                    }
                )
                AxolotlClientCommon.getInstance().configManager.load()
            } else {
                AxolotlClientCommon.getInstance().configManager.load()
            }
        }

        rendering.add(lowShield)
        rendering.add(shieldHeight)

        // Local rules enforcement (W4-C): outgoing-packet interceptor scoped to ImperiumMC.
        config.add(EnforcementConfig.category)

        // AFK acknowledgements for gated automation (rule 4): per-server keys, internal state.
        config.add(AfkAcknowledgement.category)

        // Wave 5 media: emote wheel slots (W5-A) and the now-playing toggle (W5-B).
        config.add(EmoteWheelConfig.category)
        config.add(MediaConfig.category)

        general.add(
            GenericOption(
                "profiles.title", "profiles.configure",
                GenericOption.ActionListener {
                    Minecraft.getInstance().gui.setScreen(ProfilesScreen(Minecraft.getInstance().gui.screen()))
                }
            ), false
        )
    }

    override fun updateWindowTitle(useCustom: Boolean) {
        Minecraft.getInstance().updateTitle()
    }

    // farming render-hides (wave 3): the toggles feed the chunk mesh compiler, whose
    // output is static baked geometry — flipping one needs a full re-mesh to show. The
    // re-mesh itself drains on the client tick (see FarmingProtections.tick), so the
    // option stays safe to flip from any thread (config load included).
    override fun onFarmingRenderHidesChanged() {
        FarmingProtections.requestRemesh()
    }

    // "High-detail textures" (issue #28): records the launcher preference now and
    // applies the EFFECTS pack selection on the client tick (see HighDetailTextures).
    override fun onHighDetailTexturesChanged(enabled: Boolean) {
        io.github.axolotlclient.imperium.textures.HighDetailTextures.requestApply(enabled)
    }

    override fun updateHitColor(value: Color) {
        val view =
            ((Minecraft.getInstance().gameRenderer.overlayTexture()) as OverlayTextureAccessor).`axolotlclient$getTextureView`()
        // Rebuild the 16x16 overlay the same way OverlayTexture's constructor does, with the
        // configured hit colour in the top half, then write the whole image to its GPU texture.
        val image = com.mojang.blaze3d.platform.NativeImage(16, 16, false)
        image.fillRect(0, 0, 16, 8, ClientColors.ARGB.invertAlpha(value.toInt()))
        for (y in 8 until 16) {
            for (x in 0 until 16) {
                image.setPixel(x, y, ARGB.white(((1f - x / 15f) * 0.75f * 255f).toInt()))
            }
        }
        val encoder = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder()
        image.writeToGpuTexture(encoder, view.texture())
        image.close()
    }
}
