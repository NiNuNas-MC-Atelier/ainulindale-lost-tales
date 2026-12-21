package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowPlacement;
import com.ninuna.losttales.gui.style.LostTalesDisplayPixels;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

// Minecraft wraps a message once at one width, so each view lays the messages out again at its own
// width.
public final class ChatWindowLines {
    static final IChatComponent SPACER = new ChatComponentText("");
    // Vanilla's unwrapped history, newest first.
    private static final Field CHAT_LINES = resolveChatLines();
    private static final Map<String, Cached> CACHE =
            new HashMap<String, Cached>();
    private static long revision;

    private ChatWindowLines() {}

    public static boolean isAvailable() {
        return CHAT_LINES != null;
    }

    private static final String DATE_DIVIDER_PREFIX = "losttales-chat-day:";
    private static final String NOTICE_PREFIX = "losttales-chat-notice:";

    static boolean isSpacer(ChatLine line) {
        return line != null && line.func_151461_a() == SPACER;
    }

    static IChatComponent dateDivider(String label) {
        ChatComponentText marker = new ChatComponentText("");
        marker.setChatStyle(marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        DATE_DIVIDER_PREFIX + (label == null ? "" : label))));
        return marker;
    }

    static String dateDividerLabel(ChatLine line) {
        IChatComponent component = line == null ? null : line.func_151461_a();
        if (component == null || component == SPACER
                || component.getChatStyle() == null) {
            return null;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (event == null || event.getAction() != ClickEvent.Action.SUGGEST_COMMAND
                || value == null || !value.startsWith(DATE_DIVIDER_PREFIX)) {
            return null;
        }
        return value.substring(DATE_DIVIDER_PREFIX.length());
    }

    static boolean isDateDivider(ChatLine line) {
        return dateDividerLabel(line) != null;
    }

    static IChatComponent notice(String key) {
        ChatComponentText marker = new ChatComponentText("");
        marker.setChatStyle(marker.getChatStyle().setChatClickEvent(
                new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        NOTICE_PREFIX + (key == null ? "" : key))));
        return marker;
    }

    static String noticeKey(ChatLine line) {
        IChatComponent component = line == null ? null : line.func_151461_a();
        if (component == null || component == SPACER
                || component.getChatStyle() == null) {
            return null;
        }
        ClickEvent event = component.getChatStyle().getChatClickEvent();
        String value = event == null ? null : event.getValue();
        if (event == null || event.getAction() != ClickEvent.Action.SUGGEST_COMMAND
                || value == null || !value.startsWith(NOTICE_PREFIX)) {
            return null;
        }
        return value.substring(NOTICE_PREFIX.length());
    }

    static boolean isNotice(ChatLine line) {
        return noticeKey(line) != null;
    }

    static boolean isFiller(ChatLine line) {
        return isSpacer(line) || isDateDivider(line) || isNotice(line);
    }

    static List<ChatLine> withNotice(List<ChatLine> rows, String key) {
        if (key == null || rows == null || rows.isEmpty()) {
            return rows;
        }
        int clock = rows.get(rows.size() - 1).getUpdatedCounter();
        List<ChatLine> noticed = new ArrayList<ChatLine>(rows.size() + 2);
        noticed.addAll(rows);
        noticed.add(new ChatLine(clock, SPACER, 0));
        noticed.add(new ChatLine(clock, notice(key), 0));
        return noticed;
    }

    static String noticeFor(ChatLineFilter filter, boolean fading) {
        ConversationPage only = fading || filter == null ? null : filter.only();
        return only != null && only.showsWhisperLog()
                ? ConversationPage.WHISPERS_LOGGED_KEY : null;
    }

    public static int dateDividerOver(List<ChatLine> lines, int index) {
        if (lines == null || index < 0) {
            return -1;
        }
        int above = index + 1;
        if (above < lines.size() && isSpacer(lines.get(above))) {
            above++;
        }
        return above < lines.size() && isDateDivider(lines.get(above))
                ? above : -1;
    }

    static boolean[] runsOpenedByDays(String[] days) {
        boolean[] opens = new boolean[days == null ? 0 : days.length];
        for (int index = 0; index < opens.length; index++) {
            opens[index] = days[index] != null;
        }
        return opens;
    }

    static boolean[] runsOpened(String[] days, int[] lineIds,
                                int unreadLineId) {
        boolean[] opens = runsOpenedByDays(days);
        if (unreadLineId == 0 || lineIds == null) {
            return opens;
        }
        if (opens.length < lineIds.length) {
            opens = Arrays.copyOf(opens, lineIds.length);
        }
        for (int index = 0; index < lineIds.length; index++) {
            if (lineIds[index] == unreadLineId) {
                opens[index] = true;
            }
        }
        return opens;
    }

    static int messagesThrough(List<ChatLine> lines, int lastIndex) {
        if (lines == null || lastIndex < 0) {
            return 0;
        }
        int count = 0;
        int previousId = 0;
        boolean first = true;
        int end = Math.min(lastIndex, lines.size() - 1);
        for (int index = 0; index <= end; index++) {
            ChatLine line = lines.get(index);
            if (line == null || isFiller(line)) {
                continue;
            }
            int id = line.getChatLineID();
            if (first || id != previousId) {
                count++;
            }
            previousId = id;
            first = false;
        }
        return count;
    }

    static String[] dayDividersAfter(int[] lineIdsNewestFirst) {
        int count = lineIdsNewestFirst == null ? 0 : lineIdsNewestFirst.length;
        String[] labels = new String[count];
        long olderDay = Long.MIN_VALUE;
        for (int index = count - 1; index >= 0; index--) {
            Long time = ClientChatChannelViews.timeOf(lineIdsNewestFirst[index]);
            if (time == null) {
                continue;
            }
            long day = ChatTimestampFormatter.dayKey(time.longValue());
            if (day != olderDay) {
                labels[index] = ChatTimestampFormatter.formatDay(
                        time.longValue());
            }
            olderDay = day;
        }
        return labels;
    }

    static boolean[] heldToArrivals(boolean[] grouped,
                                    int[] arrivalsNewestFirst) {
        boolean[] held = grouped == null ? new boolean[0] : grouped.clone();
        int count = Math.min(held.length,
                arrivalsNewestFirst == null ? 0 : arrivalsNewestFirst.length);
        for (int index = 0; index + 1 < count; index++) {
            if (held[index] && arrivalsNewestFirst[index]
                    - arrivalsNewestFirst[index + 1]
                    >= ChatFeedPlacement.fadeTicks()) {
                held[index] = false;
            }
        }
        return held;
    }

    // In a fading view the blank row fades with the older run. Otherwise it stays behind as an
    // empty line above the top message.
    static int spacerClock(boolean fading, int newerRunCounter,
                           int olderRunCounter) {
        return fading ? Math.min(newerRunCounter, olderRunCounter)
                : newerRunCounter;
    }

    static int nearestMessageRow(List<ChatLine> lines, int index) {
        if (lines == null || lines.isEmpty()) {
            return -1;
        }
        int start = Math.max(0, Math.min(lines.size() - 1, index));
        for (int distance = 0; distance < lines.size(); distance++) {
            int before = start - distance;
            if (before >= 0 && lines.get(before) != null
                    && !isFiller(lines.get(before))) {
                return before;
            }
            int after = start + distance;
            if (after < lines.size() && lines.get(after) != null
                    && !isFiller(lines.get(after))) {
                return after;
            }
        }
        return -1;
    }

    static boolean[] spacersAfter(int[] lineIdsNewestFirst, boolean[] grouped) {
        int count = lineIdsNewestFirst == null ? 0 : lineIdsNewestFirst.length;
        boolean[] spacers = new boolean[count];
        for (int index = 0; index + 1 < count; index++) {
            boolean runHead = grouped == null || index >= grouped.length
                    || !grouped[index];
            spacers[index] = runHead
                    && (ChatGroupRuns.of(lineIdsNewestFirst[index]) != null
                            || ChatGroupRuns.of(lineIdsNewestFirst[index + 1]) != null);
        }
        return spacers;
    }

    static List<ChatLine> assemble(List<Piece> pieces, String[] days,
                                   boolean[] spacers, boolean fading) {
        List<ChatLine> result = new ArrayList<ChatLine>(pieces.size() * 2);
        for (int index = 0; index < pieces.size(); index++) {
            Piece piece = pieces.get(index);
            Piece older = index + 1 < pieces.size()
                    ? pieces.get(index + 1) : null;
            result.addAll(piece.lines);
            if (days != null && index < days.length && days[index] != null) {
                result.add(new ChatLine(piece.updatedCounter, SPACER, 0));
                result.add(new ChatLine(piece.updatedCounter,
                        dateDivider(days[index]), 0));
                if (older != null) {
                    result.add(new ChatLine(spacerClock(fading,
                            piece.updatedCounter, older.updatedCounter),
                            SPACER, 0));
                }
                continue;
            }
            if (spacers != null && index < spacers.length && spacers[index]
                    && older != null && drawsSomething(piece)
                    && drawsSomething(older)) {
                result.add(new ChatLine(spacerClock(fading,
                        piece.updatedCounter, older.updatedCounter),
                        SPACER, 0));
            }
        }
        return result;
    }

    private static boolean drawsSomething(Piece piece) {
        for (ChatLine line : piece.lines) {
            IChatComponent component = line.func_151461_a();
            if (component != null
                    && component.getUnformattedText().trim().length() > 0) {
                return true;
            }
        }
        return false;
    }

    static synchronized List<ChatLine> forWindow(Minecraft minecraft,
                                                 GuiNewChat chat,
                                                 ChatFrame frame,
                                                 ChatLineFilter filter,
                                                 int chatWidth,
                                                 int unreadLineId) {
        if (minecraft == null || minecraft.fontRenderer == null
                || chat == null || frame == null || chatWidth <= 0) {
            return null;
        }
        ChatTimestampColumn columns =
                ChatTimestampColumn.of(frame, minecraft.fontRenderer);
        return forView(minecraft, chat, viewIdOf(frame), filter,
                WindowPlacement.wrapWidth(chatWidth,
                        chat.func_146244_h())
                        - (int)Math.ceil(columns.messageX() - 2.0F
                                + ChatMemberList.drawnWidth(frame)),
                true, false, unreadLineId);
    }

    static synchronized List<ChatLine> forFeed(Minecraft minecraft,
                                               GuiNewChat chat,
                                               ChatLineFilter filter) {
        if (minecraft == null || chat == null) {
            return null;
        }
        return forView(minecraft, chat, ChatFrame.feed().windowId,
                filter, WindowPlacement.wrapWidth(
                        ChatFeedPlacement.chatWidth(minecraft),
                        chat.func_146244_h()), false, true, 0);
    }

    private static List<ChatLine> forView(Minecraft minecraft,
                                          GuiNewChat chat, String viewId,
                                          ChatLineFilter filter,
                                          int wrapWidth, boolean chatOpen,
                                          boolean fading, int unreadLineId) {
        if (CHAT_LINES == null || minecraft == null
                || minecraft.fontRenderer == null || filter == null
                || viewId == null) {
            return null;
        }
        List<ChatLine> messages = messages(chat);
        if (messages == null) {
            return null;
        }
        int width = Math.max(1, wrapWidth);
        boolean colours = LostTalesChatVisualStyle.chatColoursEnabled();
        int displayScale = LostTalesDisplayPixels.scaleFactor();
        float speakerScale =
                LostTalesChatVisualStyle.speakerRowScale(chatOpen);
        float messageScale =
                LostTalesChatVisualStyle.messageRowScale(chatOpen);
        float quoteScale =
                LostTalesChatVisualStyle.quoteRowScale(chatOpen);
        long day = chatOpen ? ChatTimestampFormatter.dayKey(
                System.currentTimeMillis()) : 0L;
        String notice = noticeFor(filter, fading);
        Cached cached = CACHE.get(viewId);
        if (cached == null || !cached.describes(width, colours, chatOpen,
                displayScale, fading, filter, speakerScale, messageScale,
                quoteScale, day, notice)) {
            cached = new Cached(width, colours, chatOpen, displayScale,
                    fading, filter, speakerScale, messageScale, quoteScale,
                    day, notice);
            CACHE.put(viewId, cached);
        }
        cached.refresh(minecraft.fontRenderer, messages, filter,
                signatureOf(messages), unreadLineId);
        return cached.lines;
    }

    static final String BESIDE = "|beside";

    private static String viewIdOf(ChatFrame frame) {
        return frame.beside ? frame.windowId + BESIDE : frame.windowId;
    }

    static synchronized void clear() {
        CACHE.clear();
    }

    // Window ids are never reused, so a closed window's layout would stay until the world is left
    // and keep vanilla's old messages alive.
    static synchronized void prune(List<Window> windows) {
        if (windows != null && CACHE.size() > windows.size() * 2 + 1) {
            pruneViews(CACHE, windows);
        }
    }

    static void pruneViews(Map<String, ?> views, List<Window> windows) {
        String feedId = ChatFrame.feed().windowId;
        Iterator<String> iterator = views.keySet().iterator();
        while (iterator.hasNext()) {
            String viewId = iterator.next();
            if (viewId == null || viewId.equals(feedId)) {
                continue;
            }
            boolean alive = false;
            for (int index = 0; windows != null && index < windows.size();
                 index++) {
                String windowId = windows.get(index).getId();
                if (windowId.equals(viewId)
                        || (windowId + BESIDE).equals(viewId)) {
                    alive = true;
                    break;
                }
            }
            if (!alive) {
                iterator.remove();
            }
        }
    }

    // Rewritten in place. Printing it again would move it to the end, since vanilla files every
    // printed line as the newest.
    static boolean replaceMessage(GuiNewChat chat, int chatLineId,
                                  IChatComponent replacement) {
        List<ChatLine> messages = chat == null || replacement == null ? null
                : messages(chat);
        if (messages == null) {
            return false;
        }
        for (int index = 0; index < messages.size(); index++) {
            ChatLine line = messages.get(index);
            if (line != null && line.getChatLineID() == chatLineId) {
                messages.set(index, new ChatLine(line.getUpdatedCounter(),
                        replacement, chatLineId));
                revision++;
                return true;
            }
        }
        return false;
    }

    static boolean removeMessage(GuiNewChat chat, int chatLineId) {
        List<ChatLine> messages = chat == null ? null : messages(chat);
        if (messages == null) {
            return false;
        }
        boolean removed = false;
        for (int index = messages.size() - 1; index >= 0; index--) {
            ChatLine line = messages.get(index);
            if (line != null && line.getChatLineID() == chatLineId) {
                messages.remove(index);
                removed = true;
            }
        }
        if (removed) {
            revision++;
        }
        return removed;
    }

    static List<ChatLine> messageHistory(GuiNewChat chat) {
        return chat == null ? null : messages(chat);
    }

    static synchronized void noteMutated() {
        revision++;
    }

    static boolean holdsLine(GuiNewChat chat, int chatLineId) {
        List<ChatLine> messages = messageHistory(chat);
        if (messages == null) {
            return false;
        }
        for (int index = 0; index < messages.size(); index++) {
            ChatLine line = messages.get(index);
            if (line != null && line.getChatLineID() == chatLineId) {
                return true;
            }
        }
        return false;
    }


    private static long signatureOf(List<ChatLine> messages) {
        long signature = messages.size() * 31L + revision;
        if (!messages.isEmpty()) {
            ChatLine head = messages.get(0);
            if (head != null) {
                signature = signature * 31L + head.getChatLineID();
                signature = signature * 31L + head.getUpdatedCounter();
            }
            ChatLine tail = messages.get(messages.size() - 1);
            if (tail != null) {
                signature = signature * 31L + tail.getChatLineID();
            }
        }
        return signature;
    }

    @SuppressWarnings("unchecked")
    private static List<ChatLine> messages(GuiNewChat chat) {
        try {
            return (List<ChatLine>)CHAT_LINES.get(chat);
        } catch (IllegalAccessException unreadable) {
            return null;
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    // Found by either name and checked to be a list. Without it a window can't have its own width.
    private static Field resolveChatLines() {
        String[] names = { "chatLines", "field_146252_h" };
        for (String name : names) {
            try {
                Field field = GuiNewChat.class.getDeclaredField(name);
                if (Modifier.isStatic(field.getModifiers())
                        || !List.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException missing) {
                continue;
            } catch (RuntimeException inaccessible) {
                return null;
            }
        }
        return null;
    }

    private static final class Cached {
        private final int wrapWidth;
        private final boolean colours;
        private final boolean chatOpen;
        private final int displayScale;
        private final boolean fading;
        private final ChatLineFilter filter;
        private final float speakerScale;
        private final float messageScale;
        private final float quoteScale;
        private final long day;
        private final String notice;
        private long signature = Long.MIN_VALUE;
        private int unreadLineId;
        private Map<ChatLine, Piece> wrapped =
                new IdentityHashMap<ChatLine, Piece>();
        List<ChatLine> lines = Collections.emptyList();

        Cached(int wrapWidth, boolean colours, boolean chatOpen,
               int displayScale, boolean fading, ChatLineFilter filter,
               float speakerScale, float messageScale,
               float quoteScale, long day, String notice) {
            this.wrapWidth = wrapWidth;
            this.colours = colours;
            this.chatOpen = chatOpen;
            this.displayScale = displayScale;
            this.fading = fading;
            this.filter = filter;
            this.speakerScale = speakerScale;
            this.messageScale = messageScale;
            this.quoteScale = quoteScale;
            this.day = day;
            this.notice = notice;
        }

        boolean describes(int wrapWidth, boolean colours, boolean chatOpen,
                          int displayScale, boolean fading,
                          ChatLineFilter filter, float speakerScale,
                          float messageScale, float quoteScale, long day,
                          String notice) {
            return this.wrapWidth == wrapWidth && this.colours == colours
                    && this.chatOpen == chatOpen
                    && this.displayScale == displayScale
                    && this.fading == fading
                    && this.filter.equals(filter)
                    && this.speakerScale == speakerScale
                    && this.messageScale == messageScale
                    && this.quoteScale == quoteScale
                    && this.day == day
                    && (this.notice == null ? notice == null
                            : this.notice.equals(notice));
        }

        void refresh(FontRenderer font, List<ChatLine> messages,
                     ChatLineFilter filter, long signature,
                     int unreadLineId) {
            if (signature == this.signature
                    && unreadLineId == this.unreadLineId) {
                return;
            }
            this.signature = signature;
            this.unreadLineId = unreadLineId;
            List<ChatLine> visible =
                    new ArrayList<ChatLine>(messages.size());
            for (int index = 0; index < messages.size(); index++) {
                ChatLine message = messages.get(index);
                if (message != null && filter.accepts(
                        ClientChatChannelViews.pageOf(
                                message.getChatLineID()),
                        LostTalesChatPresentation.isPingedLine(
                                message.getChatLineID()))) {
                    visible.add(message);
                }
            }
            int[] lineIds = new int[visible.size()];
            for (int index = 0; index < visible.size(); index++) {
                lineIds[index] = visible.get(index).getChatLineID();
            }
            String[] days = this.fading ? null : dayDividersAfter(lineIds);
            boolean[] grouped = this.fading
                    ? ChatGroupRuns.continuationsInFeed(lineIds)
                    : ChatGroupRuns.continuationsOf(lineIds,
                            runsOpened(days, lineIds, unreadLineId));
            if (this.fading) {
                int[] arrivals = new int[visible.size()];
                for (int index = 0; index < visible.size(); index++) {
                    arrivals[index] = visible.get(index).getUpdatedCounter();
                }
                grouped = heldToArrivals(grouped, arrivals);
            }
            boolean[] spacers = spacersAfter(lineIds, grouped);
            Map<ChatLine, Piece> kept = new IdentityHashMap<ChatLine, Piece>(
                    this.wrapped.size() + 1);
            List<Piece> pieces = new ArrayList<Piece>(visible.size());
            int runNewest = 0;
            for (int index = 0; index < visible.size(); index++) {
                ChatLine message = visible.get(index);
                if (this.fading && index > 0 && !grouped[index - 1]) {
                    runNewest = index;
                }
                int counter = this.fading
                        ? visible.get(runNewest).getUpdatedCounter()
                        : message.getUpdatedCounter();
                Piece piece = this.wrapped.get(message);
                if (piece == null || piece.grouped != grouped[index]
                        || piece.open != ChatFoldMarker.isOpen(
                                message.getChatLineID())) {
                    piece = layOut(font, message, grouped[index], counter);
                } else if (piece.updatedCounter != counter) {
                    piece = piece.on(counter);
                }
                kept.put(message, piece);
                pieces.add(piece);
            }
            this.wrapped = kept;
            this.lines = Collections.unmodifiableList(withNotice(
                    assemble(pieces, days, spacers, this.fading), this.notice));
        }

        private Piece layOut(FontRenderer font, ChatLine message,
                             boolean grouped, int updatedCounter) {
            ChatGroupRuns.Entry entry = grouped
                    ? ChatGroupRuns.of(message.getChatLineID()) : null;
            IChatComponent root = entry == null ? message.func_151461_a()
                    : entry.groupedLine;
            Long said = this.chatOpen && entry == null
                    ? ClientChatChannelViews.timeOf(message.getChatLineID())
                    : null;
            List<IChatComponent> wrappedLines = ChatMessageWrapper.wrap(font,
                    root, this.wrapWidth, this.colours, this.chatOpen,
                    said == null ? null
                            : ChatTimestampFormatter.formatDrawnStamp(
                                    said.longValue(),
                                    System.currentTimeMillis()),
                    ChatFoldMarker.foldFor(message.getChatLineID()));
            return new Piece(grouped,
                    ChatFoldMarker.isOpen(message.getChatLineID()),
                    updatedCounter, wrappedLines, message.getChatLineID());
        }
    }

    static final class Piece {
        final boolean grouped;
        final boolean open;
        final int updatedCounter;
        private final List<IChatComponent> wrappedLines;
        private final int chatLineId;
        final List<ChatLine> lines;

        Piece(boolean grouped, boolean open, int updatedCounter,
              List<IChatComponent> wrappedLines, int chatLineId) {
            this.grouped = grouped;
            this.open = open;
            this.updatedCounter = updatedCounter;
            this.wrappedLines = wrappedLines;
            this.chatLineId = chatLineId;
            List<ChatLine> built =
                    new ArrayList<ChatLine>(wrappedLines.size());
            for (int index = wrappedLines.size() - 1; index >= 0; index--) {
                built.add(new ChatLine(updatedCounter,
                        wrappedLines.get(index), chatLineId));
            }
            this.lines = built;
        }

        Piece on(int updatedCounter) {
            return new Piece(this.grouped, this.open, updatedCounter,
                    this.wrappedLines, this.chatLineId);
        }
    }
}
