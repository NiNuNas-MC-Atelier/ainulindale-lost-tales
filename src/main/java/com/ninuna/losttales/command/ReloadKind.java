package com.ninuna.losttales.command;

import com.ninuna.losttales.permission.LostTalesCapability;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

enum ReloadKind {
    QUESTS("quests", LostTalesCapability.QUEST_ADMIN,
            "chat.losttales.command.reload.kind.quests",
            "chat.losttales.command.reload.count.quests", null),
    SKILLS("skills", LostTalesCapability.PROGRESSION_ADMIN,
            "chat.losttales.command.reload.kind.skills",
            "chat.losttales.command.reload.count.skills", null),
    MARKERS("markers", LostTalesCapability.MAPMARKER_MANAGE,
            "chat.losttales.command.reload.kind.markers",
            "chat.losttales.command.reload.count.markers",
            "chat.losttales.command.reload.note.markers"),
    RACES("races", LostTalesCapability.CHARACTER_ADMIN,
            "chat.losttales.command.reload.kind.races",
            "chat.losttales.command.reload.count.races",
            "chat.losttales.command.reload.note.races"),
    CAPES("capes", LostTalesCapability.CHARACTER_ADMIN,
            "chat.losttales.command.reload.kind.capes",
            "chat.losttales.command.reload.count.capes", null),
    KITS("kits", LostTalesCapability.CHARACTER_ADMIN,
            "chat.losttales.command.reload.kind.kits",
            "chat.losttales.command.reload.count.kits", null),
    MISSIVES("missives", LostTalesCapability.QUEST_ADMIN,
            "chat.losttales.command.reload.kind.missives",
            "chat.losttales.command.reload.count.missives", null),
    LORE("lore", LostTalesCapability.CHARACTER_ADMIN,
            "chat.losttales.command.reload.kind.lore",
            "chat.losttales.command.reload.count.lore", null);

    static final String ALL = "all";
    static final LostTalesCapability ALL_CAPABILITY = LostTalesCapability.SERVER_CONFIG;
    private static final List<ReloadKind> EVERY = Collections.unmodifiableList(Arrays.asList(
            QUESTS, SKILLS, RACES, LORE, MARKERS, KITS, MISSIVES));

    interface Holder {
        boolean holds(LostTalesCapability capability);
    }

    final String id;
    final LostTalesCapability capability;
    final String wordsKey;
    final String countKey;
    final String noteKey;

    ReloadKind(String id, LostTalesCapability capability, String wordsKey, String countKey,
               String noteKey) {
        this.id = id;
        this.capability = capability;
        this.wordsKey = wordsKey;
        this.countKey = countKey;
        this.noteKey = noteKey;
    }

    static List<ReloadKind> asked(String typed) {
        String word = typed == null ? "" : typed.trim().toLowerCase(Locale.ROOT);
        if (ALL.equals(word)) {
            return EVERY;
        }
        for (ReloadKind kind : values()) {
            if (kind.id.equals(word)) {
                return Collections.singletonList(kind);
            }
        }
        return Collections.emptyList();
    }

    static LostTalesCapability capabilityFor(String typed) {
        String word = typed == null ? "" : typed.trim().toLowerCase(Locale.ROOT);
        if (ALL.equals(word)) {
            return ALL_CAPABILITY;
        }
        List<ReloadKind> kinds = asked(word);
        return kinds.isEmpty() ? null : kinds.get(0).capability;
    }

    static List<String> words() {
        List<String> words = new ArrayList<String>();
        for (ReloadKind kind : values()) {
            words.add(kind.id);
        }
        words.add(ALL);
        return words;
    }

    static List<String> wordsFor(Holder holder) {
        List<String> words = new ArrayList<String>();
        for (String word : words()) {
            if (holder.holds(capabilityFor(word))) {
                words.add(word);
            }
        }
        return words;
    }

    static int lowestOperatorLevel() {
        int lowest = ALL_CAPABILITY.getRequiredOpLevel();
        for (ReloadKind kind : values()) {
            lowest = Math.min(lowest, kind.capability.getRequiredOpLevel());
        }
        return lowest;
    }
}
