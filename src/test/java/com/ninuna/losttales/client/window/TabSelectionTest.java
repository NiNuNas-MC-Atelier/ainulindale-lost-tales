package com.ninuna.losttales.client.window;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.client.chat.TwoWindowLayout;
import com.ninuna.losttales.client.chat.ChatLayoutViews;
import com.ninuna.losttales.client.chat.ConversationPage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class TabSelectionTest {
    private Window window;
    private List<WindowPage> tabs;

    @Before
    public void setUp() {
        TwoWindowLayout.reset();
        TabSelection.clear();
        this.window = WindowLayout.window("w2");
        this.tabs = new ArrayList<WindowPage>(this.window.getTabs());
    }

    @After
    public void tearDown() {
        TabSelection.clear();
        TwoWindowLayout.reset();
    }

    @Test
    public void nothingIsMarkedToBeginWith() {
        assertNull(TabSelection.windowId());
        assertFalse(TabSelection.isGroup());
        assertTrue(TabSelection.selectedIn(this.window).isEmpty());
        assertFalse(TabSelection.isSelected(this.tabs.get(0)));
    }

    @Test
    public void aPlainPickLeavesExactlyOneTabMarked() {
        TabSelection.toggle("w2", this.tabs.get(0), this.tabs.get(2));
        assertTrue(TabSelection.isGroup());
        TabSelection.selectOnly("w2", this.tabs.get(1));
        assertEquals(java.util.Collections.singletonList(this.tabs.get(1)),
                TabSelection.selectedIn(this.window));
        assertFalse(TabSelection.isGroup());
    }

    @Test
    public void togglingAddsAndRemovesAndKeepsRowOrder() {
        WindowPage anchor = this.tabs.get(0);
        TabSelection.toggle("w2", anchor, this.tabs.get(3));
        TabSelection.toggle("w2", anchor, this.tabs.get(1));
        assertEquals(Arrays.asList(anchor, this.tabs.get(1),
                this.tabs.get(3)),
                TabSelection.selectedIn(this.window));
        assertTrue(TabSelection.isSelected(this.tabs.get(1)));
        TabSelection.toggle("w2", anchor, this.tabs.get(1));
        assertEquals(Arrays.asList(anchor, this.tabs.get(3)),
                TabSelection.selectedIn(this.window));
        assertFalse(TabSelection.isSelected(this.tabs.get(1)));
        TabSelection.toggle("w2", anchor, this.tabs.get(3));
        assertEquals(java.util.Collections.singletonList(anchor),
                TabSelection.selectedIn(this.window));
    }

    @Test
    public void theAnchorIsAlwaysMarkedAndNeverUnmarked() {
        WindowPage anchor = this.tabs.get(2);
        TabSelection.toggle("w2", anchor, this.tabs.get(0));
        assertTrue(TabSelection.isSelected(anchor));
        assertEquals(Arrays.asList(this.tabs.get(0), anchor),
                TabSelection.selectedIn(this.window));
        TabSelection.toggle("w2", anchor, anchor);
        assertEquals(Arrays.asList(this.tabs.get(0), anchor),
                TabSelection.selectedIn(this.window));
        TabSelection.toggle("w2", anchor, this.tabs.get(1));
        TabSelection.toggle("w2", anchor, anchor);
        assertTrue(TabSelection.isSelected(anchor));
    }

    @Test
    public void marksBelongToOneRowAtATime() {
        TabSelection.toggle("w2", this.tabs.get(0), this.tabs.get(1));
        TabSelection.toggle("w1", ConversationPage.of(ChatChannel.CONSOLE),
                ConversationPage.of(ChatChannel.OPERATOR));
        assertEquals("w1", TabSelection.windowId());
        assertTrue(TabSelection.selectedIn(this.window).isEmpty());
        assertEquals(Arrays.asList(ConversationPage.of(ChatChannel.CONSOLE),
                ConversationPage.of(ChatChannel.OPERATOR)),
                TabSelection.selectedIn(WindowLayout.window("w1")));
    }

    @Test
    public void pruningDropsMarksTheLayoutNoLongerHolds() {
        TabSelection.toggle("w2", this.tabs.get(0), this.tabs.get(1));
        assertTrue(WindowLayout.close(this.tabs.get(0)));
        TabSelection.prune();
        assertEquals(java.util.Collections.singletonList(this.tabs.get(1)),
                TabSelection.selectedIn(this.window));
        assertTrue(WindowLayout.moveTab(this.tabs.get(1), "w1", 0));
        TabSelection.prune();
        assertNull(TabSelection.windowId());
        TabSelection.toggle("w1", null, ConversationPage.of(ChatChannel.CONSOLE));
        assertTrue(WindowLayout.closeWindow("w1"));
        TabSelection.prune();
        assertNull(TabSelection.windowId());
    }

    @Test
    public void marksNameTabsAndOwnNothing() {
        TabSelection.toggle("w2", this.tabs.get(0), this.tabs.get(1));
        List<ChatChannel> before = ChatLayoutViews.channelsOf(this.window);
        TabSelection.clear();
        assertEquals(before, ChatLayoutViews.channelsOf(this.window));
        assertEquals(2, WindowLayout.windows().size());
    }
}
