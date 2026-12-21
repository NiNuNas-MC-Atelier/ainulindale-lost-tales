package com.ninuna.losttales.permission;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// A capability exists because some code carries it out, and the server decides which roles reach
// it. Each names the vanilla op level that holds it anyway, so an operator is never refused what
// they could do before roles. The id is permanent.
public final class LostTalesCapability {

    private static final Map<String, LostTalesCapability> BY_ID =
            new LinkedHashMap<String, LostTalesCapability>();
    private static final int OPERATOR = 2;
    private static final int SERVER_ADMINISTRATOR = 3;

    public static final LostTalesCapability CHAT_MODERATE = register("chat.moderate", OPERATOR);
    public static final LostTalesCapability CHAT_SERVER_LOG_READ =
            register("chat.server_log.read", OPERATOR);
    public static final LostTalesCapability CHAT_NARRATE = register("chat.narrate", OPERATOR);
    public static final LostTalesCapability CHAT_COPY_IDS = register("chat.copy_ids", OPERATOR);

    public static final LostTalesCapability ROLES_MANAGE =
            register("roles.manage", SERVER_ADMINISTRATOR);
    public static final LostTalesCapability SERVER_CONFIG =
            register("server.config", SERVER_ADMINISTRATOR);

    // Inspect, restore and purge any account's characters, and reload the character files
    // (/losttales reload).
    public static final LostTalesCapability CHARACTER_ADMIN =
            register("character.admin", OPERATOR);
    public static final LostTalesCapability QUEST_ADMIN = register("quest.admin", OPERATOR);
    // Check and repair the fellowship stores, clear combat markers, and make a fellowship while
    // LOTR's creation is off.
    public static final LostTalesCapability FELLOWSHIP_ADMIN = register("fellowship.admin", OPERATOR);
    public static final LostTalesCapability MAPMARKER_MANAGE =
            register("mapmarker.manage", OPERATOR);
    // Ban an account, a character or everyone from spawning LOTR structures (/losttales
    // structures).
    public static final LostTalesCapability STRUCTURES_BAN =
            register("structures.ban", OPERATOR);
    public static final LostTalesCapability PROGRESSION_ADMIN =
            register("progression.admin", OPERATOR);

    private final String id;
    private final int requiredOpLevel;

    private LostTalesCapability(String id, int requiredOpLevel) {
        this.id = id;
        this.requiredOpLevel = requiredOpLevel;
    }

    public static synchronized LostTalesCapability register(String id, int requiredOpLevel) {
        String normalized = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() == 0) {
            throw new IllegalArgumentException("a capability needs an id");
        }
        LostTalesCapability existing = BY_ID.get(normalized);
        if (existing != null) {
            return existing;
        }
        LostTalesCapability capability = new LostTalesCapability(normalized,
                Math.max(0, Math.min(4, requiredOpLevel)));
        BY_ID.put(normalized, capability);
        return capability;
    }

    public String getId() {
        return this.id;
    }

    public int getRequiredOpLevel() {
        return this.requiredOpLevel;
    }

    public static synchronized LostTalesCapability byId(String id) {
        return id == null ? null : BY_ID.get(id.trim().toLowerCase(Locale.ROOT));
    }

    public static synchronized List<LostTalesCapability> all() {
        return Collections.unmodifiableList(
                new ArrayList<LostTalesCapability>(BY_ID.values()));
    }

    @Override
    public String toString() {
        return this.id;
    }
}
