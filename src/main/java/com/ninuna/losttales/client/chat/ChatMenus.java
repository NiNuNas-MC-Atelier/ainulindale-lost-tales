package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatFellowship;
import com.ninuna.losttales.chat.ChatChannelSuggester;
import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.chat.ChatNarrator;
import com.ninuna.losttales.chat.ChatUnseenVoice;
import com.ninuna.losttales.util.LostTalesWords;
import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.chat.ChatReportReason;
import com.ninuna.losttales.chat.ChatStatusLine;
import com.ninuna.losttales.client.render.player.LostTalesCharacterHeadIconRenderer;
import com.ninuna.losttales.client.window.MenuWindow;
import com.ninuna.losttales.client.window.SubWindow;
import com.ninuna.losttales.client.window.SubWindowAnchor;
import com.ninuna.losttales.client.window.SubWindowKind;
import com.ninuna.losttales.client.window.SubWindows;
import com.ninuna.losttales.client.window.TabMark;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowMenus;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.gui.screen.character.CharactersPage;
import com.ninuna.losttales.gui.style.LostTalesUiFlatLayers;
import com.ninuna.losttales.gui.style.LostTalesUiSheet;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatDeletePacket;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.network.packet.LostTalesChatReportPacket;
import com.ninuna.losttales.permission.LostTalesCapability;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiPlayerInfo;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

final class ChatMenus {
    private static final String ENTRY_MESSAGE = "message_player";
    private static final String ENTRY_VIEW_PROFILE = "view_profile";
    private static final String ENTRY_REPLY = "reply";
    private static final String ENTRY_FORWARD = "forward";
    private static final String ENTRY_REACT = "react";
    private static final String ENTRY_COPY = "copy";
    static final String ENTRY_COPY_LINK = "copy_link";
    private static final String ENTRY_COPY_MESSAGE_ID = "copy_message_id";
    private static final String ENTRY_COPY_ACCOUNT_ID = "copy_account_id";
    private static final String ENTRY_COPY_CHARACTER_ID = "copy_character_id";
    private static final String ENTRY_EDIT = "edit";
    private static final String ENTRY_DELETE = "delete";
    private static final String ENTRY_REPORT = "report";
    private static final String ENTRY_REPORT_REASON_PREFIX = "report:";
    private static final String ENTRY_DELETE_CONFIRM = "delete_confirm";
    private static final String ENTRY_IGNORE = "ignore_account";
    private static final String ENTRY_IGNORE_IDENTITY = "ignore_identity";
    private static final int OPERATOR_ACTION_COLOR =
            ChatChannel.OPERATOR.getDisplayColor();
    private static final String ENTRY_MUTE_ACCOUNT = "mute_account";
    private static final String ENTRY_UNMUTE_ACCOUNT = "unmute_account";
    private static final String ENTRY_NARRATOR = "characters:narrator";
    private static final String ENTRY_STATUS_PREFIX = "characters:status:";
    private static final String ENTRY_STATUS_LINE = "characters:status_line";
    private static final String ENTRY_CHARACTER_PREFIX = "characters:char:";
    private static final String ENTRY_STATUS_LINE_KEEP = "status_line:keep";
    private static final String ENTRY_STATUS_LINE_CLEAR = "status_line:clear";

    interface Host {
        void sendCommand(String command);

        void identityChosen();

        void forward(ConversationPage page, long messageId);
    }

    static final class MessageAim {
        final int chatLineId;
        final long messageId;
        final String text;
        final String account;
        final String identity;
        final boolean fromDiscord;
        final UUID senderId;
        final ConversationPage page;
        final String toolbarWindowId;
        final ConversationPage copy;
        boolean confirmingDelete;

        MessageAim(int chatLineId, long messageId, String text, String account,
                   String identity, boolean fromDiscord, UUID senderId,
                   ConversationPage page, String toolbarWindowId,
                   ConversationPage copy) {
            this.chatLineId = chatLineId;
            this.messageId = messageId;
            this.text = text;
            this.account = account;
            this.identity = identity;
            this.fromDiscord = fromDiscord;
            this.senderId = senderId;
            this.page = page;
            this.toolbarWindowId = toolbarWindowId;
            this.copy = copy;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof MessageAim
                    && ((MessageAim)other).chatLineId == this.chatLineId;
        }

        @Override
        public int hashCode() {
            return this.chatLineId;
        }
    }

    private final WindowMenus menus;
    private final SubWindows windows;
    private final ChatPageActions pageActions;
    private final ChatComposer composer;
    private final ChatNoticeSink notices;
    private final Host host;
    private Minecraft mc;
    private GuiTextField field;
    private int screenWidth;
    private int screenHeight;
    private long pendingReactionTarget = ChatMessageIds.NONE;
    private ConversationPage pendingReactionCopy;

    ChatMenus(WindowMenus menus, SubWindows windows, ChatPageActions pageActions,
              ChatComposer composer, ChatNoticeSink notices, Host host) {
        this.menus = menus;
        this.windows = windows;
        this.pageActions = pageActions;
        this.composer = composer;
        this.notices = notices;
        this.host = host;
        menus.register(ChatSubWindows.MESSAGE, new MessageSource());
        menus.register(ChatSubWindows.REPORT, new ReportSource());
        menus.register(ChatSubWindows.FORWARD, new ForwardSource());
        menus.register(ChatSubWindows.PERSON, new PersonSource());
        menus.register(ChatSubWindows.CHARACTERS, new CharacterSource());
        menus.register(ChatSubWindows.STATUS_LINE, new StatusLineSource());
    }

