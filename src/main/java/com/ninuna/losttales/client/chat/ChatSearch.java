package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.client.window.WindowSearch;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;

public final class ChatSearch {
    static final float MATCH_SHARE = 0.4F;
    private static final long PAGE_WAIT_NANOS = 4000L * 1000000L;

    private static final class Cached {
        final int counter;
        final String text;
        final String identity;
        final String account;

        Cached(int counter, String text, String identity, String account) {
            this.counter = counter;
            this.text = text;
            this.identity = identity;
            this.account = account;
        }
    }

    private static final class Found {
        int seenGeneration;
        String seenQuery = "";
        ChatSearchQuery parsed = ChatSearchQuery.EMPTY;
        List<Integer> matches = Collections.emptyList();
        final Set<Integer> matchSet = new HashSet<Integer>();
        int current = -1;
        boolean pagingOlder;
        long pagingSince;
        long pagedFrom;
    }

    private static final Map<String, Found> FOUND = new HashMap<String, Found>();
    private static int seenEpoch = -1;
    private static final Map<Integer, Cached> TEXTS = new LinkedHashMap<Integer, Cached>();
    private static Found drawing;

    private ChatSearch() {}

    private static Found found(String copyId) {
        int epoch = WindowSearch.epoch();
        if (epoch != seenEpoch) {
            seenEpoch = epoch;
            FOUND.clear();
            TEXTS.clear();
        }
        String query = WindowSearch.wordsOf(copyId);
        if (query.length() == 0) {
            if (FOUND.remove(copyId) != null && FOUND.isEmpty()) {
                TEXTS.clear();
            }
            return null;
        }
        Found found = FOUND.get(copyId);
        int generation = WindowSearch.generation(copyId);
        if (found == null || found.seenGeneration != generation) {
            found = new Found();
            found.seenGeneration = generation;
            FOUND.put(copyId, found);
        }
        if (!query.equals(found.seenQuery)) {
            found.seenQuery = query;
            found.parsed = ChatSearchQuery.parse(query);
            found.current = -1;
            found.pagingOlder = false;
        }
        return found;
    }

    private static Found foundIn(String windowId) {
        WindowPage front = WindowSearch.frontOf(windowId);
        return front == null ? null : found(front.id());
    }

    static synchronized void drawingIn(String windowId) {
        drawing = windowId == null ? null : foundIn(windowId);
    }

    static synchronized float litShare(int chatLineId) {
        Found found = drawing;
        if (found == null || found.matchSet.isEmpty()) {
            return 0.0F;
        }
        Integer id = Integer.valueOf(chatLineId);
        if (found.current >= 0 && found.current < found.matches.size()
                && found.matches.get(found.current).equals(id)) {
            return 1.0F;
        }
        return found.matchSet.contains(id) ? MATCH_SHARE : 0.0F;
    }

    public static synchronized int matchCount(WindowPage copy) {
        Found found = copy == null ? null : found(copy.id());
        return found == null ? 0 : found.matches.size();
    }

    public static synchronized int position(WindowPage copy) {
        Found found = copy == null ? null : found(copy.id());
        return found == null || found.current < 0 ? 0 : found.current + 1;
    }

    static synchronized int scan(Minecraft minecraft, ChatFrame frame) {
        Found found = frame == null ? null : foundIn(frame.windowId);
        if (found == null) {
            return 0;
        }
        List<ChatLine> lines = frame.lines;
        Integer standing = found.current >= 0
                && found.current < found.matches.size()
                ? found.matches.get(found.current) : null;
        int oldestBefore = found.matches.isEmpty() ? 0
                : found.matches.get(found.matches.size() - 1).intValue();
        List<Integer> matched = new ArrayList<Integer>();
        Set<Integer> seen = new HashSet<Integer>();
        if (!found.parsed.isEmpty() && lines != null) {
            for (int index = 0; index < lines.size(); index++) {
                ChatLine line = lines.get(index);
                if (line == null || ChatWindowLines.isFiller(line)) {
                    continue;
                }
                Integer id = Integer.valueOf(line.getChatLineID());
                if (!seen.add(id)) {
                    continue;
                }
                Cached cached = read(lines, index, line);
                if (found.parsed.matches(cached.text, cached.identity,
                        cached.account)) {
                    matched.add(id);
                }
            }
        }
        found.matches = matched;
        found.matchSet.clear();
        found.matchSet.addAll(matched);
        found.current = standing == null ? -1 : matched.indexOf(standing);
        int land = 0;
        if (found.current < 0 && !matched.isEmpty() && standing == null
                && !found.pagingOlder) {
            found.current = 0;
            land = matched.get(0).intValue();
        }
        if (found.pagingOlder) {
            int oldestNow = matched.isEmpty() ? 0
                    : matched.get(matched.size() - 1).intValue();
            if (!matched.isEmpty() && oldestNow != oldestBefore
                    && (standing == null || found.current == matched.size() - 2
                            || found.current < 0)) {
                found.current = matched.size() - 1;
                land = oldestNow;
                found.pagingOlder = false;
            } else {
                keepPaging(found, minecraft, frame);
            }
        }
        return land;
    }

