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

package io.github.axolotlclient;

import java.time.LocalTime;
import java.util.List;

import io.github.axolotlclient.AxolotlClientConfigCommon.ChatTimestampFormat;
import io.github.axolotlclient.util.chat.ChatNamePing;
import io.github.axolotlclient.util.duck.ChatHudExtension;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;

/**
 * Exercises the chat_settings pipeline end to end on a real client: every option feeds the same
 * {@code ChatComponent.addMessage} wrap the live chat uses, and the assertions read back the
 * actual chat history via the {@link ChatHudExtension} duck interface, so a pass means the
 * transformations really ran (not that a helper returned true).
 *
 * Covered: timestamps (gray [HH:MM] prefix), the empty-message filter, own-name highlight
 * (gold-tinted sibling carrying the player's name), and the peek height hook (held peek key
 * switches the chat to focused height). Hover highlight is render-mouse dependent and is
 * verified at the code level only.
 */
public class ChatGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (ImperiumGametestSubsets.ci()) return; // headless "ci" subset: this suite is render-heavy, see ImperiumGametestSubsets
		GametestBookkeeping.executed(getClass().getSimpleName());
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			timestampsPrefixMessages(context);
			timestampFormatsAllFour(context);
			emptyFilterDropsBlankMessages(context);
			nameHighlightTintsOwnNameGold(context);
			nameHighlightCoversEverySibling(context);
			pingIndependentOfHighlightAndOwnMessagesSilent(context);
			compactChatMergesDuplicates(context);
			peekKeyExpandsChatHeight(context);
		} finally {
			context.runOnClient(mc -> {
				AxolotlClient.config().chatTimestamps.set(false);
				AxolotlClient.config().chatEmptyFilter.set(false);
				AxolotlClient.config().chatNameHighlight.set(false);
				AxolotlClient.config().chatNamePing.set(false);
				AxolotlClient.config().compactChat.set(false);
				AxolotlClient.config().chatPeek.set(false);
				ChatNamePing.resetPingCountForTests();
				((KeyMapping) (Object) AxolotlClient.config().peekChatKey).setDown(false);
			});
		}
	}

	private void timestampsPrefixMessages(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			AxolotlClient.config().chatTimestamps.set(true);
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("timestamp probe"));
			GuiMessage last = history(mc).getFirst();
			check(last.content().getString().matches("\\[\\d{2}:\\d{2}] timestamp probe"),
				"timestamps must prefix the message with a [HH:MM] stamp, got: " + last.content().getString());
			// The prefix lives in its own gray sibling so message styling is untouched.
			check(!last.content().getSiblings().isEmpty()
				&& TextColor.fromLegacyFormat(ChatFormatting.GRAY).equals(last.content().getSiblings().getFirst().getStyle().getColor()),
				"timestamp prefix must be a gray sibling");
			AxolotlClient.config().chatTimestamps.set(false);
		});
	}

	private void emptyFilterDropsBlankMessages(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			AxolotlClient.config().chatEmptyFilter.set(true);
			int before = history(mc).size();
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("   "));
			check(history(mc).size() == before, "whitespace-only message must be dropped entirely");
			AxolotlClient.config().chatEmptyFilter.set(false);
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("   "));
			check(history(mc).size() == before + 1, "with the filter off, blank messages pass through");
		});
	}

	private void nameHighlightTintsOwnNameGold(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			AxolotlClient.config().chatNameHighlight.set(true);
			String name = mc.getUser().getName();
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("hey " + name + " look"));
			GuiMessage last = history(mc).getFirst();
			check(last.content().getString().equals("hey " + name + " look"),
				"highlight must not change the visible text");
			List<Component> siblings = last.content().getSiblings();
			boolean goldName = siblings.stream().anyMatch(s -> s.getString().equals(name)
				&& TextColor.fromLegacyFormat(ChatFormatting.GOLD).equals(s.getStyle().getColor()));
			check(goldName, "the own-name segment must be a sibling tinted gold");
			AxolotlClient.config().chatNameHighlight.set(false);
		});
	}

	private void peekKeyExpandsChatHeight(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			AxolotlClient.config().chatPeek.set(true);
			ChatComponent chat = mc.gui.hud.getChat();
			int baseline = chat.getLinesPerPage();
			((KeyMapping) (Object) AxolotlClient.config().peekChatKey).setDown(true);
			try {
				int peeked = chat.getLinesPerPage();
				check(peeked > baseline,
					"held peek key must raise the chat to focused height (" + baseline + " -> " + peeked + ")");
			} finally {
				((KeyMapping) (Object) AxolotlClient.config().peekChatKey).setDown(false);
			}
			check(chat.getLinesPerPage() == baseline, "releasing peek must restore unfocused height");
		});
	}

	private void timestampFormatsAllFour(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			LocalTime fixed = LocalTime.of(13, 5, 9);
			check(ChatTimestampFormat.HH_MM.formatter().format(fixed).equals("13:05"),
				"HH:mm format wrong");
			check(ChatTimestampFormat.HH_MM_SS.formatter().format(fixed).equals("13:05:09"),
				"HH:mm:ss format wrong");
			check(ChatTimestampFormat.HH_MM_12.formatter().format(fixed).equals("1:05 PM"),
				"h:mm a format wrong");
			check(ChatTimestampFormat.HH_MM_SS_12.formatter().format(fixed).equals("1:05:09 PM"),
				"h:mm:ss a format wrong");
		});
	}

	private void nameHighlightCoversEverySibling(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			AxolotlClient.config().chatNameHighlight.set(true);
			AxolotlClient.config().chatNamePing.set(false);
			String name = mc.getUser().getName();
			MutableComponent root = Component.literal("head ");
			root.append(Component.literal(name + " and "));
			root.append(Component.literal("also " + name));
			mc.gui.hud.getChat().addClientSystemMessage(root);
			GuiMessage last = history(mc).getFirst();
			int gold = countGoldSegments(last.content(), name);
			check(gold == 2, "both sibling mentions must be tinted gold, got " + gold + " in: " + last.content().getString());
			AxolotlClient.config().chatNameHighlight.set(false);
		});
	}

	private static int countGoldSegments(Component component, String name) {
		int count = 0;
		if (component.getString().equals(name)
			&& TextColor.fromLegacyFormat(ChatFormatting.GOLD).equals(component.getStyle().getColor())) {
			count++;
		}
		for (Component sibling : component.getSiblings()) {
			count += countGoldSegments(sibling, name);
		}
		return count;
	}

	private void pingIndependentOfHighlightAndOwnMessagesSilent(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			// Highlight OFF: the ping must still fire (issue #8 separates the two options).
			AxolotlClient.config().chatNameHighlight.set(false);
			AxolotlClient.config().chatNamePing.set(true);
			ChatNamePing.resetPingCountForTests();
			String name = mc.getUser().getName();
			mc.gui.hud.getChat().addServerSystemMessage(Component.literal("hey " + name + " look"));
			check(ChatNamePing.pingCountForTests == 1,
				"a mention with highlight off must still ping, got " + ChatNamePing.pingCountForTests);
			// Own-format message mentioning myself: never ping.
			mc.gui.hud.getChat().addClientSystemMessage(Component.literal("<" + name + "> note to self " + name));
			check(ChatNamePing.pingCountForTests == 1,
				"own messages must never ping, got " + ChatNamePing.pingCountForTests);
			// No mention: no ping.
			mc.gui.hud.getChat().addServerSystemMessage(Component.literal("nothing here"));
			check(ChatNamePing.pingCountForTests == 1,
				"messages without the name must not ping, got " + ChatNamePing.pingCountForTests);
			AxolotlClient.config().chatNamePing.set(false);
		});
	}

	private void compactChatMergesDuplicates(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			AxolotlClient.config().compactChat.set(true);
			AxolotlClient.config().chatTimestamps.set(false);
			ChatComponent chat = mc.gui.hud.getChat();
			chat.clearMessages(true);
			// Distinct Component instances with identical visible text must merge (spec:
			// compare visible text, not object identity), into one line carrying (x3).
			for (int i = 0; i < 3; i++) {
				chat.addClientSystemMessage(Component.literal("duplicate probe"));
			}
			long probes = history(mc).stream()
				.filter(m -> m.content().getString().startsWith("duplicate probe")).count();
			check(probes == 1, "three identical messages must merge into one line, got " + probes);
			check(history(mc).getFirst().content().getString().equals("duplicate probe (x3)"),
				"merged line must carry the (x3) counter, got: " + history(mc).getFirst().content().getString());
			// A different message breaks the streak.
			chat.addClientSystemMessage(Component.literal("something else"));
			chat.addClientSystemMessage(Component.literal("duplicate probe"));
			check(history(mc).getFirst().content().getString().equals("duplicate probe"),
				"after a different message the same text must start a fresh line, got: "
					+ history(mc).getFirst().content().getString());
			// Merging still works with timestamps on (decided on the pre-timestamp text).
			AxolotlClient.config().chatTimestamps.set(true);
			chat.addClientSystemMessage(Component.literal("stamped duplicate"));
			chat.addClientSystemMessage(Component.literal("stamped duplicate"));
			check(history(mc).getFirst().content().getString().matches("\\[\\d{2}:\\d{2}] stamped duplicate \\(x2\\)"),
				"stamped duplicates must merge with (x2), got: " + history(mc).getFirst().content().getString());
			AxolotlClient.config().chatTimestamps.set(false);
			AxolotlClient.config().compactChat.set(false);
		});
	}

	private static List<GuiMessage> history(Minecraft mc) {
		return ((ChatHudExtension) mc.gui.hud.getChat()).axolotlclient$getMessages();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
