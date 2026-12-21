package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatSystemLineClassifier;
import com.ninuna.losttales.chat.ChatBroadcastMarkers;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatFellowship;
import com.ninuna.losttales.chat.ChatPageIds;
import com.ninuna.losttales.chat.ChatChannelSuggester;
import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.chat.ChatEpithet;
import com.ninuna.losttales.chat.ChatMarkdown;
import com.ninuna.losttales.chat.ChatCommandText;
import com.ninuna.losttales.chat.ChatMentions;
import com.ninuna.losttales.chat.ChatNarrator;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatReactionSummary;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.chat.ChatTranslatedWords;
import com.ninuna.losttales.chat.ChatPresentationMode;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.chat.ChatRolePresentation;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.emoji.ChatEmojiParser;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.chat.server.LostTalesServerBroadcastHook;
import com.ninuna.losttales.chat.share.ChatShowcase;
import com.ninuna.losttales.quest.LostTalesQuestDefinition;
import com.ninuna.losttales.quest.LostTalesQuestCardWords;
import com.ninuna.losttales.compat.lotr.LotrQuestReference;
import com.ninuna.losttales.client.quest.LostTalesClientQuestProgressStore;
import com.ninuna.losttales.client.quest.LostTalesClientQuestDefinitionStore;
import com.ninuna.losttales.chat.share.QuestShareInvite;
import com.ninuna.losttales.client.window.PinnedWindows;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.network.packet.LostTalesChatUpdatePacket;
import com.ninuna.losttales.network.packet.LostTalesChatReactionSyncPacket;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import com.ninuna.losttales.fellowship.sync.FellowshipInvitationNotice;
import com.ninuna.losttales.fellowship.sync.FellowshipInvitationSnapshot;
import com.ninuna.losttales.fellowship.sync.FellowshipStateSnapshot;
import com.ninuna.losttales.client.fellowship.ClientFellowshipMarks;
import com.ninuna.losttales.client.fellowship.ClientFellowshipStateCache;
import com.ninuna.losttales.fellowship.model.FellowshipMark;

public final class LostTalesChatPresentation {
    static final int QUEST_RGB = LostTalesColors.rgb(LostTalesColors.APRICOT);
    private static volatile long lastMessageNanos;
    private static volatile int lastMessageChatLineId;
    private static volatile boolean hasLastMessage;
    private static volatile ConversationPage lastMessagePage;
    private static int nextChatLineId = Integer.MIN_VALUE;
    private static final int MAX_PINGED_LINES =
            LostTalesChatHistoryHooks.MAX_CAPACITY;
    private static final LinkedHashMap<Integer, Set<String>> pingedChatLineIds =
            new LinkedHashMap<Integer, Set<String>>();
    static final String EVERY_VOICE = "*";
    private static final Set<String> EVERY_COPY =
            Collections.singleton(EVERY_VOICE);
    private static final LinkedHashSet<Integer> forwardedChatLineIds =
            new LinkedHashSet<Integer>();
    private static final int[] NO_SHOWCASES = new int[0];
    // Pings inside this window play one sound, so a burst reads as one notification.
    private static final long PING_SOUND_WINDOW_NANOS = 200L * 1000000L;
    private static long lastPingSoundNanos;
    private LostTalesChatPresentation() {}

    public static void receive(LostTalesChatMessagePacket packet) {
        receive(packet, false);
    }

    public static void receive(LostTalesChatMessagePacket packet,
                               boolean replayed) {
        receive(packet, replayed, false);
    }

    private static long serverClockOffsetMillis;

    static long serverNow() {
        return System.currentTimeMillis() + serverClockOffsetMillis;
    }

    static void forgetServerClock() {
        serverClockOffsetMillis = 0L;
    }

