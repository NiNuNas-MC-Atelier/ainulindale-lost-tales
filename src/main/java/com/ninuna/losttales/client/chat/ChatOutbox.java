package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatTypedText;
import com.ninuna.losttales.chat.ChatAction;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.chat.emoji.ChatEmojiParser;
import com.ninuna.losttales.chat.share.ChatQuestCard;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareReference;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.chat.share.ChatShowcase;
import com.ninuna.losttales.client.mapmarker.LostTalesMapMarkerData;
import com.ninuna.losttales.client.quest.ClientQuestEntry;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatEditPacket;
import com.ninuna.losttales.network.packet.LostTalesChatSendPacket;
import com.ninuna.losttales.network.packet.LostTalesChatTypingPacket;
import com.ninuna.losttales.quest.LostTalesQuestShareResolver;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;

final class ChatOutbox {
    static final long TYPING_HEARTBEAT_NANOS = 2500L * 1000000L;
    static final long TYPING_IDLE_NANOS = 4000L * 1000000L;

    private final ChatComposer composer;
    private final ChatNoticeSink notices;
    private Minecraft mc;
    private ConversationPage typingPage;
    private long typingSentNanos;
    private String typedText = "";
    private long typedNanos;

    ChatOutbox(ChatComposer composer, ChatNoticeSink notices) {
        this.composer = composer;
        this.notices = notices;
    }

    void bind(Minecraft mc) {
        this.mc = mc;
    }

    void sendMessage(ConversationPage page, String message) {
        ClientChatIdentitySelection.update();
        String outgoing = ChatInputRules.outgoingMessage(message);
        if (this.composer.isEditing()) {
            long edited = this.composer.editingMessageId();
            this.composer.cancelEdit();
            LostTalesNetworkHandler.CHANNEL.sendToServer(
                    new LostTalesChatEditPacket(edited, outgoing, message));
            return;
        }
        if (page.isNpc()) {
            LostTalesChatPresentation.echoToNpc(page, outgoing,
                    resolveLocalShowcases(outgoing),
                    this.composer.replyReference());
            this.composer.cancelReply();
            return;
        }
        recordEmojiUse(outgoing);
        sendToPage(page, outgoing, message, this.composer.replyReference(), false);
        this.composer.cancelReply();
    }

    void sendAction(ConversationPage page, String words) {
        ClientChatIdentitySelection.update();
        String outgoing = ChatAction.sentence(
                ChatInputRules.outgoingMessage(words));
        String typed = ChatTypedText.ACTION_PREFIX + words;
        if (this.composer.isEditing()) {
            long edited = this.composer.editingMessageId();
            this.composer.cancelEdit();
            LostTalesNetworkHandler.CHANNEL.sendToServer(
                    new LostTalesChatEditPacket(edited, outgoing, typed));
            return;
        }
        if (page.isNpc()) {
            LostTalesChatPresentation.echoToNpc(page, outgoing,
                    resolveLocalShowcases(outgoing),
                    this.composer.replyReference(), true);
            this.composer.cancelReply();
            return;
        }
        recordEmojiUse(outgoing);
        sendToPage(page, outgoing, typed, this.composer.replyReference(), true);
        this.composer.cancelReply();
    }

    private static void recordEmojiUse(String outgoing) {
        if (!LostTalesConfig.enableChatEmojis) {
            return;
        }
        for (ChatEmojiParser.Segment segment
                : ChatEmojiParser.split(outgoing)) {
            if (segment.isEmoji()) {
                ChatEmojiUsageStore.recordUse(segment.getEmoji());
            }
        }
    }

