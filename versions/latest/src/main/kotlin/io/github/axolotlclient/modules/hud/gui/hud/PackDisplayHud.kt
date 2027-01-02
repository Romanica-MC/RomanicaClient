/*
 * Copyright © 2024 moehreag <moehreag@gmail.com> & Contributors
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

package io.github.axolotlclient.modules.hud.gui.hud

import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

import com.mojang.blaze3d.platform.NativeImage
import io.github.axolotlclient.AxolotlClientCommon
import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption
import io.github.axolotlclient.bridge.render.AxoRenderContext
import io.github.axolotlclient.modules.hud.gui.entry.TextHudEntry
import io.github.axolotlclient.modules.hud.util.DrawPosition
import io.github.axolotlclient.util.DrawUtil
import io.github.axolotlclient.util.DrawUtil.drawString
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.resources.Identifier
import net.minecraft.server.packs.PackResources
import net.minecraft.server.packs.repository.Pack

class PackDisplayHud : TextHudEntry(120, 18, true) {

    @JvmField
    val widgets = ArrayList<PackWidget>()
    private val iconsOnly = BooleanOption("iconsonly", false)

    // Alpine profile settings (M6): display_description adds the pack.mcmeta description
    // line under the name; trim_extension strips ".zip"/".mcpack" suffixes from titles.
    @JvmField
    val displayDescription = BooleanOption("packdisplay.display_description", false)

    @JvmField
    val trimExtension = BooleanOption("packdisplay.trim_extension", true)

    private val mc: Minecraft = super.client as Minecraft
    private var placeholder: PackWidget? = null
    private val cache = PackDisplayCache<Identifier, String>()

    // Cache (issue #219): skip rebuild when the selected pack id signature is unchanged.
    private var cachedSignature: String? = null

    override fun renderComponent(context: AxoRenderContext, f: Float) {
        val graphics = context as GuiGraphicsExtractor

        val pos: DrawPosition = contentPos

        if (widgets.isEmpty()) init()

        if (background!!.get()) {
            DrawUtil.fillRect(graphics, getBounds(), backgroundColor!!.get())
        }

        if (outline!!.get()) DrawUtil.outlineRect(graphics, getBounds(), outlineColor!!.get())

        var y = pos.y() + 1
        for (i in widgets.indices.reversed()) { // Badly reverse the order (I'm sure there are better ways to do this)
            widgets[i].render(graphics, pos.x() + 1, y)
            y += widgets[i].height()
        }
        if (y - pos.y() != getContentHeight()) {
            setContentHeight(y - pos.y())
            onBoundsUpdate()
        }
    }

    override fun init() {
        rebuildIfChanged()
    }

    private fun visibleSelectedPacks(): List<Pack> {
        val selected = mc.getResourcePackRepository().getSelectedPacks()
        cachedSignature = selected.map { it.location().title().string }.sorted().joinToString(",")
        return selected.stream()
            .filter { p ->
                !(p.location().title().contents is TranslatableContents && (p.location().title().contents as TranslatableContents).key.matches(FABRIC_MOD_PACK_REGEX))
            }
            .toList()
    }

    /** Ordered displayed packs plus the widget-affecting options, computed without opening packs. */
    private fun buildKey(valid: List<Pack>): PackDisplayCache.BuildKey {
        val listSize = valid.size
        val keys = ArrayList<PackDisplayCache.PackKey>(listSize)
        for (profile in valid) {
            if (listSize != 1 && profile.getId() == "vanilla") {
                continue
            }
            keys.add(PackDisplayCache.PackKey(profile.getId(), profile.getTitle().string))
        }
        return PackDisplayCache.BuildKey(keys, trimExtension.get(), displayDescription.get())
    }

    private fun rebuildIfChanged() {
        val valid = visibleSelectedPacks()
        val key = buildKey(valid)
        cache.rebuildIfNeeded(key) {
            widgets.clear()
            val listSize = valid.size
            valid.forEach { profile ->
                profile.open().forEach { p ->
                    try {
                        p.use { pack ->
                            if (listSize == 1) {
                                widgets.add(createWidget(profile.getTitle(), pack))
                            } else if (pack.packId() != "vanilla") {
                                widgets.add(createWidget(profile.getTitle(), pack))
                            }
                        }
                    } catch (ignored: Exception) {
                    }
                }
            }
        }
        syncBoundsFromWidgets()
    }

    /** Reasserts the content size from the current widgets without reopening any pack. */
    private fun syncBoundsFromWidgets() {
        var w = 20
        widgets.forEach { packWidget ->
            val textW = mc.font.width(packWidget.getName()) + 20
            if (textW > w) w = textW
        }
        val h = widgets.sumOf { it.height() } + 1
        if (w != getContentWidth() || h != getContentHeight()) {
            setContentWidth(w)
            setContentHeight(h)
            onBoundsUpdate()
        }
    }

    private fun createWidget(displayName: Component, pack: PackResources): PackWidget {
        val id = cache.icon(pack.packId()) {
            val supplier = pack.getRootResource("pack.png")!!
            val stream = supplier.get()
            val iconId = Identifier.fromNamespaceAndPath(ID.namespace, ID.path + "/" + pack.packId())
            try {
                mc.textureManager.register(iconId, DynamicTexture({ iconId.toString() }, NativeImage.read(stream)))
            } finally {
                stream.close()
            }
            iconId
        }
        var name = displayName.string
        if (trimExtension.get()) {
            name = name.replaceFirst(EXTENSION_STRIP_REGEX, "")
        }
        return PackWidget(name, readDescription(pack), id)
    }

    /** Best-effort pack.mcmeta description line; null when absent or unreadable. */
    private fun readDescription(pack: PackResources): String? =
        cache.description(pack.packId(), displayDescription.get()) { parseDescription(pack) }

    private fun parseDescription(pack: PackResources): String? {
        val supplier = pack.getRootResource("pack.mcmeta") ?: return null
        try {
            supplier.get().use { meta ->
                return PackMetaDescription.parse(InputStreamReader(meta, StandardCharsets.UTF_8))
            }
        } catch (ignored: Exception) {
        }
        return null
    }

    override fun renderPlaceholderComponent(graphics: AxoRenderContext, f: Float) {
        var updateBounds = false
        if (getContentHeight() < 18) {
            setContentHeight(18)
            updateBounds = true
        }
        if (getContentWidth() < 56) {
            setContentWidth(56)
            updateBounds = true
        }
        if (updateBounds) {
            onBoundsUpdate()
        }
        if (placeholder == null) {
            try {
                mc.getVanillaPackResources().fullResources().use { defaultPack ->
                    placeholder = createWidget(Component.literal(defaultPack.packId()), defaultPack)
                }
            } catch (ignored: Exception) {
            }
        } else {
            placeholder!!.render(graphics as GuiGraphicsExtractor, contentPos.x() + 1, contentPos.y() + 1)
        }
    }

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(iconsOnly)
        options.add(displayDescription)
        options.add(trimExtension)
        return options
    }

    override fun getId(): Identifier = ID

    fun update() {
        val selected = mc.getResourcePackRepository().getSelectedPacks()
        val signature = selected.map { it.location().title().string }.sorted().joinToString(",")
        if (signature == cachedSignature && widgets.isNotEmpty()) {
            return
        }
        cachedSignature = signature
        rebuildIfChanged()
    }

    /** Number of widget builds that actually ran (skipped reloads do not count); test seam. */
    fun rebuildCount(): Int = cache.rebuildCount

    /** Number of pack icons loaded from disk/registered with the texture manager; test seam. */
    fun iconLoadCount(): Int = cache.iconLoadCount

    /** Number of pack.mcmeta parses; test seam. */
    fun descriptionParseCount(): Int = cache.descriptionParseCount

    inner class PackWidget(@JvmField val name: String, private val description: String?, texture: Identifier) {

        private val texture: Identifier = texture

        /** Row height: 17 for an icon row, +9 when the description line is shown. */
        fun height(): Int = if (description != null) 26 else 17

        fun getName(): String = name

        fun description(): String? = description

        fun render(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
            if (!iconsOnly.get()) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0f, 0f, 16, 16, 16, 16)
            }
            drawString(graphics, name, x + 18, y + 16 / 2 - 9 / 2, textColor.get().toInt(), shadow.get())
            if (description != null) {
                drawString(
                    graphics, description, x + 18, y + 16 / 2 - 9 / 2 + 9,
                    textColor.get().withAlpha(170).toInt(), shadow.get()
                )
            }
        }
    }

    companion object {
        @JvmField
        val ID: Identifier = Identifier.fromNamespaceAndPath(AxolotlClientCommon.MODID, "packdisplayhud")

        // Precompiled once for the whole class instead of per update()/pack.
        @JvmField
        val FABRIC_MOD_PACK_REGEX: Regex = Regex("pack\\.name\\.fabricMods?")

        @JvmField
        val EXTENSION_STRIP_REGEX: Regex = Regex("(?i)\\.(zip|mcpack)$")
    }
}