    public static void receive(LostTalesChatMessagePacket packet,
                               boolean replayed, boolean beforeArrival) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (packet == null || packet.isMalformed() || minecraft == null
                || minecraft.ingameGUI == null) {
            return;
        }
        if (!replayed && packet.getTimestampMillis() > 0L) {
            serverClockOffsetMillis = packet.getTimestampMillis()
                    - System.currentTimeMillis();
        }
        packet = asTranslatedWords(packet);
        if (packet == null) {
            return;
        }
        if (LostTalesChatMessagePacket.isSystemSender(packet.getSenderId())) {
            packet = packet.withNameColor(
                    LostTalesChatVisualStyle.asideRgb());
        }
        if (ChatMessageIds.isServerId(packet.getMessageId())
                && ClientChatMessages.get(packet.getMessageId()) != null) {
            Integer shown = ClientChatMessageIds.chatLineIdOf(
                    packet.getMessageId());
            if (shown != null && ChatWindowLines.holdsLine(
                    minecraft.ingameGUI.getChatGUI(), shown.intValue())) {
                return;
            }
            ClientChatMessages.forget(packet.getMessageId());
        }
        ChatChannel channel = packet.getChannel();
        if (packet.isAccountLine() && !LostTalesChatMessagePacket
                .isDiscordSender(packet.getSenderId())
                && !LostTalesChatMessagePacket.isSystemSender(
                        packet.getSenderId())) {
            LostTalesCharacterHeadIconRenderer.rememberAccountSkin(
                    minecraft, packet.getSenderId(),
                    packet.getIdentityName());
        }
        if (ChatRolePresentation.showsRoles(channel)) {
            ClientChatAccountRoles.remember(packet.getIdentityName(),
                    packet.getRoles());
        }
        boolean repliedTo = LostTalesConfig.enableChatPings
                && repliesToLocalPlayer(minecraft, packet.getReply());
        Set<String> pingedVoices = repliedTo ? EVERY_COPY
                : LostTalesConfig.enableChatPings ? pingedVoices(packet)
                : Collections.<String>emptySet();
        boolean mentioned = !pingedVoices.isEmpty();
        IChatComponent body = null;
        if (LostTalesChatMessagePacket.isSystemSender(packet.getSenderId())
                && packet.getBodyJson().length() > 0) {
            boolean[] localMentioned = new boolean[1];
            body = serverBody(minecraft, packet, localMentioned);
            if (body != null) {
                mentioned = repliedTo || (LostTalesConfig.enableChatPings
                        && localMentioned[0]);
            }
        }
        ConversationPage page = pageOf(packet);
        // Asking with the conversation's own page would find no window and open a second Faction
        // page.
        ConversationPage row = ConversationPage.row(page);
        if (row != null && !ChatLayout.isOpen(row)) {
            if (ChatLayout.opensByItself(row)) {
                ChatLayout.openReader(page, windowIdOfSelection(), false);
            } else if (!replayed && row.isPlaceConversation()) {
                ChatLayout.reopenConversation(page, windowIdOfSelection());
            }
        } else if (row != null && page.isWhisper() && !replayed
                && ChatLayout.readersOf(page).isEmpty()) {
            ChatLayout.openReader(page, windowIdOfSelection(), false);
        }
        if (page == null) {
            return;
        }
        if (page.isWhisper() && minecraft.thePlayer != null
                && !minecraft.thePlayer.getUniqueID().equals(
                        packet.getSenderId())) {
            ClientChatChannelState.rememberPartnerColor(page,
                    packet.getNameColor());
            ClientChatChannelState.rememberPartnerName(page,
                    packet.getIdentityName());
        }
        if (page.isWhisper()) {
            ClientChatChannelState.rememberPartnerCharacterId(page,
                    packet.getPartnerCharacterId());
        }
        if (replayed) {
            Integer above = ClientChatOlderHistory.anchorFor(minecraft, page,
                    packet.getMessageId());
            if (above != null) {
                printOlder(minecraft, packet, page, above.intValue(), body);
                return;
            }
        }
        int confirmed = replayed ? 0
                : confirmPendingEcho(minecraft, packet, page);
        int chatLineId;
        receivingReplayed = replayed;
        receivingBeforeArrival = (replayed && beforeArrival)
                || !ClientChatChannelState.isAvailable(page);
        try {
            chatLineId = confirmed != 0 ? confirmed
                    : print(minecraft, packet, page, mentioned,
                            body == null ? ChatBodyKind.MESSAGE
                                    : ChatBodyKind.ANSWER, body);
        } finally {
            receivingReplayed = false;
            receivingBeforeArrival = false;
        }
        if (mentioned) {
            markPinged(chatLineId, pingedVoices);
        }
        if (page.isWhisper() && packet.getReply() != null
                && packet.getReply().isForward()
                && !isLocalAccount(packet.getSenderId())) {
            markForwarded(chatLineId);
        }
        if (lineChimes(page, mentioned, isLocalAccount(packet.getSenderId()),
                replayed) && ClientChatChannelState.isAvailable(page)) {
            playPingSound(minecraft, page);
        }
        if (!replayed) {
            askToJoinSharedQuests(minecraft, packet, page);
        }
    }

    private static void askToJoinSharedQuests(Minecraft minecraft,
                                              LostTalesChatMessagePacket packet,
                                              ConversationPage page) {
        if (packet.getChannel() != ChatChannel.FELLOWSHIP
                || isLocalAccount(packet.getSenderId())
                || LostTalesChatMessagePacket.isSystemSender(packet.getSenderId())
                || LostTalesChatMessagePacket.isDiscordSender(packet.getSenderId())
                || packet.getReply().isForward()
                || !ChatMessageIds.isServerId(packet.getMessageId())) {
            return;
        }
        for (ChatShowcase showcase : packet.getShowcases()) {
            if (showcase == null || showcase.getKind() != ChatShareKind.QUEST
                    || !showcase.isQuestJoinable()
                    || !couldJoin(showcase.getQuestReference())) {
                continue;
            }
            IChatComponent line = QuestShareInvite.line(packet.getIdentityName(),
                    LostTalesQuestCardWords.title(showcase.getQuestReference(),
                            showcase.getQuestCard()),
                    packet.getMessageId(), showcase.getTokenIndex());
            boolean addressed = LostTalesConfig.enableChatPings;
            int chatLineId = printServerLine(minecraft, page, line, addressed,
                    packet.getTimestampMillis(), ChatReplyReference.NONE,
                    ChatMessageIds.NONE);
            if (addressed) {
                markPinged(chatLineId);
            }
            if (lineChimes(page, addressed, false, false)
                    && ClientChatChannelState.isAvailable(page)) {
                playPingSound(minecraft, page);
            }
        }
    }

    private static boolean couldJoin(String reference) {
        if (reference == null || LotrQuestReference.isLotrQuest(reference)
                || LostTalesClientQuestProgressStore.isQuestActive(reference)) {
            return false;
        }
        LostTalesQuestDefinition quest =
                LostTalesClientQuestDefinitionStore.getQuest(reference);
        return quest == null
                ? !LostTalesClientQuestProgressStore.isQuestCompleted(reference)
                : quest.mayTakeAgain(
                        LostTalesClientQuestProgressStore.getQuestHistoryEntry(reference));
    }

    static boolean lineChimes(ConversationPage page, boolean addressed, boolean own,
                              boolean replayed) {
        return !own && !replayed && ChatLayout.chimes(page, addressed);
    }

    // Edited lines stay where they are. A conversation that reorders itself around a typo would be
    // worse than the typo.
    public static void applyUpdate(LostTalesChatUpdatePacket packet) {
        if (packet == null || packet.isMalformed()) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.ingameGUI == null) {
            return;
        }
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        Integer chatLineId = ClientChatMessageIds.chatLineIdOf(
                packet.getMessageId());
        if (packet.isRemoved()) {
            ClientChatMessages.forget(packet.getMessageId());
            if (chatLineId != null
                    && ChatWindowLines.removeMessage(chat,
                            chatLineId.intValue())) {
                ChatGroupRuns.forget(chatLineId.intValue());
                LostTalesChatHistoryHooks.refresh(chat);
            }
            return;
        }
        ClientChatMessages.Remembered held =
                ClientChatMessages.get(packet.getMessageId());
        if (held != null) {
            LostTalesChatMessagePacket now = edited(held.packet, packet);
            if (now != null && held.packet.getMessage().equals(now.getMessage())) {
                return;
            }
        }
        boolean quotesChanged = refreshQuotesOf(chat, packet.getMessageId(),
                packet.getMessage());
        ClientChatMessages.Remembered remembered =
                ClientChatMessages.get(packet.getMessageId());
        if (remembered == null || chatLineId == null) {
            if (quotesChanged) {
                LostTalesChatHistoryHooks.refresh(chat);
            }
            return;
        }
        LostTalesChatMessagePacket edited = edited(remembered.packet, packet);
        if (edited == null) {
            return;
        }
        if (!rebuildInPlace(chat, chatLineId.intValue(), remembered, edited,
                true)) {
            if (quotesChanged) {
                LostTalesChatHistoryHooks.refresh(chat);
            }
            return;
        }
        ClientChatMessages.rewrite(packet.getMessageId(), edited);
        Minecraft here = Minecraft.getMinecraft();
        Set<String> voices = !LostTalesConfig.enableChatPings
                ? Collections.<String>emptySet()
                : repliesToLocalPlayer(here, edited.getReply()) ? EVERY_COPY
                : pingedVoices(edited);
        if (!voices.isEmpty()) {
            markPinged(chatLineId.intValue(), voices);
        } else {
            unmarkPinged(chatLineId.intValue());
        }
        LostTalesChatHistoryHooks.refresh(chat);
    }

    static LostTalesChatMessagePacket edited(LostTalesChatMessagePacket line,
                                             LostTalesChatUpdatePacket update) {
        try {
            return asTranslatedWords(line.withMessage(update.getMessage())
                    .withServerBody(update.getBodyJson(),
                            update.getNamedPlayers())
                    .withMentionedRoles(update.getMentionedRoles())
                    .withTyped(update.getTyped()));
        } catch (RuntimeException refused) {
            return null;
        }
    }

    public static void applyReactions(LostTalesChatReactionSyncPacket packet) {
        if (packet == null || packet.isMalformed()) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.ingameGUI == null) {
            return;
        }
        ClientChatMessages.Remembered held =
                ClientChatMessages.get(packet.getMessageId());
        if (held == null) {
            return;
        }
        LostTalesChatMessagePacket updated;
        try {
            updated = held.packet.withReactions(packet.getReactions());
        } catch (RuntimeException refused) {
            return;
        }
        ClientChatMessages.refresh(packet.getMessageId(), updated);
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        Integer chatLineId = ClientChatMessageIds.chatLineIdOf(
                packet.getMessageId());
        if (chatLineId != null && rebuildInPlace(chat, chatLineId.intValue(),
                held, updated, held.edited)) {
            LostTalesChatHistoryHooks.refresh(chat);
        }
    }

    private static boolean rebuildInPlace(GuiNewChat chat, int chatLineId,
                                          ClientChatMessages.Remembered held,
                                          LostTalesChatMessagePacket packet,
                                          boolean edited) {
        boolean grouped = groupable(packet);
        IChatComponent full = build(packet, held.page, held.showcaseIds, false,
                held.kind, held.body == null ? null : held.body.createCopy());
        IChatComponent groupedLine = build(packet, held.page,
                held.showcaseIds, grouped, held.kind,
                held.body == null ? null : held.body.createCopy());
        if (edited) {
            full = markEdited(full);
            groupedLine = markEdited(groupedLine);
        }
        if (!ChatWindowLines.replaceMessage(chat, chatLineId, full)) {
            return false;
        }
        ChatGroupRuns.replaceGroupedLine(chatLineId, groupedLine);
        return true;
    }

    static boolean isReactable(int chatLineId) {
        if (!LostTalesConfig.enableChatEmojis) {
            return false;
        }
        long messageId = ClientChatMessageIds.messageIdOf(chatLineId);
        return ChatMessageIds.isServerId(messageId)
                && ClientChatMessages.get(messageId) != null;
    }

    static String whyNotReactable(int chatLineId) {
        if (isReactable(chatLineId)) {
            return "";
        }
        String unnamed = unnamedReason(chatLineId);
        return unnamed.length() > 0 ? unnamed : StatCollector.translateToLocal(
                LostTalesConfig.enableChatEmojis
                        ? "gui.losttales.chat.message.not_held"
                        : "gui.losttales.chat.message.emoji_off");
    }

    static String whyNotForwardable(int chatLineId) {
        String unnamed = unnamedReason(chatLineId);
        if (unnamed.length() > 0) {
            return unnamed;
        }
        ConversationPage page = ClientChatChannelViews.pageOf(chatLineId);
        if (page != null && page.getChannel() == ChatChannel.SERVER_LOG) {
            return StatCollector.translateToLocal(
                    "gui.losttales.chat.message.console_stays");
        }
        ClientChatMessages.Remembered held = ClientChatMessages.get(
                ClientChatMessageIds.messageIdOf(chatLineId));
        if (held != null && LostTalesChatMessagePacket.isSystemSender(
                held.packet.getSenderId())) {
            return StatCollector.translateToLocal(
                    "gui.losttales.chat.message.not_forwardable");
        }
        return "";
    }

    static boolean isSystemLine(int chatLineId) {
        ChatGroupRuns.Entry entry = chatLineId == 0 ? null
                : ChatGroupRuns.of(chatLineId);
        return entry != null
                && LostTalesChatMessagePacket.isSystemSender(entry.senderId);
    }

    static String whyNotRepliable(int chatLineId) {
        return isRepliable(chatLineId) ? "" : StatCollector.translateToLocal(
                "gui.losttales.chat.input.hint.read_only");
    }

    static String unnamedReason(int chatLineId) {
        if (ChatMessageIds.isServerId(ClientChatMessageIds.messageIdOf(chatLineId))) {
            return "";
        }
        return StatCollector.translateToLocal(
                ClientChatPendingEchoes.isPending(chatLineId)
                        ? "gui.losttales.chat.message.sending"
                        : "gui.losttales.chat.message.local_only");
    }

    private static boolean refreshQuotesOf(GuiNewChat chat, long messageId,
                                           String newText) {
        boolean changed = false;
        List<Long> replies = ClientChatMessages.replyingTo(messageId);
        for (int index = 0; index < replies.size(); index++) {
            long replyId = replies.get(index).longValue();
            ClientChatMessages.Remembered entry =
                    ClientChatMessages.get(replyId);
            Integer lineId = ClientChatMessageIds.chatLineIdOf(replyId);
            if (entry == null || lineId == null) {
                continue;
            }
            LostTalesChatMessagePacket updated;
            try {
                ChatReplyReference old = entry.packet.getReply();
                if (old.isForward()) {
                    continue;
                }
                updated = entry.packet.withReply(ChatReplyReference.of(
                        messageId, old.getAuthor(), newText,
                        old.getAuthorColor()).withHeadOf(old)
                        .asAction(old.isAction()).asUnseen(old.isUnseen()));
            } catch (RuntimeException refused) {
                continue;
            }
            IChatComponent full = build(updated, entry.page,
                    entry.showcaseIds, false);
            IChatComponent groupedLine = build(updated, entry.page,
                    entry.showcaseIds, false);
            if (entry.edited) {
                full = markEdited(full);
                groupedLine = markEdited(groupedLine);
            }
            if (!ChatWindowLines.replaceMessage(chat, lineId.intValue(),
                    full)) {
                continue;
            }
            ChatGroupRuns.replaceGroupedLine(lineId.intValue(), groupedLine);
            ClientChatMessages.refresh(replyId, updated);
            changed = true;
        }
        return changed;
    }

    private static IChatComponent markEdited(IChatComponent line) {
        int color = LostTalesChatVisualStyle.asideRgb();
        ChatComponentText mark = text(
                StatCollector.translateToLocal("gui.losttales.chat.edited"),
                nearestFormatting(color), false);
        mark.getChatStyle().setItalic(Boolean.TRUE);
        return insertBeforeReactions(line, mark);
    }

    private static IChatComponent insertBeforeReactions(IChatComponent line,
                                                        IChatComponent part) {
        List<?> siblings = line.getSiblings();
        for (int index = 0; siblings != null && index < siblings.size(); index++) {
            Object value = siblings.get(index);
            if (value instanceof IChatComponent
                    && ChatLayoutMarker.isRowBreak((IChatComponent)value)) {
                part.getChatStyle().setParentStyle(line.getChatStyle());
                @SuppressWarnings("unchecked")
                List<Object> mutable = (List<Object>)siblings;
                mutable.add(index, part);
                return line;
            }
        }
        return line.appendSibling(part);
    }

    private static int print(Minecraft minecraft,
                             LostTalesChatMessagePacket packet, ConversationPage page,
                             boolean mentioned) {
        return print(minecraft, packet, page, mentioned,
                ChatBodyKind.MESSAGE);
    }

    private static int print(Minecraft minecraft,
                             LostTalesChatMessagePacket packet, ConversationPage page,
                             boolean mentioned, ChatBodyKind kind) {
        return print(minecraft, packet, page, mentioned, kind, null);
    }

    // Each form is built on a copy, since one component under two roots would share one style.
    private static int print(Minecraft minecraft,
                             LostTalesChatMessagePacket packet, ConversationPage page,
                             boolean mentioned, ChatBodyKind kind,
                             IChatComponent body) {
        int chatLineId = allocateChatLineId();
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        int[] showcaseIds = decodeShowcases(packet);
        chat.printChatMessageWithOptionalDeletion(
                build(packet, page, showcaseIds, false, kind, body),
                chatLineId);
        if (receivingBeforeArrival) {
            ageOutOfFeed(minecraft, chat, chatLineId);
        }
        rememberPrinted(chatLineId, packet, page, showcaseIds, kind,
                body == null ? null : body.createCopy(), mentioned);
        return chatLineId;
    }

    private static void printOlder(Minecraft minecraft,
                                   LostTalesChatMessagePacket packet, ConversationPage page,
                                   int aboveChatLineId, IChatComponent body) {
        ChatBodyKind kind = body == null ? ChatBodyKind.MESSAGE
                : ChatBodyKind.ANSWER;
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        List<ChatLine> messages = ChatWindowLines.messageHistory(chat);
        List<ChatLine> drawn;
        try {
            drawn = LostTalesChatOverlayRenderer.getDrawnLines(chat);
        } catch (IllegalAccessException unavailable) {
            drawn = null;
        }
        if (messages == null || drawn == null
                || messages.size() + 1 >= LostTalesChatHistoryHooks.capacity()) {
            return;
        }
        int anchorIndex = -1;
        for (int index = 0; index < messages.size(); index++) {
            ChatLine line = messages.get(index);
            if (line != null && line.getChatLineID() == aboveChatLineId) {
                anchorIndex = index;
                break;
            }
        }
        int anchorRowEnd = -1;
        for (int index = drawn.size() - 1; index >= 0; index--) {
            ChatLine row = drawn.get(index);
            if (row != null && row.getChatLineID() == aboveChatLineId) {
                anchorRowEnd = index;
                break;
            }
        }
        if (anchorIndex < 0 || anchorRowEnd < 0) {
            return;
        }
        int age = messages.get(anchorIndex).getUpdatedCounter();
        int chatLineId = allocateChatLineId();
        int[] showcaseIds = decodeShowcases(packet);
        int messagesBefore = messages.size();
        chat.printChatMessageWithOptionalDeletion(
                build(packet, page, showcaseIds, false, kind, body),
                chatLineId);
        if (messages.size() != messagesBefore + 1 || messages.get(0) == null
                || messages.get(0).getChatLineID() != chatLineId) {
            ChatWindowLines.noteMutated();
            return;
        }
        ChatLine added = messages.remove(0);
        messages.add(anchorIndex + 1, new ChatLine(age, added.func_151461_a(),
                chatLineId));
        List<ChatLine> rows = new ArrayList<ChatLine>();
        while (!drawn.isEmpty() && drawn.get(0) != null
                && drawn.get(0).getChatLineID() == chatLineId) {
            rows.add(drawn.remove(0));
        }
        int insertAt = anchorRowEnd + 1;
        for (int index = 0; index < rows.size(); index++) {
            drawn.add(insertAt + index, new ChatLine(age,
                    rows.get(index).func_151461_a(), chatLineId));
        }
        ChatWindowLines.noteMutated();
        rememberRun(chatLineId, page, packet,
                build(packet, page, showcaseIds, groupable(packet),
                        kind, body == null ? null : body.createCopy()));
        ClientChatMessageIds.remember(chatLineId, packet.getMessageId());
        ClientChatMessages.remember(packet, page, showcaseIds, kind,
                body == null ? null : body.createCopy());
        ClientChatChannelViews.recordBackfilled(chatLineId, page);
        ClientChatChannelViews.recordTime(chatLineId, packet.getTimestampMillis());
    }

    private static void rememberPrinted(int chatLineId,
                                        LostTalesChatMessagePacket packet,
                                        ConversationPage page, int[] showcaseIds,
                                        ChatBodyKind kind,
                                        IChatComponent groupedBody,
                                        boolean mentioned) {
        IChatComponent keptBody = groupedBody == null ? null
                : groupedBody.createCopy();
        rememberRun(chatLineId, page, packet,
                build(packet, page, showcaseIds, groupable(packet), kind,
                        groupedBody));
        ClientChatMessageIds.remember(chatLineId, packet.getMessageId());
        ClientChatMessages.remember(packet, page, showcaseIds, kind, keptBody);
        noteLinePrinted(chatLineId, page, mentioned,
                packet.getTimestampMillis());
    }

    static boolean groupable(LostTalesChatMessagePacket packet) {
        return !packet.getReply().exists();
    }

    private static boolean narrated(LostTalesChatMessagePacket packet) {
        return packet.isNarrator()
                || (packet.isAction() && !packet.getReply().isForward());
    }

    private static void rememberRun(int chatLineId, ConversationPage page,
                                    LostTalesChatMessagePacket packet,
                                    IChatComponent groupedLine) {
        boolean narrated = narrated(packet);
        ChatGroupRuns.remember(chatLineId, page,
                narrated ? ChatGroupRuns.NARRATOR_VOICE : packet.getSenderId(),
                narrated ? ChatNarrator.NAME : packet.getIdentityName(),
                !narrated && packet.isAccountLine(),
                packet.getTimestampMillis(), groupable(packet), groupedLine);
    }

    private static LostTalesChatMessagePacket signedPacket(
            Minecraft minecraft, ConversationPage page, String message,
            List<ChatShowcase> showcases, ChatReplyReference reply,
            long messageId, long timestampMillis) {
        ClientChatSignature.Signature signature = ClientChatSignature.of(page);
        LostTalesChatMessagePacket packet = new LostTalesChatMessagePacket(
                page.getChannel(), minecraft.thePlayer.getUniqueID(),
                signature.identityName, signature.accountName, "",
                LostTalesColors.rgb(LostTalesColors.HUD_LABEL),
                signature.nameColor,
                message, timestampMillis, signature.skinId,
                showcases, "", page.isWhisper() ? page.getPartner() : "",
                signature.roles, signature.accountLine, messageId, reply,
                page.isWhisper() && !page.isNpc()
                        ? page.getPartnerIdentity() : "", 0L,
                ClientChatPresence.speakerOf(page).getCharacterId());
        if (signature.accountLine) {
            LostTalesCharacterHeadIconRenderer.rememberAccountSkin(
                    minecraft, packet.getSenderId(),
                    signature.accountName);
        }
        return packet;
    }

    public static boolean echoToNpc(ConversationPage page, String message,
                                    List<ChatShowcase> showcases,
                                    ChatReplyReference reply) {
        return echoToNpc(page, message, showcases, reply, false);
    }

    public static boolean echoToNpc(ConversationPage page, String message,
                                    List<ChatShowcase> showcases,
                                    ChatReplyReference reply,
                                    boolean action) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (page == null || !page.isNpc() || message == null
                || !ChatMessageValidator.isValid(message)
                || minecraft == null || minecraft.ingameGUI == null
                || minecraft.thePlayer == null) {
            return false;
        }
        LostTalesChatMessagePacket packet = signedPacket(minecraft, page,
                message, showcases, reply, ClientChatMessageIds.nextLocal(),
                System.currentTimeMillis()).withAction(action);
        if (ChatLayout.openTab(page, windowIdOfSelection()) == null) {
            return false;
        }
        boolean mentioned = LostTalesConfig.enableChatPings
                && ChatMentions.mentionsAny(message, localMentionNames(minecraft));
        int chatLineId = print(minecraft, packet, page, mentioned);
        if (mentioned) {
            markPinged(chatLineId);
        }
        return true;
    }

    public static long echoPending(ConversationPage page, String message,
                                   List<ChatShowcase> showcases,
                                   ChatReplyReference reply,
                                   boolean action) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (page == null || page.isNpc() || message == null
                || !ChatMessageValidator.isValid(message)
                || minecraft == null || minecraft.ingameGUI == null
                || minecraft.thePlayer == null
                || ChatWindowLines.messageHistory(
                        minecraft.ingameGUI.getChatGUI()) == null) {
            return 0L;
        }
        LostTalesChatMessagePacket packet = signedPacket(minecraft, page,
                message, showcases, reply, ClientChatMessageIds.nextLocal(),
                serverNow()).withAction(action)
                .withSpeechRange(ChatSpeechRanges.of(page));
        long nonce = ClientChatPendingEchoes.nextNonce();
        int chatLineId = print(minecraft, packet, page, false);
        ClientChatPendingEchoes.remember(nonce, chatLineId, packet, page,
                decodeShowcases(packet), System.currentTimeMillis());
        return nonce;
    }

    private static int confirmPendingEcho(Minecraft minecraft,
                                          LostTalesChatMessagePacket packet,
                                          ConversationPage page) {
        if (packet.getEchoNonce() == 0L || minecraft.thePlayer == null
                || !minecraft.thePlayer.getUniqueID().equals(
                        packet.getSenderId())) {
            return 0;
        }
        ClientChatPendingEchoes.Pending pending =
                ClientChatPendingEchoes.take(packet.getEchoNonce());
        if (pending == null) {
            return 0;
        }
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        int chatLineId = pending.chatLineId;
        int[] showcaseIds = decodeShowcases(packet);
        if (!ChatWindowLines.replaceMessage(chat, chatLineId,
                build(packet, page, showcaseIds, false))) {
            ChatWindowLines.removeMessage(chat, chatLineId);
            ChatGroupRuns.forget(chatLineId);
            LostTalesChatHistoryHooks.refresh(chat);
            return 0;
        }
        rememberRun(chatLineId, page, packet,
                build(packet, page, showcaseIds, groupable(packet)));
        ClientChatMessageIds.remember(chatLineId, packet.getMessageId());
        ClientChatMessages.remember(packet, page, showcaseIds);
        ClientChatChannelViews.recordTime(chatLineId,
                packet.getTimestampMillis());
        ClientChatChannelViews.noteOwnLine(page, chatLineId,
                packet.getMessageId());
        LostTalesChatHistoryHooks.refresh(chat);
        return chatLineId;
    }

    public static void expirePendingEchoes() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.ingameGUI == null) {
            return;
        }
        List<ClientChatPendingEchoes.Pending> gone =
                ClientChatPendingEchoes.expired(System.currentTimeMillis());
        if (gone.isEmpty()) {
            return;
        }
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        boolean changed = false;
        for (ClientChatPendingEchoes.Pending pending : gone) {
            IChatComponent line = markUndelivered(build(pending.packet,
                    pending.page, pending.showcaseIds, false));
            if (ChatWindowLines.replaceMessage(chat, pending.chatLineId,
                    line)) {
                ChatGroupRuns.replaceGroupedLine(pending.chatLineId,
                        markUndelivered(build(pending.packet, pending.page,
                                pending.showcaseIds, true)));
                changed = true;
            }
        }
        if (changed) {
            LostTalesChatHistoryHooks.refresh(chat);
        }
    }

    private static IChatComponent markUndelivered(IChatComponent line) {
        int color = LostTalesColors.rgb(LostTalesColors.CRIMSON);
        ChatComponentText mark = text(
                StatCollector.translateToLocal(
                        "gui.losttales.chat.undelivered"),
                nearestFormatting(color), false);
        mark.getChatStyle().setItalic(Boolean.TRUE);
        return line.appendSibling(mark);
    }

    static String windowIdOfSelection() {
        Window window = WindowLayout.windowOf(
                ClientChatChannelState.getSelected());
        return window == null ? null : window.getId();
    }

    private static void playPingSound(Minecraft minecraft, ConversationPage page) {
        if (ClientChatPresence.holdsCues(page)) {
            return;
        }
        String sound = LostTalesConfig.chatPingSound == null
                ? "" : LostTalesConfig.chatPingSound.trim();
        if (sound.length() == 0 || minecraft.getSoundHandler() == null) {
            return;
        }
        long now = System.nanoTime();
        if (lastPingSoundNanos != 0L
                && now - lastPingSoundNanos < PING_SOUND_WINDOW_NANOS) {
            return;
        }
        lastPingSoundNanos = now;
        minecraft.getSoundHandler().playSound(
                new LostTalesChatPingSound(new ResourceLocation(sound)));
    }

    private static boolean receivingReplayed;

    private static boolean receivingBeforeArrival;

    private static void ageOutOfFeed(Minecraft minecraft, GuiNewChat chat,
                                     int chatLineId) {
        int aged = minecraft.ingameGUI.getUpdateCounter()
                - ChatFeedPlacement.MOST_TICKS;
        restampHead(ChatWindowLines.messageHistory(chat), chatLineId, aged);
        List<ChatLine> drawn;
        try {
            drawn = LostTalesChatOverlayRenderer.getDrawnLines(chat);
        } catch (IllegalAccessException unavailable) {
            drawn = null;
        }
        restampHead(drawn, chatLineId, aged);
        ChatWindowLines.noteMutated();
    }

    private static void restampHead(List<ChatLine> lines, int chatLineId,
                                    int updatedCounter) {
        if (lines == null) {
            return;
        }
        for (int index = 0; index < lines.size(); index++) {
            ChatLine line = lines.get(index);
            if (line == null || line.getChatLineID() != chatLineId) {
                return;
            }
            lines.set(index, new ChatLine(updatedCounter,
                    line.func_151461_a(), chatLineId));
        }
    }

    private static void noteLinePrinted(int chatLineId, ConversationPage page,
                                        boolean mentioned,
                                        long timestampMillis) {
        if (!receivingBeforeArrival) {
            lastMessageChatLineId = chatLineId;
            hasLastMessage = true;
            lastMessageNanos = System.nanoTime();
            lastMessagePage = page;
        }
        long serverId = ClientChatMessageIds.messageIdOf(chatLineId);
        ConversationPage typedIn = ClientChatChannelState.getSelected();
        ClientChatChannelViews.record(chatLineId, page,
                WindowLayout.showsPage(WindowLayout.windowOf(typedIn))
                        || PinnedWindows.shows(typedIn)
                        ? null : typedIn, mentioned,
                serverId, timestampMillis, receivingReplayed);
        ClientChatChannelViews.recordTime(chatLineId, timestampMillis);
    }

    private static int[] decodeShowcases(LostTalesChatMessagePacket packet) {
        List<ChatShowcase> showcases = packet.getShowcases();
        if (showcases == null || showcases.isEmpty()) {
            return NO_SHOWCASES;
        }
        int[] ids = new int[ChatShareTokenParser.MAX_TOKENS];
        for (int index = 0; index < ids.length; index++) {
            ids[index] = -1;
        }
        for (ChatShowcase showcase : showcases) {
            if (showcase.getKind() == ChatShareKind.ITEM) {
                ItemStack stack = ChatShowcase.decodeStack(
                        showcase.getStackData());
                if (stack != null) {
                    ids[showcase.getTokenIndex()] =
                            ClientChatShowcaseStore.registerItem(stack);
                }
            } else if (showcase.getKind() == ChatShareKind.MARKER) {
                ids[showcase.getTokenIndex()] =
                        ClientChatShowcaseStore.registerMarker(
                                inOwnMarkColor(packet, showcase));
            } else {
                ids[showcase.getTokenIndex()] =
                        ClientChatShowcaseStore.registerQuest(showcase,
                                packet.getMessageId());
            }
        }
        return ids;
    }

    static LostTalesChatMessagePacket asTranslatedWords(
            LostTalesChatMessagePacket packet) {
        boolean discord = LostTalesChatMessagePacket.isDiscordSender(
                packet.getSenderId());
        if ((!discord && !LostTalesChatMessagePacket.isSystemSender(
                        packet.getSenderId()))
                || packet.getBodyJson().length() == 0) {
            return packet;
        }
        List<ChatNamedPlayer> named = discord ? packet.getNamedPlayers()
                : Collections.<ChatNamedPlayer>emptyList();
        String words = translatedWords(packet.getBodyJson());
        if (words != null) {
            try {
                return packet.withMessage(words).withServerBody("", named);
            } catch (RuntimeException refused) {
                // The translated text would drop a link from the line, so the server's text is
                // kept.
            }
        }
        if (!discord) {
            return packet;
        }
        try {
            return packet.withServerBody("", named);
        } catch (RuntimeException refused) {
            return null;
        }
    }

    private static String translatedWords(String bodyJson) {
        try {
            IChatComponent component = IChatComponent.Serializer.func_150699_a(
                    bodyJson);
            if (!ChatTranslatedWords.isWordsComponent(component)) {
                return null;
            }
            String words = component.getUnformattedText();
            return ChatMessageValidator.isValid(words) ? words : null;
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    private static ChatShowcase inOwnMarkColor(LostTalesChatMessagePacket packet,
                                               ChatShowcase showcase) {
        if (packet.getChannel() != ChatChannel.FELLOWSHIP
                || !showcase.getMarkerId().startsWith(
                        FellowshipMark.MARKER_ID_PREFIX)) {
            return showcase;
        }
        String tint = ClientFellowshipMarks.markTint(
                ChatFellowship.idOf(packet.getScopeValue()));
        return tint == null ? showcase : ChatShowcase.marker(
                showcase.getTokenIndex(), showcase.getMarkerId(),
                showcase.getMarkerName(), showcase.getMarkerIcon(), tint,
                showcase.getMarkerDimension(), showcase.getMarkerX(),
                showcase.getMarkerZ());
    }

    static Set<String> pingedVoices(LostTalesChatMessagePacket packet) {
        if (packet.getReply().isForward()) {
            return Collections.emptySet();
        }
        Set<String> voices = new LinkedHashSet<String>();
        for (ChatNamedPlayer named : packet.getNamedPlayers()) {
            if (isLocalIdentity(named, packet.getChannel())) {
                voices.add(named.getCharacterId() == null
                        || packet.getChannel() == null
                        || packet.getChannel().getPresentation()
                                == ChatPresentationMode.OUT_OF_CHARACTER
                        ? EVERY_VOICE
                        : ConversationPage.ownerKeyOf(named.getCharacterId()));
            }
        }
        for (ChatAccountRole role : ClientChatChannelState.localRoles()) {
            if (packet.getMentionedRoles().contains(role.getId())) {
                voices.add(EVERY_VOICE);
            }
        }
        return voices.contains(EVERY_VOICE) ? EVERY_COPY : voices;
    }

    private static boolean repliesToLocalPlayer(Minecraft minecraft,
                                                ChatReplyReference reply) {
        return minecraft != null && minecraft.thePlayer != null
                && repliesTo(reply, minecraft.thePlayer.getUniqueID());
    }

    static boolean repliesTo(ChatReplyReference reply, UUID player) {
        if (reply == null || !reply.exists() || reply.isForward()
                || player == null) {
            return false;
        }
        UUID quoted = reply.getSenderId();
        if (quoted == null && reply.isAnchored()) {
            ClientChatMessages.Remembered held =
                    ClientChatMessages.get(reply.getMessageId());
            quoted = held == null ? null : held.packet.getSenderId();
        }
        return player.equals(quoted);
    }

    private static int hoveredChatLineId;

    static void setHoveredLine(int chatLineId) {
        hoveredChatLineId = chatLineId;
    }

    static boolean isRepliable(int chatLineId) {
        return chatLineId != 0
                && ClientChatChannelState.canSend(
                        ClientChatChannelViews.pageOf(chatLineId));
    }

    static String quoteAuthorFor(String signedName) {
        return signedName != null && signedName.trim().length() > 0
                ? signedName.trim()
                : StatCollector.translateToLocal(
                        "chat.losttales.reply.unnamed");
    }

    static ChatHeadMarker.Data headOfLine(int chatLineId) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (chatLineId == 0 || minecraft == null
                || minecraft.ingameGUI == null) {
            return null;
        }
        List<ChatLine> messages = ChatWindowLines.messageHistory(
                minecraft.ingameGUI.getChatGUI());
        if (messages == null) {
            return null;
        }
        for (int index = 0; index < messages.size(); index++) {
            ChatLine message = messages.get(index);
            if (message != null && message.getChatLineID() == chatLineId) {
                return ChatHeadMarker.of(message.func_151461_a());
            }
        }
        return null;
    }

    static boolean isHoveredLine(int chatLineId) {
        return hoveredChatLineId != 0 && chatLineId == hoveredChatLineId;
    }

    private static IChatComponent hoveredComponent;
    private static IChatComponent hoveredLine;
    private static int hoveredIndex = -1;

    static void setHoveredComponent(IChatComponent line, int index,
                                    IChatComponent component) {
        hoveredLine = component == null ? null : line;
        hoveredIndex = component == null ? -1 : index;
        hoveredComponent = component;
    }

    static IChatComponent hoveredComponent() {
        return hoveredComponent;
    }

    static boolean isHoveredRun(IChatComponent line, int index) {
        return line != null && line == hoveredLine && index == hoveredIndex;
    }

    static boolean isHoveredLineRow(IChatComponent line) {
        return line != null && line == hoveredLine;
    }

    private static IChatComponent hoveredSenderRow;

    static void setHoveredSenderRow(IChatComponent row) {
        hoveredSenderRow = row;
    }

    static boolean isHoveredSenderRow(IChatComponent line) {
        return line != null && line == hoveredSenderRow;
    }

    private static final Map<Integer, HoverFade> HOVER_FADES =
            new HashMap<Integer, HoverFade>();
    private static final Map<String, HoverFade> CHIP_FADES =
            new HashMap<String, HoverFade>();
    private static long frameIndex;
    private static long frameNanos;
    private static double frameElapsedSeconds;

    private static final class HoverFade {
        float value;
        long frame;
    }

    static void beginFrame() {
        long now = System.nanoTime();
        frameElapsedSeconds = frameNanos == 0L ? 0.0D
                : Math.min(0.25D, (now - frameNanos) / 1.0E9D);
        frameNanos = now;
        frameIndex++;
        ChatLineHover.advance(hoveredChatLineId, now);
        Iterator<HoverFade> stale = HOVER_FADES.values().iterator();
        while (stale.hasNext()) {
            if (stale.next().frame < frameIndex - 1) {
                stale.remove();
            }
        }
        Iterator<HoverFade> staleChips = CHIP_FADES.values().iterator();
        while (staleChips.hasNext()) {
            if (staleChips.next().frame < frameIndex - 1) {
                staleChips.remove();
            }
        }
    }

    static float lineHoverFade(int chatLineId, boolean hovered) {
        if (chatLineId == 0 || !Motions.enabled()) {
            return hovered ? 1.0F : 0.0F;
        }
        Integer key = Integer.valueOf(chatLineId);
        HoverFade fade = HOVER_FADES.get(key);
        if (fade == null) {
            if (!hovered) {
                return 0.0F;
            }
            fade = new HoverFade();
            HOVER_FADES.put(key, fade);
        }
        if (fade.frame != frameIndex) {
            fade.frame = frameIndex;
            fade.value = WindowStyle.hoverFade(fade.value,
                    hovered, frameElapsedSeconds);
        }
        if (fade.value <= 0.0F && !hovered) {
            HOVER_FADES.remove(key);
            return 0.0F;
        }
        return fade.value;
    }

    static float chipHoverFade(ChatReactionMarker.Data chip,
                               boolean hovered) {
        if (chip == null) {
            return hovered ? 1.0F : 0.0F;
        }
        return chipFade(chip.messageId + ":" + chip.key, hovered);
    }

    static float addButtonHoverFade(long messageId, boolean hovered) {
        return chipFade(messageId + ":+", hovered);
    }

    static float backdropHoverFade(int chatLineId, String element,
                                   boolean hovered) {
        return chipFade("backdrop:" + chatLineId + ":" + element, hovered);
    }

    private static float chipFade(String key, boolean hovered) {
        if (!Motions.enabled()) {
            return hovered ? 1.0F : 0.0F;
        }
        HoverFade fade = CHIP_FADES.get(key);
        if (fade == null) {
            if (!hovered) {
                return 0.0F;
            }
            fade = new HoverFade();
            CHIP_FADES.put(key, fade);
        }
        if (fade.frame != frameIndex) {
            fade.frame = frameIndex;
            fade.value = WindowStyle.hoverFade(fade.value,
                    hovered, frameElapsedSeconds);
        }
        if (fade.value <= 0.0F && !hovered) {
            CHIP_FADES.remove(key);
            return 0.0F;
        }
        return fade.value;
    }

    private static final long FLASH_NANOS = 1200L * 1000000L;
    private static int flashedChatLineId;
    private static long flashedNanos;

    static void flashLine(int chatLineId) {
        flashedChatLineId = chatLineId;
        flashedNanos = System.nanoTime();
    }

    static float flashStrength(int chatLineId) {
        if (flashedNanos == 0L || chatLineId != flashedChatLineId) {
            return 0.0F;
        }
        long elapsed = System.nanoTime() - flashedNanos;
        if (elapsed < 0L || elapsed >= FLASH_NANOS) {
            return 0.0F;
        }
        if (!Motions.enabled()) {
            return 1.0F;
        }
        return 1.0F - elapsed / (float)FLASH_NANOS;
    }

    static void markPinged(int chatLineId) {
        markPinged(chatLineId, EVERY_COPY);
    }

    static void markPinged(int chatLineId, Set<String> voices) {
        Set<String> kept = Collections.unmodifiableSet(
                new LinkedHashSet<String>(voices));
        if (kept.equals(pingedChatLineIds.put(Integer.valueOf(chatLineId), kept))) {
            return;
        }
        while (pingedChatLineIds.size() > MAX_PINGED_LINES) {
            Iterator<Integer> iterator = pingedChatLineIds.keySet().iterator();
            iterator.next();
            iterator.remove();
        }
        ClientChatChannelViews.invalidateCache();
        ChatWindowLines.noteMutated();
    }

    static void unmarkPinged(int chatLineId) {
        if (pingedChatLineIds.remove(Integer.valueOf(chatLineId)) != null) {
            ClientChatChannelViews.invalidateCache();
            ChatWindowLines.noteMutated();
        }
    }

    static boolean isPingedLine(int chatLineId) {
        return pingedChatLineIds.containsKey(Integer.valueOf(chatLineId));
    }

    static boolean isPingedIn(int chatLineId, ConversationPage view) {
        Set<String> voices = pingedChatLineIds.get(Integer.valueOf(chatLineId));
        if (voices == null) {
            return false;
        }
        if (voices.contains(EVERY_VOICE) || view == null) {
            return true;
        }
        ClientChatIdentities.Identity voice = ClientChatIdentities.viewing(view);
        return voices.contains(ConversationPage.ownerKeyOf(
                voice == null ? null : voice.characterId));
    }

    static List<Integer> pingedLines() {
        return new ArrayList<Integer>(pingedChatLineIds.keySet());
    }

    private static void markForwarded(int chatLineId) {
        if (!forwardedChatLineIds.add(Integer.valueOf(chatLineId))) {
            return;
        }
        while (forwardedChatLineIds.size() > MAX_PINGED_LINES) {
            Iterator<Integer> iterator = forwardedChatLineIds.iterator();
            iterator.next();
            iterator.remove();
        }
    }

    static List<Integer> forwardedLines() {
        return new ArrayList<Integer>(forwardedChatLineIds);
    }

    static long getLastMessageNanos() {
        return lastMessageNanos;
    }

    static boolean isLastMessage(int chatLineId) {
        return hasLastMessage && chatLineId == lastMessageChatLineId;
    }

    static ConversationPage getLastMessagePage() {
        return lastMessagePage;
    }

    public static void onVanillaHistoryCleared() {
        ClientChatChannelViews.forgetLines();
        lastMessageChatLineId = 0;
        hasLastMessage = false;
        lastMessagePage = null;
        pingedChatLineIds.clear();
        forwardedChatLineIds.clear();
        flashedChatLineId = 0;
        flashedNanos = 0L;
        hoveredChatLineId = 0;
        hoveredComponent = null;
        hoveredLine = null;
        hoveredSenderRow = null;
        hoveredIndex = -1;
        pendingJumpChatLineId = 0;
        lastCommandEchoPage = null;
        lastCommandEchoLineId = 0;
        lastCommandEcho = null;
        HOVER_FADES.clear();
        CHIP_FADES.clear();
        ChatLineHover.clear();
        ChatSpoilerMarker.clear();
        ChatFoldMarker.clear();
    }

    public static void clear() {
        lastMessageNanos = 0L;
        lastMessageChatLineId = 0;
        hasLastMessage = false;
        lastMessagePage = null;
        nextChatLineId = Integer.MIN_VALUE;
        pingedChatLineIds.clear();
        forwardedChatLineIds.clear();
        lastPingSoundNanos = 0L;
        flashedChatLineId = 0;
        flashedNanos = 0L;
        hoveredChatLineId = 0;
        hoveredComponent = null;
        hoveredLine = null;
        hoveredSenderRow = null;
        hoveredIndex = -1;
        pendingJumpChatLineId = 0;
        lastCommandEchoPage = null;
        lastCommandEchoLineId = 0;
        lastCommandEcho = null;
        commandAnswered = false;
        ANSWERED_COMMANDS.clear();
        HOVER_FADES.clear();
        CHIP_FADES.clear();
        ChatLineHover.clear();
        frameNanos = 0L;
        commandPage = null;
        commandUntilMillis = 0L;
        ChatSpoilerMarker.clear();
        ChatFoldMarker.clear();
    }

    private static int allocateChatLineId() {
        int allocated = nextChatLineId;
        nextChatLineId = nextChatLineId == -1
                ? Integer.MIN_VALUE : nextChatLineId + 1;
        return allocated;
    }

    private static ConversationPage pageOf(LostTalesChatMessagePacket packet) {
        ConversationPage filed = fileUnder(packet);
        ClientChatContextHistory.remember(filed, packet.getMessageId());
        return filed;
    }

    static ConversationPage fileUnder(LostTalesChatMessagePacket packet) {
        if (LostTalesChatMessagePacket.isSystemSender(packet.getSenderId())
                && packet.getPageId().length() > 0) {
            ConversationPage stated = ConversationPage.fromId(packet.getPageId());
            if (stated != null) {
                return stated;
            }
        }
        if (packet.getChannel() == ChatChannel.WHISPER) {
            return ConversationPage.whisper(packet.getPartner(),
                    packet.getPartnerIdentity(),
                    ConversationPage.ownerKeyOf(packet.getOwnCharacterId()));
        }
        return ConversationPage.of(packet.getChannel(), packet.getScopeValue());
    }

    static IChatComponent build(LostTalesChatMessagePacket packet,
                                ConversationPage page, int[] showcaseIds,
                                boolean grouped) {
        return build(packet, page, showcaseIds, grouped,
                ChatBodyKind.MESSAGE);
    }

    static IChatComponent build(LostTalesChatMessagePacket packet,
                                ConversationPage page, int[] showcaseIds,
                                boolean grouped, ChatBodyKind kind) {
        return build(packet, page, showcaseIds, grouped, kind, null);
    }

    static IChatComponent build(LostTalesChatMessagePacket packet,
                                ConversationPage page, int[] showcaseIds,
                                boolean grouped, ChatBodyKind kind,
                                IChatComponent body) {
        IChatComponent line = buildLine(packet, page, showcaseIds, grouped,
                kind, body);
        appendReactions(line, packet);
        return line;
    }

    private static void appendReactions(IChatComponent root,
                                        LostTalesChatMessagePacket packet) {
        ChatReactionSummary reactions = packet.getReactions();
        if (reactions.isEmpty()
                || !ChatMessageIds.isServerId(packet.getMessageId())) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        FontRenderer font = minecraft == null ? null : minecraft.fontRenderer;
        root.appendSibling(ChatLayoutMarker.rowBreak());
        boolean first = true;
        for (ChatReactionSummary.Reaction reaction : reactions.getReactions()) {
            if (!first) {
                root.appendSibling(ChatSpacerMarker.of(
                        ChatReactionMarker.BETWEEN));
            }
            first = false;
            root.appendSibling(ChatReactionMarker.create(reaction.emoji,
                    reaction.count, reaction.mineAs, packet.getMessageId(),
                    ChatReactionMarker.countWidth(font, reaction.count)));
        }
        root.appendSibling(ChatSpacerMarker.of(ChatReactionMarker.BETWEEN));
        root.appendSibling(ChatReactionMarker.addButton(
                packet.getMessageId()));
    }

    private static IChatComponent buildLine(LostTalesChatMessagePacket packet,
                                            ConversationPage page, int[] showcaseIds,
                                            boolean grouped, ChatBodyKind kind,
                                            IChatComponent body) {
        ChatChannel channel = packet.getChannel();
        ChatComponentText root = new ChatComponentText("");
        ConversationPage named = page == null ? pageOf(packet) : page;
        boolean action = packet.isAction() && kind.parsesBody()
                && !packet.getReply().isForward();
        if (grouped) {
            root.appendSibling(ChatLayoutMarker.anchor());
            if (action) {
                appendActionBody(root, packet, showcaseIds, channel);
            } else {
                appendBody(root, packet, showcaseIds, channel, kind, body);
            }
            return root;
        }
        if (packet.getReply().exists()) {
            appendReplyQuote(root, packet.getReply());
            root.appendSibling(ChatLayoutMarker.lineBreak());
        }
        appendChannelPrefix(root, named, channel == ChatChannel.FACTION
                ? packet.getNameColor()
                : ClientChatChannelState.displayColor(named));
        root.appendSibling(ChatLayoutMarker.anchor());
        if (action && !packet.isAccountLine()) {
            appendNarratorHeader(root, packet);
            appendActionBody(root, packet, showcaseIds, channel);
            return root;
        }

        String whisper = senderSuggestion(packet);
        root.appendSibling(reply(text("<", nearestFormatting(
                packet.getNameColor()), false), whisper));
        ChatComponentText marker = text("  ",
                EnumChatFormatting.WHITE, true);
        marker.setChatStyle(marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        ChatHeadMarker.encode(packet.getSenderId(),
                                packet.isAccountLine(),
                                packet.getIdentityCharacterId(),
                                packet.getSkinId(), packet.getMessage(),
                                packet.getTitleColor(),
                                packet.getNameColor()))));
        root.appendSibling(marker);

        root.appendSibling(reply(text(shownName(packet),
                nearestFormatting(packet.getNameColor()), false), whisper));
        if (packet.isNotInWorld()) {
            root.appendSibling(ChatWorldMark.run());
        }
        if (packet.getTitle().length() > 0) {
            // Follows LOTR's NPC naming, "Name, the Gondor Farmer". A Discord member gets their
            // server, "Name, of The Shire".
            String epithet = epithetOf(packet);
            root.appendSibling(ChatTitleMarker.apply(
                    text(ChatEpithet.titleSuffix(
                            LostTalesChatMessagePacket.isDiscordSender(
                                    packet.getSenderId()), epithet),
                            nearestFormatting(packet.getTitleColor()),
                            false),
                    packet.getTitleColor(), epithet));
        }
        String account = ChatAccountAside.suffix(shownName(packet),
                packet.getAccountName(), !packet.isAccountLine()
                        && !packet.isNarrator()
                        && packet.getIdentityCharacterId() != null);
        if (account.length() > 0) {
            root.appendSibling(ChatAccountMarker.apply(text(account,
                    EnumChatFormatting.GRAY, false)));
        }
        root.appendSibling(ChatSpacerMarker.of(
                ChatInlineIcons.NAME_GAP - 1));
        root.appendSibling(reply(text("> ", nearestFormatting(
                packet.getNameColor()), false), whisper));
        if (action) {
            appendActionBody(root, packet, showcaseIds, channel);
        } else {
            appendBody(root, packet, showcaseIds, channel, kind, body);
        }
        return root;
    }

    private static void appendBody(ChatComponentText root,
                                   LostTalesChatMessagePacket packet,
                                   int[] showcaseIds, ChatChannel channel,
                                   ChatBodyKind kind, IChatComponent body) {
        boolean forwardedAction = kind.parsesBody() && packet.isAction()
                && packet.getReply().isForward();
        if (forwardedAction) {
            root.appendSibling(ChatLayoutMarker.bodyBreak(
                    ChatNarrator.color(), ChatLineMark.ACTION,
                    packet.getDistanceStep()));
        } else {
            root.appendSibling(ChatLayoutMarker.bodyBreak(
                    packet.getNameColor(), kind == ChatBodyKind.COMMAND
                            ? ChatLineMark.COMMAND : ChatLineMark.SAID,
                    packet.getDistanceStep()));
        }
        int bodyStart = root.getSiblings().size();
        if (kind.parsesBody()) {
            if (forwardedAction) {
                root.appendSibling(authorRun(packet.getReply()));
                root.appendSibling(text(" ", null, false));
            }
            int wordsStart = root.getSiblings().size();
            buildingNamedPlayers = packet.getNamedPlayers();
            try {
                appendMessageBody(root, packet.getMessage(), showcaseIds,
                        channel);
            } finally {
                buildingNamedPlayers =
                        Collections.<ChatNamedPlayer>emptyList();
            }
            ChatSpoilerMarker.mark(root.getSiblings(), wordsStart,
                    packet.getMessageId());
            if (packet.isNarrator() || forwardedAction
                    || packet.getSpeechRange() == ChatSpeechRange.WHISPER) {
                italicise(root.getSiblings(), bodyStart);
            }
            if (packet.getSpeechRange() == ChatSpeechRange.SHOUT) {
                embolden(root.getSiblings(), wordsStart);
            }
        } else if (kind == ChatBodyKind.ANSWER) {
            root.appendSibling(body != null ? body
                    : text(packet.getMessage(), null, false));
        } else {
            root.appendSibling(codeRun(withoutSlash(packet.getMessage()), true));
        }
    }

    private static String withoutSlash(String command) {
        return command != null && command.startsWith("/")
                ? command.substring(1) : command;
    }

    private static void appendNarratorHeader(ChatComponentText root,
                                             LostTalesChatMessagePacket packet) {
        int parchment = ChatNarrator.color();
        root.appendSibling(ChatColorMarker.apply(text("<",
                nearestFormatting(parchment), false), parchment));
        root.appendSibling(voicedHead(packet));
        root.appendSibling(ChatColorMarker.apply(text(
                ChatNames.narrator(LostTalesWords.LANG),
                nearestFormatting(parchment), false), parchment));
        root.appendSibling(ChatSpacerMarker.of(
                ChatInlineIcons.NAME_GAP - 1));
        root.appendSibling(ChatColorMarker.apply(text("> ",
                nearestFormatting(parchment), false), parchment));
    }

    private static void appendActionBody(ChatComponentText root,
                                         LostTalesChatMessagePacket packet,
                                         int[] showcaseIds,
                                         ChatChannel channel) {
        root.appendSibling(ChatLayoutMarker.bodyBreak(ChatNarrator.color(),
                ChatLineMark.ACTION, packet.getDistanceStep()));
        root.appendSibling(ChatHeadMarker.asAvatar(voicedHead(packet)));
        String whisper = senderSuggestion(packet);
        int sentenceStart = root.getSiblings().size();
        root.appendSibling(reply(text(shownName(packet),
                nearestFormatting(packet.getNameColor()), false), whisper));
        root.appendSibling(ChatLayoutMarker.spanEnd());
        root.appendSibling(text(" ", null, false));
        int wordsStart = root.getSiblings().size();
        buildingNamedPlayers = packet.getNamedPlayers();
        try {
            appendMessageBody(root, packet.getMessage(), showcaseIds, channel);
        } finally {
            buildingNamedPlayers = Collections.<ChatNamedPlayer>emptyList();
        }
        ChatSpoilerMarker.mark(root.getSiblings(), wordsStart,
                packet.getMessageId());
        italicise(root.getSiblings(), sentenceStart);
        if (packet.getSpeechRange() == ChatSpeechRange.SHOUT) {
            embolden(root.getSiblings(), wordsStart);
        }
    }

    private static ChatComponentText voicedHead(LostTalesChatMessagePacket packet) {
        ChatComponentText head = text("  ", EnumChatFormatting.WHITE, true);
        head.setChatStyle(head.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        ChatHeadMarker.encodeVoiced(packet.getSenderId(),
                                packet.getIdentityCharacterId(),
                                packet.getSkinId(), packet.getMessage(),
                                packet.getTitleColor(),
                                packet.getNameColor()))));
        return head;
    }

    private static ChatComponentText authorRun(ChatReplyReference quoted) {
        int color = quoted.getAuthorColor();
        if (color < 0) {
            color = LostTalesColors.rgb(LostTalesColors.ROSE_BEIGE);
        }
        return ChatColorMarker.apply(text(ChatNames.sender(LostTalesWords.LANG,
                quoted.getSenderId(), quoted.getSkinId(), quoted.getAuthor()),
                nearestFormatting(color), false), color);
    }

    static String shownName(LostTalesChatMessagePacket packet) {
        return ChatNames.sender(LostTalesWords.LANG, packet.getSenderId(),
                packet.getSkinId(), packet.getIdentityName());
    }

    static String epithetOf(LostTalesChatMessagePacket packet) {
        if (LostTalesChatMessagePacket.isDiscordSender(packet.getSenderId())) {
            return packet.getTitle().trim();
        }
        return ChatEpithet.epithet(
                ClientChatChannelState.factionPeople(packet.getFactionId()),
                ChatEpithet.titleName(packet.getTitle()));
    }

    private static void italicise(List<IChatComponent> parts, int from) {
        for (int index = from; index < parts.size(); index++) {
            IChatComponent part = parts.get(index);
            part.setChatStyle(part.getChatStyle().setItalic(Boolean.TRUE));
        }
    }

    private static void embolden(List<IChatComponent> parts, int from) {
        for (int index = from; index < parts.size(); index++) {
            IChatComponent part = parts.get(index);
            part.setChatStyle(part.getChatStyle().setBold(Boolean.TRUE));
        }
    }

    private static void appendReplyQuote(ChatComponentText root,
                                         ChatReplyReference reply) {
        int quiet = LostTalesColors.rgb(LostTalesColors.ROSE_BEIGE);
        int ivory = LostTalesColors.rgb(LostTalesColors.HUD_LABEL);
        long id = reply.getMessageId();
        if (reply.isUnkept()) {
            root.appendSibling(ChatReplyMarker.applyIcon(
                    text("", null, false), quiet, id));
            ChatComponentText unkept = ChatReplyMarker.apply(text(
                    StatCollector.translateToLocal(ChatReplyReference.UNKEPT_KEY),
                    nearestFormatting(quiet), false), quiet, id);
            unkept.getChatStyle().setItalic(Boolean.TRUE);
            root.appendSibling(unkept);
            return;
        }
        ClientChatMessages.Remembered held = id == ChatMessageIds.NONE
                ? null : ClientChatMessages.get(id);
        LostTalesChatMessagePacket quoted = held == null ? null
                : held.packet;
        UUID senderId = reply.hasHead() ? reply.getSenderId()
                : quoted == null ? null : quoted.getSenderId();
        boolean accountLine = reply.hasHead() ? reply.isAccountLine()
                : quoted != null && quoted.isAccountLine();
        boolean npcLine = reply.hasHead() && reply.isNpcLine();
        String skinId = reply.hasHead() ? reply.getSkinId()
                : quoted == null ? "" : quoted.getSkinId();
        int name = quoted != null ? quoted.getNameColor()
                : reply.getAuthorColor();
        if (senderId != null
                && LostTalesChatMessagePacket.isSystemSender(senderId)) {
            name = LostTalesChatVisualStyle.asideRgb();
        }
        if (name < 0) {
            name = ClientChatAccountRoles.colorOf(reply.getAuthor());
        }
        if (name < 0) {
            name = quiet;
        }
        if (reply.isForward()) {
            appendForwardQuote(root, reply, name, senderId, accountLine,
                    npcLine, skinId);
            return;
        }
        root.appendSibling(ChatReplyMarker.applyIcon(
                text("", null, false), quiet, id));
        if (reply.isAction()) {
            int parchment = ChatNarrator.color();
            root.appendSibling(ChatReplyMarker.apply(text("<",
                    nearestFormatting(parchment), false), parchment, id));
            root.appendSibling(ChatReplyMarker.applyHead(
                    text("  ", EnumChatFormatting.WHITE, true), parchment, id,
                    senderId != null ? senderId : ChatGroupRuns.NARRATOR_VOICE,
                    false, false, ChatNarrator.SKIN_ID));
            root.appendSibling(ChatReplyMarker.apply(text(
                    ChatNames.narrator(LostTalesWords.LANG),
                    nearestFormatting(parchment), false), parchment, id));
            root.appendSibling(ChatSpacerMarker.of(
                    ChatInlineIcons.NAME_GAP - 1));
            root.appendSibling(ChatReplyMarker.apply(text(
                    ChatLineMark.ACTION.separator,
                    nearestFormatting(parchment), false), parchment, id));
            ChatComponentText author = ChatReplyMarker.apply(
                    text(ChatNames.sender(LostTalesWords.LANG, senderId, skinId,
                            reply.getAuthor()), nearestFormatting(name), false),
                    name, id);
            ChatComponentText words = ChatReplyMarker.apply(
                    text(" " + ClientChatProfanity.filterMessage(
                            reply.getExcerpt()), nearestFormatting(ivory),
                            false), ivory, id);
            author.getChatStyle().setItalic(Boolean.TRUE);
            words.getChatStyle().setItalic(Boolean.TRUE);
            root.appendSibling(author);
            root.appendSibling(words);
            return;
        }
        root.appendSibling(ChatReplyMarker.apply(
                text("<", nearestFormatting(name), false), name, id));
        if (senderId != null && !reply.isUnseenVoice()) {
            root.appendSibling(ChatReplyMarker.applyHead(
                    text("  ", EnumChatFormatting.WHITE, true), name, id,
                    senderId, accountLine, npcLine, skinId));
        }
        root.appendSibling(ChatReplyMarker.apply(
                text(ChatNames.sender(LostTalesWords.LANG, senderId, skinId,
                        reply.getAuthor()), nearestFormatting(name), false),
                name, id));
        root.appendSibling(ChatSpacerMarker.of(ChatInlineIcons.NAME_GAP - 1));
        boolean command = ChatInputRules.isCommand(reply.getExcerpt());
        root.appendSibling(ChatReplyMarker.apply(text(command
                        ? ChatLineMark.COMMAND.separator
                        : ChatLineMark.SAID.separator,
                nearestFormatting(name), false), name, id));
        if (command) {
            root.appendSibling(ChatReplyMarker.apply(
                    codeRun(withoutSlash(reply.getExcerpt()), false),
                    LostTalesChatVisualStyle.asideRgb(), id));
            return;
        }
        int words = senderId != null
                && LostTalesChatMessagePacket.isSystemSender(senderId)
                ? LostTalesChatVisualStyle.serverTextRgb() : ivory;
        root.appendSibling(ChatReplyMarker.apply(
                text(ClientChatProfanity.filterMessage(reply.getExcerpt()),
                        nearestFormatting(words), false),
                words, id));
    }

    private static void appendForwardQuote(ChatComponentText root,
                                           ChatReplyReference reply, int name,
                                           UUID senderId, boolean accountLine,
                                           boolean npcLine, String skinId) {
        int aside = LostTalesChatVisualStyle.asideRgb();
        long id = reply.getMessageId();
        root.appendSibling(ChatReplyMarker.applyIcon(
                text("", null, false), aside, id, true));
        root.appendSibling(ChatReplyMarker.apply(text(
                StatCollector.translateToLocal(
                        "gui.losttales.chat.message.forwarded_from") + " ",
                nearestFormatting(aside), false), aside, id));
        ChatChannelSuggester.Link link =
                ChatChannelSuggester.linkAt(reply.getForwardedFrom(), 0);
        if (link != null) {
            appendChannelLink(root, link.channel, link.scope, 0, id);
        } else {
            root.appendSibling(ChatReplyMarker.apply(text(
                    reply.getForwardedFrom(), nearestFormatting(aside), false),
                    aside, id));
        }
        root.appendSibling(ChatReplyMarker.apply(
                text(" ", nearestFormatting(aside), false), aside, id));
        if (senderId != null) {
            root.appendSibling(ChatReplyMarker.applyHead(
                    text("  ", EnumChatFormatting.WHITE, true), name, id,
                    senderId, accountLine, npcLine, skinId));
        }
        root.appendSibling(ChatReplyMarker.apply(
                text(ChatNames.sender(LostTalesWords.LANG, senderId, skinId,
                        reply.getAuthor()), nearestFormatting(name), false),
                name, id));
    }

    private static ChatComponentText reply(ChatComponentText part,
                                           String whisper) {
        if (whisper == null) {
            return part;
        }
        part.setChatStyle(part.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, whisper)));
        return part;
    }

    private static String senderSuggestion(LostTalesChatMessagePacket packet) {
        return packet.isUnseenVoice() ? null
                : ChatSenderSpan.suggestionFor(packet.getAccountName());
    }

    // An announcement names its player without talking to them, so the mention only highlights.
    public static boolean receiveSystemLine(IChatComponent message,
                                            ChatChannel channel,
                                            boolean audibleMentionCue) {
        long messageId = takeBroadcastId(message);
        List<ChatNamedPlayer> named = takeNamedPlayers(message);
        return receiveSystemLine(message, channel, audibleMentionCue,
                System.currentTimeMillis(), messageId, named);
    }

    private static IChatComponent serverBody(Minecraft minecraft,
                                             LostTalesChatMessagePacket packet,
                                             boolean[] localMentioned) {
        IChatComponent component;
        try {
            component = IChatComponent.Serializer.func_150699_a(
                    packet.getBodyJson());
        } catch (RuntimeException unreadable) {
            return null;
        }
        if (component == null) {
            return null;
        }
        ChatSystemLineClassifier.Kind kind =
                ChatSystemLineClassifier.kindOf(component);
        component = rewriteServerLine(component, packet.getChannel(),
                localNamesOn(minecraft, packet.getChannel()), localMentioned,
                packet.getNamedPlayers());
        return asAnnouncement(component, kind);
    }

    static IChatComponent asAnnouncement(IChatComponent line,
                                         ChatSystemLineClassifier.Kind kind) {
        if (line == null || kind == null
                || kind == ChatSystemLineClassifier.Kind.OTHER) {
            return line;
        }
        String words = line.getUnformattedText().trim();
        if (words.length() == 0
                || asSentence(words).length() == words.length()) {
            return line;
        }
        IChatComponent sentence = line.createCopy();
        sentence.appendSibling(new ChatComponentText("."));
        return sentence;
    }

    private static long takeBroadcastId(IChatComponent message) {
        if (message == null) {
            return ChatMessageIds.NONE;
        }
        List<?> siblings = message.getSiblings();
        for (int index = 0; siblings != null && index < siblings.size(); index++) {
            Object value = siblings.get(index);
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent sibling = (IChatComponent)value;
            ClickEvent click = sibling.getChatStyle() == null ? null
                    : sibling.getChatStyle().getChatClickEvent();
            if (click == null || click.getAction() != ClickEvent.Action.SUGGEST_COMMAND) {
                continue;
            }
            long id = ChatBroadcastMarkers.decode(click.getValue());
            if (id != ChatMessageIds.NONE) {
                siblings.remove(index);
                return id;
            }
        }
        return ChatMessageIds.NONE;
    }

    static IChatComponent plainAdminNotice(IChatComponent notice) {
        Object[] arguments = ((ChatComponentTranslation)notice).getFormatArgs();
        if (arguments == null || arguments.length < 2) {
            return notice;
        }
        ChatComponentTranslation plain = new ChatComponentTranslation(
                "chat.losttales.console.admin", arguments[0], arguments[1]);
        plain.getChatStyle().setColor(EnumChatFormatting.YELLOW);
        for (Object argument : arguments) {
            if (argument instanceof IChatComponent) {
                ((IChatComponent)argument).getChatStyle()
                        .setParentStyle(plain.getChatStyle());
            }
        }
        for (Object sibling : notice.getSiblings()) {
            if (sibling instanceof IChatComponent) {
                plain.appendSibling((IChatComponent)sibling);
            }
        }
        return plain;
    }

    static List<ChatNamedPlayer> takeNamedPlayers(IChatComponent message) {
        List<ChatNamedPlayer> named = new ArrayList<ChatNamedPlayer>();
        List<?> siblings = message == null ? null : message.getSiblings();
        for (int index = 0; siblings != null && index < siblings.size(); ) {
            Object value = siblings.get(index);
            ClickEvent click = value instanceof IChatComponent
                    && ((IChatComponent)value).getChatStyle() != null
                    ? ((IChatComponent)value).getChatStyle().getChatClickEvent()
                    : null;
            ChatNamedPlayer player = click == null
                    || click.getAction() != ClickEvent.Action.SUGGEST_COMMAND
                    ? null : ChatBroadcastMarkers.decodeNamed(click.getValue());
            if (player == null) {
                index++;
                continue;
            }
            siblings.remove(index);
            if (named.size() < ChatNamedPlayer.MAX_PER_LINE) {
                named.add(player);
            }
        }
        return named;
    }

    private static boolean isFromIgnored(UUID invitationId) {
        FellowshipStateSnapshot fellowship = invitationId == null ? null
                : ClientFellowshipStateCache.getSnapshot();
        if (fellowship == null) {
            return false;
        }
        for (FellowshipInvitationSnapshot invitation : fellowship.getIncomingInvitations()) {
            if (invitationId.equals(invitation.getInvitationId())) {
                return ClientChatIgnores.isIgnored(invitation.getInvitingOwnerId())
                        || ClientChatIgnores.isIgnoredCharacter(
                                invitation.getInvitingIdentityId());
            }
        }
        return false;
    }

    private static boolean receiveSystemLine(IChatComponent message,
                                             ChatChannel channel,
                                             boolean audibleMentionCue,
                                             long timestampMillis,
                                             long messageId,
                                             List<ChatNamedPlayer> named) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (message == null || channel == null || minecraft == null
                || minecraft.ingameGUI == null) {
            return false;
        }
        if (isFromIgnored(FellowshipInvitationNotice.invitationIdOf(message))) {
            return true;
        }
        ConversationPage page = ConversationPage.of(channel);
        boolean adminNotice = ChatSystemLineClassifier.isAdminNotice(message);
        ConversationPage asked = channel == ChatChannel.CONSOLE && !adminNotice
                ? commandOutputPage() : null;
        ConversationPage addressed = asked == null
                && FellowshipInvitationNotice.isNotice(message)
                ? ClientChatChannelState.getSelected() : null;
        if (asked == null && addressed == null && !ChatLayout.isOpen(page)
                && ChatLayout.opensByItself(page)) {
            ChatLayout.openTab(page, windowIdOfSelection());
        }
        boolean[] localMentioned = new boolean[1];
        IChatComponent shown = rewriteServerLine(adminNotice
                        ? plainAdminNotice(message) : message, channel,
                localNamesOn(minecraft, channel), localMentioned, named);
        boolean mentioned = localMentioned[0]
                || (LostTalesConfig.enableChatPings
                        && FellowshipInvitationNotice.isNotice(message));
        shown = asAnnouncement(shown,
                ChatSystemLineClassifier.kindOf(message));
        long now = timestampMillis;
        ChatReplyReference reply = ChatReplyReference.NONE;
        if (addressed != null) {
            page = addressed;
        } else if (asked != null) {
            page = asked;
            reply = commandEchoQuote();
            mentioned |= LostTalesConfig.enableChatPings
                    && repliesToLocalPlayer(minecraft, reply);
        }
        int chatLineId = printServerLine(minecraft, page, shown, mentioned,
                now, reply, messageId);
        if (asked != null && lastCommandEcho != null) {
            rememberAnswer(chatLineId, lastCommandEcho.getMessage());
        }
        if (mentioned) {
            markPinged(chatLineId);
        }
        if (ChatLayout.chimes(page, mentioned && audibleMentionCue)) {
            playPingSound(minecraft, page);
        }
        return true;
    }

    public static void receiveConsoleEvent(ChatConsoleEvent event,
                                           boolean replayed,
                                           boolean beforeArrival) {
        if (event == null || !ClientChatConsoleEvents.noteShown(event.getId())) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.ingameGUI == null) {
            return;
        }
        ConversationPage console = ConversationPage.of(ChatChannel.SERVER_LOG);
        boolean[] mentioned = new boolean[1];
        IChatComponent body;
        if (event.getKind() == ChatConsoleEvent.Kind.COMMAND) {
            body = commandNotice(minecraft, event, mentioned);
        } else if (event.getReport() != null) {
            body = reportNotice(minecraft, event, mentioned);
        } else {
            ChatComponentText line = new ChatComponentText("");
            String actor = event.getActor();
            if (actor.length() > 0 && !isServerActor(actor)) {
                line.appendSibling(actorMention(localMentionNames(minecraft),
                        actor, event.getActorIdentity(), mentioned));
                line.appendSibling(text(" ", null, false));
            }
            line.appendSibling(text(asSentence(event.getText()),
                    consoleWordsColour(event), false));
            body = line;
        }
        int chatLineId;
        receivingReplayed = replayed;
        receivingBeforeArrival = replayed && beforeArrival;
        try {
            chatLineId = printServerLine(minecraft, console, body,
                    mentioned[0], event.getTimestampMillis(),
                    event.getReport() == null ? ChatReplyReference.NONE
                            : event.getReport().quote(), event.getId());
        } finally {
            receivingReplayed = false;
            receivingBeforeArrival = false;
        }
        if (mentioned[0]) {
            markPinged(chatLineId);
        }
        if (lineChimes(console, mentioned[0], false, replayed)) {
            playPingSound(minecraft, console);
        }
    }

    static EnumChatFormatting consoleWordsColour(ChatConsoleEvent event) {
        if (event.getSeverity() == ChatConsoleEvent.Severity.WARNING) {
            return EnumChatFormatting.RED;
        }
        switch (event.getKind()) {
            case SERVER:
            case MODERATION:
            case CONFIG:
                return EnumChatFormatting.YELLOW;
            default:
                return null;
        }
    }

    private static IChatComponent reportNotice(Minecraft minecraft,
                                               ChatConsoleEvent event,
                                               boolean[] mentioned) {
        ChatConsoleEvent.Report report = event.getReport();
        IChatComponent reporter = actorMention(localMentionNames(minecraft),
                event.getActor(), event.getActorIdentity(), mentioned);
        ChatComponentText where = new ChatComponentText("");
        ChatChannelSuggester.Link link =
                ChatChannelSuggester.linkAt(report.getLink(), 0);
        if (link != null) {
            appendChannelLink(where, link.channel, link.scope, 0,
                    link.messageId);
        } else {
            where.appendSibling(text(report.getLink(), null, false));
        }
        IChatComponent reason = text(StatCollector.translateToLocal(
                report.getReason().langKey()), null, false);
        mentioned[0] = true;
        return report.getNote().length() == 0
                ? sentence("chat.losttales.console.report", reporter, where,
                        reason)
                : sentence("chat.losttales.console.report.note", reporter,
                        where, reason, text(report.getNote(), null, false));
    }

    private static boolean isServerActor(String actor) {
        String name = actor == null ? "" : actor.trim();
        return LostTalesServerBroadcastHook.SERVER_NAME.equalsIgnoreCase(name)
                || name.equalsIgnoreCase(ChatNames.server(LostTalesWords.LANG));
    }

    static IChatComponent actorMention(List<String> localNames,
                                       String actor, ChatNamedPlayer recorded,
                                       boolean[] mentioned) {
        String account = actor == null ? "" : actor.trim();
        if (account.length() == 0) {
            return text(account, null, false);
        }
        if (isServerActor(account)) {
            return text(ChatNames.server(LostTalesWords.LANG), null, false);
        }
        IChatComponent placed = asMentionName(account,
                ChatChannel.SERVER_LOG, localNames, mentioned,
                recorded == null ? Collections.<ChatNamedPlayer>emptyList()
                        : Collections.singletonList(recorded));
        if (placed != null) {
            return placed;
        }
        int color = ChatMentionColors.PLAYER_RGB;
        return ChatMentionMarker.apply(text("@" + account,
                nearestFormatting(color), false), color, account,
                knownNow(account));
    }

    static String asSentence(String words) {
        String sentence = words == null ? "" : words.trim();
        if (sentence.length() == 0) {
            return sentence;
        }
        char last = sentence.charAt(sentence.length() - 1);
        return last == '.' || last == '!' || last == '?' || last == '\u2026'
                ? sentence : sentence + ".";
    }

    private static IChatComponent commandNotice(Minecraft minecraft,
                                                ChatConsoleEvent event,
                                                boolean[] mentioned) {
        IChatComponent actor = actorMention(localMentionNames(minecraft),
                event.getActor(), event.getActorIdentity(), mentioned);
        IChatComponent command = codeRun(event.getText(), true);
        ConversationPage typedIn = ConversationPage.fromId(event.getContext());
        if (typedIn == null) {
            return sentence("chat.losttales.console.command.used.nowhere",
                    actor, command);
        }
        int color = ClientChatChannelState.displayColor(typedIn);
        ChatComponentText link = new ChatComponentText("");
        appendChannelLink(link,
                "#" + ClientChatChannelState.displayName(typedIn), color,
                event.getContext(),
                commandEchoLineFor(minecraft, event, typedIn),
                ChatMessageIds.NONE);
        return sentence("chat.losttales.console.command.used", actor,
                command, link);
    }

    // Filled with components, so each piece keeps its own colour and marker.
    private static IChatComponent sentence(String key,
                                           IChatComponent... parts) {
        String pattern = StatCollector.translateToLocal(key);
        ChatComponentText root = new ChatComponentText("");
        int from = 0;
        int next = 0;
        while (next < parts.length) {
            int at = pattern.indexOf("%s", from);
            if (at < 0) {
                break;
            }
            if (at > from) {
                root.appendSibling(text(pattern.substring(from, at), null,
                        false));
            }
            root.appendSibling(parts[next++]);
            from = at + 2;
        }
        if (from < pattern.length()) {
            root.appendSibling(text(pattern.substring(from), null, false));
        }
        return root;
    }

    private static final long COMMAND_ECHO_LINK_WINDOW_MILLIS = 10000L;
    private static ConversationPage lastCommandEchoPage;
    private static int lastCommandEchoLineId;
    private static long lastCommandEchoMillis;
    private static LostTalesChatMessagePacket lastCommandEcho;

    private static int commandEchoLineFor(Minecraft minecraft,
                                          ChatConsoleEvent event,
                                          ConversationPage typedIn) {
        if (minecraft.thePlayer == null || lastCommandEchoPage == null
                || !lastCommandEchoPage.equals(typedIn)
                || !event.getActor().equalsIgnoreCase(
                        minecraft.thePlayer.getCommandSenderName())
                || System.currentTimeMillis() - lastCommandEchoMillis
                        > COMMAND_ECHO_LINK_WINDOW_MILLIS) {
            return 0;
        }
        return lastCommandEchoLineId;
    }

    private static int printServerLine(Minecraft minecraft, ConversationPage page,
                                       IChatComponent body, boolean mentioned,
                                       long timestampMillis,
                                       ChatReplyReference reply,
                                       long messageId) {
        if (!ChatLayout.isOpen(page) && ChatLayout.opensByItself(page)) {
            ChatLayout.openTab(page, windowIdOfSelection());
        }
        return print(minecraft, serverPacket(page, body, timestampMillis, reply,
                messageId), page, mentioned, ChatBodyKind.ANSWER, body);
    }

    private static LostTalesChatMessagePacket serverPacket(
            ConversationPage page, IChatComponent body, long timestampMillis,
            ChatReplyReference reply, long messageId) {
        return systemPacket(LostTalesChatMessagePacket.SERVER_SENDER_ID,
                ChatNames.server(LostTalesWords.LANG), page, body, timestampMillis,
                reply, messageId);
    }

    static LostTalesChatMessagePacket clientPacket(
            ConversationPage page, IChatComponent body, long timestampMillis,
            ChatReplyReference reply) {
        return systemPacket(LostTalesChatMessagePacket.CLIENT_SENDER_ID,
                ChatNames.client(LostTalesWords.LANG), page, body, timestampMillis,
                reply, ChatMessageIds.NONE);
    }

    private static LostTalesChatMessagePacket systemPacket(
            UUID senderId, String name, ConversationPage page, IChatComponent body,
            long timestampMillis, ChatReplyReference reply, long messageId) {
        return new LostTalesChatMessagePacket(page.getChannel(),
                senderId, name, name, "",
                LostTalesColors.rgb(LostTalesColors.HUD_LABEL),
                LostTalesChatVisualStyle.asideRgb(),
                copyTextOf(body), timestampMillis, "", null, "",
                page.isWhisper() ? page.getPartner() : "", 0, true,
                ChatMessageIds.isServerId(messageId) ? messageId
                        : ClientChatMessageIds.nextLocal(),
                reply == null ? ChatReplyReference.NONE : reply,
                page.isWhisper() && !page.isNpc()
                        ? page.getPartnerIdentity() : "");
    }

    static String copyTextOf(IChatComponent body) {
        String text = ChatMessageValidator.cleaned(
                body == null ? "" : body.getUnformattedText());
        return text.length() == 0 ? "-" : text;
    }

    static Integer quotedLineByWords(List<ChatLine> lines, int replyIndex) {
        if (lines == null || replyIndex < 0 || replyIndex >= lines.size()
                || lines.get(replyIndex) == null) {
            return null;
        }
        int replyLineId = lines.get(replyIndex).getChatLineID();
        ChatReplyReference quote = quoteOf(replyLineId,
                lines.get(replyIndex).func_151461_a());
        if (quote == null || !quote.exists() || quote.isUnkept()) {
            return null;
        }
        int seen = replyLineId;
        for (int index = replyIndex + 1; index < lines.size(); index++) {
            ChatLine line = lines.get(index);
            if (line == null || line.getChatLineID() == 0
                    || line.getChatLineID() == seen) {
                continue;
            }
            seen = line.getChatLineID();
            String words = LostTalesChatClipboard.messageTextOf(lines, index);
            if (!ChatReplyReference.excerptOf(words).equals(quote.getExcerpt())) {
                continue;
            }
            if (quoteAuthorFor(authorOfLine(lines, index, seen))
                    .equals(quote.getAuthor())) {
                return Integer.valueOf(seen);
            }
        }
        return null;
    }

    private static ChatReplyReference quoteOf(int replyLineId,
                                              IChatComponent replyRow) {
        ClientChatMessages.Remembered remembered = ClientChatMessages.get(
                ClientChatMessageIds.messageIdOf(replyLineId));
        if (remembered != null && remembered.packet.getReply().exists()) {
            return remembered.packet.getReply();
        }
        String author = null;
        String words = "";
        boolean closed = false;
        for (Object value : replyRow) {
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent part = (IChatComponent)value;
            if (!ChatReplyMarker.isMarker(part)
                    || ChatReplyMarker.isIconSlot(part)
                    || ChatReplyMarker.headOf(part) != null) {
                continue;
            }
            String run = part.getUnformattedTextForChat();
            if (author == null) {
                if (!run.equals("<")) {
                    author = run;
                }
                continue;
            }
            if (!closed) {
                closed = run.startsWith(">");
                continue;
            }
            words = run;
            break;
        }
        return author == null ? null : ChatReplyReference.unanchored(author,
                words, ChatReplyReference.NO_COLOR);
    }

    private static String authorOfLine(List<ChatLine> lines, int index,
                                       int chatLineId) {
        ClientChatMessages.Remembered remembered = ClientChatMessages.get(
                ClientChatMessageIds.messageIdOf(chatLineId));
        if (remembered != null) {
            return remembered.packet.getIdentityName();
        }
        String identity = ChatMenus.messageIdentity(lines, index,
                chatLineId);
        return identity.length() > 0 ? identity
                : ChatMenus.messageAccount(lines, index, chatLineId);
    }

    private static final long PENDING_JUMP_NANOS = 2000L * 1000000L;
    private static int pendingJumpChatLineId;
    private static long pendingJumpNanos;

    static void requestJump(int chatLineId) {
        pendingJumpChatLineId = chatLineId;
        pendingJumpNanos = System.nanoTime();
    }

    static int pendingJump() {
        if (pendingJumpChatLineId != 0
                && System.nanoTime() - pendingJumpNanos > PENDING_JUMP_NANOS) {
            pendingJumpChatLineId = 0;
        }
        return pendingJumpChatLineId;
    }

    static void clearPendingJump() {
        pendingJumpChatLineId = 0;
    }

    private static final long COMMAND_OUTPUT_WINDOW_MILLIS = 3000L;
    private static ConversationPage commandPage;
    private static long commandUntilMillis;

    public static void expectCommandOutput(ConversationPage page) {
        commandPage = page;
        commandUntilMillis = System.currentTimeMillis() + COMMAND_OUTPUT_WINDOW_MILLIS;
        commandAnswered = false;
    }

    private static boolean commandAnswered;
    private static final int MAX_REMEMBERED_ANSWERS = 256;
    private static final Map<Integer, String> ANSWERED_COMMANDS =
            new java.util.LinkedHashMap<Integer, String>();

    private static void rememberAnswer(int chatLineId, String command) {
        ANSWERED_COMMANDS.put(Integer.valueOf(chatLineId), command);
        while (ANSWERED_COMMANDS.size() > MAX_REMEMBERED_ANSWERS) {
            Iterator<Integer> oldest = ANSWERED_COMMANDS.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    static String commandAnsweredOn(int chatLineId) {
        String command = ANSWERED_COMMANDS.get(Integer.valueOf(chatLineId));
        return command == null ? "" : command;
    }

    private static ChatReplyReference commandEchoQuote() {
        if (commandAnswered) {
            return ChatReplyReference.NONE;
        }
        commandAnswered = true;
        if (lastCommandEcho == null || lastCommandEchoLineId == 0) {
            return ChatReplyReference.NONE;
        }
        return ChatReplyReference.of(lastCommandEcho.getMessageId(),
                lastCommandEcho.getIdentityName(),
                lastCommandEcho.getMessage(), lastCommandEcho.getNameColor())
                .withHead(lastCommandEcho.getSenderId(),
                        lastCommandEcho.isAccountLine(),
                        lastCommandEcho.getSkinId());
    }

    private static ConversationPage commandOutputPage() {
        if (commandPage == null || System.currentTimeMillis() > commandUntilMillis) {
            commandPage = null;
            return null;
        }
        return commandPage;
    }

    // The server never echoes a command, so the line has a local id. A secret it carried is left
    // out.
    public static void echoCommand(ConversationPage page, String command) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (page == null || command == null || command.length() == 0
                || minecraft == null || minecraft.ingameGUI == null
                || minecraft.thePlayer == null) {
            return;
        }
        if (!ChatLayout.isOpen(page) && ChatLayout.opensByItself(page)) {
            ChatLayout.openTab(page, windowIdOfSelection());
        }
        long now = System.currentTimeMillis();
        LostTalesChatMessagePacket packet = signedPacket(minecraft, page,
                ChatCommandText.describeTyped(command,
                        ClientChatChannelState.getPrivateCommands()), null,
                ChatReplyReference.NONE, ClientChatMessageIds.nextLocal(), now);
        lastCommandEchoLineId = print(minecraft, packet, page, false,
                ChatBodyKind.COMMAND);
        lastCommandEcho = packet;
        lastCommandEchoPage = page;
        lastCommandEchoMillis = now;
    }

    // Only lines with id zero are adopted. A line with its own id may be replaced or deleted by it
    // later.
    static boolean adoptStrayLine(List<ChatLine> messages, int index) {
        if (messages == null || index < 0 || index >= messages.size()) {
            return false;
        }
        ChatLine line = messages.get(index);
        if (line == null || line.getChatLineID() != 0) {
            return false;
        }
        int chatLineId = allocateChatLineId();
        long now = System.currentTimeMillis();
        ConversationPage asked = commandOutputPage();
        ConversationPage page = asked != null ? asked : ConversationPage.of(ChatChannel.CONSOLE);
        IChatComponent body = line.func_151461_a();
        LostTalesChatMessagePacket packet = clientPacket(page, body, now,
                asked != null ? commandEchoQuote() : ChatReplyReference.NONE);
        Minecraft minecraft = Minecraft.getMinecraft();
        boolean repliedTo = LostTalesConfig.enableChatPings
                && repliesToLocalPlayer(minecraft, packet.getReply());
        messages.set(index, new ChatLine(line.getUpdatedCounter(),
                build(packet, page, NO_SHOWCASES, false, ChatBodyKind.ANSWER,
                        body), chatLineId));
        rememberPrinted(chatLineId, packet, page, NO_SHOWCASES,
                ChatBodyKind.ANSWER, body.createCopy(), repliedTo);
        if (asked != null && lastCommandEcho != null) {
            rememberAnswer(chatLineId, lastCommandEcho.getMessage());
        }
        if (!ChatLayout.isOpen(page) && ChatLayout.opensByItself(page)) {
            ChatLayout.openTab(page, windowIdOfSelection());
        }
        if (repliedTo) {
            markPinged(chatLineId);
        }
        if (ChatLayout.chimes(page, repliedTo)) {
            playPingSound(minecraft, page);
        }
        return true;
    }

    private static List<String> localNamesOn(Minecraft minecraft,
                                             ChatChannel channel) {
        if (channel == null || channel.getPresentation()
                == ChatPresentationMode.OUT_OF_CHARACTER) {
            return localMentionNames(minecraft);
        }
        return characterNamesInUse(new ArrayList<String>(2));
    }

    private static List<String> localMentionNames(Minecraft minecraft) {
        List<String> names = new ArrayList<String>(4);
        if (minecraft != null && minecraft.thePlayer != null) {
            names.add(minecraft.thePlayer.getCommandSenderName());
        }
        return characterNamesInUse(names);
    }

    private static List<String> characterNamesInUse(List<String> names) {
        for (ClientChatIdentities.Identity identity : ClientChatIdentities.inUse()) {
            boolean known = false;
            for (String name : names) {
                known |= name.equalsIgnoreCase(identity.name);
            }
            if (!identity.account && identity.name.length() > 0 && !known) {
                names.add(identity.name);
            }
        }
        return names;
    }

    // A translation caches its children the first time something walks it, so one with a changed
    // argument is rebuilt as a new instance.
    private static IChatComponent rewriteServerLine(
            IChatComponent component, ChatChannel channel,
            List<String> localNames, boolean[] localMentioned,
            List<ChatNamedPlayer> named) {
        if (component == null) {
            return null;
        }
        IChatComponent achievement = unbracketedAchievement(component);
        if (achievement != null) {
            return achievement;
        }
        IChatComponent mention = LostTalesConfig.enableChatPings
                ? asMention(component, channel, localNames, localMentioned,
                        named)
                : null;
        if (mention != null) {
            return mention;
        }
        List<?> siblings = component.getSiblings();
        for (int index = 0; siblings != null
                && index < siblings.size(); index++) {
            Object value = siblings.get(index);
            if (!(value instanceof IChatComponent)) {
                continue;
            }
            IChatComponent sibling = (IChatComponent)value;
            IChatComponent replaced = rewriteServerLine(sibling, channel,
                    localNames, localMentioned, named);
            if (replaced != sibling) {
                @SuppressWarnings("unchecked")
                List<Object> mutable = (List<Object>)siblings;
                mutable.set(index, replaced);
            }
        }
        if (!(component instanceof ChatComponentTranslation)) {
            return component;
        }
        ChatComponentTranslation translation =
                (ChatComponentTranslation)component;
        Object[] arguments = translation.getFormatArgs();
        if (arguments == null) {
            return component;
        }
        Object[] rewritten = new Object[arguments.length];
        boolean changed = false;
        for (int index = 0; index < arguments.length; index++) {
            Object argument = arguments[index];
            if (argument instanceof IChatComponent) {
                rewritten[index] = rewriteServerLine(
                        (IChatComponent)argument, channel, localNames,
                        localMentioned, named);
            } else if (argument instanceof String) {
                IChatComponent mentionOf = LostTalesConfig.enableChatPings
                        ? asMentionName((String)argument, channel, localNames,
                                localMentioned, named)
                        : null;
                rewritten[index] = mentionOf != null ? mentionOf : argument;
            } else {
                rewritten[index] = argument;
            }
            changed |= rewritten[index] != argument;
        }
        if (!changed) {
            return component;
        }
        ChatComponentTranslation fresh = new ChatComponentTranslation(
                translation.getKey(), rewritten);
        fresh.setChatStyle(component.getChatStyle());
        // setChatStyle re-parents the siblings but not the arguments. Without this they'd lose the
        // line's style.
        for (int index = 0; index < rewritten.length; index++) {
            if (rewritten[index] instanceof IChatComponent) {
                ((IChatComponent)rewritten[index]).getChatStyle()
                        .setParentStyle(fresh.getChatStyle());
            }
        }
        for (int index = 0; siblings != null
                && index < siblings.size(); index++) {
            Object value = siblings.get(index);
            if (value instanceof IChatComponent) {
                fresh.appendSibling((IChatComponent)value);
            }
        }
        return fresh;
    }

    static IChatComponent unbracketedAchievement(IChatComponent component) {
        if (component == null || component.getChatStyle() == null
                || !ChatInteractions.isAchievement(component)) {
            return null;
        }
        String name = component.getUnformattedText().trim();
        if (name.startsWith("[")) {
            name = name.substring(1);
        }
        if (name.endsWith("]")) {
            name = name.substring(0, name.length() - 1);
        }
        ChatComponentText run = new ChatComponentText(name.trim());
        run.setChatStyle(component.getChatStyle().createShallowCopy());
        return run;
    }

    // Vanilla and LOTR put the player's name in a component of its own, so matching the whole text
    // never splits anyone's words.
    private static IChatComponent asMention(IChatComponent component,
                                            ChatChannel channel,
                                            List<String> localNames,
                                            boolean[] localMentioned,
                                            List<ChatNamedPlayer> named) {
        if (!(component instanceof ChatComponentText)
                || !component.getSiblings().isEmpty()) {
            return null;
        }
        return asMentionName(component.getUnformattedTextForChat(),
                channel, localNames, localMentioned, named);
    }

    static IChatComponent asMentionName(String rawText,
                                                ChatChannel channel,
                                                List<String> localNames,
                                                boolean[] localMentioned,
                                                List<ChatNamedPlayer> named) {
        String text = rawText == null ? "" : rawText.trim();
        if (text.length() == 0) {
            return null;
        }
        boolean local = matchesAny(text, localNames);
        boolean outOfCharacter = channel != null && channel.getPresentation()
                == ChatPresentationMode.OUT_OF_CHARACTER;
        ChatNamedPlayer recorded = ChatNamedPlayer.find(named, text);
        if (recorded != null) {
            if (isLocalIdentity(recorded, channel)) {
                localMentioned[0] = true;
            }
            int recordedColor = ChatMentionColors.PLAYER_RGB;
            ChatComponentText piece = text("@" + (outOfCharacter
                            ? recorded.getAccount() : recorded.getIdentityName()),
                    nearestFormatting(recordedColor), false);
            return ChatMentionMarker.apply(piece, recordedColor,
                    recorded.getAccount(), recorded);
        }
        String account = ChatMentionColors.accountFor(text);
        if (!local && account == null) {
            return null;
        }
        String characterName = account == null || outOfCharacter ? null
                : ChatMentionColors.characterNameFor(account);
        String shown = characterName != null ? characterName
                : outOfCharacter && account != null ? account : text;
        int color = ChatMentionColors.colorOf(text);
        if (color < 0) {
            color = ChatMentionColors.PLAYER_RGB;
        }
        if (local) {
            localMentioned[0] = true;
        }
        ChatComponentText piece = text("@" + shown,
                nearestFormatting(color), false);
        return account != null
                ? ChatMentionMarker.apply(piece, color, account,
                        knownNow(account))
                : ChatColorMarker.apply(piece, color);
    }

    static boolean isLocalIdentity(ChatNamedPlayer named, ChatChannel channel) {
        Minecraft minecraft = Minecraft.getMinecraft();
        UUID account = minecraft == null || minecraft.thePlayer == null ? null
                : minecraft.thePlayer.getUniqueID();
        UUID played = ClientChatIdentities.played().characterId;
        for (ClientChatIdentities.Identity identity : ClientChatIdentities.inUse()) {
            if (namesIdentity(named, channel, account, played, identity.characterId)) {
                return true;
            }
        }
        return false;
    }

    static boolean namesIdentity(ChatNamedPlayer named, ChatChannel channel,
                                 UUID account, UUID played, UUID speaking) {
        if (named == null || account == null
                || !account.equals(named.getPlayerId())) {
            return false;
        }
        if (channel == null || channel.getPresentation()
                == ChatPresentationMode.OUT_OF_CHARACTER) {
            return true;
        }
        UUID character = named.getCharacterId();
        return sameId(character, played) || sameId(character, speaking);
    }

    private static boolean sameId(UUID first, UUID second) {
        return first == null ? second == null : first.equals(second);
    }

    static boolean isLocalAccount(UUID playerId) {
        Minecraft minecraft = Minecraft.getMinecraft();
        return playerId != null && minecraft != null
                && minecraft.thePlayer != null
                && playerId.equals(minecraft.thePlayer.getUniqueID());
    }

    static ChatNamedPlayer knownNow(String account) {
        Minecraft minecraft = Minecraft.getMinecraft();
        UUID playerId = minecraft == null ? null
                : ChatChannelIcons.partnerId(minecraft, account);
        if (playerId == null) {
            return null;
        }
        CharacterAppearance appearance =
                ClientCharacterAppearanceCache.get(playerId);
        if (appearance == null || !appearance.hasCharacter()) {
            return ChatNamedPlayer.account(playerId, account);
        }
        return new ChatNamedPlayer(playerId, account,
                appearance.getCharacterId(), appearance.getCharacterName(),
                appearance.getSkinId());
    }

    private static boolean matchesAny(String text, List<String> names) {
        for (int index = 0; index < names.size(); index++) {
            String name = names.get(index);
            if (name != null && text.equalsIgnoreCase(name.trim())) {
                return true;
            }
        }
        return false;
    }

    public static boolean receiveNpcSpeech(ConversationPage page, UUID npcId,
                                           String npcName,
                                           String texturePath,
                                           String message,
                                           int nameColor,
                                           String factionName) {
        return receiveNpcSpeech(page, npcId, npcName, texturePath, message,
                nameColor, factionName, null);
    }

    public static boolean receiveNpcSpeech(ConversationPage page, UUID npcId,
                                           String npcName,
                                           String texturePath,
                                           String message,
                                           int nameColor,
                                           String factionName,
                                           IChatComponent answers) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (page == null || npcId == null || npcName == null
                || npcName.length() == 0 || message == null
                || message.length() == 0 || minecraft == null
                || minecraft.ingameGUI == null) {
            return false;
        }
        ChatChannelIcons.rememberNpc(page, npcId, texturePath);
        ChatChannelIcons.rememberNpcFaction(npcId, factionName);
        ClientChatChannelState.rememberPartnerColor(page,
                nameColor & 0xFFFFFF);
        ChatLayout.noteNpcSpoke(page);
        if (page.isWhisper() && !ChatLayout.isOpen(page)) {
            ChatLayout.reopenConversation(page, windowIdOfSelection());
            if (ChatLayout.isOpen(page)) {
                ChatLayout.closeQuietNpcConversations(page,
                        LostTalesConfig.npcConversationsOpen);
            }
        }
        List<String> localNames = localMentionNames(minecraft);
        boolean mentioned = LostTalesConfig.enableChatPings
                && ChatMentions.mentionsAny(ChatMentions.mentionNames(
                        message, localNames), localNames);
        int chatLineId = allocateChatLineId();
        long now = System.currentTimeMillis();
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        chat.printChatMessageWithOptionalDeletion(
                withAnswers(buildNpcSpeech(page, npcId, npcName,
                        texturePath, message, nameColor, false), answers),
                chatLineId);
        ChatGroupRuns.remember(chatLineId, page, npcId, npcName, false, now,
                true, withAnswers(buildNpcSpeech(page, npcId, npcName,
                        texturePath, message, nameColor, true), answers));
        ClientChatMessageIds.remember(chatLineId,
                ClientChatMessageIds.nextLocal());
        noteLinePrinted(chatLineId, page, mentioned, now);
        if (mentioned) {
            markPinged(chatLineId);
        }
        if (ChatLayout.chimes(page, mentioned)) {
            playPingSound(minecraft, page);
        }
        return true;
    }

    private static IChatComponent withAnswers(IChatComponent line,
                                              IChatComponent answers) {
        if (answers != null) {
            line.appendSibling(answers.createCopy());
        }
        return line;
    }

    static IChatComponent buildNpcSpeech(ConversationPage page, UUID npcId,
                                         String npcName,
                                         String texturePath,
                                         String message,
                                         int nameColor, boolean grouped) {
        ChatComponentText root = new ChatComponentText("");
        if (grouped) {
            root.appendSibling(ChatLayoutMarker.anchor());
            root.appendSibling(ChatLayoutMarker.bodyBreak(nameColor));
            appendMessageBody(root, ChatMentions.mentionNames(message,
                            localMentionNames(Minecraft.getMinecraft())),
                    NO_SHOWCASES, ChatChannel.WHISPER);
            return root;
        }
        appendChannelPrefix(root, page,
                ClientChatChannelState.displayColor(page));
        root.appendSibling(ChatLayoutMarker.anchor());
        nameColor &= 0xFFFFFF;
        int bodyColor = LostTalesColors.rgb(LostTalesColors.HUD_LABEL);
        root.appendSibling(ChatColorMarker.apply(
                text("<", nearestFormatting(nameColor), false),
                nameColor));
        ChatComponentText marker = text("  ",
                EnumChatFormatting.WHITE, true);
        marker.setChatStyle(marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        ChatHeadMarker.encodeNpc(npcId, texturePath,
                                message, bodyColor, nameColor))));
        root.appendSibling(marker);
        root.appendSibling(ChatColorMarker.apply(
                text(npcName, nearestFormatting(nameColor), false),
                nameColor));
        root.appendSibling(ChatColorMarker.apply(
                text("> ", nearestFormatting(nameColor), false),
                nameColor));
        root.appendSibling(ChatLayoutMarker.bodyBreak(nameColor));
        appendMessageBody(root, ChatMentions.mentionNames(message,
                        localMentionNames(Minecraft.getMinecraft())),
                NO_SHOWCASES, ChatChannel.WHISPER);
        return root;
    }

    // Faction shows the local character's faction, since the server only sends faction chat to
    // members.
    private static void appendChannelPrefix(ChatComponentText root,
                                            ConversationPage page,
                                            int channelColor) {
        String label = page != null && page.isWhisper()
                ? ChatNames.channel(LostTalesWords.LANG, ChatChannel.WHISPER)
                : ClientChatChannelState.displayName(page);
        root.appendSibling(ChatPrefixMarker.channel(
                text(label, nearestFormatting(channelColor), false),
                channelColor));
        root.appendSibling(ChatPrefixMarker.channel(
                text(": ", nearestFormatting(channelColor), false),
                channelColor));
    }

    private static void appendMessageBody(
            ChatComponentText root, String message, int[] showcaseIds,
            ChatChannel channel) {
        List<ChatShareTokenParser.Token> tokens = showcaseIds.length == 0
                ? Collections.<ChatShareTokenParser.Token>emptyList()
                : ChatShareTokenParser.parse(message);
        int literalStart = 0;
        for (int index = 0; index < tokens.size()
                && index < showcaseIds.length; index++) {
            ChatShareTokenParser.Token token = tokens.get(index);
            if (!hasPayload(token.kind, showcaseIds[index])) {
                continue;
            }
            if (literalStart < token.start) {
                appendStyledText(root, message.substring(
                        literalStart, token.start), channel);
            }
            appendShowcase(root, token.kind, showcaseIds[index]);
            literalStart = token.end;
        }
        if (literalStart < message.length()) {
            appendStyledText(root, message.substring(literalStart),
                    channel);
        }
    }

    private static boolean hasPayload(ChatShareKind kind, int showcaseId) {
        if (kind == ChatShareKind.ITEM) {
            return ClientChatShowcaseStore.getItem(showcaseId) != null;
        }
        return kind == ChatShareKind.MARKER
                ? ClientChatShowcaseStore.getMarker(showcaseId) != null
                : ClientChatShowcaseStore.getQuest(showcaseId) != null;
    }

    private static boolean appendShowcase(ChatComponentText root,
                                          ChatShareKind kind,
                                          int showcaseId) {
        if (kind == ChatShareKind.ITEM) {
            ItemStack stack = ClientChatShowcaseStore.getItem(showcaseId);
            if (stack == null) {
                return false;
            }
            EnumRarity rarity = stack.getRarity();
            EnumChatFormatting rarityFormatting = rarity == null
                    || rarity.rarityColor == null
                    ? EnumChatFormatting.WHITE : rarity.rarityColor;
            int rgb = rarityRgb(rarityFormatting);
            String name = ChatShareTokenParser.plainName(
                    stack.getDisplayName());
            appendShowcaseParts(root, kind, showcaseId, name,
                    rarityFormatting, rgb);
            return true;
        }
        if (kind == ChatShareKind.QUEST) {
            ClientChatShowcaseStore.Quest quest =
                    ClientChatShowcaseStore.getQuest(showcaseId);
            if (quest == null) return false;
            appendShowcaseParts(root, kind, showcaseId, quest.title,
                    EnumChatFormatting.GOLD, QUEST_RGB);
            return true;
        }
        ClientChatShowcaseStore.Marker marker =
                ClientChatShowcaseStore.getMarker(showcaseId);
        if (marker == null) {
            return false;
        }
        int rgb = ChatInlineIcons.markerTextRgb(marker.colorName);
        appendShowcaseParts(root, kind, showcaseId,
                ChatShareTokenParser.plainName(marker.name),
                nearestFormatting(rgb), rgb);
        return true;
    }

    private static void appendShowcaseParts(ChatComponentText root,
                                            ChatShareKind kind,
                                            int showcaseId, String name,
                                            EnumChatFormatting nearest,
                                            int rgb) {
        root.appendSibling(ChatShowcaseMarker.createIcon(kind, showcaseId));
        root.appendSibling(ChatShowcaseMarker.createText(
                kind, showcaseId, " " + name, nearest, rgb));
    }

    private static void appendStyledText(ChatComponentText root,
                                         String rawText,
                                         ChatChannel channel) {
        String displayed = rawText;
        if (!ChatMarkdown.hasMarkup(displayed)) {
            appendEmojiRuns(root, displayed, channel);
            return;
        }
        for (ChatMarkdown.Span span : ChatMarkdown.parse(displayed)) {
            if (span.isPlain()) {
                appendEmojiRuns(root, span.getText(), channel);
                continue;
            }
            if (span.isCode()) {
                root.appendSibling(marked(codeRun(span.getText(),
                        !span.isSpoiler()), span));
                continue;
            }
            ChatComponentText held = new ChatComponentText("");
            appendEmojiRuns(held, span.getText(), channel);
            List<IChatComponent> parts = new ArrayList<IChatComponent>(
                    held.getSiblings());
            for (int index = 0; index < parts.size(); index++) {
                root.appendSibling(marked(parts.get(index), span));
            }
        }
    }

    private static void appendEmojiRuns(ChatComponentText root,
                                        String text, ChatChannel channel) {
        if (!LostTalesConfig.enableChatEmojis) {
            appendLinksAndMentions(root, text, channel);
            return;
        }
        for (ChatEmojiParser.Segment segment
                : ChatEmojiParser.split(text)) {
            if (segment.isEmoji()) {
                root.appendSibling(ChatEmojiMarker.create(
                        segment.getEmoji()));
            } else {
                appendLinksAndMentions(root, segment.getText(), channel);
            }
        }
    }

    // Uses vanilla's own decorations, so the wrapper and renderer don't need to know about markup.
    private static IChatComponent marked(IChatComponent part,
                                         ChatMarkdown.Span span) {
        ChatStyle style = part.getChatStyle();
        if (span.isBold()) {
            style.setBold(Boolean.TRUE);
        }
        if (span.isItalic()) {
            style.setItalic(Boolean.TRUE);
        }
        if (span.isStrikethrough()) {
            style.setStrikethrough(Boolean.TRUE);
        }
        if (span.isUnderlined()) {
            style.setUnderlined(Boolean.TRUE);
        }
        if (span.isSpoiler()) {
            style.setObfuscated(Boolean.TRUE);
        }
        return part;
    }

    private static void appendLinksAndMentions(ChatComponentText root,
                                               String text,
                                               ChatChannel channel) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.gameSettings == null
                || !minecraft.gameSettings.chatLinks
                || text.indexOf(':') < 0) {
            appendChannelsAndMentions(root, text, channel);
            return;
        }
        String lowered = text.toLowerCase(Locale.ROOT);
        int literalStart = 0;
        int cursor = 0;
        while (cursor < text.length()) {
            int at = indexOfLink(lowered, cursor);
            if (at < 0) {
                break;
            }
            int end = at;
            while (end < text.length()
                    && !Character.isWhitespace(text.charAt(end))) {
                end++;
            }
            while (end > at && isTrailingPunctuation(text.charAt(end - 1))) {
                end--;
            }
            String url = text.substring(at, end);
            int scheme = lowered.startsWith("https", at)
                    ? "https://".length() : "http://".length();
            if (url.length() <= scheme) {
                cursor = at + 1;
                continue;
            }
            if (literalStart < at) {
                appendChannelsAndMentions(root,
                        text.substring(literalStart, at), channel);
            }
            ChatComponentText link = new ChatComponentText(url);
            ChatStyle style = link.getChatStyle()
                    .setColor(EnumChatFormatting.BLUE);
            style.setChatClickEvent(new ClickEvent(
                    ClickEvent.Action.OPEN_URL, url));
            link.setChatStyle(style);
            root.appendSibling(link);
            literalStart = end;
            cursor = end;
        }
        if (literalStart < text.length()) {
            appendChannelsAndMentions(root, text.substring(literalStart),
                    channel);
        }
    }

    private static int indexOfLink(String lowered, int from) {
        int cursor = from;
        while (cursor < lowered.length()) {
            int at = lowered.indexOf("http", cursor);
            if (at < 0) {
                return -1;
            }
            boolean opensWord = at == 0
                    || Character.isWhitespace(lowered.charAt(at - 1));
            int schemeEnd = at + 4;
            if (schemeEnd < lowered.length()
                    && lowered.charAt(schemeEnd) == 's') {
                schemeEnd++;
            }
            if (opensWord && lowered.regionMatches(schemeEnd, "://", 0, 3)) {
                return at;
            }
            cursor = at + 1;
        }
        return -1;
    }

    private static boolean isTrailingPunctuation(char character) {
        return character == '.' || character == ',' || character == ';'
                || character == ':' || character == '!' || character == '?'
                || character == ')' || character == '"' || character == '\'';
    }

    private static void appendChannelsAndMentions(ChatComponentText root,
                                                  String text,
                                                  ChatChannel channel) {
        int literalStart = 0;
        int cursor = 0;
        while (cursor < text.length()) {
            int hash = text.indexOf('#', cursor);
            if (hash < 0) {
                break;
            }
            boolean opensWord = hash == 0
                    || Character.isWhitespace(text.charAt(hash - 1));
            ChatChannelSuggester.Link link = opensWord
                    ? ChatChannelSuggester.linkAt(text, hash) : null;
            if (link == null) {
                cursor = hash + 1;
                continue;
            }
            if (literalStart < hash) {
                appendMentions(root, text.substring(literalStart, hash),
                        channel);
            }
            appendChannelLink(root, link.channel, link.scope, 0,
                    link.messageId);
            literalStart = link.end;
            cursor = link.end;
        }
        if (literalStart < text.length()) {
            appendMentions(root, text.substring(literalStart), channel);
        }
    }

    static void appendChannelLink(ChatComponentText root, ChatChannel named,
                                  String scope, int chatLineId,
                                  long messageId) {
        ConversationPage page = ConversationPage.of(named, scope);
        appendChannelLink(root, "#" + ClientChatChannelState.displayName(
                named, scope), ClientChatChannelState.displayColor(named, scope),
                page == null ? ChatPageIds.WHISPER_PREFIX : page.id(),
                chatLineId, messageId);
    }

    static void appendChannelLink(ChatComponentText root, String label,
                                  int color, String pageId, int chatLineId,
                                  long messageId) {
        boolean toMessage = chatLineId != 0
                || ChatMessageIds.isServerId(messageId);
        root.appendSibling(link(text(label, nearestFormatting(color), false),
                color, pageId, chatLineId, messageId));
        if (!toMessage) {
            return;
        }
        root.appendSibling(link(text(ChatChannelLinkMarker.MESSAGE_SEPARATOR,
                nearestFormatting(color), false), color, pageId, chatLineId,
                messageId));
        ChatComponentText slot = text(ChatChannelLinkMarker.ICON_SLOT,
                nearestFormatting(color), false);
        slot.getChatStyle().setBold(Boolean.TRUE);
        root.appendSibling(link(slot, color, pageId, chatLineId, messageId));
    }

    private static ChatComponentText link(ChatComponentText run, int color,
                                          String pageId, int chatLineId,
                                          long messageId) {
        return ChatMessageIds.isServerId(messageId)
                ? ChatChannelLinkMarker.applyMessage(run, color, pageId,
                        messageId)
                : ChatChannelLinkMarker.apply(run, color, pageId, chatLineId);
    }

    private static List<ChatNamedPlayer> buildingNamedPlayers =
            Collections.<ChatNamedPlayer>emptyList();

    private static void appendMentions(ChatComponentText root, String text,
                                       ChatChannel channel) {
        int literalStart = 0;
        int cursor = 0;
        while (cursor < text.length()) {
            int at = text.indexOf('@', cursor);
            if (at < 0) {
                break;
            }
            ChatMentions.Hit hit = ChatMentions.nameAt(text, at,
                    buildingNamedPlayers);
            int end = at + 1;
            if (hit != null) {
                end = hit.end;
            } else {
                while (end < text.length() && ChatMentions
                        .isNameCharacter(text.charAt(end))) {
                    end++;
                }
            }
            // The @ must open a word, so an email address never becomes a mention.
            boolean opensWord = at == 0 || !ChatMentions
                    .isNameCharacter(text.charAt(at - 1));
            String name = text.substring(at + 1, end);
            ChatNamedPlayer recorded = hit == null ? null : hit.player;
            int color = opensWord && end > at + 1
                    ? ChatMentionColors.colorOf(name) : -1;
            if (color < 0 && recorded != null
                    && LostTalesConfig.enableChatPings) {
                color = ChatMentionColors.PLAYER_RGB;
            }
            if (color >= 0) {
                if (at > literalStart) {
                    root.appendSibling(text(ClientChatProfanity.filter(
                            text.substring(literalStart, at)),
                            EnumChatFormatting.WHITE, false));
                }
                String account = recorded != null ? recorded.getAccount()
                        : ChatMentionColors.accountFor(name);
                ChatAccountRole role = account == null
                        ? ChatMentionColors.roleFor(name) : null;
                ChatComponentText piece = text(text.substring(at, end),
                        nearestFormatting(color), false);
                if (account != null) {
                    root.appendSibling(ChatMentionMarker.apply(piece, color,
                            account, recorded != null ? recorded
                                    : knownNow(account)));
                } else if (role != null) {
                    root.appendSibling(ChatMentionMarker.applyRole(
                            piece, color, role));
                } else {
                    root.appendSibling(ChatColorMarker.apply(piece, color));
                }
                literalStart = end;
            }
            cursor = Math.max(end, at + 1);
        }
        if (literalStart < text.length()) {
            root.appendSibling(text(ClientChatProfanity.filter(
                    text.substring(literalStart)),
                    EnumChatFormatting.WHITE, false));
        }
    }

    static int rarityRgb(EnumChatFormatting formatting) {
        if (formatting == EnumChatFormatting.YELLOW) {
            return LostTalesColors.rgb(LostTalesColors.HONEY);
        }
        if (formatting == EnumChatFormatting.AQUA) {
            return LostTalesColors.rgb(LostTalesColors.SEAFOAM);
        }
        if (formatting == EnumChatFormatting.LIGHT_PURPLE) {
            return LostTalesColors.rgb(LostTalesColors.ORCHID);
        }
        if (formatting == EnumChatFormatting.GREEN) {
            return LostTalesColors.rgb(LostTalesColors.MEADOW_GREEN);
        }
        if (formatting == EnumChatFormatting.RED) {
            return LostTalesColors.rgb(LostTalesColors.SALMON);
        }
        if (formatting == EnumChatFormatting.GOLD) {
            return LostTalesColors.rgb(LostTalesColors.APRICOT);
        }
        if (formatting == EnumChatFormatting.BLUE) {
            return LostTalesColors.rgb(LostTalesColors.STEEL_BLUE);
        }
        return LostTalesColors.rgb(LostTalesColors.HUD_LABEL);
    }

    private static ChatComponentText codeRun(String value,
                                             boolean colourMarked) {
        int color = LostTalesChatVisualStyle.asideRgb();
        ChatComponentText run = text(value, nearestFormatting(color), false);
        run.getChatStyle().setItalic(Boolean.TRUE);
        return colourMarked ? ChatColorMarker.apply(run, color) : run;
    }

    private static ChatComponentText text(
            String value, EnumChatFormatting color, boolean bold) {
        ChatComponentText component = new ChatComponentText(
                value == null ? "" : value);
        ChatStyle style = component.getChatStyle().setColor(color);
        if (bold) {
            style.setBold(Boolean.TRUE);
        }
        component.setChatStyle(style);
        return component;
    }

    // Only compared, to pick the code a player without the mod sees. Never drawn.
    private static final int[] VANILLA_FORMATTING_RGB = {
            0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA,
            0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55,
            0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    };

    static EnumChatFormatting nearestFormatting(int rgb) {
        EnumChatFormatting[] colors = new EnumChatFormatting[] {
                EnumChatFormatting.DARK_BLUE,
                EnumChatFormatting.DARK_GREEN,
                EnumChatFormatting.DARK_AQUA,
                EnumChatFormatting.DARK_RED,
                EnumChatFormatting.DARK_PURPLE,
                EnumChatFormatting.GOLD,
                EnumChatFormatting.GRAY,
                EnumChatFormatting.DARK_GRAY,
                EnumChatFormatting.BLUE,
                EnumChatFormatting.GREEN,
                EnumChatFormatting.AQUA,
                EnumChatFormatting.RED,
                EnumChatFormatting.LIGHT_PURPLE,
                EnumChatFormatting.YELLOW,
                EnumChatFormatting.WHITE
        };
        int red = rgb >> 16 & 255;
        int green = rgb >> 8 & 255;
        int blue = rgb & 255;
        long bestDistance = Long.MAX_VALUE;
        EnumChatFormatting best = EnumChatFormatting.WHITE;
        for (int index = 0; index < VANILLA_FORMATTING_RGB.length; index++) {
            int candidate = VANILLA_FORMATTING_RGB[index];
            long dr = red - (candidate >> 16 & 255);
            long dg = green - (candidate >> 8 & 255);
            long db = blue - (candidate & 255);
            long distance = dr * dr + dg * dg + db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = colors[index];
            }
        }
        return best;
    }
}
