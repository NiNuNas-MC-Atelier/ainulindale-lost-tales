package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.config.LostTalesConfig;
import java.util.UUID;
import net.minecraft.util.ChatComponentText;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public final class ChatGroupRunsTest {
    private static final UUID ALICE = UUID.randomUUID();
    private static final UUID BOB = UUID.randomUUID();
    private static final long START = 1_700_000_000_000L;

    private boolean originalGrouping;

    @Before
    public void setUp() {
        this.originalGrouping = LostTalesConfig.enableChatMessageGrouping;
        LostTalesConfig.enableChatMessageGrouping = true;
        ChatGroupRuns.clear();
    }

    @After
    public void tearDown() {
        LostTalesConfig.enableChatMessageGrouping = this.originalGrouping;
        ChatGroupRuns.clear();
    }

    private static void remember(int lineId, ChatChannel channel,
                                 UUID sender, String identity,
                                 long timestamp) {
        ChatGroupRuns.remember(lineId, ConversationPage.of(channel), sender, identity,
                true, timestamp, true, new ChatComponentText("grouped"));
    }

    @Test
    public void actionsRunOnUnderTheNarrator() {
        remember(1, ChatChannel.GLOBAL, ChatGroupRuns.NARRATOR_VOICE,
                "Narrator", START);
        remember(2, ChatChannel.GLOBAL, ChatGroupRuns.NARRATOR_VOICE,
                "Narrator", START + 1000L);
        remember(3, ChatChannel.GLOBAL, ALICE, "Alice", START + 2000L);
        assertArrayEquals(new boolean[] { false, true, false },
                ChatGroupRuns.continuationsOf(newestFirst(1, 2, 3), null));
    }

    private static int[] newestFirst(int... oldestFirst) {
        int[] ids = new int[oldestFirst.length];
        for (int index = 0; index < ids.length; index++) {
            ids[index] = oldestFirst[ids.length - 1 - index];
        }
        return ids;
    }

    @Test
    public void anotherChannelBreaksTheFeedsRunButNotTheChannelsOwn() {
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        remember(2, ChatChannel.OOC, BOB, "Bob", START + 1000L);
        remember(3, ChatChannel.GLOBAL, ALICE, "Alice", START + 2000L);

        assertArrayEquals(new boolean[] { true, false },
                ChatGroupRuns.continuationsOf(newestFirst(1, 3), null));
        assertArrayEquals(new boolean[] { false, false, false },
                ChatGroupRuns.continuationsOf(newestFirst(1, 2, 3), null));
    }

    @Test
    public void aDaysRuleOpensARunOfItsOwn() {
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        remember(2, ChatChannel.GLOBAL, ALICE, "Alice", START + 240000L);
        remember(3, ChatChannel.GLOBAL, ALICE, "Alice", START + 360000L);
        remember(4, ChatChannel.GLOBAL, ALICE, "Alice", START + 540000L);
        int[] ids = newestFirst(1, 2, 3, 4);
        assertArrayEquals(new boolean[] { false, true, true, false },
                ChatGroupRuns.continuationsOf(ids, null));
        assertArrayEquals(new boolean[] { true, true, false, false },
                ChatGroupRuns.continuationsOf(ids,
                        new boolean[] { false, false, true, false }));
    }

    @Test
    public void theUnreadDividerOpensARunWhileItStands() {
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        remember(2, ChatChannel.GLOBAL, ALICE, "Alice", START + 10000L);
        remember(3, ChatChannel.GLOBAL, ALICE, "Alice", START + 20000L);
        int[] ids = newestFirst(1, 2, 3);
        String[] noDays = new String[ids.length];
        assertArrayEquals(new boolean[] { true, false, false },
                ChatGroupRuns.continuationsOf(ids,
                        ChatWindowLines.runsOpened(noDays, ids, 2)));
        assertArrayEquals(new boolean[] { true, true, false },
                ChatGroupRuns.continuationsOf(ids,
                        ChatWindowLines.runsOpened(noDays, ids, 0)));
        assertArrayEquals(new boolean[] { false, false, false },
                ChatGroupRuns.continuationsOf(ids,
                        ChatWindowLines.runsOpened(
                                new String[] { "today", null, null }, ids,
                                2)));
    }

    @Test
    public void consecutiveMessagesFromOneIdentityGroup() {
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        remember(2, ChatChannel.GLOBAL, ALICE, "Alice", START + 1000L);
        remember(3, ChatChannel.GLOBAL, ALICE, "Alice", START + 2000L);
        assertArrayEquals(new boolean[] { true, true, false },
                ChatGroupRuns.continuationsOf(newestFirst(1, 2, 3), null));
    }

    @Test
    public void runsEndOnAnotherSenderIdentitySilenceOrUntrackedLine() {
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        remember(2, ChatChannel.GLOBAL, ALICE, "Aldric", START + 1000L);
        remember(3, ChatChannel.GLOBAL, BOB, "Bob", START + 2000L);
        remember(4, ChatChannel.GLOBAL, BOB, "Bob",
                START + 2000L + 481L * 1000L);
        remember(5, ChatChannel.GLOBAL, BOB, "Bob",
                START + 2000L + 482L * 1000L);
        assertArrayEquals(
                new boolean[] { false, true, false, false, false, false },
                ChatGroupRuns.continuationsOf(newestFirst(1, 2, 3, 4, 5, 99), null));
        assertNull(ChatGroupRuns.of(99));
        assertNotNull(ChatGroupRuns.of(1));
    }

    @Test
    public void groupingOffLeavesEveryMessageWithItsHeader() {
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        remember(2, ChatChannel.GLOBAL, ALICE, "Alice", START + 1000L);
        LostTalesConfig.enableChatMessageGrouping = false;
        assertArrayEquals(new boolean[] { false, false },
                ChatGroupRuns.continuationsOf(newestFirst(1, 2), null));
    }

    @Test
    public void aFeedRunContinuesWhileItsGroupIsStillOnScreen() {
        long step = ChatGroupRuns.feedRunMillis() * 3L / 4L;
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        remember(2, ChatChannel.GLOBAL, ALICE, "Alice", START + step);
        remember(3, ChatChannel.GLOBAL, ALICE, "Alice", START + 2L * step);
        remember(4, ChatChannel.GLOBAL, ALICE, "Alice", START + 3L * step);
        assertArrayEquals(new boolean[] { true, true, true, false },
                ChatGroupRuns.continuationsInFeed(newestFirst(1, 2, 3, 4)));
    }

    @Test
    public void aFeedRunEndsEightMinutesAfterItsHeadAsAWindowRunDoes() {
        long step = ChatGroupRuns.feedRunMillis() / 2L;
        int lines = (int)(8L * 60L * 1000L / step) + 2;
        int[] oldestFirst = new int[lines];
        boolean[] expected = new boolean[lines];
        for (int index = 0; index < lines; index++) {
            oldestFirst[index] = index + 1;
            remember(index + 1, ChatChannel.GLOBAL, ALICE, "Alice",
                    START + index * step);
            expected[index] = true;
        }
        expected[0] = false;
        expected[lines - 1] = false;
        assertArrayEquals(expected,
                ChatGroupRuns.continuationsInFeed(newestFirst(oldestFirst)));
        assertArrayEquals(expected,
                ChatGroupRuns.continuationsOf(newestFirst(oldestFirst), null));
    }

    @Test
    public void aFeedRunEndsOnceItsGroupHasFaded() {
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        remember(2, ChatChannel.GLOBAL, ALICE, "Alice",
                START + ChatGroupRuns.feedRunMillis());
        assertArrayEquals(new boolean[] { true, false },
                ChatGroupRuns.continuationsInFeed(newestFirst(1, 2)));

        ChatGroupRuns.clear();
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        remember(2, ChatChannel.GLOBAL, ALICE, "Alice",
                START + ChatGroupRuns.feedRunMillis() + 1L);
        assertArrayEquals(new boolean[] { false, false },
                ChatGroupRuns.continuationsInFeed(newestFirst(1, 2)));
    }

    @Test
    public void aWindowRunIsMeasuredFromItsHead() {
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        remember(2, ChatChannel.GLOBAL, ALICE, "Alice", START + 300000L);
        remember(3, ChatChannel.GLOBAL, ALICE, "Alice", START + 600000L);
        assertArrayEquals(new boolean[] { false, true, false },
                ChatGroupRuns.continuationsOf(newestFirst(1, 2, 3), null));
        assertArrayEquals(new boolean[] { false, false, false },
                ChatGroupRuns.continuationsInFeed(newestFirst(1, 2, 3)));
    }

    @Test
    public void aMessageThatCannotGroupStillOpensARun() {
        remember(1, ChatChannel.GLOBAL, ALICE, "Alice", START);
        ChatGroupRuns.remember(2, ConversationPage.of(ChatChannel.GLOBAL), ALICE,
                "Alice", true, START + 1000L, false,
                new ChatComponentText("grouped"));
        remember(3, ChatChannel.GLOBAL, ALICE, "Alice", START + 2000L);
        assertArrayEquals(new boolean[] { true, false, false },
                ChatGroupRuns.continuationsOf(newestFirst(1, 2, 3), null));
    }

    @Test
    public void aMessageWithoutAGroupedFormIsNotRecorded() {
        ChatGroupRuns.remember(1, ConversationPage.of(ChatChannel.GLOBAL), ALICE,
                "Alice", true, START, true, null);
        assertNull(ChatGroupRuns.of(1));
        assertFalse(ChatGroupRuns.continuationsOf(new int[] { 1 }, null)[0]);
    }
}
