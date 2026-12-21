package com.ninuna.losttales.client.chat;

import com.google.common.collect.ObjectArrays;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.character.sync.CharacterRosterSnapshot;
import com.ninuna.losttales.character.sync.CharacterSummary;
import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelSuggester;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatMentionCandidate;
import com.ninuna.losttales.chat.ChatNameSuggester;
import com.ninuna.losttales.chat.emoji.ChatEmoji;
import com.ninuna.losttales.chat.emoji.ChatEmojiSuggester;
import com.ninuna.losttales.chat.share.ChatShareSuggester;
import com.ninuna.losttales.chat.share.ChatShareTokenParser;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.character.ClientCharacterRosterCache;
import com.ninuna.losttales.client.window.PointerRegions;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.network.packet.LostTalesChatMembersPacket;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiPlayerInfo;
import net.minecraft.network.play.client.C14PacketTabComplete;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.ClientCommandHandler;
import org.apache.commons.lang3.StringUtils;
import org.lwjgl.input.Keyboard;

// Command completion is handled here, not by vanilla, so the list goes under the page Tab was
// pressed on.
final class ChatInputCompletion implements ChatInputField.MentionSource {
    private static final int KEY_NONE = 0;
    private static final int KEY_UP = 1;
    private static final int KEY_DOWN = 2;
    private static final int KEY_ACCEPT = 3;
    private static final int KEY_DISMISS = 4;

    private static final long MENTION_REFRESH_NANOS = 500L * 1000000L;

    private final ChatNoticeSink notices;
    private Minecraft mc;
    private FontRenderer font;
    private PointerRegions regions;
    private ChatInputField field;

    private final ChatEmojiSuggestionBox emojiSuggestions =
            new ChatEmojiSuggestionBox();
    private final ChatNameSuggestionBox nameSuggestions =
            new ChatNameSuggestionBox();
    private final ChatChannelSuggestionBox channelSuggestions =
            new ChatChannelSuggestionBox();
    private final ChatShareSuggestionBox shareSuggestions =
            new ChatShareSuggestionBox();
    private final List<String> completionCandidates = new ArrayList<String>();
    private int completionCycleIndex = -1;
    private boolean completionCycling;
    private boolean completionWaiting;
    private ConversationPage completionPage;
    private final ChatCommandSuggestionBox commandSuggestions =
            new ChatCommandSuggestionBox();

    private List<ChatMentionCandidate> mentionCandidates =
            Collections.emptyList();
    private int mentionRevision;
    private long mentionBuiltNanos;
    private ConversationPage mentionPage;

    ChatInputCompletion(ChatNoticeSink notices) {
        this.notices = notices;
    }

    // initGui also runs on every resize, when vanilla replaces the field.
    void bind(Minecraft mc, FontRenderer font, PointerRegions regions,
              ChatInputField field) {
        this.mc = mc;
        this.font = font;
        this.regions = regions;
        this.field = field;
    }

    boolean handleCommandPopupKey(int keyCode) {
        this.completionWaiting = false;
        if (!this.commandSuggestions.isActive()) {
            return false;
        }
        if (keyCode == Keyboard.KEY_UP) {
            stepCompletion(-1);
            return true;
        }
        if (keyCode == Keyboard.KEY_DOWN) {
            stepCompletion(1);
            return true;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            dismissCompletion();
            return true;
        }
        return false;
    }

    void onKeyNotTab() {
        this.completionCycling = false;
        this.commandSuggestions.clear();
    }

    boolean handleSuggestionKey(int keyCode) {
        if (LostTalesConfig.enableChatEmojis) {
            this.emojiSuggestions.update(this.field.getText(),
                    this.field.getCursorPosition());
            if (this.emojiSuggestions.isActive()
                    && serveEmojiKey(suggestionAction(keyCode))) {
                return true;
            }
        }
        if (LostTalesConfig.enableChatPings) {
            refreshNameSuggestions();
            if (this.nameSuggestions.isActive()
                    && serveNameKey(suggestionAction(keyCode))) {
                return true;
            }
        }
        refreshChannelSuggestions();
        if (this.channelSuggestions.isActive()
                && serveChannelKey(suggestionAction(keyCode))) {
            return true;
        }
        refreshShareSuggestions();
        return this.shareSuggestions.isActive()
                && serveShareKey(suggestionAction(keyCode));
    }

