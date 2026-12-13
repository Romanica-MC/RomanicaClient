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

package io.github.axolotlclient.mixin

import io.github.axolotlclient.AxolotlClient
import io.github.axolotlclient.modules.chat.ChatCopy
import io.github.axolotlclient.modules.chat.ChatCopyCollector
import io.github.axolotlclient.modules.chat.ChatScreenshot
import io.github.axolotlclient.modules.chat.ChatScreenshotButton
import io.github.axolotlclient.util.chat.ChatAlgebra
import io.github.axolotlclient.util.chat.ChatSelection
import io.github.axolotlclient.util.duck.ChatHudExtension
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.network.chat.Component
import com.mojang.blaze3d.platform.InputConstants
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.Shadow
import org.spongepowered.asm.mixin.Unique
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

/**
 * Chat screen extras (issue #8):
 *
 * - the screenshot camera button (`chat_screenshot_button`), at the right end of the input row;
 * - chat algebra: a `=expr` in the box shows its result as a hint above the input, Tab inserts
 *   the result, and Enter submits the result instead of the expression (never sent);
 * - the copy context menu: right-clicking a chat line offers Copy text (plain), Copy with
 *   formatting (`§` codes) and Copy as image (that line rendered to a PNG on the clipboard);
 * - drag selection over chat lines: the screenshot keybind/button then captures just the
 *   selected range instead of the whole chat box.
 *
 * Extends [Screen] (the FriendsOverlay pattern) so the inherited
 * `addRenderableWidget` is callable from the injected init code.
 */
@Mixin(ChatScreen::class)
abstract class ChatScreenMixin private constructor(title: Component) : Screen(title) {

    @Shadow
    private var input: EditBox? = null

    // ── copy context menu state ────────────────────────────────────────────────

    @Unique
    private var copyMenuLine: GuiMessage.Line? = null

    @Unique
    private var copyRectX = 0

    @Unique
    private var copyRectY = 0

    @Unique
    private var copyRectW = 0

    @Unique
    private var menuX = 0

    @Unique
    private var menuY = 0

    @Unique
    private var menuW = 0

    @Unique
    private val menuH = 2 * MENU_PAD + MENU_ROW_H * MENU_ITEMS

    @Inject(method = ["init"], at = [At("TAIL")])
    private fun `axolotlclient$addChatScreenshotButton`(ci: CallbackInfo) {
        ChatSelection.clear()
        if (!AxolotlClient.config().chatScreenshotButton.get()) {
            return
        }
        val size = 12
        val gap = 2
        // Vanilla's input spans x 4 .. width-4 on the bottom 12px row; leave room for the
        // camera at its right end so the two never overlap.
        input!!.setWidth(width - 8 - size - gap)
        addRenderableWidget(ChatScreenshotButton(width - 4 - size, height - 12, size))
    }

    // ── chat algebra ───────────────────────────────────────────────────────────

