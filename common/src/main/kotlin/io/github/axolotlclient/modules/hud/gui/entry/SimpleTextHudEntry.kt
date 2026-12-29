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

package io.github.axolotlclient.modules.hud.gui.entry

import io.github.axolotlclient.AxolotlClientConfig.api.options.Option
import io.github.axolotlclient.AxolotlClientConfig.api.util.Color
import io.github.axolotlclient.AxolotlClientConfig.impl.options.ColorOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.EnumOption
import io.github.axolotlclient.AxolotlClientConfig.impl.options.IntegerOption
import io.github.axolotlclient.bridge.events.Events
import io.github.axolotlclient.bridge.render.AxoRenderContext
import io.github.axolotlclient.modules.hud.gui.layout.Justification
import io.github.axolotlclient.modules.hud.util.CachedRow
import io.github.axolotlclient.modules.hud.util.DrawPosition
import io.github.axolotlclient.modules.hud.util.HudRowFormat
import io.github.axolotlclient.modules.hud.util.HudRowPart
import io.github.axolotlclient.modules.hud.util.HudTextCache
import io.github.axolotlclient.modules.hud.util.InfoHudRow
import io.github.axolotlclient.modules.hud.util.InfoHudRowSource
import io.github.axolotlclient.modules.hud.util.LabelPosition
import io.github.axolotlclient.modules.hud.util.LabelWrapStyle
import io.github.axolotlclient.modules.hud.util.build
import io.github.axolotlclient.util.ClientColors

/**
 * This implementation of Hud modules is based on KronHUD.
 * <a href="https://github.com/DarkKronicle/KronHUD">Github Link.</a>
 *
 * <p>License: GPL-3.0</p>
 */
abstract class SimpleTextHudEntry protected constructor(
    width: Int, height: Int, backgroundAllowed: Boolean
) : TextHudEntry(width, height, backgroundAllowed), InfoHudRowSource {

    @JvmField
    protected val justification: EnumOption<Justification> =
        EnumOption("justification", Justification::class.java, Justification.CENTER)
    @JvmField
    protected val labelPosition: EnumOption<LabelPosition> =
        EnumOption("simple_text_hud.label_position", LabelPosition::class.java, LabelPosition.BEFORE)
    @JvmField
    protected val labelWrap: EnumOption<LabelWrapStyle> =
        EnumOption("simple_text_hud.label_wrap", LabelWrapStyle::class.java, LabelWrapStyle.COLON)
    @JvmField
    protected val labelColor: ColorOption = ColorOption("simple_text_hud.label_color", ClientColors.GRAY)
    private val minWidth: IntegerOption = IntegerOption("minwidth", width, 1, 300)
    private val minHeight: IntegerOption = IntegerOption("hud.height", height, 1, 150)

    private val textCache = HudTextCache()

    constructor() : this(53, 13, true)

    protected constructor(width: Int) : this(width, 13, true)

    init {
        // A language change must not leave a cached row built in the old language.
        Events.END_RESOURCE_RELOAD.register(Runnable { textCache.reset() })
    }

    override fun renderComponent(render: AxoRenderContext, delta: Float) {
        val row = currentRow(render, null, null)
        drawRow(row, render)
        updateBounds(row.width)
    }

    override fun renderPlaceholderComponent(ctx: AxoRenderContext, delta: Float) {
        val row = currentRow(ctx, getPlaceholderValue(), getPlaceholderLabel())
        drawRow(row, ctx)
        updateBounds(row.width)
    }

    /**
     * The row for the given value/label (falling back to [getValue]/[getLabel] when
     * they are null), cached by (label, value): the row is rebuilt only when either
     * changes.
     */
    private fun currentRow(render: AxoRenderContext, value: String?, label: String?): CachedRow {
        val v = value ?: getValue()
        val l = label ?: getLabel()
        val key = RowKey(l, v)
        return textCache.get(key) {
            val row = HudRowFormat(labelPosition.get(), labelWrap.get()).build(l, v)
            val width = render.`br$getFont`().`br$getWidth`(row.text)
            CachedRow(row, width)
        }
    }

    /** Draws the row's parts in order: label parts with [labelColor], value parts with the text color. */
    private fun drawRow(row: CachedRow, render: AxoRenderContext) {
        val pos: DrawPosition = contentPos
        val y = pos.y() + (Math.round(getContentHeight() / 2f)) - 4
        var cursor = pos.x() + justification.get().getXOffset(row.width, getContentWidth() - 4) + 2
        for (part in row.row.parts) {
            val color = when (part) {
                is HudRowPart.Label -> labelColor.get()
                is HudRowPart.Value -> getTextColor()
            }
            val end = render.`br$drawString`(part.text, cursor, y, color.toInt(), shadow.get())
            cursor = end
        }
    }

    private fun updateBounds(valueWidth: Int) {
        val elementWidth = valueWidth + 4
        val elementHeight = client.`br$getFont`().`br$getFontHeight`() + 4
        var boundsChanged = false
        val minW = minWidth.get()
        if (elementWidth < minW) {
            if (getContentWidth() != minW) {
                setContentWidth(minW)
                boundsChanged = true
            }
        } else if (elementWidth != getContentWidth()) {
            setContentWidth(elementWidth)
            boundsChanged = true
        }
        val minH = minHeight.get()
        if (elementHeight < minH) {
            if (getContentHeight() != minH) {
                setContentHeight(minH)
                boundsChanged = true
            }
        } else if (elementHeight != getContentHeight()) {
            setContentHeight(elementHeight)
            boundsChanged = true
        }

        if (boundsChanged) {
            onBoundsUpdate()
        }
    }

    abstract fun getPlaceholderValue(): String

    open fun getPlaceholderLabel(): String = getLabel()

    abstract fun getValue(): String

    open fun getLabel(): String = ""

    open fun getTextColor(): Color = textColor.get()

    override fun getConfigurationOptions(): MutableList<Option<*>> {
        val options = super.getConfigurationOptions()
        options.add(justification)
        options.add(labelPosition)
        options.add(labelWrap)
        options.add(labelColor)
        options.add(minWidth)
        options.add(minHeight)
        return options
    }

    /**
     * Exposes the entry's current row to the Info HUD (issue #196). The row hides
     * in the Info HUD when it has no value (filtered by [InfoHudRowAdapter]).
     */
    override fun infoRows(): List<InfoHudRow> {
        val label = getLabel()
        return listOf(
            InfoHudRow(
                label = label.takeIf { it.isNotBlank() },
                value = getValue(),
                labelColor = labelColor.get().toInt(),
                valueColor = getTextColor().toInt(),
            )
        )
    }

    private data class RowKey(val label: String?, val value: String)
}
