package com.ninuna.losttales.character.switching;

import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.state.CharacterPlayerStateAccount;
import com.ninuna.losttales.character.state.CharacterPlayerStateRecord;
import com.ninuna.losttales.character.validation.CharacterErrorId;
import com.ninuna.losttales.storage.NbtTags;
import com.ninuna.losttales.util.LostTalesLog;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import java.util.UUID;

public final class CharacterSwitchSourceRestore {

    public enum Refusal {
        SOURCE_GONE("source_gone"),
        STATE_GONE("state_gone"),
        STORE_UNAVAILABLE("store_unavailable"),
        QUARANTINE_FULL("quarantine_full"),
        STATE_UNREADABLE("state_unreadable");

        private final String id;

        Refusal(String id) {
            this.id = id;
        }

        public String getId() {
            return this.id;
        }
    }

    private static final String TAG_TRANSACTION = "TransactionUUID";
    private static final String TAG_SOURCE = "SourceCharacterUUID";
    private static final String TAG_TARGET = "TargetCharacterUUID";
    private static final String TAG_PLAYED = "PlayedCharacterUUID";
    private static final String TAG_SOURCE_STATE_GENERATION = "SourceStateGeneration";
    private static final String TAG_SET_ASIDE_AT = "SetAsideAt";
    private static final String TAG_COMPONENTS = "Components";

    private CharacterSwitchSourceRestore() {}

    public static CharacterErrorId characterRemovalRefusal(World world, UUID ownerId) {
        CharacterSwitchWorldData data;
        try {
            data = CharacterSwitchStorage.get(world);
        } catch (RuntimeException exception) {
            LostTalesLog.warning("Could not read the character switch store for "
                    + "owner %s: %s", ownerId, exception.toString());
            return CharacterErrorId.SWITCH_STORAGE_READ_ONLY;
        }
        return characterRemovalRefusal(data.isReadOnlyForNewerVersion(),
                data.isOwnerBlocked(ownerId), data.getAccount(ownerId));
    }

    static CharacterErrorId characterRemovalRefusal(boolean storeReadOnly,
                                                    boolean ownerBlocked,
                                                    CharacterSwitchAccountState account) {
        if (storeReadOnly) {
            return CharacterErrorId.SWITCH_STORAGE_READ_ONLY;
        }
        CharacterSwitchTransaction transaction =
                account == null ? null : account.getTransaction();
        if (ownerBlocked || transaction != null && transaction.isHeld()) {
            return CharacterErrorId.SWITCH_JOURNAL_HELD;
        }
        return CharacterErrorId.NONE;
    }

    static void markForRestore(CharacterSwitchAccountState account, long timestamp) {
        CharacterSwitchTransaction transaction = account.getTransaction();
        if (transaction == null) {
            throw new IllegalStateException("The account has no switch journal");
        }
        transaction.markRestoreSource(timestamp);
        account.setFrozen(true);
    }

    static Refusal refusal(CharacterSwitchTransaction transaction,
                           CharacterRoster roster,
                           CharacterPlayerStateAccount states,
                           boolean storesWritable,
                           boolean quarantineHasRoom) {
        if (!storesWritable) {
            return Refusal.STORE_UNAVAILABLE;
        }
        UUID sourceId = transaction.getSourceCharacterId();
        if (roster == null || sourceId != null && roster.getCharacter(sourceId) == null) {
            return Refusal.SOURCE_GONE;
        }
        UUID gameplayId = sourceId == null ? roster.getOwnerId() : sourceId;
        CharacterPlayerStateRecord record = states == null
                ? null : states.getRecord(gameplayId);
        if (record == null
                || record.find(transaction.getSourceStateGeneration()) == null) {
            return Refusal.STATE_GONE;
        }
        if (!quarantineHasRoom) {
            return Refusal.QUARANTINE_FULL;
        }
        return null;
    }

    static NBTTagCompound setAside(CharacterSwitchTransaction transaction,
                                   UUID playedCharacterId,
                                   long timestamp,
                                   NBTTagCompound components) {
        NBTTagCompound kept = new NBTTagCompound();
        NbtTags.writeUuid(kept, TAG_TRANSACTION, transaction.getTransactionId());
        NbtTags.writeUuid(kept, TAG_SOURCE, transaction.getSourceCharacterId());
        NbtTags.writeUuid(kept, TAG_TARGET, transaction.getTargetCharacterId());
        NbtTags.writeUuid(kept, TAG_PLAYED, playedCharacterId);
        kept.setLong(TAG_SOURCE_STATE_GENERATION, transaction.getSourceStateGeneration());
        kept.setLong(TAG_SET_ASIDE_AT, Math.max(0L, timestamp));
        kept.setTag(TAG_COMPONENTS, components == null
                ? new NBTTagCompound() : components.copy());
        return kept;
    }

    static boolean playSource(CharacterRoster roster,
                              CharacterSwitchTransaction transaction) {
        UUID sourceId = transaction.getSourceCharacterId();
        UUID played = roster.getActiveCharacterId();
        if (sourceId == null ? played == null : sourceId.equals(played)) {
            return false;
        }
        roster.setActiveCharacterId(sourceId);
        roster.incrementRevision();
        return true;
    }

    static void settle(CharacterSwitchAccountState account) {
        CharacterSwitchTransaction transaction = account.getTransaction();
        account.restorePreviousCooldown(transaction);
        account.setTransaction(null);
        account.setFrozen(false);
    }

    static void holdAgain(CharacterSwitchAccountState account, long timestamp) {
        CharacterSwitchTransaction transaction = account.getTransaction();
        if (transaction != null) {
            transaction.markRecoveryRequired(timestamp);
        }
        account.setFrozen(true);
    }
}