    private boolean serveChannelKey(int action) {
        switch (action) {
            case KEY_UP:
                this.channelSuggestions.moveSelection(-1);
                return true;
            case KEY_DOWN:
                this.channelSuggestions.moveSelection(1);
                return true;
            case KEY_ACCEPT:
                acceptChannelSuggestion(this.channelSuggestions.getSelected());
                return true;
            case KEY_DISMISS:
                this.channelSuggestions.dismiss();
                return true;
            default:
                return false;
        }
    }

    static int suggestionAction(int keyCode) {
        if (keyCode == Keyboard.KEY_UP) {
            return KEY_UP;
        }
        if (keyCode == Keyboard.KEY_DOWN) {
            return KEY_DOWN;
        }
        if (keyCode == Keyboard.KEY_TAB || keyCode == Keyboard.KEY_RETURN
                || keyCode == Keyboard.KEY_NUMPADENTER) {
            return KEY_ACCEPT;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            return KEY_DISMISS;
        }
        return KEY_NONE;
    }

    private boolean serveEmojiKey(int action) {
        switch (action) {
            case KEY_UP:
                this.emojiSuggestions.moveSelection(-1);
                return true;
            case KEY_DOWN:
                this.emojiSuggestions.moveSelection(1);
                return true;
            case KEY_ACCEPT:
                acceptSuggestion(this.emojiSuggestions.getSelected());
                return true;
            case KEY_DISMISS:
                this.emojiSuggestions.dismiss();
                return true;
            default:
                return false;
        }
    }

    private boolean serveNameKey(int action) {
        switch (action) {
            case KEY_UP:
                this.nameSuggestions.moveSelection(-1);
                return true;
            case KEY_DOWN:
                this.nameSuggestions.moveSelection(1);
                return true;
            case KEY_ACCEPT:
                acceptNameSuggestion(this.nameSuggestions.getSelected());
                return true;
            case KEY_DISMISS:
                this.nameSuggestions.dismiss();
                return true;
            default:
                return false;
        }
    }

    private boolean serveShareKey(int action) {
        switch (action) {
            case KEY_UP:
                this.shareSuggestions.moveSelection(-1);
                return true;
            case KEY_DOWN:
                this.shareSuggestions.moveSelection(1);
                return true;
            case KEY_ACCEPT:
                acceptShareSuggestion(this.shareSuggestions.getSelected());
                return true;
            case KEY_DISMISS:
                this.shareSuggestions.dismiss();
                return true;
            default:
                return false;
        }
    }

    void refreshAfterTyping() {
        if (LostTalesConfig.enableChatEmojis) {
            this.emojiSuggestions.update(this.field.getText(),
                    this.field.getCursorPosition());
        }
        if (LostTalesConfig.enableChatPings) {
            refreshNameSuggestions();
        }
        refreshChannelSuggestions();
        refreshShareSuggestions();
    }

    private void refreshChannelSuggestions() {
        List<ChatChannel> channels = new ArrayList<ChatChannel>();
        for (ChatChannel channel : ChatChannel.presentationOrder()) {
            if (ClientChatChannelState.isAvailable(channel)) {
                channels.add(channel);
            }
        }
        this.channelSuggestions.update(this.field.getText(),
                this.field.getCursorPosition(), channels);
    }

    private void refreshNameSuggestions() {
        this.nameSuggestions.update(this.field.getText(),
                this.field.getCursorPosition(),
                mentionCandidates(), this.mentionRevision);
    }

    private void refreshShareSuggestions() {
        this.shareSuggestions.update(this.field.getText(),
                this.field.getCursorPosition(), this.mc.thePlayer);
    }

    void completeInput() {
        if (this.completionCycling && !this.completionCandidates.isEmpty()) {
            if (ClientChatChannelState.getSelected().equals(
                    this.completionPage)) {
                insertCompletion((this.completionCycleIndex + 1)
                        % this.completionCandidates.size());
                return;
            }
            dismissCompletion();
        }
        String beforeCursor = this.field.getText().substring(0,
                this.field.getCursorPosition());
        if (beforeCursor.length() < 1 || this.mc.thePlayer == null
                || this.mc.thePlayer.sendQueue == null) {
            return;
        }
        int wordStart = this.field.func_146197_a(-1,
                this.field.getCursorPosition(), false);
        ClientCommandHandler.instance.autoComplete(beforeCursor,
                this.field.getText().substring(wordStart)
                        .toLowerCase(Locale.ROOT));
        this.mc.thePlayer.sendQueue.addToSendQueue(new C14PacketTabComplete(
                ChatMessageValidator.oneLine(beforeCursor)));
        this.completionWaiting = true;
        this.completionPage = ClientChatChannelState.getSelected();
    }

