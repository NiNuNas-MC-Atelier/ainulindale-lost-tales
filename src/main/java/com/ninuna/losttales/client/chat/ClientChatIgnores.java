package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.character.LostTalesClientAccount;
import com.ninuna.losttales.config.LostTalesConfigFiles;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.network.packet.LostTalesChatTypingSyncPacket;
import com.ninuna.losttales.util.LostTalesTextFiles;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Characters are kept by id, so a rename keeps the ignore. The server still sends the lines and
// this client drops them, so the ignored player can't tell.
public final class ClientChatIgnores {
    static final String FOLDER = LostTalesConfigFiles.CHAT_IGNORES;
    public static final int MAX_IGNORES = 256;
    private static final String ACCOUNT_LINE = "ignore";
    private static final String CHARACTER_LINE = "ignore-character";

    private static File storeFile;
    private static final Map<UUID, String> ignoredAccounts =
            new LinkedHashMap<UUID, String>();
    private static final Map<UUID, IgnoredCharacter> ignoredCharacters =
            new LinkedHashMap<UUID, IgnoredCharacter>();
    private static final Set<String> knownNames = new HashSet<String>();

    private static final class IgnoredCharacter {
        final UUID accountId;
        final String name;

        IgnoredCharacter(UUID accountId, String name) {
            this.accountId = accountId;
            this.name = name == null ? "" : name.trim();
        }
    }

    private ClientChatIgnores() {}

    public static synchronized void initialize(File configDirectory) {
        initialize(configDirectory, configDirectory == null ? null
                : LostTalesClientAccount.signedInId());
    }

    static synchronized void initialize(File configDirectory, UUID accountId) {
        storeFile = configDirectory == null || accountId == null ? null
                : new File(new File(configDirectory, FOLDER), accountId + ".txt");
        ignoredAccounts.clear();
        knownNames.clear();
        ignoredCharacters.clear();
        load();
    }

    public static synchronized boolean isIgnored(UUID accountId) {
        return accountId != null && ignoredAccounts.containsKey(accountId);
    }

    public static synchronized boolean isIgnoredCharacter(UUID characterId) {
        return characterId != null && ignoredCharacters.containsKey(characterId);
    }

    public static synchronized boolean isIgnoredLine(
            LostTalesChatMessagePacket packet, UUID localAccount) {
        if (packet == null || packet.getSenderId() == null
                || packet.getSenderId().equals(localAccount)) {
            return false;
        }
        return isIgnored(packet.getSenderId())
                || isIgnoredCharacter(packet.getIdentityCharacterId());
    }

    public static synchronized boolean isIgnoredTyping(
            LostTalesChatTypingSyncPacket packet) {
        if (packet == null || packet.isNarrator() || packet.isUnseen()) {
            return false;
        }
        if (packet.getAccountId() != null) {
            return isIgnored(packet.getAccountId())
                    || isIgnoredCharacter(packet.getCharacterId());
        }
        return isIgnoredName(packet.getIdentityName());
    }

    public static synchronized boolean ignoreCharacter(UUID accountId,
                                                       UUID characterId,
                                                       String name) {
        if (accountId == null || characterId == null) {
            return false;
        }
        if (!ignoredCharacters.containsKey(characterId) && count() >= MAX_IGNORES) {
            return false;
        }
        ignoredCharacters.put(characterId, new IgnoredCharacter(accountId, name));
        save();
        return true;
    }

    public static synchronized boolean unignoreCharacter(UUID characterId) {
        if (characterId == null || ignoredCharacters.remove(characterId) == null) {
            return false;
        }
        save();
        return true;
    }

    public static synchronized boolean isIgnoredName(String name) {
        String key = nameKey(name);
        return key.length() > 0 && knownNames.contains(key);
    }

    public static synchronized boolean ignore(UUID accountId,
                                              String accountName) {
        if (accountId == null) {
            return false;
        }
        if (!ignoredAccounts.containsKey(accountId) && count() >= MAX_IGNORES) {
            return false;
        }
        String name = accountName == null ? "" : accountName.trim();
        ignoredAccounts.put(accountId, name);
        String key = nameKey(name);
        if (key.length() > 0) {
            knownNames.add(key);
        }
        save();
        return true;
    }

