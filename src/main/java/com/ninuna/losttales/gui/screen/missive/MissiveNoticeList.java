package com.ninuna.losttales.gui.screen.missive;

import com.ninuna.losttales.client.window.PageSearch;
import com.ninuna.losttales.quest.missive.LostTalesMissiveData;
import com.ninuna.losttales.quest.missive.LostTalesMissiveObjectiveData;
import com.ninuna.losttales.quest.missive.MissiveNotice;
import com.ninuna.losttales.quest.missive.MissiveWords;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class MissiveNoticeList {
    private MissiveNoticeList() {}

    static List<MissiveNotice> of(List<MissiveNotice> notices, String query) {
        if (notices == null || notices.isEmpty()) {
            return Collections.emptyList();
        }
        PageSearch search = PageSearch.of(query);
        List<MissiveNotice> kept = new ArrayList<MissiveNotice>();
        for (MissiveNotice notice : notices) {
            if (notice != null && (search.isEmpty() || matches(search, notice))) {
                kept.add(notice);
            }
        }
        return kept;
    }

    private static boolean matches(PageSearch search, MissiveNotice notice) {
        LostTalesMissiveData missive = notice.getMissive();
        if (missive == null) {
            return false;
        }
        List<String> parts = new ArrayList<String>();
        parts.add(MissiveWords.title(missive));
        parts.add(MissiveWords.issuer(missive));
        parts.add(MissiveWords.description(missive));
        parts.add(MissiveWords.flavor(missive));
        for (LostTalesMissiveObjectiveData objective : missive.getObjectives()) {
            parts.add(MissiveWords.objective(objective));
        }
        return search.matches(parts.toArray(new String[parts.size()]));
    }

    static MissiveNotice inSlot(List<MissiveNotice> notices, int slot) {
        if (notices == null) {
            return null;
        }
        for (MissiveNotice notice : notices) {
            if (notice.getSlot() == slot) {
                return notice;
            }
        }
        return null;
    }

    static int keepPick(List<MissiveNotice> notices, int pickedSlot,
                        String pickedQuestId) {
        if (notices == null || notices.isEmpty()) {
            return -1;
        }
        if (pickedQuestId != null && pickedQuestId.length() > 0) {
            for (MissiveNotice notice : notices) {
                if (pickedQuestId.equals(notice.getQuestId())) {
                    return notice.getSlot();
                }
            }
        }
        if (pickedSlot < 0) {
            return notices.get(0).getSlot();
        }
        int before = -1;
        for (MissiveNotice notice : notices) {
            if (notice.getSlot() == pickedSlot) {
                return pickedSlot;
            }
            if (notice.getSlot() < pickedSlot) {
                before = notice.getSlot();
            }
        }
        return before >= 0 ? before : notices.get(0).getSlot();
    }

    static int step(List<MissiveNotice> shown, int pickedSlot, int step) {
        if (shown == null || shown.isEmpty()) {
            return -1;
        }
        int index = -1;
        for (int at = 0; at < shown.size(); at++) {
            if (shown.get(at).getSlot() == pickedSlot) {
                index = at;
                break;
            }
        }
        if (index < 0) {
            return shown.get(0).getSlot();
        }
        int next = Math.max(0, Math.min(shown.size() - 1, index + step));
        return shown.get(next).getSlot();
    }

    static long ticksLeft(MissiveNotice notice, long receivedAt, long now) {
        if (notice == null || notice.staysUp()) {
            return MissiveNotice.STAYS_UP;
        }
        long passed = Math.max(0L, now - receivedAt);
        return Math.max(0L, notice.getTicksLeft() - passed);
    }
}
