package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.client.motion.Motions;
import com.ninuna.losttales.client.motion.MotionIds;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.ChatLine;

// Lines stay in GuiNewChat, this only remembers each line's page. Messages are never copied.
public final class ClientChatChannelViews {
    private static final int TRACKED_LINES_MARGIN = 64;
    public static final int MAX_UNREAD = 99;
    public static final ChatChannel SYSTEM_LINE_VIEW = ChatChannel.CONSOLE;
    private static final LinkedHashMap<Integer, ConversationPage> PAGE_BY_LINE_ID =
            new LinkedHashMap<Integer, ConversationPage>();
    private static final LinkedHashMap<Integer, Long> TIME_BY_LINE_ID =
            new LinkedHashMap<Integer, Long>();
    private static final Map<ConversationPage, Double> SCROLL =
            new HashMap<ConversationPage, Double>();
    private static final Map<ConversationPage, Ease> RENDERED =
            new HashMap<ConversationPage, Ease>();
    private static final Map<ConversationPage, Integer> WAITING_BELOW =
            new HashMap<ConversationPage, Integer>();
    private static final Map<ConversationPage, Anchor> ANCHORS =
            new HashMap<ConversationPage, Anchor>();
    private static final Map<ConversationPage, KeptRow> KEPT_ROWS =
            new HashMap<ConversationPage, KeptRow>();
    private static final Map<ConversationPage, Integer> SCROLL_REVISION =
            new HashMap<ConversationPage, Integer>();
    private static final double SCROLL_SNAP_LINES = 0.01D;
    private static final Map<ConversationPage, Integer> UNREAD_PINGS =
            new HashMap<ConversationPage, Integer>();
    private static final Map<ConversationPage, Integer> UNREAD_OTHER =
            new HashMap<ConversationPage, Integer>();
    private static final Map<ConversationPage, UnreadDivider> UNREAD_DIVIDERS =
            new HashMap<ConversationPage, UnreadDivider>();
    private static final Map<ConversationPage, Long> NEWEST_MESSAGE_BY_VIEW =
            new HashMap<ConversationPage, Long>();
    private static long sessionArrival = ChatMessageIds.NONE;

    private static final int MAX_CACHED_FILTERS = 8;
    private static final LinkedHashMap<ChatLineFilter, CachedView> CACHE =
            new LinkedHashMap<ChatLineFilter, CachedView>(16, 0.75F, true);

    private ClientChatChannelViews() {}

    private static ConversationPage viewKey(ConversationPage page) {
        return ConversationPage.viewed(page);
    }

    private static ConversationPage sharedKey(ConversationPage page) {
        return ConversationPage.viewedConversation(page);
    }

    public static synchronized void record(int chatLineId, ConversationPage page,
                                           ConversationPage selected,
                                           boolean mentionsLocalPlayer,
                                           long serverId,
                                           long timestampMillis,
                                           boolean replayed) {
        if (page == null) {
            return;
        }
        PAGE_BY_LINE_ID.put(Integer.valueOf(chatLineId), page.conversation());
        while (PAGE_BY_LINE_ID.size() > maxTrackedLines()) {
            Iterator<Integer> iterator = PAGE_BY_LINE_ID.keySet().iterator();
            iterator.next();
            iterator.remove();
        }
        invalidateCache();
        recordIn(page.conversation(), chatLineId, selected, mentionsLocalPlayer,
                serverId, timestampMillis, replayed);
    }

