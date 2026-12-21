package com.ninuna.losttales.client.character;

import com.ninuna.losttales.character.sync.CharacterGear;
import com.ninuna.losttales.character.sync.CharacterRosterSnapshot;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.character.CharacterGearRequestPacket;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientCharacterGearCache {
    static final long ANSWER_NANOS = 5L * 1000L * 1000L * 1000L;

    private static final Map<UUID, Answer> ANSWERS = new HashMap<UUID, Answer>();
    private static final Map<UUID, Question> ASKED = new HashMap<UUID, Question>();

    private ClientCharacterGearCache() {}

    public static CharacterGear want(UUID characterId) {
        CharacterRosterSnapshot snapshot = ClientCharacterRosterCache.getSnapshot();
        if (characterId == null || snapshot == null
                || snapshot.getCharacter(characterId) == null
                || characterId.equals(snapshot.getActiveCharacterId())) {
            return null;
        }
        long revision = snapshot.getRevision();
        CharacterGear known = known(characterId, revision);
        if (known != null || !markAsked(characterId, revision, System.nanoTime())) {
            return known;
        }
        LostTalesNetworkHandler.CHANNEL.sendToServer(
                new CharacterGearRequestPacket(characterId));
        return null;
    }

    static synchronized CharacterGear known(UUID characterId, long revision) {
        Answer answer = ANSWERS.get(characterId);
        return answer != null && answer.revision == revision ? answer.gear : null;
    }

    static synchronized boolean markAsked(UUID characterId, long revision, long now) {
        Question waiting = ASKED.get(characterId);
        if (waiting != null && waiting.revision == revision
                && now - waiting.askedNanos < ANSWER_NANOS) {
            return false;
        }
        ASKED.put(characterId, new Question(revision, now));
        return true;
    }

    public static synchronized void accept(UUID characterId, CharacterGear gear) {
        Question question = characterId == null ? null : ASKED.remove(characterId);
        if (question == null || gear == null) {
            return;
        }
        ANSWERS.put(characterId, new Answer(question.revision, gear));
    }

    public static synchronized void clear() {
        ANSWERS.clear();
        ASKED.clear();
    }

    private static final class Answer {
        final long revision;
        final CharacterGear gear;

        Answer(long revision, CharacterGear gear) {
            this.revision = revision;
            this.gear = gear;
        }
    }

    private static final class Question {
        final long revision;
        final long askedNanos;

        Question(long revision, long askedNanos) {
            this.revision = revision;
            this.askedNanos = askedNanos;
        }
    }
}