    void bind(Minecraft mc, GuiTextField field, int screenWidth,
              int screenHeight) {
        this.mc = mc;
        this.field = field;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    boolean isOpen(SubWindowKind kind) {
        return this.menus.isOpen(kind);
    }

    int messageMenuChatLineId() {
        MessageAim aim = openMessageAim();
        return aim == null ? 0 : aim.chatLineId;
    }

    ChatFrame toolbarMenuFrame() {
        MessageAim aim = openMessageAim();
        return aim == null || aim.toolbarWindowId == null ? null
                : ChatFrame.find(aim.toolbarWindowId);
    }

    private MessageAim openMessageAim() {
        return this.menus.isOpen(ChatSubWindows.MESSAGE)
                ? messageOf(this.menus.menu(ChatSubWindows.MESSAGE)) : null;
    }

    long takeReactionTarget() {
        long target = this.pendingReactionTarget;
        this.pendingReactionTarget = ChatMessageIds.NONE;
        return target;
    }

    ConversationPage takeReactionCopy() {
        ConversationPage copy = this.pendingReactionCopy;
        this.pendingReactionCopy = null;
        return copy;
    }

    private static MessageAim messageOf(MenuWindow menu) {
        return menu.about() instanceof MessageAim ? (MessageAim)menu.about()
                : null;
    }

    private static LostTalesChatCard.Target targetOf(MenuWindow menu) {
        return menu.about() instanceof LostTalesChatCard.Target
                ? (LostTalesChatCard.Target)menu.about() : null;
    }

    private boolean stillHeld(int chatLineId) {
        GuiNewChat chat = this.mc == null || this.mc.ingameGUI == null ? null
                : this.mc.ingameGUI.getChatGUI();
        return ChatWindowLines.messageHistory(chat) == null
                || ChatWindowLines.holdsLine(chat, chatLineId);
    }

    static void addEveryConversation(Minecraft mc,
                                     List<MenuWindow.Entry> entries,
                                     String filter) {
        for (ConversationPage page : channelPages(false)) {
            String name = ClientChatChannelState.displayName(page);
            if (page.answers(filter)) {
                entries.add(new MenuWindow.Entry(page.id(), name,
                        ChatLayout.isMuted(page),
                        ClientChatChannelState.displayColor(page), page));
            }
        }
        for (String name : whisperCandidates(mc)) {
            ConversationPage conversation = ConversationPage.whisper(name, "");
            if (conversation != null
                    && WindowMenus.matchesFilter(name, filter)) {
                entries.add(new MenuWindow.Entry(conversation.id(), name,
                        ChatLayout.isMuted(conversation), -1, conversation));
            }
        }
        for (ConversationPage npc : ChatLayout.npcConversations(false)) {
            String name = npc.title();
            if (npc.answers(filter)) {
                entries.add(new MenuWindow.Entry(npc.id(), name,
                        npc.isMuted(), -1, npc));
            }
        }
    }

    static List<ConversationPage> channelPages(boolean closedOnly) {
        List<ConversationPage> result = new ArrayList<ConversationPage>();
        for (ChatChannel channel : ChatChannel.presentationOrder()) {
            if (channel == ChatChannel.FELLOWSHIP) {
                for (ChatFellowship fellowship : ClientChatIdentitySelection.fellowships()) {
                    ConversationPage page = ConversationPage.of(channel, ConversationPage.ownerKeyOf(fellowship.getId()));
                    if (ClientChatChannelState.isAvailable(page)
                            && !(closedOnly && ChatLayout.isOpen(page))) {
                        result.add(page);
                    }
                }
            } else if (ClientChatChannelState.isAvailable(channel)
                    && !(closedOnly && ChatLayout.isOpen(channel))) {
                result.add(ConversationPage.of(channel));
            }
        }
        return result;
    }

    private static List<String> whisperCandidates(Minecraft mc) {
        if (mc == null || mc.thePlayer == null || mc.thePlayer.sendQueue == null
                || mc.thePlayer.sendQueue.playerInfoList == null) {
            return new ArrayList<String>();
        }
        List<String> accounts = new ArrayList<String>();
        for (Object value : mc.thePlayer.sendQueue.playerInfoList) {
            if (value instanceof GuiPlayerInfo) {
                accounts.add(((GuiPlayerInfo)value).name);
            }
        }
        return whisperCandidates(mc.thePlayer.getCommandSenderName(),
                accounts);
    }

    static List<String> whisperCandidates(String self, List<String> accounts) {
        List<String> result = new ArrayList<String>();
        for (String account : accounts) {
            if (account == null || account.trim().length() == 0
                    || account.equalsIgnoreCase(self)) {
                continue;
            }
            String name = account.trim();
            boolean seen = false;
            for (String kept : result) {
                if (kept.equalsIgnoreCase(name)) {
                    seen = true;
                    break;
                }
            }
            if (!seen) {
                result.add(name);
            }
        }
        Collections.sort(result, String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    static TabMark closedMark() {
        return TabMark.combined(closedConversations());
    }

    static int closedUnreadCount() {
        int total = 0;
        for (ConversationPage page : closedConversations()) {
            total += ClientChatChannelViews.unreadCount(page);
        }
        return Math.min(ClientChatChannelViews.MAX_UNREAD + 1, total);
    }

    private static List<ConversationPage> closedConversations() {
        List<ConversationPage> closed = new ArrayList<ConversationPage>(channelPages(true));
        closed.addAll(ChatLayout.npcConversations(true));
        return closed;
    }

    boolean openMessageMenu(int mouseX, int mouseY) {
        String text = LostTalesChatClipboard.messageTextAt(
                this.mc.ingameGUI.getChatGUI(), this.mc, mouseX, mouseY);
        if (text.length() == 0) {
            return false;
        }
        LostTalesChatOverlayRenderer.Band band =
                LostTalesChatOverlayRenderer.bandAt(this.mc,
                        (float)WindowPlacement.preciseMouseX(this.mc,
                                this.screenWidth),
                        (float)WindowPlacement.preciseMouseY(this.mc,
                                this.screenHeight));
        if (band == null || band.lines == null
                || band.viewIndex >= band.lines.size()
                || band.lines.get(band.viewIndex) == null) {
            return false;
        }
        this.menus.show(ChatSubWindows.MESSAGE, messageAim(text,
                        band.lines.get(band.viewIndex).getChatLineID(),
                        band.lines, band.viewIndex, null, band.frame.view),
                WindowMenus.hangingFrom(pointerAnchor(mouseX, mouseY)), false);
        return true;
    }

    boolean toggleToolbarMessageMenu(ChatFrame frame, int chatLineId,
                                     int row, SubWindowAnchor anchor) {
        if (frame == null || row < 0 || row >= frame.lines.size()) {
            return false;
        }
        String text = LostTalesChatClipboard.messageTextOf(frame.lines, row);
        if (text.length() == 0) {
            return false;
        }
        this.menus.show(ChatSubWindows.MESSAGE, messageAim(text, chatLineId,
                        frame.lines, row, frame.windowId, frame.view),
                WindowMenus.hangingFrom(anchor), true);
        return true;
    }

    private SubWindowAnchor pointerAnchor(int mouseX, int mouseY) {
        return SubWindowAnchor.inward(mouseX, mouseY, mouseX, mouseY,
                ChatFrame.drawnAt(mouseX, mouseY), this.screenWidth,
                this.screenHeight);
    }

    private static MessageAim messageAim(String text, int chatLineId,
                                         List<ChatLine> lines, int viewIndex,
                                         String toolbarWindowId,
                                         ConversationPage copy) {
        long messageId = ClientChatMessageIds.messageIdOf(chatLineId);
        ClientChatMessages.Remembered remembered =
                ClientChatMessages.get(messageId);
        ConversationPage page = ClientChatChannelViews.pageOf(chatLineId);
        if (remembered != null) {
            return new MessageAim(chatLineId, messageId, text,
                    remembered.packet.getAccountName(),
                    remembered.packet.getIdentityName(),
                    LostTalesChatMessagePacket.isDiscordSender(
                            remembered.packet.getSenderId()),
                    remembered.packet.getSenderId(), page, toolbarWindowId, copy);
        }
        return new MessageAim(chatLineId, messageId, text,
                messageAccount(lines, viewIndex, chatLineId),
                messageIdentity(lines, viewIndex, chatLineId),
                isFromDiscord(lines, chatLineId), null, page, toolbarWindowId,
                copy);
    }

    private final class MessageSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            MessageAim aim = messageOf(menu);
            return aim != null
                    && (aim.page == null || ChatLayout.isOpen(aim.page))
                    && stillHeld(aim.chatLineId);
        }

        @Override
        public void rebuild(MenuWindow menu) {
            menu.setTitle(null, LostTalesUiSheet.MORE);
            menu.setRows(messageRows(messageOf(menu)));
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            return actOnMessage(menu, entry, window);
        }
    }

    private List<MenuWindow.Entry> messageRows(MessageAim aim) {
        List<MenuWindow.Entry> entries = new ArrayList<MenuWindow.Entry>();
        if (aim.confirmingDelete) {
            MenuWindow.Entry confirm = new MenuWindow.Entry(
                    ENTRY_DELETE_CONFIRM, StatCollector.translateToLocal(
                            "gui.losttales.chat.message.delete.confirm"))
                    .withSprite(LostTalesUiSheet.TRASH,
                            LostTalesUiSheet.TRASH_LIT, false);
            entries.add(isOwnMessage(aim) ? confirm
                    : confirm.withLabelColor(OPERATOR_ACTION_COLOR));
            return entries;
        }
        entries.add(action(ENTRY_REACT, "gui.losttales.chat.message.react",
                LostTalesChatPresentation.whyNotReactable(aim.chatLineId)));
        entries.add(action(ENTRY_REPLY, "gui.losttales.chat.message.reply",
                LostTalesChatPresentation.whyNotRepliable(aim.chatLineId)));
        entries.add(action(ENTRY_FORWARD, "gui.losttales.chat.message.forward",
                LostTalesChatPresentation.whyNotForwardable(aim.chatLineId)));
        entries.add(new MenuWindow.Entry(ENTRY_COPY,
                StatCollector.translateToLocal(
                        "gui.losttales.chat.message.copy")));
        entries.add(action(ENTRY_COPY_LINK,
                "gui.losttales.chat.message.copy_link",
                whyNotLinkable(aim.chatLineId)));
        // The server checks this too. Operators can remove any message but not edit it.
        if (isOwnMessage(aim) || canModerateMessage(aim)) {
            entries.add(MenuWindow.Entry.separator());
        }
        if (isOwnMessage(aim)) {
            entries.add(action(ENTRY_EDIT, "gui.losttales.chat.message.edit",
                    whyNotEditable(aim.messageId)));
            entries.add(new MenuWindow.Entry(ENTRY_DELETE,
                    StatCollector.translateToLocal(
                            "gui.losttales.chat.message.delete"))
                    .withSprite(LostTalesUiSheet.TRASH,
                            LostTalesUiSheet.TRASH_LIT, false));
        } else if (canModerateMessage(aim)) {
            entries.add(new MenuWindow.Entry(ENTRY_DELETE,
                    StatCollector.translateToLocal(
                            "gui.losttales.chat.message.delete"))
                    .withSprite(LostTalesUiSheet.TRASH,
                            LostTalesUiSheet.TRASH_LIT, false)
                    .withLabelColor(OPERATOR_ACTION_COLOR));
        }
        entries.add(MenuWindow.Entry.separator());
        entries.add(action(ENTRY_REPORT, "gui.losttales.chat.message.report",
                whyNotReportable(aim))
                .withLabelColor(OPERATOR_ACTION_COLOR)
                .withSprite(LostTalesUiSheet.EXCLAMATION,
                        LostTalesUiSheet.EXCLAMATION_REPORT, false));
        if (mayCopyIds() && ChatMessageIds.isServerId(aim.messageId)) {
            entries.add(MenuWindow.Entry.separator());
            entries.add(copyIdRow(ENTRY_COPY_MESSAGE_ID,
                    "gui.losttales.chat.message.copy_id"));
        }
        return entries;
    }

    private static boolean mayCopyIds() {
        return ClientChatChannelState.holds(LostTalesCapability.CHAT_COPY_IDS);
    }

    private static MenuWindow.Entry copyIdRow(String id, String langKey) {
        return new MenuWindow.Entry(id, StatCollector.translateToLocal(langKey))
                .withSprite(LostTalesUiSheet.COPY_ID,
                        LostTalesUiSheet.COPY_ID_LIT, false);
    }

    private void copyId(String id) {
        if (LostTalesChatClipboard.copy(id)) {
            this.notices.showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.copied"));
        }
    }

    private boolean actOnMessage(MenuWindow menu, MenuWindow.Entry entry,
                                 SubWindow window) {
        MessageAim aim = messageOf(menu);
        if (ENTRY_DELETE.equals(entry.id)) {
            if (!isOwnMessage(aim) && !canModerateMessage(aim)) {
                return false;
            }
            aim.confirmingDelete = true;
            menu.setRows(messageRows(aim));
            this.windows.refit(window);
            return true;
        }
        if (ENTRY_REACT.equals(entry.id)) {
            this.pendingReactionTarget = aim.messageId;
            this.pendingReactionCopy = aim.copy;
        } else if (ENTRY_REPLY.equals(entry.id)) {
            startReply(aim);
        } else if (ENTRY_EDIT.equals(entry.id)) {
            startEdit(aim);
        } else if (ENTRY_DELETE_CONFIRM.equals(entry.id)) {
            confirmDelete(aim);
        } else if (ENTRY_COPY.equals(entry.id)) {
            if (LostTalesChatClipboard.copy(aim.text)) {
                this.notices.showNotice(StatCollector.translateToLocal(
                        "gui.losttales.chat.copied"));
            }
        } else if (ENTRY_COPY_LINK.equals(entry.id)) {
            String link = messageLinkFor(aim.chatLineId);
            if (link != null && LostTalesChatClipboard.copy(link)) {
                this.notices.showNotice(StatCollector.translateToLocal(
                        "gui.losttales.chat.copied"));
            }
        } else if (ENTRY_COPY_MESSAGE_ID.equals(entry.id)
                && ChatMessageIds.isServerId(aim.messageId)) {
            copyId(Long.toString(aim.messageId));
        } else if (ENTRY_REPORT.equals(entry.id)) {
            this.menus.show(ChatSubWindows.REPORT, aim,
                    WindowMenus.hangingFrom(WindowMenus.inPlaceOf(window)),
                    false);
        } else if (ENTRY_FORWARD.equals(entry.id)
                && ChatMessageIds.isServerId(aim.messageId)) {
            this.menus.show(ChatSubWindows.FORWARD,
                    Long.valueOf(aim.messageId),
                    WindowMenus.hangingFrom(WindowMenus.inPlaceOf(window)),
                    false);
        }
        return false;
    }

    void toggleForward(long messageId, SubWindowAnchor anchor) {
        if (ChatMessageIds.isServerId(messageId)) {
            this.menus.show(ChatSubWindows.FORWARD, Long.valueOf(messageId),
                    WindowMenus.hangingFrom(anchor), true);
        }
    }

    private final class ForwardSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof Long;
        }