    private static void recordIn(ConversationPage view, int chatLineId,
                                 ConversationPage selected,
                                 boolean mentionsLocalPlayer, long serverId,
                                 long timestampMillis, boolean replayed) {
        boolean named = ChatMessageIds.isServerId(serverId);
        if (named) {
            Long newest = NEWEST_MESSAGE_BY_VIEW.get(view);
            if (newest == null || serverId > newest.longValue()) {
                NEWEST_MESSAGE_BY_VIEW.put(view, Long.valueOf(serverId));
            }
        }
        String server = ClientChatSession.currentKey();
        if (replayed && named) {
            long arrived = ClientChatReadMarks.arrival(server);
            if (!ChatMessageIds.isServerId(arrived) || serverId < arrived
                    || serverId == sessionArrival) {
                ClientChatReadMarks.markRead(server, view, serverId);
                return;
            }
            if (serverId <= ClientChatReadMarks.lastRead(server, view)) {
                return;
            }
        }
        if (view.equals(sharedKey(selected))) {
            if (replayed) {
                UnreadDivider divider = UNREAD_DIVIDERS.get(view);
                if (divider == null || divider.seen) {
                    UNREAD_DIVIDERS.put(view,
                            new UnreadDivider(chatLineId, timestampMillis));
                }
                return;
            }
            if (target(viewKey(selected)) > 0.0D) {
                int waiting = count(WAITING_BELOW, view);
                WAITING_BELOW.put(view, Integer.valueOf(
                        Math.min(MAX_UNREAD + 1, waiting + 1)));
                if (waiting == 0) {
                    UNREAD_DIVIDERS.put(view,
                            new UnreadDivider(chatLineId, timestampMillis));
                }
            } else if (named) {
                ClientChatReadMarks.markRead(server, view, serverId);
            }
            return;
        }
        {
            Map<ConversationPage, Integer> counter = mentionsLocalPlayer
                    ? UNREAD_PINGS : UNREAD_OTHER;
            counter.put(view, Integer.valueOf(
                    Math.min(MAX_UNREAD + 1, count(counter, view) + 1)));
            UnreadDivider divider = UNREAD_DIVIDERS.get(view);
            if (divider == null || divider.seen) {
                UNREAD_DIVIDERS.put(view,
                        new UnreadDivider(chatLineId, timestampMillis));
            }
        }
    }

    public static synchronized void noteArrival(long arrivalId) {
        if (!ChatMessageIds.isServerId(arrivalId)) {
            return;
        }
        sessionArrival = arrivalId;
        ClientChatReadMarks.markArrival(ClientChatSession.currentKey(),
                arrivalId);
    }

    public static synchronized void recordBackfilled(int chatLineId, ConversationPage page) {
        if (page == null) {
            return;
        }
        PAGE_BY_LINE_ID.put(Integer.valueOf(chatLineId), page.conversation());
        while (PAGE_BY_LINE_ID.size() > maxTrackedLines()) {
            Iterator<Integer> iterator = PAGE_BY_LINE_ID.keySet().iterator();
            iterator.next();
            iterator.remove();
        }
        invalidateCache();
    }

    public static synchronized void recordTime(int chatLineId,
                                               long timestampMillis) {
        TIME_BY_LINE_ID.put(Integer.valueOf(chatLineId),
                Long.valueOf(timestampMillis));
        while (TIME_BY_LINE_ID.size() > maxTrackedLines()) {
            Iterator<Integer> iterator = TIME_BY_LINE_ID.keySet().iterator();
            iterator.next();
            iterator.remove();
        }
    }

    public static synchronized Long timeOf(int chatLineId) {
        return TIME_BY_LINE_ID.get(Integer.valueOf(chatLineId));
    }

    static synchronized void holdPosition(ConversationPage page,
                                          ChatFrame frame) {
        ConversationPage view = viewKey(page);
        if (view == null || frame == null) {
            return;
        }
        double current = target(view);
        List<ChatLine> lines = frame.lines;
        if (placeKeptRow(view, frame, current)) {
            ANCHORS.remove(view);
            return;
        }
        if (current <= 0.0D || lines == null || lines.isEmpty()) {
            ANCHORS.remove(view);
            WAITING_BELOW.remove(sharedKey(page));
            return;
        }
        int divider = frame.dividerLineIndex;
        frame.resolveRows();
        ChatStackRows rows = frame.rows;
        Anchor anchor = ANCHORS.get(view);
        if (anchor != null && anchor.revision == revision(view)) {
            int index = anchor.locate(lines);
            if (index >= 0) {
                double offset = rows.rowsAt(rows.top(
                        LostTalesChatOverlayRenderer.rowOfLine(index, divider))
                        + anchor.deltaPixels);
                double ceiling = frame.scrollCeiling();
                if (offset > ceiling) {
                    // Holding the anchor while it's clamped would make the page jitter every frame,
                    // so it's dropped here.
                    place(view, ceiling, current);
                    ANCHORS.remove(view);
                } else {
                    place(view, offset, current);
                }
                return;
            }
        }
        int edgeRow = (int)Math.floor(current);
        int index = ChatStackRows.isDividerRow(edgeRow, divider)
                ? olderMessageOver(lines, divider) : -1;
        if (index < 0) {
            index = Math.max(0, Math.min(lines.size() - 1,
                    LostTalesChatOverlayRenderer.lineOfRow(edgeRow, divider)));
            index = ChatWindowLines.nearestMessageRow(lines, index);
        }
        ChatLine line = index < 0 ? null : lines.get(index);
        if (line == null) {
            ANCHORS.remove(view);
            return;
        }
        ANCHORS.put(view, new Anchor(line.getChatLineID(), index,
                rows.offsetOf(current) - rows.top(
                        LostTalesChatOverlayRenderer.rowOfLine(index, divider)),
                revision(view)));
    }