    static synchronized int walk(boolean forward, Minecraft minecraft,
                                 ChatFrame frame) {
        Found found = frame == null ? null : foundIn(frame.windowId);
        if (found == null) {
            return 0;
        }
        if (forward) {
            if (found.current > 0) {
                found.current--;
                return found.matches.get(found.current).intValue();
            }
            return 0;
        }
        if (found.current >= 0 && found.current < found.matches.size() - 1) {
            found.current++;
            return found.matches.get(found.current).intValue();
        }
        if (found.current < 0 && !found.matches.isEmpty()) {
            found.current = 0;
            return found.matches.get(0).intValue();
        }
        askOlder(found, minecraft, frame);
        return 0;
    }

    private static void askOlder(Found found, Minecraft minecraft,
                                 ChatFrame frame) {
        if (found.parsed.isEmpty() || frame.view == null
                || ClientChatOlderHistory.isExhausted(frame.view)) {
            found.pagingOlder = false;
            return;
        }
        long oldest = ClientChatOlderHistory.oldestNamedIn(frame.lines);
        if (ClientChatOlderHistory.requestIfAtTop(minecraft, frame.view,
                frame.lines, true)) {
            found.pagingOlder = true;
            found.pagingSince = System.nanoTime();
            found.pagedFrom = oldest;
        }
    }

    private static void keepPaging(Found found, Minecraft minecraft,
                                   ChatFrame frame) {
        long now = System.nanoTime();
        if (frame.view == null || ClientChatOlderHistory.isExhausted(frame.view)
                || now - found.pagingSince > PAGE_WAIT_NANOS) {
            found.pagingOlder = false;
            return;
        }
        long oldest = ClientChatOlderHistory.oldestNamedIn(frame.lines);
        if (oldest != found.pagedFrom && ClientChatOlderHistory.requestIfAtTop(
                minecraft, frame.view, frame.lines, true)) {
            found.pagingSince = now;
            found.pagedFrom = oldest;
        }
    }

    private static Cached read(List<ChatLine> lines, int index, ChatLine line) {
        Integer id = Integer.valueOf(line.getChatLineID());
        Cached cached = TEXTS.get(id);
        if (cached != null && cached.counter == line.getUpdatedCounter()) {
            return cached;
        }
        String text = LostTalesChatClipboard.messageTextOf(lines, index);
        ChatGroupRuns.Entry run = ChatGroupRuns.of(line.getChatLineID());
        String identity = run == null ? "" : run.identityName;
        String account = "";
        ClientChatMessages.Remembered remembered = ClientChatMessages.get(
                ClientChatMessageIds.messageIdOf(line.getChatLineID()));
        if (remembered != null) {
            account = remembered.packet.getAccountName();
            if (identity.length() == 0) {
                identity = remembered.packet.getIdentityName();
            }
        }
        UUID senderId = run != null ? run.senderId
                : remembered != null ? remembered.packet.getSenderId() : null;
        identity = ChatNames.sender(LostTalesWords.LANG, senderId,
                remembered != null ? remembered.packet.getSkinId() : "", identity);
        cached = new Cached(line.getUpdatedCounter(), text, identity, account);
        TEXTS.put(id, cached);
        while (TEXTS.size() > ClientChatChannelViews.maxTrackedLines()) {
            TEXTS.remove(TEXTS.keySet().iterator().next());
        }
        return cached;
    }
}