        @Override
        public void prepare(MenuWindow menu) {
            menu.openField(StatCollector.translateToLocal(
                            "gui.losttales.chat.forward.prompt"),
                    null, LostTalesUiSheet.FORWARD,
                    MenuWindow.MAX_FILTER_LENGTH, false);
        }

        @Override
        public void rebuild(MenuWindow menu) {
            menu.setTitle(null, LostTalesUiSheet.FORWARD);
            menu.setRows(forwardRows(menu.filter()));
        }

        @Override
        public boolean readsAsTyped() {
            return true;
        }

        @Override
        public MenuWindow.Entry firstFound(MenuWindow menu) {
            return WindowMenus.firstTyped(menu);
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            ConversationPage page = ConversationPage.from(WindowPage.fromId(entry.id));
            if (page != null && menu.about() instanceof Long) {
                ChatMenus.this.host.forward(page,
                        ((Long)menu.about()).longValue());
            }
            return false;
        }
    }

    private List<MenuWindow.Entry> forwardRows(String filter) {
        List<MenuWindow.Entry> entries = new ArrayList<MenuWindow.Entry>();
        List<MenuWindow.Entry> open = new ArrayList<MenuWindow.Entry>();
        java.util.Set<ConversationPage> listed = new java.util.HashSet<ConversationPage>();
        for (WindowPage each : WindowLayout.order()) {
            ConversationPage page = ConversationPage.from(each);
            page = page == null ? null : page.conversation();
            if (page != null && listed.add(page) && forwardsInto(page)
                    && page.answers(filter)) {
                open.add(new MenuWindow.Entry(page.id(), page.title(),
                        page.isMuted(), page.tone(), page));
            }
        }
        WindowMenus.addSection(entries, StatCollector.translateToLocal(
                "gui.losttales.window.search.open"), open);
        List<MenuWindow.Entry> channels = new ArrayList<MenuWindow.Entry>();
        for (ConversationPage page : channelPages(true)) {
            String name = ClientChatChannelState.displayName(page);
            if (forwardsInto(page) && page.answers(filter)) {
                channels.add(new MenuWindow.Entry(page.id(), name,
                        ChatLayout.isMuted(page),
                        ClientChatChannelState.displayColor(page), page));
            }
        }
        WindowMenus.addSection(entries, StatCollector.translateToLocal(
                "gui.losttales.chat.open.channels"), channels);
        List<MenuWindow.Entry> players = new ArrayList<MenuWindow.Entry>();
        for (String name : whisperCandidates(this.mc)) {
            ConversationPage conversation = ConversationPage.whisper(name, "");
            if (conversation != null && !ChatLayout.isOpen(conversation)
                    && forwardsInto(conversation)
                    && WindowMenus.matchesFilter(name, filter)) {
                players.add(new MenuWindow.Entry(conversation.id(), name,
                        ChatLayout.isMuted(conversation), -1, conversation));
            }
        }
        WindowMenus.addSection(entries, StatCollector.translateToLocal(
                "gui.losttales.chat.open.players"), players);
        if (entries.isEmpty()) {
            entries.add(MenuWindow.Entry.passive(StatCollector.translateToLocal(
                    "gui.losttales.window.search.none")));
        }
        return entries;
    }

    private static boolean forwardsInto(ConversationPage page) {
        return !page.isNpc() && ClientChatChannelState.canSend(page);
    }

    private static MenuWindow.Entry action(String id, String labelKey,
                                           String why) {
        MenuWindow.Entry entry = new MenuWindow.Entry(id,
                StatCollector.translateToLocal(labelKey));
        return why.length() == 0 ? entry : entry.unavailable(why);
    }

    private String whyNotReportable(MessageAim aim) {
        String unnamed = LostTalesChatPresentation.unnamedReason(aim.chatLineId);
        if (unnamed.length() > 0) {
            return unnamed;
        }
        if (isOwnMessage(aim)) {
            return StatCollector.translateToLocal("gui.losttales.chat.report.own");
        }
        if (aim.senderId == null
                || LostTalesChatMessagePacket.isSystemSender(aim.senderId)) {
            return StatCollector.translateToLocal(
                    "gui.losttales.chat.report.not_player");
        }
        return "";
    }

    private final class ReportSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return messageOf(menu) != null;
        }

        @Override
        public void prepare(MenuWindow menu) {
            menu.openField(StatCollector.translateToLocal(
                            "gui.losttales.chat.report.prompt"),
                    null, LostTalesUiSheet.EXCLAMATION,
                    ChatConsoleEvent.Report.MAX_NOTE_LENGTH, false);
        }

        @Override
        public void rebuild(MenuWindow menu) {
            menu.setTitle(null, LostTalesUiSheet.EXCLAMATION);
            menu.setRows(reportRows());
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            sendReport(messageOf(menu), entry.id, menu.filter());
            return false;
        }
    }

    private static List<MenuWindow.Entry> reportRows() {
        List<MenuWindow.Entry> entries = new ArrayList<MenuWindow.Entry>();
        for (ChatReportReason reason : ChatReportReason.values()) {
            entries.add(new MenuWindow.Entry(
                    ENTRY_REPORT_REASON_PREFIX + reason.name(),
                    StatCollector.translateToLocal(reason.langKey())));
        }
        return entries;
    }

    private static void sendReport(MessageAim aim, String entryId,
                                   String note) {
        ChatReportReason reason = null;
        for (ChatReportReason known : ChatReportReason.values()) {
            if ((ENTRY_REPORT_REASON_PREFIX + known.name()).equals(entryId)) {
                reason = known;
            }
        }
        if (reason == null || aim == null
                || !ChatMessageIds.isServerId(aim.messageId)) {
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new LostTalesChatReportPacket(aim.messageId, reason, note));
    }

    static String whyNotEditable(long messageId) {
        ClientChatMessages.Remembered held = ClientChatMessages.get(messageId);
        if (held == null) {
            return StatCollector.translateToLocal(
                    "gui.losttales.chat.message.edit.unheld");
        }
        return held.packet.getReply().isForward()
                ? StatCollector.translateToLocal(
                        "gui.losttales.chat.message.edit.forward")
                : "";
    }

    static String whyNotLinkable(int chatLineId) {
        if (messageLinkFor(chatLineId) != null) {
            return "";
        }
        String unnamed = LostTalesChatPresentation.unnamedReason(chatLineId);
        return unnamed.length() > 0 ? unnamed : StatCollector.translateToLocal(
                "gui.losttales.chat.message.not_linkable");
    }

    static String messageLinkFor(int chatLineId) {
        long messageId = ClientChatMessageIds.messageIdOf(chatLineId);
        ConversationPage page = ClientChatChannelViews.pageOf(chatLineId);
        return page == null ? null : ChatChannelSuggester.messageLink(
                page.getChannel(), page.getOwnerKey(), messageId);
    }

    boolean openPersonMenu(LostTalesChatCard.Target person, int mouseX,
                           int mouseY) {
        if (person == null || person.role != null || person.npcIdentity
                || person.playerId == null
                || (person.accountName.length() == 0 && person.characterId == null)
                || LostTalesChatMessagePacket.DISCORD_SENDER_ID.equals(
                        person.playerId)
                || ChatNarrator.SENDER_ID.equals(person.playerId)
                || ChatUnseenVoice.SENDER_ID.equals(person.playerId)
                || LostTalesChatMessagePacket.isSystemSender(person.playerId)
                || (isSelf(person) && !mayCopyIds())) {
            return false;
        }
        this.menus.show(ChatSubWindows.PERSON, person,
                WindowMenus.hangingFrom(pointerAnchor(mouseX, mouseY)), false);
        return true;
    }

    private final class PersonSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return targetOf(menu) != null;
        }

        @Override
        public void rebuild(MenuWindow menu) {
            LostTalesChatCard.Target target = targetOf(menu);
            menu.setTitle(target.windowTitle(), null);
            menu.setRows(personRows(target));
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            return actOnPerson(targetOf(menu), entry);
        }
    }

    private static boolean isSelf(LostTalesChatCard.Target person) {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft.thePlayer != null && person.playerId != null
                && person.playerId.equals(minecraft.thePlayer.getUniqueID());
    }

    private static String personName(LostTalesChatCard.Target person) {
        return LostTalesChatVisualStyle.removeColorCodes(
                person.identityName).trim();
    }

    private static List<MenuWindow.Entry> personRows(
            LostTalesChatCard.Target person) {
        List<MenuWindow.Entry> entries = new ArrayList<MenuWindow.Entry>();
        String name = personName(person);
        if (person.hasProfile()) {
            entries.add(new MenuWindow.Entry(ENTRY_VIEW_PROFILE,
                    StatCollector.translateToLocal(
                            "gui.losttales.chat.card.view_profile")));
        }
        if (isSelf(person)) {
            addCopyIdRows(entries, person);
            return entries;
        }
        if (!LostTalesChatMessagePacket.isDiscordSender(person.playerId)) {
            entries.add(new MenuWindow.Entry(ENTRY_MESSAGE,
                    StatCollector.translateToLocalFormatted(
                            "gui.losttales.chat.message.whisper",
                            name.length() > 0 ? name : person.accountName)));
        }
        if (!entries.isEmpty()) {
            entries.add(MenuWindow.Entry.separator());
        }
        boolean identityRow = name.length() > 0 && !person.accountIdentity
                && person.characterId != null;
        if (identityRow) {
            entries.add(new MenuWindow.Entry(ENTRY_IGNORE_IDENTITY,
                    StatCollector.translateToLocalFormatted(
                            ClientChatIgnores.isIgnoredCharacter(
                                    person.characterId)
                                    ? "gui.losttales.chat.message.unignore"
                                    : "gui.losttales.chat.message.ignore",
                            name)));
        }
        if (person.accountName.length() == 0) {
            addCopyIdRows(entries, person);
            return entries;
        }
        boolean accountIgnored = ClientChatIgnores.isIgnored(person.playerId);
        entries.add(new MenuWindow.Entry(ENTRY_IGNORE,
                StatCollector.translateToLocalFormatted(
                        identityRow
                                ? accountIgnored
                                        ? "gui.losttales.chat.message.unignore_account"
                                        : "gui.losttales.chat.message.ignore_account"
                                : accountIgnored
                                        ? "gui.losttales.chat.message.unignore"
                                        : "gui.losttales.chat.message.ignore",
                        person.accountName)));
        if (ClientChatChannelState.canModerate()) {
            boolean muted = ClientChatChannelState.isMutedSender(
                    person.playerId);
            entries.add(MenuWindow.Entry.separator());
            entries.add(new MenuWindow.Entry(
                    muted ? ENTRY_UNMUTE_ACCOUNT : ENTRY_MUTE_ACCOUNT,
                    StatCollector.translateToLocalFormatted(muted
                            ? "gui.losttales.chat.message.unmute"
                            : "gui.losttales.chat.message.mute",
                            person.accountName))
                    .withLabelColor(OPERATOR_ACTION_COLOR));
        }
        addCopyIdRows(entries, person);
        return entries;
    }

    private static void addCopyIdRows(List<MenuWindow.Entry> entries,
                                      LostTalesChatCard.Target person) {
        if (!mayCopyIds()
                || LostTalesChatMessagePacket.isDiscordSender(person.playerId)) {
            return;
        }
        if (!entries.isEmpty()) {
            entries.add(MenuWindow.Entry.separator());
        }
        entries.add(copyIdRow(ENTRY_COPY_ACCOUNT_ID,
                "gui.losttales.chat.person.copy_account_id"));
        if (person.characterId != null && !person.accountIdentity) {
            entries.add(copyIdRow(ENTRY_COPY_CHARACTER_ID,
                    "gui.losttales.chat.person.copy_character_id"));
        }
    }

    private boolean actOnPerson(LostTalesChatCard.Target person,
                                MenuWindow.Entry entry) {
        boolean fromDiscord = LostTalesChatMessagePacket.isDiscordSender(
                person.playerId);
        if (ENTRY_IGNORE.equals(entry.id)) {
            toggleIgnore(person);
            return true;
        }
        if (ENTRY_IGNORE_IDENTITY.equals(entry.id)) {
            toggleIgnoreIdentity(person);
            return true;
        }
        if (ENTRY_VIEW_PROFILE.equals(entry.id) && person.hasProfile()) {
            CharactersPage.visit(person.visit());
        } else if (ENTRY_MESSAGE.equals(entry.id)) {
            if (person.accountName.length() > 0) {
                this.pageActions.openWhisperPage(person.accountName,
                        person.identityName);
            } else {
                ConversationPage page = this.pageActions.openWhisperPage(
                        person.identityName, person.identityName);
                if (page != null && person.characterId != null) {
                    ClientChatChannelState.rememberPartnerCharacterId(page,
                            person.characterId);
                }
            }
        } else if (ENTRY_MUTE_ACCOUNT.equals(entry.id)) {
            startMute(muteTarget(fromDiscord, person.accountName));
        } else if (ENTRY_UNMUTE_ACCOUNT.equals(entry.id)) {
            this.host.sendCommand("/losttales chat unmute "
                    + muteTarget(fromDiscord, person.accountName));
        } else if (ENTRY_COPY_ACCOUNT_ID.equals(entry.id)) {
            copyId(person.playerId.toString());
        } else if (ENTRY_COPY_CHARACTER_ID.equals(entry.id)
                && person.characterId != null) {
            copyId(person.characterId.toString());
        }
        return false;
    }

    void toggleCharacterMenu(WindowPage page, SubWindowAnchor anchor) {
        this.menus.show(ChatSubWindows.CHARACTERS, aboutFor(page),
                WindowMenus.hangingFrom(anchor), true);
    }

    boolean isCharacterMenuOutFor(WindowPage page) {
        return this.menus.isOpenFor(ChatSubWindows.CHARACTERS, aboutFor(page));
    }

    private static WindowPage aboutFor(WindowPage page) {
        return page instanceof ConversationPage ? null : page;
    }

    private static WindowPage subjectOf(MenuWindow menu) {
        return menu.about() instanceof WindowPage ? (WindowPage)menu.about()
                : ClientChatChannelState.getSelected();
    }

    private final class CharacterSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return !(menu.about() instanceof WindowPage)
                    || WindowLayout.windowOf((WindowPage)menu.about()) != null;
        }

        @Override
        public void rebuild(MenuWindow menu) {
            WindowPage subject = subjectOf(menu);
            boolean statusOnly = !ClientChatIdentities.picksIdentity(subject);
            if (statusOnly && menu.hasField()) {
                menu.closeField();
            } else if (!statusOnly && !menu.hasField()) {
                menu.openField(StatCollector.translateToLocal(
                                "gui.losttales.chat.character_selection.search"),
                        null, LostTalesUiSheet.SEARCH,
                        MenuWindow.MAX_FILTER_LENGTH, false);
            }
            menu.setTitle(StatCollector.translateToLocal(statusOnly
                    ? "gui.losttales.chat.character_selection.status"
                    : "gui.losttales.chat.sub.characters"), null);
            menu.setRows(characterSelectionEntries(subject, menu.filter(),
                    statusOnly));
        }

        @Override
        public boolean readsAsTyped() {
            return true;
        }

        @Override
        public MenuWindow.Entry firstFound(MenuWindow menu) {
            if (menu.filter().length() == 0) {
                return null;
            }
            for (MenuWindow.Entry entry : menu.entries()) {
                if (entry.isTakeable()
                        && entry.id.startsWith(ENTRY_CHARACTER_PREFIX)) {
                    return entry;
                }
            }
            return null;
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            WindowPage subject = subjectOf(menu);
            if (ENTRY_STATUS_LINE.equals(entry.id)) {
                ChatMenus.this.menus.show(ChatSubWindows.STATUS_LINE,
                        ClientChatPresence.speakerOf(subject),
                        WindowMenus.besideWindow(window), true);
                return true;
            }
            chooseIdentityOrStatus(entry, subject);
            ChatMenus.this.host.identityChosen();
            return ENTRY_NARRATOR.equals(entry.id);
        }
    }

    private List<MenuWindow.Entry> characterSelectionEntries(
            WindowPage subject, String filter, boolean statusOnly) {
        UUID self = this.mc.thePlayer == null ? null
                : this.mc.thePlayer.getUniqueID();
        ConversationPage copy = ConversationPage.from(subject);
        ClientChatIdentities.Identity current = ClientChatIdentities.viewing(copy);
        List<MenuWindow.Entry> entries = new ArrayList<MenuWindow.Entry>();
        if (statusOnly) {
            ClientChatIdentities.Identity shown =
                    ClientChatIdentities.effectiveFor(subject);
            entries.add(MenuWindow.Entry.passive(shown.name)
                    .withPicture(head(self, shown.account ? ""
                            : shown.skinId)));
            WindowMenus.addSection(entries, StatCollector.translateToLocal(
                    "gui.losttales.chat.character_selection.status"),
                    statusRows(subject));
            return entries;
        }
        entries.add(MenuWindow.Entry.passive(ClientChatIdentities.isNarrating(copy)
                ? ChatNames.narrator(LostTalesWords.LANG) : current.name)
                .withPicture(head(self, current.account ? ""
                        : current.skinId)));
        if (ClientChatChannelState.holds(LostTalesCapability.CHAT_NARRATE)) {
            entries.add(new MenuWindow.Entry(ENTRY_NARRATOR,
                    StatCollector.translateToLocal(
                            "gui.losttales.chat.character_selection.narrator"),
                    false, -1, null)
                    .withSprite(LostTalesUiSheet.SPEECH_BUBBLE,
                            LostTalesUiSheet.SPEECH_BUBBLE_HOVER,
                            ClientChatIdentities.isNarrating(copy)));
        }
        WindowMenus.addSection(entries, StatCollector.translateToLocal(
                "gui.losttales.chat.character_selection.characters"),
                characterRows(copy, ClientChatIdentities.characterIdentities(),
                        filter, self));
        WindowMenus.addSection(entries, StatCollector.translateToLocal(
                "gui.losttales.chat.character_selection.lore"),
                characterRows(copy, ClientChatIdentities.loreIdentities(),
                        filter, self));
        if (entries.size() == 1) {
            entries.add(MenuWindow.Entry.passive(
                    StatCollector.translateToLocal(
                            "gui.losttales.chat.character_selection.none")));
        }
        WindowMenus.addSection(entries, StatCollector.translateToLocal(
                "gui.losttales.chat.character_selection.status"),
                statusRows(subject));
        return entries;
    }

    private static List<MenuWindow.Entry> statusRows(WindowPage page) {
        ChatPresenceIdentity speaker = ClientChatPresence.speakerOf(page);
        ChatPresence chosen = ClientChatPresence.chosen(speaker);
        List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
        for (ChatPresence presence : ChatPresence.values()) {
            if (!presence.isChoosable()) {
                continue;
            }
            rows.add(new MenuWindow.Entry(ENTRY_STATUS_PREFIX + presence.name(),
                    StatCollector.translateToLocal(presence.labelKey()), false,
                    -1, null)
                    .withSprite(ChatPresenceMark.markOf(presence),
                            LostTalesUiSheet.PRESENCE_SELECTED,
                            chosen == presence));
        }
        String line = ClientChatPresence.chosenLine(speaker);
        rows.add(new MenuWindow.Entry(ENTRY_STATUS_LINE,
                line.length() == 0 ? StatCollector.translateToLocal(
                        "gui.losttales.chat.status_line.set") : line,
                line.length() > 0, -1, null)
                .withLabel(INLINE_TEXT)
                .withSprite(LostTalesUiSheet.SPEECH_BUBBLE,
                        LostTalesUiSheet.SPEECH_BUBBLE_HOVER, false));
        return rows;
    }

    private static List<MenuWindow.Entry> characterRows(ConversationPage copy,
            List<ClientChatIdentities.Identity> identities,
            String filter, UUID self) {
        List<MenuWindow.Entry> rows = new ArrayList<MenuWindow.Entry>();
        for (ClientChatIdentities.Identity identity : identities) {
            if (WindowMenus.matchesFilter(identity.name, filter)) {
                rows.add(characterEntry(copy,
                        ENTRY_CHARACTER_PREFIX + identity.characterId,
                        identity, self));
            }
        }
        return rows;
    }

    private static MenuWindow.Entry characterEntry(ConversationPage copy,
            String id, ClientChatIdentities.Identity identity,
            UUID self) {
        return new MenuWindow.Entry(id, identity.name, false, -1, null)
                .withPicture(head(self, identity.skinId))
                .chosen(ClientChatIdentities.isSelected(copy, identity));
    }

    private static void chooseIdentityOrStatus(MenuWindow.Entry entry,
                                               WindowPage subject) {
        ConversationPage copy = ConversationPage.from(subject);
        if (ENTRY_NARRATOR.equals(entry.id)) {
            ClientChatIdentities.setNarrating(copy,
                    !ClientChatIdentities.isNarrating(copy));
            return;
        }
        if (entry.id.startsWith(ENTRY_STATUS_PREFIX)) {
            try {
                ClientChatPresence.choose(
                        ClientChatPresence.speakerOf(subject),
                        ChatPresence.valueOf(entry.id.substring(
                                ENTRY_STATUS_PREFIX.length())));
            } catch (IllegalArgumentException ignored) {
                // An unknown status from another version is ignored.
            }
            return;
        }
        if (!entry.id.startsWith(ENTRY_CHARACTER_PREFIX)) {
            return;
        }
        UUID characterId;
        try {
            characterId = UUID.fromString(
                    entry.id.substring(ENTRY_CHARACTER_PREFIX.length()));
        } catch (IllegalArgumentException ignored) {
            return;
        }
        for (ClientChatIdentities.Identity identity
                : ClientChatIdentities.characterIdentities()) {
            if (characterId.equals(identity.characterId)) {
                ClientChatIdentities.select(copy, identity);
                return;
            }
        }
        for (ClientChatIdentities.Identity identity
                : ClientChatIdentities.loreIdentities()) {
            if (characterId.equals(identity.characterId)) {
                ClientChatIdentities.select(copy, identity);
                return;
            }
        }
    }

    private final class StatusLineSource extends WindowMenus.Source {
        @Override
        public boolean stillStands(MenuWindow menu) {
            return menu.about() instanceof ChatPresenceIdentity;
        }

        @Override
        public void prepare(MenuWindow menu) {
            menu.openField(StatCollector.translateToLocal(
                            "gui.losttales.chat.status_line.prompt"),
                    null, LostTalesUiSheet.SPEECH_BUBBLE,
                    ChatStatusLine.MAX_CHARACTERS, true);
            menu.setFilter(ClientChatPresence.chosenLine(
                    (ChatPresenceIdentity)menu.about()));
        }

        @Override
        public void rebuild(MenuWindow menu) {
            ChatPresenceIdentity identity = (ChatPresenceIdentity)menu.about();
            menu.setTitle(null, LostTalesUiSheet.SPEECH_BUBBLE);
            List<MenuWindow.Entry> entries = new ArrayList<MenuWindow.Entry>(2);
            entries.add(new MenuWindow.Entry(ENTRY_STATUS_LINE_KEEP,
                    StatCollector.translateToLocal(
                            "gui.losttales.chat.status_line.keep")));
            if (ClientChatPresence.chosenLine(identity).length() > 0) {
                entries.add(new MenuWindow.Entry(ENTRY_STATUS_LINE_CLEAR,
                        StatCollector.translateToLocal(
                                "gui.losttales.chat.status_line.clear")));
            }
            menu.setRows(entries);
        }

        @Override
        public MenuWindow.Entry firstFound(MenuWindow menu) {
            for (MenuWindow.Entry entry : menu.entries()) {
                if (entry.isTakeable()) {
                    return entry;
                }
            }
            return null;
        }

        @Override
        public boolean act(MenuWindow menu, MenuWindow.Entry entry,
                           SubWindow window, boolean back) {
            ChatPresenceIdentity identity = (ChatPresenceIdentity)menu.about();
            if (ENTRY_STATUS_LINE_KEEP.equals(entry.id)) {
                ClientChatPresence.setLine(identity, menu.filter());
            } else if (ENTRY_STATUS_LINE_CLEAR.equals(entry.id)) {
                ClientChatPresence.setLine(identity, "");
            }
            return false;
        }
    }

    static final MenuWindow.Label INLINE_TEXT = new MenuWindow.Label() {
        @Override
        public int width(FontRenderer font, String text) {
            return ChatInlineText.width(font, text, "");
        }

        @Override
        public void draw(Minecraft minecraft, FontRenderer font, String text,
                         String style, int x, int y, int rgb, int alpha) {
            ChatInlineText.draw(minecraft, font, text, style, x, y, rgb,
                    alpha);
        }
    };

    static MenuWindow.Picture head(final UUID owner, String skinId) {
        final String skin = skinId == null ? "" : skinId;
        return new MenuWindow.Picture() {
            @Override
            public void draw(final Minecraft minecraft, float iconX,
                             float labelTop, int alpha) {
                final float headX = iconX + 1.0F;
                final float headY = labelTop
                        + LostTalesChatOverlayRenderer.HEAD_TOP_OFFSET;
                final float opacity = alpha / 255.0F;
                LostTalesUiFlatLayers.draw(alpha, headX - 1.0F, headY - 1.0F,
                        headX + 10.0F, headY + 10.0F,
                        new LostTalesUiFlatLayers.Layers() {
                            @Override
                            public void draw() {
                                if (skin.length() == 0) {
                                    LostTalesCharacterHeadIconRenderer
                                            .drawAccountHead(minecraft, owner,
                                                    headX, headY, 8.0F, 1.0F,
                                                    opacity);
                                } else {
                                    LostTalesCharacterHeadIconRenderer
                                            .drawSnapshotHead(minecraft, owner,
                                                    skin, headX, headY, 8.0F,
                                                    1.0F, opacity);
                                }
                            }
                        });
            }
        };
    }

    private void startReply(MessageAim aim) {
        if (aim.page == null) {
            return;
        }
        String name = aim.identity.length() > 0 ? aim.identity : aim.account;
        if (!ChatMessageIds.isServerId(aim.messageId)) {
            name = LostTalesChatPresentation.quoteAuthorFor(name);
        }
        this.pageActions.selectChannel(aim.page);
        this.composer.startReply(aim.page, aim.messageId, name, aim.text,
                LostTalesChatPresentation.headOfLine(aim.chatLineId));
    }

    private boolean isOwnMessage(MessageAim aim) {
        return isOwnMessage(aim.messageId, aim.fromDiscord, aim.account,
                this.mc.thePlayer == null ? null
                        : this.mc.thePlayer.getCommandSenderName());
    }

    static boolean isOwnMessage(long messageId, boolean fromDiscord,
                                String account, String self) {
        return ChatMessageIds.isServerId(messageId) && !fromDiscord
                && self != null && account.equalsIgnoreCase(self);
    }

    private static boolean canModerateMessage(MessageAim aim) {
        return ChatMessageIds.isServerId(aim.messageId)
                && ClientChatChannelState.canModerate()
                && !(aim.page != null
                        && aim.page.getChannel() == ChatChannel.SERVER_LOG
                        && LostTalesChatMessagePacket.isServerSender(
                                aim.senderId));
    }

    private void startEdit(MessageAim aim) {
        ClientChatMessages.Remembered remembered =
                ClientChatMessages.get(aim.messageId);
        if (!isOwnMessage(aim) || aim.page == null || remembered == null) {
            return;
        }
        this.pageActions.selectChannel(aim.page);
        this.composer.startEdit(aim.page, aim.messageId);
        String typed = remembered.packet.getTyped().length() > 0
                ? remembered.packet.getTyped() : remembered.packet.getMessage();
        this.field.setText(typed);
        ClientChatChannelState.setDraft(typed);
    }

    private void confirmDelete(MessageAim aim) {
        if (!ChatMessageIds.isServerId(aim.messageId)) {
            return;
        }
        this.composer.forgetEditOf(aim.messageId);
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new LostTalesChatDeletePacket(aim.messageId));
    }

    private void startMute(String target) {
        this.composer.cancelReply();
        String command = "/losttales chat mute " + target + " ";
        this.field.setText(command);
        this.field.setCursorPositionEnd();
        ClientChatChannelState.setDraft(command);
    }

    static String muteTarget(boolean fromDiscord, String account) {
        return fromDiscord ? "discord:" + account : account;
    }

    private void toggleIgnore(LostTalesChatCard.Target person) {
        if (ClientChatIgnores.isIgnored(person.playerId)) {
            ClientChatIgnores.unignore(person.playerId);
            this.notices.showNotice(StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.unignored", person.accountName));
        } else if (ClientChatIgnores.ignore(person.playerId,
                person.accountName)) {
            ClientChatIgnores.rememberName(person.playerId,
                    person.identityName);
            this.notices.showNotice(StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.ignored", person.accountName));
        } else {
            this.notices.showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.ignore_full"));
        }
    }

    private void toggleIgnoreIdentity(LostTalesChatCard.Target person) {
        String name = personName(person);
        if (name.length() == 0 || person.characterId == null) {
            return;
        }
        if (ClientChatIgnores.isIgnoredCharacter(person.characterId)) {
            ClientChatIgnores.unignoreCharacter(person.characterId);
            this.notices.showNotice(StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.unignored", name));
        } else if (ClientChatIgnores.ignoreCharacter(person.playerId,
                person.characterId, name)) {
            this.notices.showNotice(StatCollector.translateToLocalFormatted(
                    "gui.losttales.chat.ignored_identity", name));
        } else {
            this.notices.showNotice(StatCollector.translateToLocal(
                    "gui.losttales.chat.ignore_full"));
        }
    }

    static String messageAccount(List<ChatLine> lines, int index,
                                 int chatLineId) {
        if (lines == null) {
            return "";
        }
        for (int step = 0; step < lines.size(); step++) {
            for (int side = 0; side < 2; side++) {
                int at = side == 0 ? index - step : index + step;
                if (at < 0 || at >= lines.size() || lines.get(at) == null
                        || lines.get(at).getChatLineID() != chatLineId) {
                    continue;
                }
                ClickEvent reply = findReplySuggestion(
                        lines.get(at).func_151461_a());
                if (reply != null) {
                    return replyAccount(reply.getValue());
                }
            }
        }
        return "";
    }

    static String messageIdentity(List<ChatLine> lines, int index,
                                  int chatLineId) {
        if (lines == null) {
            return "";
        }
        for (int step = 0; step < lines.size(); step++) {
            for (int side = 0; side < 2; side++) {
                int at = side == 0 ? index - step : index + step;
                if (at < 0 || at >= lines.size() || lines.get(at) == null
                        || lines.get(at).getChatLineID() != chatLineId) {
                    continue;
                }
                String name = identityOfLine(lines.get(at).func_151461_a());
                if (name.length() > 0) {
                    return name;
                }
            }
        }
        return "";
    }

    static String identityOfLine(IChatComponent line) {
        boolean afterHead = false;
        for (Object value : line) {
            IChatComponent part = (IChatComponent)value;
            if (ChatHeadMarker.decode(part) != null) {
                afterHead = true;
                continue;
            }
            if (!afterHead) {
                continue;
            }
            if (ChatSenderSpan.isSenderName(part)) {
                return part.getUnformattedTextForChat().trim();
            }
        }
        return "";
    }

    static boolean isFromDiscord(List<ChatLine> lines, int chatLineId) {
        for (ChatLine line : lines) {
            if (line == null || line.getChatLineID() != chatLineId) {
                continue;
            }
            for (Object value : line.func_151461_a()) {
                ChatHeadMarker.Data head = ChatHeadMarker.decode(
                        (IChatComponent)value);
                if (head != null) {
                    return head.isDiscordSender();
                }
            }
        }
        return false;
    }

    static String replyAccount(String suggestion) {
        return ChatSenderSpan.accountOf(suggestion);
    }

    static ClickEvent findReplySuggestion(IChatComponent line) {
        return ChatSenderSpan.findSuggestion(line);
    }
}