    static synchronized void keepInPlace(ConversationPage page, ChatFrame frame,
                                         int chatLineId, boolean top) {
        ConversationPage view = viewKey(page);
        int index = view == null || frame == null || frame.lines == null
                ? -1 : rowOf(frame.lines, chatLineId, top);
        if (index < 0) {
            return;
        }
        frame.resolveRows();
        ChatStackRows rows = frame.rows;
        double scrollPixels = rows.offsetOf(target(view));
        KEPT_ROWS.put(view, new KeptRow(chatLineId, top,
                scrollPixels - rows.top(LostTalesChatOverlayRenderer
                        .rowOfLine(index, frame.dividerLineIndex)),
                scrollPixels, revision(view)));
    }

    private static boolean placeKeptRow(ConversationPage view, ChatFrame frame,
                                        double current) {
        KeptRow kept = KEPT_ROWS.remove(view);
        List<ChatLine> lines = frame.lines;
        if (kept == null || kept.revision != revision(view) || lines == null) {
            return false;
        }
        int index = rowOf(lines, kept.chatLineId, kept.top);
        if (index < 0) {
            return false;
        }
        frame.resolveRows();
        ChatStackRows rows = frame.rows;
        double offset = Math.max(0.0D, Math.min(frame.scrollCeiling(),
                rows.rowsAt(rows.top(LostTalesChatOverlayRenderer.rowOfLine(
                        index, frame.dividerLineIndex)) + kept.deltaPixels)));
        place(view, offset, current);
        frame.glide.shifted((float)(rows.offsetOf(offset)
                - kept.scrollPixels), System.nanoTime());
        return true;
    }

    static int rowOf(List<ChatLine> lines, int chatLineId, boolean top) {
        int found = -1;
        for (int index = 0; index < lines.size(); index++) {
            ChatLine line = lines.get(index);
            if (line != null && line.getChatLineID() == chatLineId) {
                if (!top) {
                    return index;
                }
                found = index;
            } else if (found >= 0) {
                break;
            }
        }
        return found;
    }

    private static int olderMessageOver(List<ChatLine> lines, int divider) {
        for (int index = divider + 1; index < lines.size(); index++) {
            ChatLine line = lines.get(index);
            if (line != null && !ChatWindowLines.isFiller(line)) {
                return index;
            }
        }
        return -1;
    }

    private static void place(ConversationPage view, double offset, double current) {
        double bounded = Math.max(0.0D, offset);
        if (bounded == current) {
            return;
        }
        SCROLL.put(view, Double.valueOf(bounded));
        Ease ease = RENDERED.get(view);
        if (ease != null) {
            ease.value = Math.max(0.0D, ease.value + bounded - current);
        }
    }

    private static final class KeptRow {
        final int chatLineId;
        final boolean top;
        final double deltaPixels;
        final double scrollPixels;
        final int revision;

        KeptRow(int chatLineId, boolean top, double deltaPixels,
                double scrollPixels, int revision) {
            this.chatLineId = chatLineId;
            this.top = top;
            this.deltaPixels = deltaPixels;
            this.scrollPixels = scrollPixels;
            this.revision = revision;
        }
    }

    private static final class Anchor {
        final int chatLineId;
        final double deltaPixels;
        final int revision;
        private int lastIndex;

        Anchor(int chatLineId, int index, double deltaPixels, int revision) {
            this.chatLineId = chatLineId;
            this.lastIndex = index;
            this.deltaPixels = deltaPixels;
            this.revision = revision;
        }