    @Inject(method = ["keyPressed"], at = [At("HEAD")], cancellable = true)
    private fun `axolotlclient$algebraKeys`(event: KeyEvent, ci: CallbackInfoReturnable<Boolean>) {
        if (copyMenuLine != null && event.key() == InputConstants.KEY_ESCAPE) {
            `axolotlclient$closeCopyMenu`()
            ci.returnValue = true
            return
        }
        if (event.key() == InputConstants.KEY_ESCAPE && ChatSelection.range != null) {
            ChatSelection.clear()
            ci.returnValue = true
            return
        }
        if (!AxolotlClient.config().chatAlgebra.get()) {
            return
        }
        val box = input ?: return
        val result = ChatAlgebra.resultForChatInput(box.value) ?: return
        when (event.key()) {
            InputConstants.KEY_TAB, InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                box.value = result
                box.moveCursorToEnd(false)
                ci.returnValue = true
            }
        }
    }

    @Inject(method = ["extractRenderState"], at = [At("TAIL")])
    private fun `axolotlclient$renderExtras`(
        graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float, ci: CallbackInfo
    ) {
        `axolotlclient$drawAlgebraHint`(graphics)
        `axolotlclient$drawCopyMenu`(graphics, mouseX, mouseY)
    }

    @Unique
    private fun `axolotlclient$drawAlgebraHint`(graphics: GuiGraphicsExtractor) {
        if (!AxolotlClient.config().chatAlgebra.get()) {
            return
        }
        val box = input ?: return
        val hint = ChatAlgebra.hintForChatInput(box.value) ?: return
        // Above the input row (the bottom 12 px), under the newest chat line's notice area.
        graphics.text(font, hint, 4, height - 24, 0xFFAAAAAA.toInt(), true)
    }

    // ── chat line selection (range screenshot) ────────────────────────────────

    @Unique
    private fun `axolotlclient$chatLineAt`(mouseX: Double, mouseY: Double): Int? {
        val client = Minecraft.getInstance()
        val chatWidth = ChatComponent.getWidth(client.options.chatWidth().get())
        if (mouseX < -4 || mouseX > chatWidth + 8) {
            return null
        }
        val chat = client.gui.hud.chat as ChatHudExtension
        return ChatSelection.lineAt(
            mouseY.toInt(), height, chat.`axolotlclient$getLineHeight`(),
            client.options.chatScale().get().toDouble(), chat.`axolotlclient$getVisibleLineCount`()
        )
    }

    override fun mouseDragged(event: MouseButtonEvent, deltaX: Double, deltaY: Double): Boolean {
        if (event.button() == 0) {
            `axolotlclient$chatLineAt`(event.x(), event.y())?.let { ChatSelection.drag(it) }
            if (ChatSelection.isSelecting()) {
                return true
            }
        }
        return super.mouseDragged(event, deltaX, deltaY)
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        if (event.button() == 0) {
            ChatSelection.release()
        }
        return super.mouseReleased(event)
    }

    @Inject(method = ["mouseScrolled"], at = [At("HEAD")])
    private fun `axolotlclient$clearSelectionOnScroll`(
        mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double, ci: CallbackInfoReturnable<Boolean>
    ) {
        ChatSelection.clear()
    }

    @Inject(method = ["removed"], at = [At("HEAD")])
    private fun `axolotlclient$clearSelectionOnClose`(ci: CallbackInfo) {
        ChatSelection.clear()
    }

    // ── copy context menu ──────────────────────────────────────────────────────

    @Inject(method = ["mouseClicked"], at = [At("HEAD")], cancellable = true)
    private fun `axolotlclient$copyMenuMouseClicked`(
        event: MouseButtonEvent, doubled: Boolean, ci: CallbackInfoReturnable<Boolean>
    ) {
        if (copyMenuLine != null) {
            if (event.button() == 0) {
                `axolotlclient$menuItemAt`(event.x(), event.y())?.let { `axolotlclient$performCopyAction`(it) }
            }
            `axolotlclient$closeCopyMenu`()
            ci.returnValue = true
            return
        }
        if (event.button() == 0) {
            // A press on a chat line starts a selection; anywhere else (input row, camera
            // button) the current selection is kept so the screenshot action can use it.
            ChatSelection.press(`axolotlclient$chatLineAt`(event.x(), event.y()))
            return
        }
        if (event.button() != 1 || !AxolotlClient.config().chatCopyMenu.get()) {
            return
        }
        val (line, hit) = `axolotlclient$hitTest`(event) ?: return
        copyMenuLine = line
        copyRectX = hit.tx
        copyRectY = hit.ty
        copyRectW = font.width(line.content().let { seq ->
            val out = StringBuilder()
            seq.accept { _, _, codePoint -> out.appendCodePoint(codePoint); true }
            out.toString()
        })
        val labels = `axolotlclient$menuLabels`()
        menuW = (labels.maxOf { font.width(it) } + 2 * MENU_PAD).coerceAtLeast(90)
        menuX = event.x().toInt().coerceIn(0, (width - menuW).coerceAtLeast(0))
        menuY = event.y().toInt().coerceIn(0, (height - menuH).coerceAtLeast(0))
        ci.returnValue = true
    }

    @Unique
    private fun `axolotlclient$hitTest`(event: MouseButtonEvent): Pair<GuiMessage.Line, ChatCopyCollector.Hit>? {
        val chat = Minecraft.getInstance().gui.hud.chat
        val collector = ChatCopyCollector()
        chat.captureClickableText(
            collector, event.x().toInt(), event.y().toInt(), ChatComponent.DisplayMode.FOREGROUND
        )
        val hit = collector.pick(event.x(), event.y(), font) ?: return null
        val line = (chat as ChatHudExtension).`axolotlclient$findLine`(hit.sequence) ?: return null
        return line to hit
    }

    @Unique
    private fun `axolotlclient$menuLabels`(): List<String> = listOf(
        Component.translatable("chat_copy.copy_text").string,
        Component.translatable("chat_copy.copy_formatted").string,
        Component.translatable("chat_copy.copy_image").string
    )

    @Unique
    private fun `axolotlclient$menuItemAt`(mouseX: Double, mouseY: Double): Int? {
        if (mouseX < menuX || mouseX >= menuX + menuW ||
            mouseY < menuY || mouseY >= menuY + menuH
        ) {
            return null
        }
        val row = ((mouseY - menuY - MENU_PAD) / MENU_ROW_H).toInt()
        return row.takeIf { it in 0 until MENU_ITEMS }
    }

    @Unique
    private fun `axolotlclient$performCopyAction`(index: Int) {
        val line = copyMenuLine ?: return
        val message = line.parent().content()
        when (index) {
            0 -> ChatCopy.copyPlain(message)
            1 -> ChatCopy.copyFormatted(message)
            else -> ChatScreenshot.captureLineToClipboard(
                Minecraft.getInstance(),
                copyRectX - 2,
                copyRectY - 1,
                copyRectW + 4,
                font.lineHeight + 2
            )
        }
    }

    @Unique
    private fun `axolotlclient$closeCopyMenu`() {
        copyMenuLine = null
    }

    @Unique
    private fun `axolotlclient$drawCopyMenu`(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (copyMenuLine == null) {
            return
        }
        val x = menuX
        val y = menuY
        val w = menuW
        val h = menuH
        graphics.fill(x, y, x + w, y + h, MENU_BG)
        graphics.fill(x, y, x + w, y + 1, MENU_BORDER)
        graphics.fill(x, y + h - 1, x + w, y + h, MENU_BORDER)
        graphics.fill(x, y, x + 1, y + h, MENU_BORDER)
        graphics.fill(x + w - 1, y, x + w, y + h, MENU_BORDER)
        val labels = `axolotlclient$menuLabels`()
        for (i in labels.indices) {
            val rowY = y + MENU_PAD + i * MENU_ROW_H
            val hovered = mouseX >= x && mouseX < x + w && mouseY >= rowY && mouseY < rowY + MENU_ROW_H
            if (hovered) {
                graphics.fill(x + 1, rowY, x + w - 1, rowY + MENU_ROW_H, MENU_HOVER)
            }
            graphics.text(
                font, labels[i], x + MENU_PAD,
                rowY + (MENU_ROW_H - font.lineHeight) / 2,
                if (hovered) MENU_TEXT_HOVER else MENU_TEXT, false
            )
        }
    }

}

private const val MENU_ITEMS = 3
private const val MENU_PAD = 4
private const val MENU_ROW_H = 14
private val MENU_BG = 0xE61C1C22.toInt()
private val MENU_BORDER = 0xFF4A4A55.toInt()
private val MENU_HOVER = 0x33FFFFFF.toInt()
private val MENU_TEXT = 0xFFCCCCCC.toInt()
private val MENU_TEXT_HOVER = 0xFFFFFFFF.toInt()
