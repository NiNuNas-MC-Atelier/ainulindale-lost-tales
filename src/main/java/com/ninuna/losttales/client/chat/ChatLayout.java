package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatFellowship;
import com.ninuna.losttales.client.gui.animation.LostTalesGuiAnimationSample;
import com.ninuna.losttales.client.window.PageCategory;
import com.ninuna.losttales.client.window.PinnedWindows;
import com.ninuna.losttales.client.window.View;
import com.ninuna.losttales.client.window.ViewDefaults;
import com.ninuna.losttales.client.window.Views;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowLayoutStore;
import com.ninuna.losttales.client.window.WindowMenus;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.client.window.WindowPage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ChatLayout {
    private static final List<ConversationPage> FIRST_PAGES =
            Collections.unmodifiableList(Arrays.asList(
                    ConversationPage.of(ChatChannel.GLOBAL),
                    ConversationPage.of(ChatChannel.OOC)));
    private static final List<ConversationPage> CONSOLES =
            Collections.unmodifiableList(Arrays.asList(
                    ConversationPage.of(ChatChannel.CONSOLE),
                    ConversationPage.of(ChatChannel.SERVER_LOG)));
    private static final List<ConversationPage> OPENED_BY_HAND =
            Collections.unmodifiableList(Arrays.asList(
                    ConversationPage.of(ChatChannel.OPERATOR),
                    ConversationPage.of(ChatChannel.CONSOLE),
                    ConversationPage.of(ChatChannel.SERVER_LOG)));
    private static final Map<ConversationPage, ChatLineChoice> NOTIFICATIONS =
            new HashMap<ConversationPage, ChatLineChoice>();
    private static final Map<ConversationPage, ChatLineChoice> FEED_CHOICES =
            new HashMap<ConversationPage, ChatLineChoice>();
    static final int MAX_NPC_CONVERSATIONS = 64;
    private static final Map<ConversationPage, Long> NPC_SPOKEN =
            new LinkedHashMap<ConversationPage, Long>();
    private static long npcTurn;
    private static final Set<ConversationPage> CLOSED_BY_HAND = new HashSet<ConversationPage>();
    private static final Map<String, List<String[]>> CONVERSATIONS =
            new LinkedHashMap<String, List<String[]>>();
    private static final Map<String, Set<String>> CLOSED_CONVERSATIONS =
            new LinkedHashMap<String, Set<String>>();
    private static String conversationsPlace = "";
    private static final Map<String, Panels> PANELS_BY_PAGE = new HashMap<String, Panels>();
    private static final Set<ConversationPage> WAITING = new LinkedHashSet<ConversationPage>();
    private static String collectingWindowId;
    private static double feedOffsetX = 50.0D;
    private static double feedOffsetY = 100.0D;
    private static boolean feedPlaced;
    private static boolean toolbarCollapsed;
    private static boolean installed;

    private static final class Panels {
        boolean areaHidden;
        boolean membersHidden;
        double membersWidth;

        boolean isAsFirst() {
            return !this.areaHidden && !this.membersHidden
                    && this.membersWidth <= 0.0D;
        }
    }

    private ChatLayout() {}

    public static synchronized void install() {
        if (installed) {
            return;
        }
        installed = true;
        ChatFrame.install();
        WindowPlacement.setOwnLineWidths(ChatWindowLines.isAvailable());
        WindowStyle.setAsideTone(new WindowStyle.Tone() {
            @Override
            public int rgb() {
                return LostTalesChatVisualStyle.asideRgb();
            }
        });
        WindowPage.addReader(new WindowPage.Reader() {
            @Override
            public WindowPage read(String id) {
                return ConversationPage.fromId(id);
            }
        });
        WindowLayout.setDefaults(DEFAULT_WINDOWS);
        WindowMenus.registerShared(ChatSubWindows.INBOX, ChatInbox.SOURCE);
        ViewDefaults.addPages(ViewDefaults.CHAT, new ViewDefaults.Pages() {
            @Override
            public List<? extends WindowPage> pages() {
                return chatViewPages();
            }
        });
        ViewDefaults.addPages(ViewDefaults.FELLOWSHIP_CHATS,
                new ViewDefaults.Pages() {
                    @Override
                    public List<? extends WindowPage> pages() {
                        return fellowshipConversations();
                    }
                });
        WindowLayout.addViewPages(new WindowLayout.ViewPages() {
            @Override
            public List<? extends WindowPage> pagesOf(PageCategory category) {
                List<ConversationPage> pages = new ArrayList<ConversationPage>();
                if (category == PageCategory.CONSOLES) {
                    for (ConversationPage console : CONSOLES) {
                        if (ClientChatChannelState.isAvailable(console)) {
                            pages.add(console);
                        }
                    }
                }
                return pages;
            }
        });
        WindowLayoutStore.addPart(PART);
        PinnedWindows.setConversationPainter(
                new PinnedWindows.ConversationPainter() {
                    @Override
                    public void draw(net.minecraft.client.Minecraft minecraft,
                                     Window window, int screenWidth,
                                     int screenHeight,
                                     LostTalesGuiAnimationSample shown) {
                        LostTalesChatOverlayRenderer.drawWindowForScreen(
                                minecraft, window, screenWidth, screenHeight,
                                shown);
                    }
                });
    }

    public static synchronized void reset() {
        install();
        PART.clear();
        WAITING.clear();
        collectingWindowId = null;
        forgetNpcConversations();
        WindowLayout.reset();
    }

    static final Runnable DEFAULT_WINDOWS = new Runnable() {
        @Override
        public void run() {
            WindowLayout.buildView(Views.of(PageCategory.CHANNELS));
        }
    };

    private static synchronized List<ConversationPage> chatViewPages() {
        List<ConversationPage> pages = new ArrayList<ConversationPage>(FIRST_PAGES);
        Iterator<ConversationPage> waiting = WAITING.iterator();
        while (waiting.hasNext()) {
            ConversationPage page = waiting.next();
            if (WindowLayout.isOpen(page)) {
                waiting.remove();
            } else if (!pages.contains(page)) {
                pages.add(page);
            }
        }
        return pages;
    }

    private static List<ConversationPage> fellowshipConversations() {
        List<ConversationPage> conversations = new ArrayList<ConversationPage>();
        for (ChatFellowship fellowship : ClientChatIdentitySelection.fellowships()) {
            ConversationPage page = ConversationPage.of(ChatChannel.FELLOWSHIP,
                    ConversationPage.ownerKeyOf(fellowship.getId()));
            if (page != null && page.isFellowship()) {
                conversations.add(page);
            }
        }
        return conversations;
    }

    public static synchronized ConversationPage frontIn(View view) {
        List<Window> stacked = WindowLayout.stacked();
        for (int index = stacked.size() - 1; index >= 0; index--) {
            Window window = stacked.get(index);
            ConversationPage front = ConversationPage.frontOf(window);
            if (WindowLayout.viewOf(window) == view && front != null
                    && ClientChatChannelState.isSelectable(front)) {
                return front;
            }
        }
        return null;
    }

    public static synchronized boolean isOpen(ConversationPage page) {
        return WindowLayout.windowOf(ConversationPage.row(page)) != null;
    }

    public static synchronized boolean isOpen(ChatChannel channel) {
        return isOpen(ConversationPage.of(channel));
    }

    public static synchronized List<ChatChannel> closedChannels() {
        List<ChatChannel> result = new ArrayList<ChatChannel>();
        for (ChatChannel channel : ChatChannel.presentationOrder()) {
            if (!isOpen(channel)) {
                result.add(channel);
            }
        }
        return result;
    }

    static ChatLineChoice defaultNotification(ConversationPage page) {
        return page != null && page.isWhisper()
                ? ChatLineChoice.EVERYTHING : ChatLineChoice.ONLY_MENTIONS;
    }

    private static ConversationPage sharedRow(ConversationPage page) {
        ConversationPage row = ConversationPage.row(page);
        return row == null ? null : row.conversation();
    }

    public static synchronized ChatLineChoice notification(ConversationPage page) {
        ConversationPage row = sharedRow(page);
        ChatLineChoice choice = row == null ? null : NOTIFICATIONS.get(row);
        return choice == null ? defaultNotification(row) : choice;
    }

    public static synchronized void setNotification(ConversationPage page,
                                                    ChatLineChoice choice) {
        ConversationPage row = sharedRow(page);
        if (row == null || choice == null || notification(row) == choice) {
            return;
        }
        if (choice == defaultNotification(row)) {
            NOTIFICATIONS.remove(row);
        } else {
            NOTIFICATIONS.put(row, choice);
        }
        WindowLayout.persist();
    }

    public static synchronized ChatLineChoice feedChoice(ConversationPage page) {
        ConversationPage row = sharedRow(page);
        ChatLineChoice choice = row == null ? null : FEED_CHOICES.get(row);
        return choice == null ? ChatLineChoice.EVERYTHING : choice;
    }

    public static synchronized void setFeedChoice(ConversationPage page,
                                                  ChatLineChoice choice) {
        ConversationPage row = sharedRow(page);
        if (row == null || choice == null || feedChoice(row) == choice) {
            return;
        }
        if (choice == ChatLineChoice.EVERYTHING) {
            FEED_CHOICES.remove(row);
        } else {
            FEED_CHOICES.put(row, choice);
        }
        WindowLayout.persist();
    }

    public static synchronized boolean isMuted(ConversationPage page) {
        return notification(page) == ChatLineChoice.NOTHING;
    }

    public static synchronized boolean chimes(ConversationPage page, boolean addressed) {
        return page != null && notification(page).lets(addressed);
    }

    static synchronized List<ConversationPage> readersOf(ConversationPage conversation) {
        List<ConversationPage> readers = new ArrayList<ConversationPage>();
        ConversationPage filed = ConversationPage.viewedConversation(conversation);
        if (filed == null) {
            return readers;
        }
        for (WindowPage each : WindowLayout.order()) {
            ConversationPage copy = ConversationPage.from(each);
            if (copy != null && filed.equals(ConversationPage.viewedConversation(copy))) {
                readers.add(copy);
            }
        }
        return readers;
    }

    public static synchronized ConversationPage openReader(ConversationPage conversation,
                                                           String windowId,
                                                           boolean asked) {
        List<ConversationPage> readers = readersOf(conversation);
        if (!readers.isEmpty()) {
            ConversationPage used = ConversationPage.from(
                    WindowLayout.lastUsed(readers.get(0)));
            return used != null && readers.contains(used) ? used : readers.get(0);
        }
        ConversationPage row = ConversationPage.row(conversation);
        ConversationPage opened = WindowLayout.isOpen(row)
                ? ConversationPage.from(WindowLayout.openCopy(row, windowId))
                : asked ? openHere(row, windowId) : openTab(row, windowId);
        String identity = identityHolding(conversation);
        if (opened != null && identity != null) {
            ClientChatIdentities.holdAs(opened, identity);
        }
        return opened;
    }

    private static String identityHolding(ConversationPage conversation) {
        if (conversation.isWhisper()) {
            return conversation.getOwnerKey();
        }
        if (conversation.getChannel() == null || !conversation.getChannel().isScoped()
                || conversation.getOwnerKey().length() == 0) {
            return null;
        }
        if (conversation.getOwnerKey().equals(ClientChatChannelState
                .playedScopeKey(conversation.getChannel()))) {
            return null;
        }
        for (ClientChatIdentities.Identity identity : ClientChatIdentities.inUse()) {
            String key = ConversationPage.ownerKeyOf(identity.characterId);
            if (conversation.getOwnerKey().equals(ClientChatChannelState
                    .scopeOfIdentity(conversation.getChannel(), key))) {
                return key;
            }
        }
        return null;
    }

    static synchronized void forgetCopy(ConversationPage copy) {
        ConversationPage row = ConversationPage.row(copy);
        if (row != null) {
            PANELS_BY_PAGE.remove(row.id());
        }
    }

    static synchronized List<ConversationPage> notificationPages() {
        return writtenPages(NOTIFICATIONS.keySet());
    }

    static synchronized List<ConversationPage> feedChoicePages() {
        return writtenPages(FEED_CHOICES.keySet());
    }

    private static List<ConversationPage> writtenPages(Set<ConversationPage> pages) {
        List<ConversationPage> result = new ArrayList<ConversationPage>();
        for (ConversationPage page : pages) {
            if (!page.isNpc()) {
                result.add(page);
            }
        }
        Collections.sort(result, new Comparator<ConversationPage>() {
            @Override
            public int compare(ConversationPage a, ConversationPage b) {
                return a.id().compareTo(b.id());
            }
        });
        return result;
    }

    public static synchronized boolean opensByItself(ConversationPage page) {
        ConversationPage row = page == null ? null : sharedRow(page);
        return row != null && !OPENED_BY_HAND.contains(row)
                && !CLOSED_BY_HAND.contains(row);
    }

    public static List<ConversationPage> feedPages() {
        return feedPages(ChatLineChoice.EVERYTHING);
    }

    public static List<ConversationPage> mentionFeedPages() {
        return feedPages(ChatLineChoice.ONLY_MENTIONS);
    }

    static ChatLineFilter feedFilter() {
        return ChatLineFilter.of(feedPages(), mentionFeedPages());
    }

    private static List<ConversationPage> feedPages(ChatLineChoice choice) {
        Set<ConversationPage> shown = new LinkedHashSet<ConversationPage>();
        for (ChatChannel channel : ChatChannel.presentationOrder()) {
            ConversationPage page = ConversationPage.of(channel);
            if (ClientChatChannelState.isAvailable(page)) {
                addToFeed(shown, ConversationPage.playedConversation(page), choice);
            }
        }
        for (WindowPage each : WindowLayout.order()) {
            ConversationPage page = ConversationPage.from(each);
            if (page != null && (page.isWhisper() || page.isFellowship())
                    && ClientChatChannelState.isAvailable(page)) {
                addToFeed(shown, ConversationPage.playedConversation(page), choice);
            }
        }
        return new ArrayList<ConversationPage>(shown);
    }

    private static void addToFeed(Set<ConversationPage> shown,
                                  ConversationPage conversation,
                                  ChatLineChoice choice) {
        if (conversation == null || shown.contains(conversation)) {
            return;
        }
        for (ConversationPage reader : readersOf(conversation)) {
            if (PinnedWindows.shows(reader)) {
                return;
            }
        }
        if (feedChoice(conversation) == choice) {
            shown.add(conversation);
        }
    }

    public static synchronized boolean close(ConversationPage page) {
        if (!WindowLayout.close(page)) {
            return false;
        }
        if (isRemembered(page) && !isOpen(page)) {
            CLOSED_BY_HAND.add(sharedRow(page));
        }
        if (page.instance() > 1) {
            ClientChatChannelState.setDraft(page, "");
        }
        return true;
    }

    public static synchronized ConversationPage openWhisper(
            String partner, String identity, String preferredWindowId) {
        return openHere(ConversationPage.whisper(partner, identity), preferredWindowId);
    }

    public static synchronized ConversationPage openTab(ConversationPage page,
                                               String preferredWindowId) {
        ConversationPage row = ConversationPage.row(page);
        int windows = WindowLayout.windows().size();
        ConversationPage opened = ConversationPage.from(WindowLayout.openTab(row,
                preferredWindowId));
        if (opened == null && row != null) {
            WAITING.add(row);
        }
        if (opened != null && WindowLayout.windows().size() > windows) {
            collectingWindowId = WindowLayout.windowOf(opened).getId();
        }
        return opened;
    }

    public static synchronized ConversationPage waitingInOwnWindow() {
        Window window = WindowLayout.window(collectingWindowId);
        if (window == null) {
            return null;
        }
        ConversationPage front = ConversationPage.from(window.getActiveTab());
        if (waits(front)) {
            return front;
        }
        for (WindowPage each : window.getTabs()) {
            ConversationPage page = ConversationPage.from(each);
            if (waits(page)) {
                return page;
            }
        }
        return null;
    }

    private static boolean waits(ConversationPage page) {
        return ClientChatChannelState.isSelectable(page)
                && ClientChatChannelViews.hasUnread(page);
    }

    public static synchronized ConversationPage openConsoles(
            ConversationPage console) {
        return ConversationPage.from(WindowLayout.openInView(
                ConversationPage.row(console),
                Views.of(PageCategory.CONSOLES)));
    }

    public static synchronized ConversationPage openHere(ConversationPage page,
                                                String preferredWindowId) {
        return ConversationPage.from(WindowLayout.openByHand(
                ConversationPage.row(page), preferredWindowId));
    }

    private static boolean isRemembered(ConversationPage page) {
        return page != null && page.isPlaceConversation();
    }

    static synchronized void rememberConversations(String serverKey) {
        if (serverKey == null || serverKey.length() == 0) {
            return;
        }
        List<String[]> open = new ArrayList<String[]>();
        for (Window window : WindowLayout.windows()) {
            for (WindowPage each : window.getTabs()) {
                ConversationPage page = ConversationPage.from(each);
                if (isRemembered(page)) {
                    open.add(new String[] {window.getId(), page.id()});
                }
            }
        }
        Set<String> closed = new LinkedHashSet<String>();
        for (ConversationPage page : CLOSED_BY_HAND) {
            closed.add(page.id());
        }
        CONVERSATIONS.put(serverKey, open);
        CLOSED_CONVERSATIONS.put(serverKey, closed);
        ClientChatIdentities.rememberVoices(serverKey);
    }

    public static synchronized void restoreConversations(String serverKey) {
        conversationsPlace = serverKey == null ? "" : serverKey;
        if (conversationsPlace.length() == 0) {
            return;
        }
        Set<String> closed = CLOSED_CONVERSATIONS.get(conversationsPlace);
        if (closed != null) {
            for (String id : closed) {
                ConversationPage page = ConversationPage.fromId(id);
                if (isRemembered(page)) {
                    CLOSED_BY_HAND.add(page);
                }
            }
        }
        List<String[]> open = CONVERSATIONS.get(conversationsPlace);
        if (open != null) {
            for (String[] entry : open) {
                ConversationPage page = ConversationPage.fromId(entry[1]);
                if (isRemembered(page) && !WindowLayout.holds(page)) {
                    CLOSED_BY_HAND.remove(page.conversation());
                    putBack(page, entry[0]);
                }
            }
        }
        ClientChatIdentities.restoreVoices(conversationsPlace);
    }

    private static void putBack(ConversationPage page, String windowId) {
        Window window = WindowLayout.window(windowId);
        if (window == null) {
            openTab(page, null);
        } else {
            WindowLayout.appendTabs(window, Collections.singletonList(page));
        }
    }

    public static synchronized ConversationPage reopenConversation(ConversationPage page,
                                                          String preferredWindowId) {
        if (page == null || !(page.isWhisper() || page.isFellowship())) {
            return null;
        }
        CLOSED_BY_HAND.remove(sharedRow(page));
        return openReader(page, preferredWindowId, false);
    }

    public static synchronized void closeConversations() {
        rememberConversations(conversationsPlace);
        conversationsPlace = "";
        WAITING.clear();
        collectingWindowId = null;
        forgetNpcConversations();
        CLOSED_BY_HAND.clear();
        List<WindowPage> removed = WindowLayout.removeTabs(
                new WindowLayout.TabFilter() {
                    @Override
                    public boolean matches(WindowPage page) {
                        ConversationPage conversation = ConversationPage.from(page);
                        return conversation != null
                                && (conversation.isWhisper()
                                        || conversation.isFellowship());
                    }
                });
        if (!removed.isEmpty()) {
            WindowLayout.persist();
        }
    }

    public static synchronized void dropFellowshipsLeft() {
        List<WindowPage> removed = WindowLayout.removeTabs(
                new WindowLayout.TabFilter() {
                    @Override
                    public boolean matches(WindowPage page) {
                        return isLeftFellowship(ConversationPage.from(page));
                    }
                });
        boolean changed = !removed.isEmpty();
        for (WindowPage page : removed) {
            ConversationPage copy = ConversationPage.from(page);
            copy.forgetCopy();
            ConversationPage row = ConversationPage.row(copy);
            if (row != null) {
                PANELS_BY_PAGE.remove(row.id());
            }
        }
        Iterator<ConversationPage> closed = CLOSED_BY_HAND.iterator();
        while (closed.hasNext()) {
            if (isLeftFellowship(closed.next())) {
                closed.remove();
                changed = true;
            }
        }
        Iterator<ConversationPage> waiting = WAITING.iterator();
        while (waiting.hasNext()) {
            if (isLeftFellowship(waiting.next())) {
                waiting.remove();
            }
        }
        changed |= forgetLeft(NOTIFICATIONS.keySet().iterator());
        changed |= forgetLeft(FEED_CHOICES.keySet().iterator());
        if (changed) {
            WindowLayout.persist();
        }
    }

    private static boolean isLeftFellowship(ConversationPage page) {
        return page != null && page.isFellowship()
                && !ClientChatIdentitySelection.keepsFellowship(page.getOwnerKey());
    }

    private static boolean forgetLeft(Iterator<ConversationPage> rows) {
        boolean any = false;
        while (rows.hasNext()) {
            if (isLeftFellowship(rows.next())) {
                rows.remove();
                any = true;
            }
        }
        return any;
    }

    public static synchronized void noteNpcSpoke(ConversationPage page) {
        if (page == null || !page.isNpc()) {
            return;
        }
        NPC_SPOKEN.remove(page);
        NPC_SPOKEN.put(page, Long.valueOf(++npcTurn));
        Iterator<ConversationPage> quietest = NPC_SPOKEN.keySet().iterator();
        while (NPC_SPOKEN.size() > MAX_NPC_CONVERSATIONS && quietest.hasNext()) {
            quietest.next();
            quietest.remove();
        }
    }

    static synchronized List<ConversationPage> npcConversations(boolean closedOnly) {
        List<ConversationPage> result = new ArrayList<ConversationPage>();
        for (ConversationPage page : NPC_SPOKEN.keySet()) {
            if (!(closedOnly && isOpen(page))) {
                result.add(page);
            }
        }
        Collections.reverse(result);
        return result;
    }

    public static synchronized void closeQuietNpcConversations(ConversationPage spoke,
                                                               int limit) {
        Map<ConversationPage, Long> open = new LinkedHashMap<ConversationPage, Long>();
        Set<ConversationPage> exempt = new HashSet<ConversationPage>();
        if (spoke != null) {
            exempt.add(spoke);
        }
        for (Window window : WindowLayout.windows()) {
            for (WindowPage each : window.getTabs()) {
                ConversationPage page = ConversationPage.from(each);
                if (page == null || !page.isNpc()) {
                    continue;
                }
                Long turn = NPC_SPOKEN.get(page.conversation());
                open.put(page, turn == null ? Long.valueOf(0L) : turn);
                if (each.equals(window.getActiveTab())
                        || ClientChatChannelState.getDraft(page).length() > 0) {
                    exempt.add(page);
                }
            }
        }
        final List<ConversationPage> closing = npcPagesToClose(open, exempt, limit);
        if (closing.isEmpty()) {
            return;
        }
        WindowLayout.removeTabs(new WindowLayout.TabFilter() {
            @Override
            public boolean matches(WindowPage page) {
                return closing.contains(page);
            }
        });
        WindowLayout.persist();
    }

    static List<ConversationPage> npcPagesToClose(Map<ConversationPage, Long> open,
                                         Set<ConversationPage> exempt, int limit) {
        List<ConversationPage> closing = new ArrayList<ConversationPage>();
        int excess = open.size() - Math.max(0, limit);
        if (excess <= 0) {
            return closing;
        }
        List<Map.Entry<ConversationPage, Long>> quietFirst =
                new ArrayList<Map.Entry<ConversationPage, Long>>(open.entrySet());
        Collections.sort(quietFirst, new Comparator<Map.Entry<ConversationPage, Long>>() {
            @Override
            public int compare(Map.Entry<ConversationPage, Long> a,
                               Map.Entry<ConversationPage, Long> b) {
                return a.getValue().compareTo(b.getValue());
            }
        });
        for (Map.Entry<ConversationPage, Long> entry : quietFirst) {
            if (closing.size() >= excess) {
                break;
            }
            if (!exempt.contains(entry.getKey())) {
                closing.add(entry.getKey());
            }
        }
        return closing;
    }

    private static void forgetNpcConversations() {
        NPC_SPOKEN.clear();
        npcTurn = 0L;
        Iterator<ConversationPage> notified = NOTIFICATIONS.keySet().iterator();
        while (notified.hasNext()) {
            if (notified.next().isNpc()) {
                notified.remove();
            }
        }
        Iterator<ConversationPage> fed = FEED_CHOICES.keySet().iterator();
        while (fed.hasNext()) {
            if (fed.next().isNpc()) {
                fed.remove();
            }
        }
    }

    public static synchronized double feedOffsetX() {
        return feedOffsetX;
    }

    public static synchronized double feedOffsetY() {
        return feedOffsetY;
    }

    public static synchronized boolean isFeedPlaced() {
        return feedPlaced;
    }

    public static synchronized void setFeedPosition(double offsetX,
                                                    double offsetY,
                                                    boolean persist) {
        feedOffsetX = clampPercent(offsetX);
        feedOffsetY = clampPercent(offsetY);
        feedPlaced = true;
        if (persist) {
            WindowLayout.persist();
        }
    }

    public static synchronized void resetFeedPlace() {
        if (feedPlaced) {
            feedPlaced = false;
            feedOffsetX = 50.0D;
            feedOffsetY = 100.0D;
            WindowLayout.persist();
        }
    }

    public static synchronized void saveFeedPosition() {
        WindowLayoutStore.saveLine(FEED, feedLine());
    }

    private static String feedLine() {
        return FEED + " x=" + format(feedOffsetX) + " y=" + format(feedOffsetY);
    }

    private static double clampPercent(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(100.0D, value));
    }

    private static String describePanels(Panels panels) {
        StringBuilder line = new StringBuilder();
        if (panels.areaHidden) {
            line.append(" area=").append(PUT_AWAY);
        }
        if (panels.membersHidden) {
            line.append(" members=").append(PUT_AWAY);
        }
        if (panels.membersWidth > 0.0D) {
            line.append(" members_width=").append(format(panels.membersWidth));
        }
        return line.toString().trim();
    }

    public static synchronized boolean isToolbarCollapsed() {
        return toolbarCollapsed;
    }

    public static synchronized void setToolbarCollapsed(boolean collapsed) {
        if (toolbarCollapsed != collapsed) {
            toolbarCollapsed = collapsed;
            WindowLayout.persist();
        }
    }

    static final int MAX_PANELS = 256;

    private static Panels panelsToChange(ConversationPage page) {
        if (page == null) {
            return null;
        }
        Panels panels = PANELS_BY_PAGE.get(panelsKey(page));
        if (panels == null) {
            if (PANELS_BY_PAGE.size() >= MAX_PANELS) {
                return null;
            }
            panels = new Panels();
            PANELS_BY_PAGE.put(panelsKey(page), panels);
        }
        return panels;
    }

    private static String panelsKey(ConversationPage page) {
        return ConversationPage.row(page).id();
    }

    private static Panels panelsOf(ConversationPage page) {
        return page == null ? null : PANELS_BY_PAGE.get(panelsKey(page));
    }

    private static void settle(ConversationPage page, Panels panels) {
        if (panels.isAsFirst()) {
            PANELS_BY_PAGE.remove(panelsKey(page));
        }
    }

    public static synchronized boolean isAreaHidden(ConversationPage page) {
        Panels panels = panelsOf(page);
        return panels != null && panels.areaHidden;
    }

    public static synchronized boolean isMembersHidden(ConversationPage page) {
        Panels panels = panelsOf(page);
        return panels != null && panels.membersHidden;
    }

    public static synchronized double getMembersWidth(ConversationPage page) {
        Panels panels = panelsOf(page);
        return panels == null ? 0.0D : panels.membersWidth;
    }

    public static synchronized boolean setAreaHidden(ConversationPage page,
                                                     boolean hidden) {
        Panels panels = isAreaHidden(page) == hidden ? null : panelsToChange(page);
        if (panels == null) {
            return false;
        }
        panels.areaHidden = hidden;
        settle(page, panels);
        WindowLayout.persist();
        return true;
    }

    public static synchronized boolean setMembersHidden(ConversationPage page,
                                                        boolean hidden) {
        Panels panels = isMembersHidden(page) == hidden ? null : panelsToChange(page);
        if (panels == null) {
            return false;
        }
        panels.membersHidden = hidden;
        settle(page, panels);
        WindowLayout.persist();
        return true;
    }

    public static synchronized void resetPanels(ConversationPage page) {
        if (page != null && PANELS_BY_PAGE.remove(panelsKey(page)) != null) {
            WindowLayout.persist();
        }
    }

    public static synchronized boolean setMembersWidth(ConversationPage page,
                                                       double width,
                                                       boolean persist) {
        Panels panels = panelsToChange(page);
        if (panels == null) {
            return false;
        }
        panels.membersWidth = clampMembersWidth(width);
        settle(page, panels);
        if (persist) {
            WindowLayout.persist();
        }
        return true;
    }

    static double clampMembersWidth(double width) {
        if (Double.isNaN(width) || Double.isInfinite(width) || width <= 0.0D) {
            return 0.0D;
        }
        return Math.min(WindowLayout.MAX_WINDOW_SIZE, width);
    }

    private static final String FEED = "feed";
    private static final String TOOLBAR = "toolbar";
    private static final String NOTIFY = "notify";
    private static final String FEED_CHOICE = "feedchoice";
    private static final String CONVERSATION = "conversation";
    private static final String VOICE = ClientChatIdentities.VOICE_LINE;
    private static final String CLOSED_CONVERSATION = "closedconversation";
    private static final String PANELS = "panels";
    private static final String PUT_AWAY = "hidden";

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    // Layout file lines like "feed x=50.00 y=88.00" use spaces. The panels, notify, feedchoice,
    // conversation and voice lines use tabs, since names can hold spaces.
    private static final WindowLayoutStore.Part PART = new WindowLayoutStore.Part() {
        @Override
        public void clear() {
            NOTIFICATIONS.clear();
            FEED_CHOICES.clear();
            CLOSED_BY_HAND.clear();
            CONVERSATIONS.clear();
            CLOSED_CONVERSATIONS.clear();
            ClientChatIdentities.clearKept();
            conversationsPlace = "";
            PANELS_BY_PAGE.clear();
            feedOffsetX = 50.0D;
            feedOffsetY = 100.0D;
            feedPlaced = false;
            toolbarCollapsed = false;
        }

        @Override
        public boolean read(String line) {
            if (line.startsWith(CONVERSATION + "\t")
                    || line.startsWith(CLOSED_CONVERSATION + "\t")) {
                readConversation(line.split("\t"));
                return true;
            }
            if (line.startsWith(NOTIFY + "\t")) {
                readNotification(line.split("\t"));
                return true;
            }
            if (line.startsWith(VOICE + "\t")) {
                ClientChatIdentities.readVoice(line.split("\t", -1));
                return true;
            }
            if (line.startsWith(FEED_CHOICE + "\t")) {
                readFeedChoice(line.split("\t"));
                return true;
            }
            if (line.startsWith(PANELS + "\t")) {
                readView(line.split("\t"));
                return true;
            }
            String[] parts = line.split("\\s+");
            String key = parts[0];
            if (FEED.equals(key)) {
                feedPlaced = true;
                for (int index = 1; index < parts.length; index++) {
                    if (parts[index].startsWith("x=")) {
                        feedOffsetX = clampPercent(
                                WindowLayoutStore.parseDouble(parts[index].substring(2)));
                    } else if (parts[index].startsWith("y=")) {
                        feedOffsetY = clampPercent(
                                WindowLayoutStore.parseDouble(parts[index].substring(2)));
                    }
                }
                return true;
            }
            if (TOOLBAR.equals(key)) {
                for (int index = 1; index < parts.length; index++) {
                    if (parts[index].startsWith("collapsed=")) {
                        toolbarCollapsed = "true".equalsIgnoreCase(
                                parts[index].substring(10));
                    }
                }
                return true;
            }
            return false;
        }

        private void readNotification(String[] fields) {
            if (fields.length != 3) {
                return;
            }
            ChatLineChoice choice = ChatLineChoice.fromId(fields[1]);
            ConversationPage row = sharedRow(ConversationPage.fromId(fields[2]));
            if (choice != null && row != null && !row.isNpc()
                    && choice != defaultNotification(row)) {
                NOTIFICATIONS.put(row, choice);
            }
        }

        private void readView(String[] fields) {
            ConversationPage page = fields.length == 3
                    ? ConversationPage.row(ConversationPage.fromId(fields[1])) : null;
            Panels panels = page == null || page.isNpc() ? null : panelsToChange(page);
            if (panels == null) {
                return;
            }
            for (String part : fields[2].split("\\s+")) {
                int equals = part.indexOf('=');
                String key = equals < 0 ? part : part.substring(0, equals);
                String value = equals < 0 ? "" : part.substring(equals + 1);
                if ("area".equals(key)) {
                    panels.areaHidden = PUT_AWAY.equalsIgnoreCase(value);
                } else if ("members".equals(key)) {
                    panels.membersHidden = PUT_AWAY.equalsIgnoreCase(value);
                } else if ("members_width".equals(key)) {
                    panels.membersWidth = clampMembersWidth(
                            WindowLayoutStore.parseDouble(value));
                }
            }
            settle(page, panels);
        }

        private void readFeedChoice(String[] fields) {
            if (fields.length != 3) {
                return;
            }
            ChatLineChoice choice = ChatLineChoice.fromId(fields[1]);
            ConversationPage row = sharedRow(ConversationPage.fromId(fields[2]));
            if (choice != null && row != null && !row.isNpc()
                    && choice != ChatLineChoice.EVERYTHING) {
                FEED_CHOICES.put(row, choice);
            }
        }

        private void readConversation(String[] fields) {
            if (CONVERSATION.equals(fields[0]) && fields.length == 4) {
                List<String[]> open = CONVERSATIONS.get(fields[1]);
                if (open == null) {
                    open = new ArrayList<String[]>();
                    CONVERSATIONS.put(fields[1], open);
                }
                open.add(new String[] {fields[2], fields[3]});
            } else if (CLOSED_CONVERSATION.equals(fields[0])
                    && fields.length == 3) {
                Set<String> closedHere = CLOSED_CONVERSATIONS.get(fields[1]);
                if (closedHere == null) {
                    closedHere = new LinkedHashSet<String>();
                    CLOSED_CONVERSATIONS.put(fields[1], closedHere);
                }
                closedHere.add(fields[2]);
            }
        }

        @Override
        public void describe(List<String> lines) {
            if (feedPlaced) {
                lines.add(feedLine());
            }
            lines.add(TOOLBAR + " collapsed=" + toolbarCollapsed);
            for (ConversationPage page : notificationPages()) {
                lines.add(NOTIFY + "\t" + notification(page).id() + "\t"
                        + page.id());
            }
            for (ConversationPage page : feedChoicePages()) {
                lines.add(FEED_CHOICE + "\t" + feedChoice(page).id() + "\t"
                        + page.id());
            }
            for (Map.Entry<String, Panels> each : PANELS_BY_PAGE.entrySet()) {
                ConversationPage page = ConversationPage.fromId(each.getKey());
                if (page != null && !page.isNpc()) {
                    lines.add(PANELS + "\t" + each.getKey() + "\t"
                            + describePanels(each.getValue()));
                }
            }
            rememberConversations(conversationsPlace);
            for (Map.Entry<String, List<String[]>> place
                    : CONVERSATIONS.entrySet()) {
                for (String[] entry : place.getValue()) {
                    lines.add(CONVERSATION + "\t" + place.getKey() + "\t"
                            + entry[0] + "\t" + entry[1]);
                }
            }
            for (Map.Entry<String, Set<String>> place
                    : CLOSED_CONVERSATIONS.entrySet()) {
                for (String id : place.getValue()) {
                    lines.add(CLOSED_CONVERSATION + "\t" + place.getKey()
                            + "\t" + id);
                }
            }
            ClientChatIdentities.describeVoices(lines);
        }
    };
}