        int locate(List<ChatLine> lines) {
            if (this.lastIndex >= 0 && this.lastIndex < lines.size()
                    && lines.get(this.lastIndex) != null
                    && lines.get(this.lastIndex).getChatLineID()
                            == this.chatLineId) {
                return this.lastIndex;
            }
            for (int index = 0; index < lines.size(); index++) {
                if (lines.get(index) != null
                        && lines.get(index).getChatLineID()
                                == this.chatLineId) {
                    this.lastIndex = index;
                    return index;
                }
            }
            return -1;
        }
    }

    public static synchronized void markViewed(ConversationPage page) {
        page = sharedKey(page);
        if (page != null) {
            UNREAD_PINGS.remove(page);
            UNREAD_OTHER.remove(page);
            UnreadDivider divider = UNREAD_DIVIDERS.get(page);
            if (divider != null) {
                divider.seen = true;
            }
            Long newest = NEWEST_MESSAGE_BY_VIEW.get(page);
            if (newest != null) {
                ClientChatReadMarks.markRead(ClientChatSession.currentKey(),
                        page, newest.longValue());
            }
        }
    }

    public static synchronized void noteOwnLine(ConversationPage page, int chatLineId,
                                                long serverId) {
        if (page == null || !ChatMessageIds.isServerId(serverId)) {
            return;
        }
        ConversationPage conversation = page.conversation();
        PAGE_BY_LINE_ID.put(Integer.valueOf(chatLineId), conversation);
        Long newest = NEWEST_MESSAGE_BY_VIEW.get(conversation);
        if (newest == null || serverId > newest.longValue()) {
            NEWEST_MESSAGE_BY_VIEW.put(conversation, Long.valueOf(serverId));
        }
        ClientChatReadMarks.markRead(ClientChatSession.currentKey(), conversation,
                serverId);
        invalidateCache();
    }

    static synchronized void forgetCopy(ConversationPage copy) {
        ConversationPage row = ConversationPage.row(copy);
        if (row == null) {
            return;
        }
        for (Map<ConversationPage, ?> kept : Arrays.<Map<ConversationPage, ?>>asList(
                SCROLL, RENDERED, ANCHORS, KEPT_ROWS, SCROLL_REVISION)) {
            Iterator<ConversationPage> views = kept.keySet().iterator();
            while (views.hasNext()) {
                if (row.equals(ConversationPage.row(views.next()))) {
                    views.remove();
                }
            }
        }
    }

    public static synchronized Integer unreadDividerLine(ConversationPage page) {
        UnreadDivider divider = page == null ? null
                : UNREAD_DIVIDERS.get(sharedKey(page));
        return divider == null ? null : Integer.valueOf(divider.lineId);
    }

    public static synchronized long unreadDividerTimestamp(ConversationPage page) {
        UnreadDivider divider = page == null ? null
                : UNREAD_DIVIDERS.get(sharedKey(page));
        return divider == null ? 0L : divider.timestampMillis;
    }

    public static synchronized void dismissSeenDivider(ConversationPage page) {
        ConversationPage view = sharedKey(page);
        UnreadDivider divider = view == null ? null
                : UNREAD_DIVIDERS.get(view);
        if (divider != null && divider.seen) {
            UNREAD_DIVIDERS.remove(view);
        }
    }

    public static synchronized void dismissDivider(ConversationPage page) {
        if (page != null) {
            UNREAD_DIVIDERS.remove(sharedKey(page));
        }
    }

