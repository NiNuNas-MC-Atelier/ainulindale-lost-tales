package com.ninuna.losttales.client.character;

import com.ninuna.losttales.character.model.CharacterProfile;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.character.CharacterProfilePacket;
import com.ninuna.losttales.network.packet.character.CharacterProfileRequestPacket;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientCharacterProfileCache {
    private static final int MAX_KEPT = 128;
    private static final long ANSWER_NANOS = 5L * 1000L * 1000L * 1000L;

    private static final LinkedHashMap<UUID, CharacterProfile> PROFILES =
            new LinkedHashMap<UUID, CharacterProfile>(16, 0.75F, true) {
                private static final long serialVersionUID = 1L;

                @Override
                protected boolean removeEldestEntry(
                        Map.Entry<UUID, CharacterProfile> eldest) {
                    return size() > MAX_KEPT;
                }
            };
    private static final Map<UUID, Boolean> UNAVAILABLE =
            new HashMap<UUID, Boolean>();
    private static final Map<UUID, Long> ASKED = new HashMap<UUID, Long>();

    private ClientCharacterProfileCache() {}

    public static synchronized CharacterProfile get(UUID characterId) {
        return characterId == null ? null : PROFILES.get(characterId);
    }

    public static synchronized boolean isUnavailable(UUID characterId) {
        return characterId != null && UNAVAILABLE.containsKey(characterId);
    }

    public static void want(UUID characterId) {
        if (characterId == null || !markAsked(characterId, false)) {
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new CharacterProfileRequestPacket(characterId));
    }

    public static void refresh(UUID characterId) {
        if (characterId == null || !markAsked(characterId, true)) {
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new CharacterProfileRequestPacket(characterId));
    }

    static synchronized boolean markAsked(UUID characterId, boolean force) {
        long now = System.nanoTime();
        if (!force && (PROFILES.containsKey(characterId)
                || UNAVAILABLE.containsKey(characterId))) {
            return false;
        }
        Long asked = ASKED.get(characterId);
        if (!force && asked != null && now - asked.longValue() < ANSWER_NANOS) {
            return false;
        }
        if (ASKED.size() >= MAX_KEPT * 4) {
            ASKED.clear();
        }
        ASKED.put(characterId, Long.valueOf(now));
        return true;
    }

    public static synchronized void accept(CharacterProfilePacket packet) {
        if (packet == null || packet.getCharacterId() == null) {
            return;
        }
        UUID characterId = packet.getCharacterId();
        if (packet.isAvailable()) {
            UNAVAILABLE.remove(characterId);
            PROFILES.put(characterId, packet.getProfile());
        } else {
            PROFILES.remove(characterId);
            if (UNAVAILABLE.size() >= MAX_KEPT) {
                UNAVAILABLE.clear();
            }
            UNAVAILABLE.put(characterId, Boolean.TRUE);
        }
    }

    public static synchronized void clear() {
        PROFILES.clear();
        UNAVAILABLE.clear();
        ASKED.clear();
    }
}