    // An answer that arrives after the page changed is dropped, since it would break the other
    // page's draft.
    void onServerCompletions(String[] serverCompletions) {
        if (!this.completionWaiting || serverCompletions == null) {
            return;
        }
        this.completionWaiting = false;
        this.completionCycling = false;
        this.completionCandidates.clear();
        this.completionCycleIndex = -1;
        this.commandSuggestions.clear();
        ConversationPage owner = this.completionPage;
        if (owner == null
                || !owner.equals(ClientChatChannelState.getSelected())) {
            return;
        }
        String[] merged = serverCompletions;
        String[] client = ClientCommandHandler.instance.latestAutoComplete;
        if (client != null) {
            merged = ObjectArrays.concat(client, serverCompletions,
                    String.class);
        }
        for (String candidate : merged) {
            if (candidate != null && candidate.length() > 0) {
                this.completionCandidates.add(candidate);
            }
        }
        String actionHint = "";
        String typed = this.field.getText().substring(0,
                this.field.getCursorPosition());
        if (ChatInputRules.isAction(ChatInputRules.ACTION_VERB,
                        owner.getChannel())
                && typed.indexOf(' ') < 0
                && ChatInputRules.ACTION_VERB.startsWith(
                        typed.toLowerCase(Locale.ROOT))) {
            if (!this.completionCandidates.contains(
                    ChatInputRules.ACTION_VERB)) {
                this.completionCandidates.add(ChatInputRules.ACTION_VERB);
            }
            actionHint = StatCollector.translateToLocal(
                    "gui.losttales.chat.command.action_hint");
        }
        this.commandSuggestions.setHint(ChatInputRules.ACTION_VERB,
                actionHint);
        String word = this.field.getText().substring(
                this.field.func_146197_a(-1,
                        this.field.getCursorPosition(), false));
        String prefix = EnumChatFormatting.getTextWithoutFormattingCodes(
                StringUtils.getCommonPrefix(serverCompletions));
        if (prefix != null && prefix.length() > 0
                && !word.equalsIgnoreCase(prefix)) {
            this.field.deleteFromCursor(
                    this.field.func_146197_a(-1,
                            this.field.getCursorPosition(), false)
                            - this.field.getCursorPosition());
            this.field.writeText(prefix);
            if (this.completionCandidates.size() > 1) {
                this.commandSuggestions.show(this.completionCandidates);
            }
        } else if (!this.completionCandidates.isEmpty()) {
            this.completionCycling = true;
            if (this.completionCandidates.size() > 1) {
                this.commandSuggestions.show(this.completionCandidates);
            }
            insertCompletion(0);
        }
    }

    private void insertCompletion(int index) {
        this.field.deleteFromCursor(
                this.field.func_146197_a(-1,
                        this.field.getCursorPosition(), false)
                        - this.field.getCursorPosition());
        this.field.writeText(
                EnumChatFormatting.getTextWithoutFormattingCodes(
                        this.completionCandidates.get(index)));
        this.completionCycleIndex = index;
        this.commandSuggestions.setSelected(index);
    }

    private void stepCompletion(int delta) {
        if (this.completionCandidates.isEmpty()) {
            return;
        }
        this.completionCycling = true;
        int size = this.completionCandidates.size();
        int index = this.completionCycleIndex < 0
                ? (delta > 0 ? 0 : size - 1)
                : ((this.completionCycleIndex + delta) % size + size) % size;
        insertCompletion(index);
    }

    void dismissCompletion() {
        this.completionCycling = false;
        this.commandSuggestions.clear();
    }

    void invalidateMentionCandidates() {
        this.mentionBuiltNanos = 0L;
    }

    void draw(int anchor, int inputX, double mouseX, double mouseY) {
        if (LostTalesConfig.enableChatEmojis) {
            this.emojiSuggestions.update(this.field.getText(),
                    this.field.getCursorPosition());
            this.emojiSuggestions.draw(this.mc, this.font, this.regions,
                    anchor, inputX, mouseX, mouseY);
        }
        if (LostTalesConfig.enableChatPings) {
            refreshNameSuggestions();
            this.nameSuggestions.draw(this.mc, this.font, this.regions,
                    anchor, inputX, mouseX, mouseY);
        }
        refreshChannelSuggestions();
        this.channelSuggestions.draw(this.mc, this.font, this.regions,
                anchor, inputX, mouseX, mouseY);
        refreshShareSuggestions();
        this.shareSuggestions.draw(this.mc, this.font, this.regions, anchor,
                inputX, mouseX, mouseY);
        this.commandSuggestions.draw(this.font, this.regions, anchor, inputX,
                mouseX, mouseY);
    }