    public static synchronized boolean unignore(UUID accountId) {
        if (accountId == null
                || ignoredAccounts.remove(accountId) == null) {
            return false;
        }
        rebuildKnownNames();
        save();
        return true;
    }

    public static synchronized void rememberName(UUID accountId,
                                                 String name) {
        String key = nameKey(name);
        if (key.length() > 0 && isIgnored(accountId)) {
            knownNames.add(key);
        }
    }

    public static synchronized void clearSessionNames() {
        rebuildKnownNames();
    }

    public static synchronized int count() {
        return ignoredAccounts.size() + ignoredCharacters.size();
    }

    public static final class Ignored {
        public final UUID accountId;
        public final UUID characterId;
        public final String name;
        public final boolean identity;

        Ignored(UUID accountId, UUID characterId, String name) {
            this.accountId = accountId;
            this.characterId = characterId;
            this.name = name;
            this.identity = characterId != null;
        }
    }

    public static synchronized List<Ignored> ignored() {
        List<Ignored> all = new ArrayList<Ignored>(count());
        for (Map.Entry<UUID, String> account : ignoredAccounts.entrySet()) {
            all.add(new Ignored(account.getKey(), null, account.getValue()));
        }
        for (Map.Entry<UUID, IgnoredCharacter> character
                : ignoredCharacters.entrySet()) {
            all.add(new Ignored(character.getValue().accountId,
                    character.getKey(), character.getValue().name));
        }
        return all;
    }

    private static void rebuildKnownNames() {
        knownNames.clear();
        for (String name : ignoredAccounts.values()) {
            String key = nameKey(name);
            if (key.length() > 0) {
                knownNames.add(key);
            }
        }
    }

    private static String nameKey(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    private static void load() {
        File file = storeFile;
        if (file == null || !file.isFile()) {
            return;
        }
        List<String> lines = LostTalesTextFiles.readLines(file, 2 * MAX_IGNORES);
        if (lines != null) {
            for (String line : lines) {
                parseLine(line.trim());
            }
        }
        rebuildKnownNames();
    }

    static void parseLine(String line) {
        String[] parts = line.split(" ");
        if (parts.length < 2 || count() >= MAX_IGNORES) {
            return;
        }
        UUID accountId = idOf(parts[1]);
        if (accountId == null) {
            return;
        }
        if (ACCOUNT_LINE.equals(parts[0]) && parts.length <= 3) {
            ignoredAccounts.put(accountId, parts.length == 3 ? parts[2] : "");
        } else if (CHARACTER_LINE.equals(parts[0]) && parts.length >= 3) {
            UUID characterId = idOf(parts[2]);
            if (characterId == null) {
                return;
            }
            StringBuilder name = new StringBuilder();
            for (int index = 3; index < parts.length; index++) {
                if (name.length() > 0) {
                    name.append(' ');
                }
                name.append(parts[index]);
            }
            ignoredCharacters.put(characterId,
                    new IgnoredCharacter(accountId, name.toString()));
        }
    }

    private static UUID idOf(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    static synchronized List<String> describe() {
        List<String> lines = new ArrayList<String>(count());
        for (Map.Entry<UUID, String> entry : ignoredAccounts.entrySet()) {
            lines.add(ACCOUNT_LINE + " " + entry.getKey()
                    + (entry.getValue().length() > 0
                            ? " " + entry.getValue() : ""));
        }
        for (Map.Entry<UUID, IgnoredCharacter> entry
                : ignoredCharacters.entrySet()) {
            IgnoredCharacter character = entry.getValue();
            lines.add(CHARACTER_LINE + " " + character.accountId + " "
                    + entry.getKey()
                    + (character.name.length() > 0 ? " " + character.name : ""));
        }
        return lines;
    }

    private static void save() {
        File file = storeFile;
        if (file == null) {
            return;
        }
        LostTalesTextFiles.writeLines(file, describe());
    }
}
