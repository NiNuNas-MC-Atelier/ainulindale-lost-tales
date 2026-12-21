package com.ninuna.losttales.compat.discord;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class DiscordMessageSweepTest {

    private static DiscordJson.Message message(String id, String content,
                                               String editedTimestamp) {
        return new DiscordJson.Message(id, "1", "User", false, content,
                Collections.<String, String>emptyMap(), "",
                editedTimestamp, "", "", "", null, null, "");
    }

    @Test
    public void anotherEditStampIsAnEditAndIsReportedOnce() {
        DiscordMessageSweep sweep = new DiscordMessageSweep();
        sweep.track(message("100", "hello", ""));
        List<DiscordJson.Message> page = Arrays.asList(
                message("100", "hello there", "2026-09-01T00:00:00Z"),
                message("200", "unrelated", ""));
        DiscordMessageSweep.Changes changes = sweep.apply(page);
        assertEquals(1, changes.edited.size());
        assertEquals("hello there", changes.edited.get(0).content);
        assertTrue(changes.deletedIds.isEmpty());
        assertTrue(sweep.apply(page).edited.isEmpty());
        assertEquals(1, sweep.apply(Arrays.asList(
                message("100", "third", "2026-09-01T00:01:00Z")))
                .edited.size());
    }

    @Test
    public void missingFromACoveringPageIsDeleted() {
        DiscordMessageSweep sweep = new DiscordMessageSweep();
        sweep.track(message("200", "doomed", ""));
        DiscordMessageSweep.Changes changes = sweep.apply(Arrays.asList(
                message("100", "older", ""),
                message("300", "newer", "")));
        assertEquals(Arrays.asList("200"), changes.deletedIds);
        assertTrue(sweep.isEmpty());
        assertTrue(sweep.apply(Collections.<DiscordJson.Message>emptyList())
                .deletedIds.isEmpty());
    }

    @Test
    public void driftingOutOfThePageIsNotADeletion() {
        DiscordMessageSweep sweep = new DiscordMessageSweep();
        sweep.track(message("100", "old", ""));
        DiscordMessageSweep.Changes changes = sweep.apply(Arrays.asList(
                message("500", "newer", ""),
                message("600", "newest", "")));
        assertTrue(changes.deletedIds.isEmpty());
        assertTrue(changes.edited.isEmpty());
        assertTrue(sweep.isEmpty());
    }

    @Test
    public void anEmptyPageIsAChannelWithNothingLeft() {
        DiscordMessageSweep sweep = new DiscordMessageSweep();
        sweep.track(message("100", "first", ""));
        sweep.track(message("200", "second", ""));
        DiscordMessageSweep.Changes changes = sweep.apply(
                Collections.<DiscordJson.Message>emptyList());
        assertEquals(Arrays.asList("100", "200"), changes.deletedIds);
        assertTrue(sweep.isEmpty());
    }

    // Bad JSON on a good status must never read as an emptied channel.
    @Test
    public void aPageThatCouldNotBeReadChangesNothing() {
        DiscordMessageSweep sweep = new DiscordMessageSweep();
        sweep.track(message("100", "first", ""));
        sweep.track(message("200", "second", ""));
        DiscordMessageSweep.Changes changes = sweep.apply(
                DiscordJson.parseMessages("{\"not\":\"a page\"}"));
        assertTrue(changes.deletedIds.isEmpty());
        assertTrue(changes.edited.isEmpty());
        DiscordMessageSweep.Changes next = sweep.apply(Arrays.asList(
                message("100", "first, rewritten", "2026-09-01T00:00:00Z"),
                message("300", "newer", "")));
        assertEquals(1, next.edited.size());
        assertEquals("100", next.edited.get(0).id);
        assertEquals(Arrays.asList("200"), next.deletedIds);
    }

    @Test
    public void theWatchIsBounded() {
        DiscordMessageSweep relayed = new DiscordMessageSweep();
        for (int index = 0; index < 200; index++) {
            relayed.track(message(Integer.toString(1000 + index), "x", ""));
        }
        List<String> kept = relayed.apply(
                Collections.<DiscordJson.Message>emptyList()).deletedIds;
        assertEquals(128, kept.size());
        assertEquals("1072", kept.get(0));
        assertEquals("1199", kept.get(127));

        DiscordMessageSweep sweep = new DiscordMessageSweep();
        for (int index = 0; index < 200; index++) {
            sweep.track(message(Integer.toString(1000 + index), "x", ""));
        }
        for (int index = 0; index < 200; index++) {
            sweep.watch(Integer.toString(5000 + index));
        }
        kept = sweep.apply(Collections.<DiscordJson.Message>emptyList()).deletedIds;
        assertEquals(128, kept.size());
        assertEquals("5072", kept.get(0));
        assertEquals("5199", kept.get(127));
    }

    @Test
    public void aMessageWatchedWithoutItsStampLearnsItFirst() {
        DiscordMessageSweep sweep = new DiscordMessageSweep();
        sweep.watch("100");
        sweep.watch("100");
        assertTrue(sweep.apply(Arrays.asList(
                message("100", "edited before", "2026-09-01T00:00:00Z"),
                message("300", "newer", ""))).edited.isEmpty());
        assertEquals(1, sweep.apply(Arrays.asList(
                message("100", "edited again", "2026-09-01T00:01:00Z"),
                message("300", "newer", ""))).edited.size());
        sweep.watch("200");
        assertEquals(Arrays.asList("200"), sweep.apply(Arrays.asList(
                message("100", "edited again", "2026-09-01T00:01:00Z"),
                message("300", "newer", ""))).deletedIds);
        assertEquals(Arrays.asList("100"), sweep.apply(
                Collections.<DiscordJson.Message>emptyList()).deletedIds);
        DiscordMessageSweep tracked = new DiscordMessageSweep();
        tracked.track(message("100", "hello", ""));
        tracked.watch("100");
        assertEquals(1, tracked.apply(Arrays.asList(
                message("100", "hello there", "2026-09-01T00:00:00Z")))
                .edited.size());
    }
}
