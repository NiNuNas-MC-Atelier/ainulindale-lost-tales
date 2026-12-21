package com.ninuna.losttales.chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class ChatMentionCandidate {
    private final String key;
    private final String displayName;
    private final String accountId;
    private final String characterId;
    private final int roleColor;
    private final List<String> aliases;

    public static ChatMentionCandidate role(String key, String name,
                                            List<String> aliases, int color) {
        return new ChatMentionCandidate(key, name, aliases, "", "",
                color & 0xFFFFFF);
    }

    public static ChatMentionCandidate player(String key, String displayName,
                                              String accountId,
                                              String characterId,
                                              List<String> aliases) {
        return new ChatMentionCandidate(key, displayName, aliases, accountId,
                characterId, -1);
    }

    private ChatMentionCandidate(String key, String displayName,
                                 List<String> aliases, String accountId,
                                 String characterId, int roleColor) {
        String trimmedDisplay = displayName == null ? "" : displayName.trim();
        this.key = key == null || key.trim().length() == 0
                ? trimmedDisplay.toLowerCase(Locale.ROOT) : key.trim();
        this.displayName = trimmedDisplay;
        List<String> normalized = new ArrayList<String>(2);
        addAlias(normalized, trimmedDisplay);
        if (aliases != null) {
            for (int index = 0; index < aliases.size(); index++) {
                addAlias(normalized, aliases.get(index));
            }
        }
        this.aliases = Collections.unmodifiableList(normalized);
        this.accountId = accountId == null ? "" : accountId.trim();
        this.characterId = characterId == null ? "" : characterId.trim();
        this.roleColor = roleColor;
    }

    public String getCharacterId() {
        return this.characterId;
    }

    public String getAccountId() {
        return this.accountId;
    }

    public boolean isRole() {
        return this.roleColor >= 0;
    }

    public int getRoleColor() {
        return this.roleColor;
    }

    private static void addAlias(List<String> target, String alias) {
        String trimmed = alias == null ? "" : alias.trim();
        if (trimmed.length() == 0) {
            return;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!target.contains(lower)) {
            target.add(lower);
        }
    }

    public String getKey() {
        return this.key;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public List<String> getAliases() {
        return this.aliases;
    }

    public boolean isUsable() {
        return this.displayName.length() > 0;
    }

    public boolean matches(String lowercasePrefix) {
        if (lowercasePrefix == null) {
            return false;
        }
        for (int index = 0; index < this.aliases.size(); index++) {
            if (this.aliases.get(index).startsWith(lowercasePrefix)) {
                return true;
            }
        }
        return false;
    }
}
