package com.ninuna.losttales.compat.discord;

import java.util.UUID;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class DiscordPingBudgetTest {

    @Test
    public void pingsAreSpentWithinTheWindowAndComeBackAfterIt() {
        DiscordPingBudget budget = new DiscordPingBudget();
        UUID player = UUID.randomUUID();
        long now = 1000000L;
        assertTrue(budget.allows(player, 5, now));
        budget.spend(player, 5, now);
        budget.spend(player, 5, now + 1000L);
        assertFalse(budget.allows(player, 1, now + 2000L));
        assertTrue(budget.allows(player, 0, now + 2000L));
        assertTrue(budget.allows(UUID.randomUUID(), 3, now + 2000L));
        assertTrue(budget.allows(player, 5, now + DiscordPingBudget.WINDOW_MILLIS + 10L));
        assertFalse(budget.allows(player, 6, now + DiscordPingBudget.WINDOW_MILLIS + 10L));
        assertFalse(budget.allows(player, DiscordPingBudget.MOST_PINGS + 1,
                now + 10L * DiscordPingBudget.WINDOW_MILLIS));
        assertFalse(budget.allows(null, 1, now));
        budget.clear();
        assertTrue(budget.allows(player, DiscordPingBudget.MOST_PINGS, now + 3000L));
    }

    @Test
    public void onlyPingsReallyMadeAreCounted() {
        DiscordPingBudget budget = new DiscordPingBudget();
        UUID player = UUID.randomUUID();
        long now = 1000000L;
        for (int ask = 0; ask < 50; ask++) {
            assertTrue(budget.allows(player, DiscordPingBudget.MOST_PINGS, now));
        }
        for (int post = 0; post < 3; post++) {
            assertTrue(budget.allows(player, 1, now));
            budget.spend(player, 1, now);
        }
        assertTrue(budget.allows(player, DiscordPingBudget.MOST_PINGS - 3, now));
        assertFalse(budget.allows(player, DiscordPingBudget.MOST_PINGS - 2, now));
        budget.spend(player, 50, now + 1000L);
        assertFalse(budget.allows(player, 1, now + 1000L));
        assertTrue(budget.allows(player, DiscordPingBudget.MOST_PINGS,
                now + 1000L + DiscordPingBudget.WINDOW_MILLIS));
        budget.spend(null, 1, now);
        budget.spend(player, 0, now);
    }
}