    static final class Slot {
        static final int EMOJI = 0;
        static final int NAME = 1;
        static final int CHANNEL = 2;
        static final int SHARE = 3;
        static final int COMMAND = 4;

        final int box;
        final int row;

        Slot(int box, int row) {
            this.box = box;
            this.row = row;
        }
    }

    Slot slotAt(double x, double y, int anchor, int inputX) {
        if (LostTalesConfig.enableChatEmojis && this.emojiSuggestions.contains(
                this.font, x, y, anchor, inputX)) {
            return new Slot(Slot.EMOJI, this.emojiSuggestions.rowAt(
                    this.font, x, y, anchor, inputX));
        }
        if (LostTalesConfig.enableChatPings && this.nameSuggestions.contains(
                this.font, x, y, anchor, inputX)) {
            return new Slot(Slot.NAME, this.nameSuggestions.rowAt(
                    this.font, x, y, anchor, inputX));
        }
        if (this.channelSuggestions.contains(this.font, x, y, anchor, inputX)) {
            return new Slot(Slot.CHANNEL, this.channelSuggestions.rowAt(
                    this.font, x, y, anchor, inputX));
        }
        if (this.shareSuggestions.contains(this.font, x, y, anchor, inputX)) {
            return new Slot(Slot.SHARE, this.shareSuggestions.rowAt(
                    this.font, x, y, anchor, inputX));
        }
        if (this.commandSuggestions.contains(this.font, x, y, anchor, inputX)) {
            return new Slot(Slot.COMMAND, this.commandSuggestions.rowAt(
                    this.font, x, y, anchor, inputX));
        }
        return null;
    }

    boolean accept(Slot slot) {
        if (slot == null || slot.row < 0) {
            return false;
        }
        switch (slot.box) {
            case Slot.EMOJI: {
                ChatEmoji emoji = this.emojiSuggestions.at(slot.row);
                if (emoji == null) {
                    return false;
                }
                acceptSuggestion(emoji);
                return true;
            }
            case Slot.NAME: {
                ChatMentionCandidate candidate =
                        this.nameSuggestions.at(slot.row);
                if (candidate == null) {
                    return false;
                }
                acceptNameSuggestion(candidate);
                return true;
            }
            case Slot.CHANNEL: {
                ChatChannel channel = this.channelSuggestions.at(slot.row);
                if (channel == null) {
                    return false;
                }
                acceptChannelSuggestion(channel);
                return true;
            }
            case Slot.SHARE: {
                ChatShareCandidates.Entry entry =
                        this.shareSuggestions.at(slot.row);
                if (entry == null) {
                    return false;
                }
                acceptShareSuggestion(entry);
                return true;
            }
            case Slot.COMMAND:
                this.completionCycling = true;
                insertCompletion(slot.row);
                return true;
            default:
                return false;
        }
    }

    private void acceptSuggestion(ChatEmoji emoji) {
        ChatEmojiSuggester.Query query = this.emojiSuggestions.getQuery();
        if (emoji == null || query == null) {
            return;
        }
        replaceAtCursor(query.colonIndex, emoji.getShortcode() + " ");
        this.emojiSuggestions.update(this.field.getText(),
                this.field.getCursorPosition());
    }

    private void acceptNameSuggestion(ChatMentionCandidate candidate) {
        ChatNameSuggester.Query query = this.nameSuggestions.getQuery();
        if (candidate == null || query == null) {
            return;
        }
        replaceAtCursor(query.atIndex, "@" + candidate.getDisplayName() + " ");
        refreshNameSuggestions();
    }

    private void acceptChannelSuggestion(ChatChannel channel) {
        ChatChannelSuggester.Query query = this.channelSuggestions.getQuery();
        String token = channel == null ? null : ChatChannelSuggester.token(
                channel, ClientChatChannelState.scopeKeyRead(ChatChannel.FACTION,
                        ClientChatChannelState.getSelected()));
        if (token == null || query == null) {
            return;
        }
        replaceAtCursor(query.hashIndex, token + " ");
        refreshChannelSuggestions();
    }