    void sendWhisper(ConversationPage page, String text) {
        if (text.length() == 0) {
            return;
        }
        if (!ChatMessageValidator.isValid(text)) {
            this.notices.showNotice(StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.too_long",
                    Integer.valueOf(ChatMessageValidator.visibleLength(text)),
                    Integer.valueOf(ChatMessageValidator.MAX_CHARACTERS)));
            return;
        }
        sendToPage(page, ChatInputRules.outgoingMessage(text), text,
                ChatReplyReference.NONE, false);
    }

    void forward(ConversationPage page, long messageId) {
        if (page == null || !ChatMessageIds.isServerId(messageId)) {
            return;
        }
        ClientChatIdentitySelection.update();
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                LostTalesChatSendPacket.forward(page.getChannel(),
                        page.target(), ClientChatIdentities.wireKind(page),
                        ClientChatIdentities.wireCharacterId(page),
                        page.isWhisper() ? page.getPartnerIdentity() : "",
                        page.isWhisper()
                                ? ClientChatChannelState.partnerCharacterIdOf(page)
                                : null,
                        messageId)
                        .range(ChatSpeechRanges.of(page)));
        this.notices.showNotice(StatCollector.translateToLocalFormatted(
                "gui.losttales.chat.forwarded", page.title()));
    }

    private void sendToPage(ConversationPage page, String outgoing, String typed,
                           ChatReplyReference reply, boolean action) {
        if (page == null) {
            return;
        }
        ClientChatIdentitySelection.update();
        boolean named = ChatMessageIds.isServerId(reply.getMessageId());
        boolean unkept = !named && reply.exists();
        long echoNonce = LostTalesChatPresentation.echoPending(page, outgoing,
                resolveLocalShowcases(outgoing),
                unkept ? ChatReplyReference.UNKEPT : reply, action);
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new LostTalesChatSendPacket(page.getChannel(), outgoing,
                        resolveShareReferences(outgoing), page.target(),
                        ClientChatIdentities.wireKind(page),
                        ClientChatIdentities.wireCharacterId(page),
                        named ? reply.getMessageId() : ChatMessageIds.NONE,
                        page.isWhisper() ? page.getPartnerIdentity() : "",
                        echoNonce,
                        page.isWhisper()
                                ? ClientChatChannelState.partnerCharacterIdOf(page)
                                : null,
                        unkept, action)
                        .narrating(ClientChatIdentities.wireNarrating(page))
                        .typed(typed)
                        .range(ChatSpeechRanges.of(page)));
    }

    private List<ChatShowcase> resolveLocalShowcases(String message) {
        List<ChatShareTokenParser.Token> tokens =
                ChatShareTokenParser.parse(message);
        if (tokens.isEmpty() || this.mc.thePlayer == null) {
            return null;
        }
        return resolveLocalShowcases(tokens,
                ChatShareCandidates.items(this.mc.thePlayer),
                ChatShareCandidates.markers(), ChatShareCandidates.quests());
    }

    static List<ChatShowcase> resolveLocalShowcases(
            List<ChatShareTokenParser.Token> tokens,
            List<ChatShareCandidates.ItemEntry> items,
            List<ChatShareCandidates.MarkerEntry> markers,
            List<ChatShareCandidates.QuestEntry> quests) {
        List<ChatShowcase> showcases = new ArrayList<ChatShowcase>();
        int index = 0;
        for (ChatShareTokenParser.Token token : tokens) {
            if (index >= ChatShareTokenParser.MAX_TOKENS) {
                break;
            }
            if (token.kind == ChatShareKind.ITEM) {
                for (ChatShareCandidates.ItemEntry entry : items) {
                    if (!entry.matchesToken(token)) {
                        continue;
                    }
                    byte[] encoded = ChatShowcase.encodeStack(
                            entry.stack.copy());
                    if (encoded != null) {
                        showcases.add(ChatShowcase.item(index, encoded));
                    }
                    break;
                }
            } else if (token.kind == ChatShareKind.MARKER) {
                for (ChatShareCandidates.MarkerEntry entry : markers) {
                    if (!entry.matchesToken(token)) {
                        continue;
                    }
                    LostTalesMapMarkerData marker = entry.marker;
                    ChatShowcase showcase = ChatShowcase.marker(index,
                            marker.getId(), marker.getGivenName(),
                            marker.getNamedAfter(),
                            marker.getIconName(), marker.getColorName(),
                            marker.getDimensionId(), marker.getX(),
                            marker.getZ());
                    if (showcase != null) {
                        showcases.add(showcase);
                    }
                    break;
                }
            } else {
                for (ChatShareCandidates.QuestEntry entry : quests) {
                    if (!entry.matchesToken(token)) continue;
                    ChatQuestCard card = localCard(entry.quest);
                    if (card != null) {
                        showcases.add(ChatShowcase.quest(index,
                                entry.quest.getReference(), card,
                                entry.quest.getSource()
                                        == ClientQuestEntry.Source.LOST_TALES));
                    }
                    break;
                }
            }
            index++;
        }
        return showcases.isEmpty() ? null : showcases;
    }

    private static ChatQuestCard localCard(ClientQuestEntry quest) {
        try {
            if (quest.getSource() == ClientQuestEntry.Source.LOST_TALES
                    && quest.getLostTalesDefinition() != null) {
                return LostTalesQuestShareResolver.card(
                        quest.getLostTalesDefinition(),
                        quest.getLostTalesProgress());
            }
            String line = quest.getObjectives().isEmpty() ? ""
                    : quest.getObjectives().get(0).getText();
            List<ChatQuestCard.Objective> objectives = line.length() == 0
                    ? Collections.<ChatQuestCard.Objective>emptyList()
                    : Collections.singletonList(new ChatQuestCard.Objective(
                            "", "", Collections.<String, String>emptyMap(), 0, 0,
                            false, LostTalesQuestShareResolver.fitBytes(line,
                                    ChatQuestCard.MAX_OBJECTIVE_TEXT_BYTES)));
            return new ChatQuestCard(ChatQuestCard.Source.LOTR,
                    LostTalesQuestShareResolver.fitBytes(quest.getTitle(),
                            ChatQuestCard.MAX_TITLE_BYTES),
                    LostTalesQuestShareResolver.fitBytes(quest.getCategory(),
                            ChatQuestCard.MAX_CATEGORY_BYTES),
                    objectives, Collections.singletonMap(
                            ChatQuestCard.LOTR_PAYMENT, ""));
        } catch (IllegalArgumentException unfit) {
            return null;
        }
    }

    private List<ChatShareReference> resolveShareReferences(String message) {
        List<ChatShareTokenParser.Token> tokens =
                ChatShareTokenParser.parse(message);
        if (tokens.isEmpty()) {
            return null;
        }
        return resolveShareReferences(tokens,
                ChatShareCandidates.items(this.mc.thePlayer),
                ChatShareCandidates.markers(), ChatShareCandidates.quests());
    }

    static List<ChatShareReference> resolveShareReferences(
            List<ChatShareTokenParser.Token> tokens,
            List<ChatShareCandidates.ItemEntry> items,
            List<ChatShareCandidates.MarkerEntry> markers,
            List<ChatShareCandidates.QuestEntry> quests) {
        List<ChatShareReference> references =
                new ArrayList<ChatShareReference>(tokens.size());
        for (ChatShareTokenParser.Token token : tokens) {
            ChatShareReference reference =
                    ChatShareReference.unresolved(token.kind);
            if (token.kind == ChatShareKind.ITEM) {
                for (ChatShareCandidates.ItemEntry entry : items) {
                    if (entry.matchesToken(token)) {
                        reference = ChatShareReference.item(entry.slot);
                        break;
                    }
                }
            } else if (token.kind == ChatShareKind.MARKER) {
                for (ChatShareCandidates.MarkerEntry entry : markers) {
                    if (entry.matchesToken(token)) {
                        reference = ChatShareReference.marker(
                                entry.marker.getId());
                        break;
                    }
                }
            } else {
                for (ChatShareCandidates.QuestEntry entry : quests) {
                    if (entry.matchesToken(token)) {
                        reference = ChatShareReference.quest(
                                entry.quest.getReference());
                        break;
                    }
                }
            }
            references.add(reference);
        }
        return references;
    }

    void updateTyping(String text, ConversationPage selected) {
        long now = System.nanoTime();
        if (!text.equals(this.typedText)) {
            this.typedText = text;
            this.typedNanos = now;
        }
        if (!isTyping(text, selected, now - this.typedNanos)) {
            stopTyping();
            return;
        }
        if (selected.equals(this.typingPage)
                && now - this.typingSentNanos < TYPING_HEARTBEAT_NANOS) {
            return;
        }
        if (this.typingPage != null && !selected.equals(this.typingPage)) {
            sendTyping(this.typingPage, false);
        }
        sendTyping(selected, true);
        this.typingPage = selected;
        this.typingSentNanos = now;
    }

    static boolean isTyping(String text, ConversationPage selected,
                            long sinceKeystrokeNanos) {
        return LostTalesConfig.sendChatTypingStatus
                && text.trim().length() > 0
                && sinceKeystrokeNanos < TYPING_IDLE_NANOS
                && (!ChatInputRules.isCommand(text)
                        || ChatInputRules.isAction(text,
                                selected.getChannel()))
                && !selected.isNpc()
                && ClientChatChannelState.canSend(selected);
    }

    void stopTyping() {
        if (this.typingPage != null) {
            sendTyping(this.typingPage, false);
            this.typingPage = null;
        }
    }

    private static void sendTyping(ConversationPage page, boolean typing) {
        if (page == null) {
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new LostTalesChatTypingPacket(page.getChannel(),
                        page.target(), typing,
                        ClientChatIdentities.wireKind(page),
                        ClientChatIdentities.wireCharacterId(page),
                        ClientChatIdentities.wireNarrating(page),
                        page.isWhisper() ? page.getPartnerIdentity() : "",
                        page.isWhisper() ? ClientChatChannelState.partnerCharacterIdOf(page) : null)
                        .range(ChatSpeechRanges.of(page)));
    }
}
