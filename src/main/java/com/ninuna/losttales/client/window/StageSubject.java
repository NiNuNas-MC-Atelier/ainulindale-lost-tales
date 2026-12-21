package com.ninuna.losttales.client.window;

import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.client.camera.StageShot;
import java.util.UUID;

public interface StageSubject {
    CharacterAppearance stageLook(UUID playerId);

    Gear stageGear();

    StageShot stageShot();

    String stageName();

    String stageFacts();

    final class Gear {
        public static final Gear OWN = new Gear(true, null);
        public static final Gear NONE = new Gear(false, null);

        private final boolean own;
        private final UUID characterId;

        private Gear(boolean own, UUID characterId) {
            this.own = own;
            this.characterId = characterId;
        }

        public static Gear of(UUID characterId) {
            return characterId == null ? NONE : new Gear(false, characterId);
        }

        public boolean isOwn() {
            return this.own;
        }

        public UUID getCharacterId() {
            return this.characterId;
        }
    }
}
