package com.ninuna.losttales.character.switching;

import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class CharacterSwitchAccountStateTest {

    private static final UUID OWNER =
            UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID SOURCE =
            UUID.fromString("20000000-0000-0000-0000-000000000002");
    private static final UUID TARGET =
            UUID.fromString("30000000-0000-0000-0000-000000000003");

    private static final long[] COOLDOWNS = new long[] {1000L, 2000L, 4000L};

    @Test
    public void aFirstSwitchPaysTheFirstDurationAndAdvancesOneStage() {
        CharacterSwitchAccountState account = freshAccount();

        CharacterSwitchAccountState.CooldownCommit commit =
                account.planSuccessfulSwitch(5000L, COOLDOWNS);

        assertEquals(1, commit.getStage());
        assertEquals(6000L, commit.getNextAllowedAt());
        assertEquals(5000L, commit.getLastSuccessfulSwitchAt());
        assertEquals(5000L, commit.getDecayAnchorAt());
        assertEquals(5000L, commit.getLastObservedWallClock());
        assertEquals(0, account.getCooldownStage());
        assertEquals(0L, account.getNextAllowedAt());
    }

    @Test
    public void everyStageChargesItsOwnDuration() {
        assertEquals(2000L,
                account(1, 0L, 0L, 0L, 0L)
                        .planSuccessfulSwitch(5000L, COOLDOWNS).getNextAllowedAt()
                        - 5000L);
        assertEquals(4000L,
                account(2, 0L, 0L, 0L, 0L)
                        .planSuccessfulSwitch(5000L, COOLDOWNS).getNextAllowedAt()
                        - 5000L);
    }

    @Test
    public void theLastStageIsTheCeilingAndKeepsCharging() {
        CharacterSwitchAccountState.CooldownCommit commit =
                account(2, 0L, 0L, 0L, 0L).planSuccessfulSwitch(5000L, COOLDOWNS);

        assertEquals(2, commit.getStage());
        assertEquals(9000L, commit.getNextAllowedAt());
    }

    @Test
    public void aStageAboveTheConfiguredCeilingIsChargedAsTheLastStage() {
        CharacterSwitchAccountState.CooldownCommit commit =
                account(9, 0L, 0L, 0L, 0L).planSuccessfulSwitch(5000L, COOLDOWNS);

        assertEquals(2, commit.getStage());
        assertEquals(9000L, commit.getNextAllowedAt());
    }

    @Test
    public void aSingleDurationNeverEscalates() {
        CharacterSwitchAccountState.CooldownCommit commit =
                freshAccount().planSuccessfulSwitch(
                        5000L, new long[] {1500L});

        assertEquals(0, commit.getStage());
        assertEquals(6500L, commit.getNextAllowedAt());
    }

    @Test
    public void aNegativeDurationIsChargedAsNoWait() {
        assertEquals(5000L, freshAccount()
                .planSuccessfulSwitch(5000L, new long[] {-9000L, 1000L})
                .getNextAllowedAt());
    }

    @Test
    public void aCooldownNearTheEndOfTimeSaturates() {
        assertEquals(Long.MAX_VALUE, freshAccount()
                .planSuccessfulSwitch(Long.MAX_VALUE - 10L, COOLDOWNS)
                .getNextAllowedAt());
    }

    @Test(expected = IllegalArgumentException.class)
    public void aPlanWithNoConfiguredDurationsIsRejected() {
        freshAccount().planSuccessfulSwitch(5000L, new long[0]);
    }

    @Test(expected = IllegalArgumentException.class)
    public void aPlanWithoutADurationsArrayIsRejected() {
        freshAccount().planSuccessfulSwitch(5000L, null);
    }

    @Test
    public void anExemptSwitchCarriesTheCooldownAcrossUnchanged() {
        CharacterSwitchAccountState account = account(2, 2000L, 1000L, 1000L, 1000L);

        CharacterSwitchAccountState.CooldownCommit commit =
                account.planCooldownExemptSwitch(5000L);

        assertEquals(2, commit.getStage());
        assertEquals(2000L, commit.getNextAllowedAt());
        assertEquals(1000L, commit.getLastSuccessfulSwitchAt());
        assertEquals(1000L, commit.getDecayAnchorAt());
        assertEquals(5000L, commit.getLastObservedWallClock());
    }

    @Test
    public void anExemptSwitchNeverRewindsTheObservedClock() {
        assertEquals(4000L, account(2, 2000L, 1000L, 1000L, 4000L)
                .planCooldownExemptSwitch(1000L)
                .getLastObservedWallClock());
    }

    @Test
    public void aRollbackRestoresExactlyWhatTheJournalRecorded() {
        CharacterSwitchAccountState account = account(2, 2000L, 1000L, 1000L, 1000L);
        CharacterSwitchTransaction transaction = journal();

        account.applyCommittedCooldown(transaction);
        assertEquals(4, account.getCooldownStage());
        assertEquals(9000L, account.getNextAllowedAt());
        assertEquals(4000L, account.getLastSuccessfulSwitchAt());
        assertEquals(4000L, account.getDecayAnchorAt());
        assertEquals(4000L, account.getLastObservedWallClock());

        account.restorePreviousCooldown(transaction);
        assertEquals(2, account.getCooldownStage());
        assertEquals(2000L, account.getNextAllowedAt());
        assertEquals(1000L, account.getLastSuccessfulSwitchAt());
        assertEquals(1000L, account.getDecayAnchorAt());
    }

    @Test
    public void aRollbackDoesNotWindTheObservedClockBack() {
        CharacterSwitchAccountState account = account(2, 2000L, 1000L, 1000L, 1000L);
        CharacterSwitchTransaction transaction = journal();

        account.applyCommittedCooldown(transaction);
        account.restorePreviousCooldown(transaction);

        assertEquals(4000L, account.getLastObservedWallClock());
    }

    @Test
    public void aMissingJournalChangesNothing() {
        CharacterSwitchAccountState account = account(2, 2000L, 1000L, 1000L, 1000L);

        account.applyCommittedCooldown(null);
        account.restorePreviousCooldown(null);

        assertEquals(2, account.getCooldownStage());
        assertEquals(2000L, account.getNextAllowedAt());
        assertEquals(1000L, account.getLastObservedWallClock());
    }

    // A clock that jumps back, like a corrected clock or a backup restore, must not shorten a saved
    // cooldown.
    @Test
    public void aBackwardsWallClockCannotShortenAPersistedCooldown() {
        CharacterSwitchAccountState account = account(2, 9000L, 4000L, 4000L, 8000L);

        assertEquals(8000L, account.observeClock(3000L));
        assertEquals(8000L, account.getLastObservedWallClock());
        assertEquals(8000L, account.observeClock(0L));
        assertEquals(8000L, account.observeClock(-5000L));
        assertEquals(8000L, account.getLastObservedWallClock());
    }

    @Test
    public void aForwardWallClockIsAdopted() {
        CharacterSwitchAccountState account = account(2, 9000L, 4000L, 4000L, 8000L);

        assertEquals(12000L, account.observeClock(12000L));
        assertEquals(12000L, account.getLastObservedWallClock());
    }

    @Test
    public void decayStepsDownOnePeriodAtATimeAndKeepsTheRemainder() {
        CharacterSwitchAccountState account = account(3, 9000L, 500L, 1000L, 1000L);

        assertTrue(account.applyDecay(1600L, new long[] {100L, 200L, 400L}, 5));

        assertEquals(1, account.getCooldownStage());
        assertEquals(1600L, account.getDecayAnchorAt());
    }

    @Test
    public void decayStopsAtStageZero() {
        CharacterSwitchAccountState account = account(2, 9000L, 500L, 1000L, 1000L);

        assertTrue(account.applyDecay(100000L, new long[] {100L, 200L}, 5));

        assertEquals(0, account.getCooldownStage());
    }

    @Test
    public void aStageAboveTheMaximumIsClampedBeforeDecay() {
        CharacterSwitchAccountState account = account(5, 9000L, 500L, 1000L, 1000L);

        assertTrue(account.applyDecay(1400L, new long[] {100L, 200L}, 2));

        assertEquals(0, account.getCooldownStage());
        assertEquals(1300L, account.getDecayAnchorAt());
    }

    @Test
    public void aNegativeMaximumStageClearsTheStage() {
        CharacterSwitchAccountState account = account(3, 9000L, 500L, 1000L, 1000L);

        assertTrue(account.applyDecay(1000L, null, -4));

        assertEquals(0, account.getCooldownStage());
    }

    @Test
    public void withoutConfiguredPeriodsNothingDecays() {
        CharacterSwitchAccountState account = account(2, 9000L, 500L, 1000L, 1000L);

        assertFalse(account.applyDecay(100000L, new long[0], 5));
        assertFalse(account.applyDecay(100000L, null, 5));

        assertEquals(2, account.getCooldownStage());
        assertEquals(1000L, account.getDecayAnchorAt());
    }

    @Test
    public void stageZeroReportsNoChange() {
        CharacterSwitchAccountState account = account(0, 0L, 500L, 1000L, 1000L);

        assertFalse(account.applyDecay(100000L, new long[] {100L}, 5));

        assertEquals(1000L, account.getDecayAnchorAt());
    }

    @Test
    public void aMissingAnchorIsSeededFromTheLastSwitch() {
        CharacterSwitchAccountState account = account(1, 9000L, 500L, 0L, 0L);

        assertTrue(account.applyDecay(900L, new long[] {1000L}, 5));

        assertEquals(500L, account.getDecayAnchorAt());
        assertEquals(1, account.getCooldownStage());
    }

    @Test
    public void aMissingAnchorWithoutAPriorSwitchStartsFromNow() {
        CharacterSwitchAccountState account = account(1, 9000L, 0L, 0L, 0L);

        assertTrue(account.applyDecay(5000L, new long[] {1000L}, 5));

        assertEquals(5000L, account.getDecayAnchorAt());
        assertEquals(1, account.getCooldownStage());
    }

    @Test
    public void aClockBehindTheAnchorDecaysNothing() {
        CharacterSwitchAccountState account = account(2, 9000L, 4000L, 5000L, 5000L);

        assertFalse(account.applyDecay(1000L, new long[] {100L, 200L}, 5));

        assertEquals(2, account.getCooldownStage());
        assertEquals(5000L, account.getDecayAnchorAt());
    }

    @Test
    public void aNonPositivePeriodStillCostsAMillisecond() {
        CharacterSwitchAccountState account = account(1, 9000L, 500L, 1000L, 1000L);

        assertTrue(account.applyDecay(1001L, new long[] {-5L}, 5));

        assertEquals(0, account.getCooldownStage());
        assertEquals(1001L, account.getDecayAnchorAt());
    }

    @Test
    public void aResetClearsTheWaitAndReAnchorsDecay() {
        CharacterSwitchAccountState account = account(3, 9000L, 4000L, 4000L, 8000L);

        account.resetCooldown(1000L);

        assertEquals(0, account.getCooldownStage());
        assertEquals(0L, account.getNextAllowedAt());
        assertEquals(0L, account.getLastSuccessfulSwitchAt());
        assertEquals(1000L, account.getDecayAnchorAt());
        assertEquals(8000L, account.getLastObservedWallClock());
    }



    @Test
    public void aNegativeDeathTimestampIsStoredAsZero() {
        CharacterSwitchAccountState account = freshAccount();

        account.markDeathPending(-7000L);

        assertTrue(account.isDeathPending());
        assertEquals(0L, account.getDeathPendingAt());
    }



    @Test(expected = IllegalArgumentException.class)
    public void anAccountWithoutAnOwnerIsRejected() {
        new CharacterSwitchAccountState(null);
    }

    @Test
    public void negativeStoredValuesAreClamped() {
        CharacterSwitchAccountState account = new CharacterSwitchAccountState(
                OWNER, -3, -1L, -2L, -3L, -4L, false, true, -5L, null);

        assertEquals(0, account.getCooldownStage());
        assertEquals(0L, account.getNextAllowedAt());
        assertEquals(0L, account.getLastSuccessfulSwitchAt());
        assertEquals(0L, account.getDecayAnchorAt());
        assertEquals(0L, account.getLastObservedWallClock());
        assertTrue(account.isDeathPending());
        assertEquals(0L, account.getDeathPendingAt());
    }

    @Test
    public void aDeathTimestampWithoutTheFlagIsDropped() {
        CharacterSwitchAccountState account = new CharacterSwitchAccountState(
                OWNER, 1, 2000L, 1000L, 1000L, 1000L, false, false, 900L, null);

        assertFalse(account.isDeathPending());
        assertEquals(0L, account.getDeathPendingAt());
    }

    private static CharacterSwitchAccountState freshAccount() {
        return new CharacterSwitchAccountState(OWNER);
    }

    private static CharacterSwitchAccountState account(int cooldownStage,
                                                       long nextAllowedAt,
                                                       long lastSuccessfulSwitchAt,
                                                       long decayAnchorAt,
                                                       long lastObservedWallClock) {
        return new CharacterSwitchAccountState(
                OWNER,
                cooldownStage,
                nextAllowedAt,
                lastSuccessfulSwitchAt,
                decayAnchorAt,
                lastObservedWallClock,
                false,
                false,
                0L,
                null);
    }

    private static CharacterSwitchTransaction journal() {
        return new CharacterSwitchTransaction(
                UUID.fromString("50000000-0000-0000-0000-000000000005"),
                SOURCE,
                TARGET,
                3000L,
                2,
                2000L,
                1000L,
                1000L,
                1000L,
                4,
                9000L,
                4000L,
                4000L,
                4000L,
                20L,
                21L,
                CharacterSwitchTransactionStatus.PREPARED,
                0L);
    }
}