    public static synchronized void dismissSeenDividers() {
        Iterator<Map.Entry<ConversationPage, UnreadDivider>> iterator =
                UNREAD_DIVIDERS.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue().seen) {
                iterator.remove();
            }
        }
    }

    public static synchronized void scrollHome(ConversationPage page) {
        ConversationPage view = viewKey(page);
        if (view != null) {
            SCROLL.remove(view);
            ANCHORS.remove(view);
            WAITING_BELOW.remove(sharedKey(page));
            noteScrolled(view);
        }
    }

    public static synchronized int waitingBelow(ConversationPage view) {
        return count(WAITING_BELOW, sharedKey(view));
    }

    private static final class UnreadDivider {
        final int lineId;
        final long timestampMillis;
        boolean seen;

        UnreadDivider(int lineId, long timestampMillis) {
            this.lineId = lineId;
            this.timestampMillis = timestampMillis > 0L ? timestampMillis
                    : System.currentTimeMillis();
        }
    }

    public static synchronized int unreadPingCount(ConversationPage page) {
        page = sharedKey(page);
        return count(UNREAD_PINGS, page);
    }

    public static synchronized int unreadOtherCount(ConversationPage page) {
        page = sharedKey(page);
        return count(UNREAD_OTHER, page);
    }

    public static synchronized int unreadCount(ConversationPage page) {
        return Math.min(MAX_UNREAD + 1,
                unreadPingCount(page) + unreadOtherCount(page));
    }

    public static synchronized boolean hasUnread(ConversationPage page) {
        return unreadPingCount(page) + unreadOtherCount(page) > 0;
    }

    static synchronized boolean isUnread(int chatLineId) {
        ConversationPage page = PAGE_BY_LINE_ID.get(Integer.valueOf(chatLineId));
        if (page == null) {
            return false;
        }
        UnreadDivider divider = UNREAD_DIVIDERS.get(page);
        return divider != null && !divider.seen && chatLineId >= divider.lineId
                && count(UNREAD_PINGS, page) + count(UNREAD_OTHER, page) > 0;
    }

    public static synchronized ConversationPage pageOf(int chatLineId) {
        return PAGE_BY_LINE_ID.get(Integer.valueOf(chatLineId));
    }

    static synchronized List<ChatLine> visibleLines(
            List<ChatLine> drawnLines, ChatLineFilter filter) {
        if (drawnLines == null || drawnLines.isEmpty() || filter == null
                || filter.isEmpty()) {
            return Collections.emptyList();
        }
        ChatLine first = drawnLines.get(0);
        CachedView cached = CACHE.get(filter);
        if (cached != null && cached.describes(drawnLines, first)) {
            return cached.visible;
        }
        List<ChatLine> visible = new ArrayList<ChatLine>(drawnLines.size());
        for (int index = 0; index < drawnLines.size(); index++) {
            ChatLine line = drawnLines.get(index);
            if (line == null) {
                continue;
            }
            if (filter.accepts(PAGE_BY_LINE_ID.get(
                    Integer.valueOf(line.getChatLineID())),
                    LostTalesChatPresentation.isPingedLine(
                            line.getChatLineID()))) {
                visible.add(line);
            }
        }
        List<ChatLine> result = Collections.unmodifiableList(visible);
        CACHE.put(filter, new CachedView(drawnLines, first, result));
        while (CACHE.size() > MAX_CACHED_FILTERS) {
            Iterator<ChatLineFilter> iterator = CACHE.keySet().iterator();
            iterator.next();
            iterator.remove();
        }
        return result;
    }

    public static synchronized double getScroll(ConversationPage page, int totalLines,
                                                double roomLines) {
        ConversationPage view = viewKey(page);
        if (view == null) {
            return 0.0D;
        }
        double maximum = Math.max(0.0D,
                totalLines - Math.max(1.0D, roomLines));
        double clamped = Math.max(0.0D, Math.min(maximum, target(view)));
        if (clamped <= 0.0D) {
            SCROLL.remove(view);
        } else {
            SCROLL.put(view, Double.valueOf(clamped));
        }
        return clamped;
    }

    private static volatile boolean scrollEasingSuppressed;

    public static void setScrollEasingSuppressed(boolean suppressed) {
        scrollEasingSuppressed = suppressed;
    }

    public static synchronized double renderedScroll(ConversationPage page,
                                                     double target) {
        ConversationPage view = viewKey(page);
        if (view == null) {
            return 0.0D;
        }
        long now = System.nanoTime();
        Ease ease = RENDERED.get(view);
        if (ease == null) {
            ease = new Ease(target, now);
            RENDERED.put(view, ease);
            return target;
        }
        if (!Motions.enabled() || scrollEasingSuppressed) {
            ease.value = target;
            ease.nanos = now;
            return target;
        }
        double elapsed = (now - ease.nanos) / 1.0E9D;
        ease.nanos = now;
        if (Math.abs(target - ease.value) <= SCROLL_SNAP_LINES) {
            ease.value = target;
        } else {
            ease.value = Motions.followTravel(MotionIds.WINDOW_SCROLL, ease.value,
                    target, elapsed);
        }
        while (RENDERED.size() > MAX_EASED_VIEWS) {
            Iterator<ConversationPage> oldest = RENDERED.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
        return ease.value;
    }

    public static synchronized void scrollTo(ConversationPage page, double lines,
                                             int totalLines,
                                             double roomLines) {
        ConversationPage view = viewKey(page);
        if (view != null) {
            SCROLL.put(view, Double.valueOf(Math.max(0.0D, lines)));
            noteScrolled(view);
            getScroll(view, totalLines, roomLines);
        }
    }

    private static double target(ConversationPage view) {
        Double value = view == null ? null : SCROLL.get(view);
        return value == null ? 0.0D : value.doubleValue();
    }

    private static int revision(ConversationPage view) {
        Integer value = view == null ? null : SCROLL_REVISION.get(view);
        return value == null ? 0 : value.intValue();
    }

    private static void noteScrolled(ConversationPage view) {
        if (view != null) {
            SCROLL_REVISION.put(view,
                    Integer.valueOf(revision(view) + 1));
        }
    }

    private static final int MAX_EASED_VIEWS = 16;

    private static final class Ease {
        double value;
        long nanos;

        Ease(double value, long nanos) {
            this.value = value;
            this.nanos = nanos;
        }
    }

    public static synchronized void clear() {
        ClientChatContextHistory.clear();
        ClientChatOlderHistory.clear();
        PAGE_BY_LINE_ID.clear();
        TIME_BY_LINE_ID.clear();
        SCROLL.clear();
        RENDERED.clear();
        ANCHORS.clear();
        KEPT_ROWS.clear();
        SCROLL_REVISION.clear();
        WAITING_BELOW.clear();
        UNREAD_PINGS.clear();
        UNREAD_OTHER.clear();
        UNREAD_DIVIDERS.clear();
        NEWEST_MESSAGE_BY_VIEW.clear();
        sessionArrival = ChatMessageIds.NONE;
        invalidateCache();
        ChatGroupRuns.clear();
        ClientChatMessageIds.clear();
        ClientChatDeliveryMarks.clear();
        ClientChatMessages.clear();
        ClientChatPendingEchoes.clear();
        LostTalesChatPresentation.forgetServerClock();
        ChatWindowLines.clear();
        ChatFrame.clear();
        ClientChatAccountRoles.clear();
        ClientChatIdentitySelection.clear();
        ClientChatConsoleEvents.clear();
        ChatLayout.closeConversations();
        ClientChatIdentities.clear();
        ChatSpeechRanges.clear();
        ClientChatChannelState.forgetConversationHistory();
        ChatChannelIcons.forgetPortraits();
        ChatChannelIcons.forgetChannelIcons();
    }

    public static synchronized void forgetLines() {
        ClientChatContextHistory.clear();
        ClientChatOlderHistory.clear();
        PAGE_BY_LINE_ID.clear();
        TIME_BY_LINE_ID.clear();
        SCROLL.clear();
        RENDERED.clear();
        ANCHORS.clear();
        KEPT_ROWS.clear();
        SCROLL_REVISION.clear();
        WAITING_BELOW.clear();
        UNREAD_PINGS.clear();
        UNREAD_OTHER.clear();
        UNREAD_DIVIDERS.clear();
        NEWEST_MESSAGE_BY_VIEW.clear();
        sessionArrival = ChatMessageIds.NONE;
        invalidateCache();
        ChatGroupRuns.clear();
        ClientChatMessageIds.clear();
        ClientChatDeliveryMarks.clear();
        ClientChatMessages.clear();
        ClientChatPendingEchoes.clear();
        LostTalesChatPresentation.forgetServerClock();
        ChatWindowLines.clear();
        ChatFrame.clear();
        ClientChatConsoleEvents.clear();
    }

    static int maxTrackedLines() {
        return LostTalesChatHistoryHooks.capacity() + TRACKED_LINES_MARGIN;
    }

    private static int count(Map<ConversationPage, Integer> counter, ConversationPage page) {
        Integer value = page == null ? null : counter.get(page);
        return value == null ? 0 : value.intValue();
    }

    static synchronized void invalidateCache() {
        CACHE.clear();
    }

    private static final class CachedView {
        final List<ChatLine> source;
        final int sourceSize;
        final ChatLine first;
        final List<ChatLine> visible;

        CachedView(List<ChatLine> source, ChatLine first,
                   List<ChatLine> visible) {
            this.source = source;
            this.sourceSize = source.size();
            this.first = first;
            this.visible = visible;
        }

        boolean describes(List<ChatLine> drawnLines, ChatLine head) {
            return drawnLines == this.source
                    && drawnLines.size() == this.sourceSize
                    && head == this.first;
        }
    }
}
