package com.ninuna.losttales.compat.lotr.hired;

import java.nio.charset.Charset;
import java.util.UUID;

// A unit of the active identity goes to the owner's own UUID, so LOTR treats the owner as present.
// Any other unit is parked under a UUID no player has, so LOTR treats the owner as offline and the
// unit holds still.
public final class LotrHiredUnitCustodyRule {

    public enum Action { RELEASE, PARK, LEAVE }

    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private LotrHiredUnitCustodyRule() {}

    public static UUID parkedUuid(UUID ownerId) {
        return UUID.nameUUIDFromBytes(("losttales:parked:" + ownerId).getBytes(UTF_8));
    }

    public static Action decide(String tagIdentity, String activeIdentity,
                                UUID ownerId, UUID hiringUuid) {
        if (activeIdentity != null && activeIdentity.equals(tagIdentity)) {
            return ownerId.equals(hiringUuid) ? Action.LEAVE : Action.RELEASE;
        }
        return parkedUuid(ownerId).equals(hiringUuid) ? Action.LEAVE : Action.PARK;
    }

    public static UUID answersTo(UUID taggedOwner, UUID figureHolder) {
        return figureHolder != null ? figureHolder : taggedOwner;
    }

    public static UUID hiringUuidAfter(Action action, UUID ownerId, UUID current) {
        switch (action) {
            case RELEASE:
                return ownerId;
            case PARK:
                return parkedUuid(ownerId);
            default:
                return current;
        }
    }
}
