package com.ninuna.losttales.character.switching;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class CharacterSwitchWorldDataTest {

    private static final UUID OWNER =
            UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID SOURCE =
            UUID.fromString("20000000-0000-0000-0000-000000000002");
    private static final UUID TARGET =
            UUID.fromString("30000000-0000-0000-0000-000000000003");

    @Test
    public void aJournalBetweenTwoCharactersRoundTrips() {
        CharacterSwitchWorldData data = new CharacterSwitchWorldData(
                CharacterSwitchWorldData.DATA_NAME);
        CharacterSwitchAccountState state = data.getOrCreateAccount(OWNER);
        state.setTransaction(CharacterSwitchRecoveryReconcilerTest.transaction(
                SOURCE, TARGET, 20L, CharacterSwitchTransactionStatus.PREPARED));
        data.saveAccount(state);

        CharacterSwitchWorldData loaded = reload(data);

        assertFalse(loaded.isReadOnlyForNewerVersion());
        assertFalse(loaded.isOwnerBlocked(OWNER));
        CharacterSwitchTransaction transaction =
                loaded.getAccount(OWNER).getTransaction();
        assertNotNull(transaction);
        assertEquals(SOURCE, transaction.getSourceCharacterId());
        assertEquals(TARGET, transaction.getTargetCharacterId());
        assertEquals(3000L, transaction.getPreparedAt());
        assertEquals(20L, transaction.getSourceStateGeneration());
        assertEquals(21L, transaction.getTargetStateGeneration());
        assertEquals(CharacterSwitchTransactionStatus.PREPARED,
                transaction.getStatus());
    }

    @Test
    public void aFirstSwitchsJournalWithoutASourceRoundTrips() {
        CharacterSwitchWorldData data = new CharacterSwitchWorldData(
                CharacterSwitchWorldData.DATA_NAME);
        CharacterSwitchAccountState state = data.getOrCreateAccount(OWNER);
        state.setTransaction(CharacterSwitchRecoveryReconcilerTest.transaction(
                null, TARGET, 20L, CharacterSwitchTransactionStatus.COMMITTED));
        data.saveAccount(state);

        CharacterSwitchTransaction transaction =
                reload(data).getAccount(OWNER).getTransaction();

        assertNull(transaction.getSourceCharacterId());
        assertEquals(TARGET, transaction.getTargetCharacterId());
        assertEquals(20L, transaction.getSourceStateGeneration());
        assertEquals(21L, transaction.getTargetStateGeneration());
    }

    @Test
    public void aDiscardedJournalRoundTripsHeldAndFrozen() {
        CharacterSwitchWorldData data = new CharacterSwitchWorldData(
                CharacterSwitchWorldData.DATA_NAME);
        CharacterSwitchAccountState state = data.getOrCreateAccount(OWNER);
        state.setTransaction(CharacterSwitchRecoveryReconcilerTest.transaction(
                SOURCE, TARGET, 20L, CharacterSwitchTransactionStatus.RECOVERY_REQUIRED));
        CharacterSwitchSourceRestore.markForRestore(state, 6000L);
        data.saveAccount(state);

        CharacterSwitchAccountState loaded = reload(data).getAccount(OWNER);

        assertTrue(loaded.isFrozen());
        assertEquals(CharacterSwitchTransactionStatus.RESTORE_SOURCE,
                loaded.getTransaction().getStatus());
        assertTrue(loaded.getTransaction().isHeld());
        assertEquals(20L, loaded.getTransaction().getSourceStateGeneration());
        assertEquals(6000L, loaded.getTransaction().getCompletedAt());
    }

    @Test
    public void aJournalWithoutItsGenerationsIsQuarantinedAndBlocksTheOwner() {
        NBTTagCompound written = savedJournal();
        journalOf(written).removeTag("SourceStateGeneration");

        CharacterSwitchWorldData loaded = new CharacterSwitchWorldData(
                CharacterSwitchWorldData.DATA_NAME);
        loaded.readFromNBT(written);

        assertFalse(loaded.isReadOnlyForNewerVersion());
        assertNull(loaded.getAccount(OWNER));
        assertTrue(loaded.isOwnerBlocked(OWNER));
        assertEquals(1, loaded.getQuarantinedEntryCount());
    }

    @Test
    public void anOlderJournalIsPreservedReadOnly() {
        NBTTagCompound written = savedJournal();
        journalOf(written).setInteger("DataVersion",
                CharacterSwitchTransaction.CURRENT_DATA_VERSION - 1);
        assertPreservedReadOnly(written);
    }

    @Test
    public void anOlderAccountIsPreservedReadOnly() {
        NBTTagCompound written = savedJournal();
        written.getTagList("Accounts", Constants.NBT.TAG_COMPOUND)
                .getCompoundTagAt(0).setInteger("DataVersion",
                        CharacterSwitchAccountState.CURRENT_DATA_VERSION - 1);
        assertPreservedReadOnly(written);
    }

    @Test
    public void anUnversionedFileIsPreservedReadOnly() {
        NBTTagCompound written = savedJournal();
        written.removeTag("DataVersion");
        assertPreservedReadOnly(written);
    }

    @Test
    public void aNewerFileIsPreservedReadOnly() {
        NBTTagCompound newer = new NBTTagCompound();
        newer.setInteger("DataVersion", CharacterSwitchWorldData.CURRENT_DATA_VERSION + 1);
        newer.setString("Future", "kept");

        CharacterSwitchWorldData loaded = new CharacterSwitchWorldData(
                CharacterSwitchWorldData.DATA_NAME);
        loaded.readFromNBT(newer);
        NBTTagCompound written = new NBTTagCompound();
        loaded.writeToNBT(written);

        assertTrue(loaded.isReadOnlyForNewerVersion());
        assertEquals(newer, written);
    }

    private static NBTTagCompound savedJournal() {
        CharacterSwitchWorldData data = new CharacterSwitchWorldData(
                CharacterSwitchWorldData.DATA_NAME);
        CharacterSwitchAccountState state = data.getOrCreateAccount(OWNER);
        state.setTransaction(CharacterSwitchRecoveryReconcilerTest.transaction(
                SOURCE, null, 20L, CharacterSwitchTransactionStatus.PREPARED));
        data.saveAccount(state);
        NBTTagCompound written = new NBTTagCompound();
        data.writeToNBT(written);
        return written;
    }

    private static NBTTagCompound journalOf(NBTTagCompound written) {
        NBTTagList accounts = written.getTagList("Accounts", Constants.NBT.TAG_COMPOUND);
        return accounts.getCompoundTagAt(0).getCompoundTag("Transaction");
    }

    private static void assertPreservedReadOnly(NBTTagCompound saved) {
        NBTTagCompound expected = (NBTTagCompound) saved.copy();
        CharacterSwitchWorldData loaded = new CharacterSwitchWorldData(
                CharacterSwitchWorldData.DATA_NAME);
        loaded.readFromNBT(saved);
        NBTTagCompound rewritten = new NBTTagCompound();
        loaded.writeToNBT(rewritten);

        assertTrue(loaded.isReadOnlyForNewerVersion());
        assertNull(loaded.getAccount(OWNER));
        assertEquals(expected, rewritten);
    }

    private static CharacterSwitchWorldData reload(CharacterSwitchWorldData data) {
        NBTTagCompound written = new NBTTagCompound();
        data.writeToNBT(written);
        CharacterSwitchWorldData loaded = new CharacterSwitchWorldData(
                CharacterSwitchWorldData.DATA_NAME);
        loaded.readFromNBT(written);
        return loaded;
    }
}
