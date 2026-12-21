package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatMessageIds;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class ChatMessageIdAllocatorTest {

    @Before
    public void setUp() {
        ChatMessageIdAllocator.reset();
    }

    @After
    public void tearDown() {
        ChatMessageIdAllocator.reset();
    }

    @Test
    public void everyIdIsAnIdAtAll() {
        for (int index = 0; index < 100; index++) {
            assertTrue(ChatMessageIdAllocator.next() > ChatMessageIds.NONE);
        }
    }

    @Test
    public void idsStrictlyIncreaseThroughABurst() {
        long previous = ChatMessageIdAllocator.next();
        for (int index = 0; index < 10000; index++) {
            long id = ChatMessageIdAllocator.next();
            assertTrue("id " + id + " did not follow " + previous,
                    id > previous);
            previous = id;
        }
    }

    @Test
    public void idsTrackTheClock() {
        long before = System.currentTimeMillis();
        long id = ChatMessageIdAllocator.next();
        long after = System.currentTimeMillis();
        assertTrue(id >= before && id <= after);
    }

    // Simulated by allocating an id far in the future and checking the next one follows it.
    @Test
    public void aBackwardClockCannotRepeatAnId() {
        long ahead = ChatMessageIdAllocator.next();
        for (int index = 0; index < 5000; index++) {
            ahead = ChatMessageIdAllocator.next();
        }
        assertTrue(ahead > System.currentTimeMillis());
        assertEquals(ahead + 1L, ChatMessageIdAllocator.next());
    }
}
