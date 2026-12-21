package com.ninuna.losttales.fellowship.sync;

import com.ninuna.losttales.fellowship.model.FellowshipColor;
import com.ninuna.losttales.fellowship.model.FellowshipMember;

import java.util.UUID;

public final class FellowshipMemberSnapshot {

    public static final int MAX_NAME_LENGTH = 64;

    private final UUID identityId;
    private final UUID ownerId;
    private final String characterName;
    private final FellowshipColor color;
    private final FellowshipMemberPresence presence;
    // Empty unless the account plays another character now.
    private final String elsewhereName;

    public FellowshipMemberSnapshot(UUID identityId, UUID ownerId, String characterName,
                                    FellowshipColor color,
                                    FellowshipMemberPresence presence,
                                    String elsewhereName) {
        if (identityId == null || ownerId == null || color == null || presence == null) {
            throw new IllegalArgumentException("fellowship member identity, color and presence must not be null");
        }
        this.identityId = identityId;
        this.ownerId = ownerId;
        this.characterName = normalizeName(characterName);
        this.color = color;
        this.presence = presence;
        this.elsewhereName = presence == FellowshipMemberPresence.ELSEWHERE
                ? normalizeName(elsewhereName) : "";
    }

    public static FellowshipMemberSnapshot fromMember(FellowshipMember member,
                                                      FellowshipMemberPresence presence,
                                                      String elsewhereName) {
        if (member == null) {
            throw new IllegalArgumentException("member must not be null");
        }
        return new FellowshipMemberSnapshot(member.getIdentityId(), member.getOwnerId(),
                member.getCharacterName(), member.getColor(), presence, elsewhereName);
    }

    public UUID getIdentityId() {
        return this.identityId;
    }

    public UUID getOwnerId() {
        return this.ownerId;
    }

    public boolean isUnheld() {
        return FellowshipMember.UNHELD.equals(this.ownerId);
    }

    public String getCharacterName() {
        return this.characterName;
    }

    public FellowshipColor getColor() {
        return this.color;
    }

    public FellowshipMemberPresence getPresence() {
        return this.presence;
    }

    // Empty unless the account plays another character now.
    public String getElsewhereName() {
        return this.elsewhereName;
    }

    private static String normalizeName(String name) {
        String normalized = name == null ? "" : name.trim();
        return normalized.length() <= MAX_NAME_LENGTH
                ? normalized : normalized.substring(0, MAX_NAME_LENGTH);
    }
}