    private void acceptShareSuggestion(ChatShareCandidates.Entry entry) {
        ChatShareSuggester.Query query = this.shareSuggestions.getQuery();
        if (entry == null || query == null
                || refusesAnotherShareToken(entry.token())) {
            return;
        }
        replaceAtCursor(query.openIndex, entry.token() + " ");
        refreshShareSuggestions();
    }

    // The server shows anything past MAX_TOKENS as plain text, so a pick that would end up dead
    // text is refused.
    private boolean refusesAnotherShareToken(String insertion) {
        if (insertion == null
                || ChatShareTokenParser.parse(insertion).isEmpty()) {
            return false;
        }
        if (ChatShareTokenParser.parse(this.field.getText()).size()
                < ChatShareTokenParser.MAX_TOKENS) {
            return false;
        }
        this.notices.showNotice(StatCollector.translateToLocalFormatted(
                "gui.losttales.chat.too_many_shares",
                Integer.valueOf(ChatShareTokenParser.MAX_TOKENS)));
        return true;
    }

    void insertToken(String token) {
        String word = token == null ? "" : token.trim();
        if (word.length() == 0 || refusesAnotherShareToken(word)) {
            return;
        }
        String text = this.field.getText();
        int cursor = Math.max(0, Math.min(
                this.field.getCursorPosition(), text.length()));
        boolean separated = cursor == 0
                || Character.isWhitespace(text.charAt(cursor - 1));
        this.field.writeText((separated ? "" : " ") + word + " ");
    }

    private void replaceAtCursor(int from, String replacement) {
        String text = this.field.getText();
        int start = Math.max(0, Math.min(from, text.length()));
        int cursor = Math.max(start, Math.min(
                this.field.getCursorPosition(), text.length()));
        this.field.setText(text.substring(0, start)
                + replacement + text.substring(cursor));
        this.field.setCursorPosition(Math.min(
                this.field.getText().length(),
                start + replacement.length()));
    }

    @Override
    public List<ChatMentionCandidate> candidates() {
        return mentionCandidates();
    }

    private List<ChatMentionCandidate> mentionCandidates() {
        ConversationPage page = ClientChatChannelState.getSelected();
        long now = System.nanoTime();
        if (page != null && page.equals(this.mentionPage)
                && this.mentionBuiltNanos != 0L
                && now - this.mentionBuiltNanos < MENTION_REFRESH_NANOS) {
            return this.mentionCandidates;
        }
        this.mentionBuiltNanos = now;
        this.mentionPage = page;
        List<ChatMentionCandidate> built = buildMentionCandidates(page);
        if (!sameCandidates(built, this.mentionCandidates)) {
            this.mentionCandidates = built;
            this.mentionRevision++;
        }
        return this.mentionCandidates;
    }

    private List<ChatMentionCandidate> buildMentionCandidates(ConversationPage page) {
        if (this.mc.thePlayer == null) {
            return new ArrayList<ChatMentionCandidate>();
        }
        List<LostTalesChatMembersPacket.Member> members =
                Collections.<LostTalesChatMembersPacket.Member>emptyList();
        if (page != null) {
            ClientChatMembers.requestIfDue(page);
            ClientChatMembers.Answer answer = ClientChatMembers.of(page);
            if (answer != null) {
                members = answer.members;
            }
        }
        Map<String, CharacterAppearance> byAccount =
                new HashMap<String, CharacterAppearance>();
        for (CharacterAppearance appearance
                : ClientCharacterAppearanceCache.snapshot().values()) {
            if (appearance != null && appearance.hasCharacter()
                    && appearance.getAccountName().length() > 0) {
                byAccount.put(appearance.getAccountName()
                        .toLowerCase(Locale.ROOT), appearance);
            }
        }
        CharacterRosterSnapshot snapshot =
                ClientCharacterRosterCache.getSnapshot();
        CharacterSummary active = snapshot == null
                ? null : snapshot.getActiveCharacter();
        List<String> online = new ArrayList<String>();
        if (this.mc.thePlayer.sendQueue != null
                && this.mc.thePlayer.sendQueue.playerInfoList != null) {
            for (Object value : this.mc.thePlayer.sendQueue.playerInfoList) {
                if (value instanceof GuiPlayerInfo) {
                    online.add(((GuiPlayerInfo)value).name);
                }
            }
        }
        return mentionCandidatesFor(
                this.mc.thePlayer.getUniqueID(),
                this.mc.thePlayer.getCommandSenderName(),
                active == null ? "" : active.getName(),
                active == null ? null : active.getCharacterId(),
                members, online, byAccount);
    }

    static List<ChatMentionCandidate> mentionCandidatesFor(
            UUID selfId, String selfAccount,
            String selfCharacter, UUID selfCharacterId,
            List<LostTalesChatMembersPacket.Member> members,
            List<String> onlineAccounts,
            Map<String, CharacterAppearance> appearancesByAccount) {
        List<ChatMentionCandidate> result =
                new ArrayList<ChatMentionCandidate>();
        for (ChatAccountRole role : ChatAccountRole.mentionable()) {
            String name = role.getDisplayName();
            if (name.length() > 0) {
                result.add(ChatMentionCandidate.role("role:" + role.getId(),
                        name, role.mentionNames(), role.getColor()));
            }
        }
        result.add(candidate(selfId == null ? "self" : selfId.toString(),
                selfAccount, selfCharacter,
                selfId == null ? "" : selfId.toString(),
                selfCharacterId == null ? "" : selfCharacterId.toString()));
        List<ChatMentionCandidate> here = new ArrayList<ChatMentionCandidate>();
        List<ChatMentionCandidate> absent = new ArrayList<ChatMentionCandidate>();
        Set<String> listedAccounts = new HashSet<String>();
        for (LostTalesChatMembersPacket.Member member : members) {
            if (member == null || member.isNpc()
                    || member.getPlayerId() == null
                    || member.getPlayerId().equals(selfId)
                    || LostTalesChatMessagePacket.isSystemSender(
                            member.getPlayerId())) {
                continue;
            }
            listedAccounts.add(member.getAccount().toLowerCase(Locale.ROOT));
            String character = member.getCharacterId() == null ? ""
                    : member.getName();
            (member.isOnline() ? here : absent).add(candidate(
                    member.getPlayerId() + (member.getCharacterId() == null
                            ? "" : ":" + member.getCharacterId()),
                    member.getAccount(), character,
                    member.getPlayerId().toString(),
                    member.getCharacterId() == null ? ""
                            : member.getCharacterId().toString()));
        }
        for (String account : onlineAccounts) {
            if (account == null || account.trim().length() == 0
                    || account.equalsIgnoreCase(selfAccount)
                    || listedAccounts.contains(account.toLowerCase(Locale.ROOT))) {
                continue;
            }
            CharacterAppearance appearance = appearancesByAccount.get(
                    account.toLowerCase(Locale.ROOT));
            String key = appearance == null
                    ? "account:" + account.toLowerCase(Locale.ROOT)
                    : appearance.getPlayerId().toString();
            here.add(candidate(key, account, appearance == null
                    ? "" : appearance.getCharacterName(),
                    appearance == null ? ""
                            : appearance.getPlayerId().toString(),
                    appearance == null || appearance.getCharacterId() == null
                            ? "" : appearance.getCharacterId().toString()));
        }
        Collections.sort(here, BY_DISPLAY_NAME);
        Collections.sort(absent, BY_DISPLAY_NAME);
        result.addAll(here);
        result.addAll(absent);
        return result;
    }

    private static final Comparator<ChatMentionCandidate> BY_DISPLAY_NAME =
            new Comparator<ChatMentionCandidate>() {
                @Override
                public int compare(ChatMentionCandidate left,
                                   ChatMentionCandidate right) {
                    return left.getDisplayName().compareToIgnoreCase(
                            right.getDisplayName());
                }
            };

    private static ChatMentionCandidate candidate(
            String key, String account, String character,
            String accountId, String characterId) {
        String display = character == null
                || character.trim().length() == 0 ? account : character;
        return ChatMentionCandidate.player(key, display, accountId,
                characterId, Arrays.asList(account, character));
    }

    static boolean sameCandidates(List<ChatMentionCandidate> left,
                                  List<ChatMentionCandidate> right) {
        if (left.size() != right.size()) {
            return false;
        }
        for (int index = 0; index < left.size(); index++) {
            ChatMentionCandidate a = left.get(index);
            ChatMentionCandidate b = right.get(index);
            if (!a.getKey().equals(b.getKey())
                    || !a.getDisplayName().equals(b.getDisplayName())
                    || !a.getCharacterId().equals(b.getCharacterId())
                    || !a.getAliases().equals(b.getAliases())) {
                return false;
            }
        }
        return true;
    }
}
