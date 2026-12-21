package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.chat.ChatFrame;
import com.ninuna.losttales.client.chat.TwoWindowLayout;
import java.util.List;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class WindowPlacementTest {

    @After
    public void cleanUp() {
        TwoWindowLayout.reset();
    }

    @Test
    public void aPageFillingItsWindowHasTheRowAndTheBarPastItsEdges() {
        TwoWindowLayout.reset();
        Window conversation = WindowLayout.windows().get(1);
        WindowPlacement.Box before = WindowPlacement.windowBounds(
                conversation, null, 1000, 600);
        assertTrue(Borderless.enter(conversation));
        try {
            WindowPlacement.Box filled = WindowPlacement.windowBounds(
                    conversation, null, 1000, 600);
            assertEquals(before.x, filled.x, 0.0001D);
            assertEquals(before.y - WindowPlacement.rowHeight(null),
                    filled.y, 0.0001D);
            assertEquals("the bar starts at the window's bottom edge",
                    before.bottom(), filled.barTop(), 0.0001D);
            assertEquals(before.width, filled.width);
            assertEquals(Window.ScreenFill.NONE, conversation.getFill());
        } finally {
            Borderless.leave(conversation);
        }
        WindowPlacement.Box after = WindowPlacement.windowBounds(
                conversation, null, 1000, 600);
        assertEquals(before.x, after.x, 0.0001D);
        assertEquals(before.y, after.y, 0.0001D);
    }

    @Test
    public void aPageFillingAWindowThatFillsTheScreenKeepsItsFrame() {
        TwoWindowLayout.reset();
        Window conversation = WindowLayout.windows().get(1);
        assertTrue(WindowLayout.setFill(conversation.getId(),
                Window.ScreenFill.FULL, false));
        assertTrue(Borderless.enter(conversation));
        try {
            WindowPlacement.Box full = WindowPlacement.fillBounds(
                    Window.ScreenFill.FULL, null, 1000, 600);
            WindowPlacement.Box filled = WindowPlacement.windowBounds(
                    conversation, null, 1000, 600);
            assertEquals(full.x, filled.x, 0.0001D);
            assertEquals(full.y - WindowPlacement.rowHeight(null), filled.y,
                    0.0001D);
            assertEquals("the bar starts at the full screen box's foot",
                    full.y + full.height, filled.barTop(), 0.0001D);
            assertEquals(full.width, filled.width, 0.0001D);
        } finally {
            Borderless.leave(conversation);
        }
    }

    @Test
    public void aWindowFillingTheScreenTakesItAllAndGivesItBack() {
        TwoWindowLayout.reset();
        Window console = WindowLayout.windows().get(0);
        Window conversation = WindowLayout.windows().get(1);
        WindowPlacement.Box before = WindowPlacement.windowBounds(
                conversation, null, 1000, 600);
        WindowPlacement.Box consoleBefore =
                WindowPlacement.windowBounds(console, null, 1000, 600);
        assertTrue(WindowLayout.setFill(conversation.getId(),
                Window.ScreenFill.FULL, false));
        WindowPlacement.Box full = WindowPlacement.windowBounds(
                conversation, null, 1000, 600);
        int frame = WindowPlacement.FRAME_WIDTH;
        assertEquals(frame, full.x, 0.0001D);
        assertEquals(frame, full.y, 0.0001D);
        assertEquals(WindowPlacement.boxWidthForChatWidth(
                WindowPlacement.chatWidthForBox(1000.0D - 2 * frame,
                        null), null), full.width, 0.0001D);
        assertEquals(600.0D - frame, full.bottom(), 0.0001D);
        assertEquals(WindowPlacement.chatWidthForBox(1000.0D - 2 * frame,
                null), WindowPlacement.drawnChatWidth(conversation, null,
                1000));
        WindowPlacement.Box consoleDuring =
                WindowPlacement.windowBounds(console, null, 1000, 600);
        assertEquals(consoleBefore.x, consoleDuring.x, 0.0001D);
        assertEquals(consoleBefore.y, consoleDuring.y, 0.0001D);
        assertTrue(WindowLayout.setFill(conversation.getId(),
                Window.ScreenFill.NONE, false));
        WindowPlacement.Box after = WindowPlacement.windowBounds(
                conversation, null, 1000, 600);
        assertEquals(before.x, after.x, 0.0001D);
        assertEquals(before.y, after.y, 0.0001D);
        assertEquals(before.width, after.width);
        assertEquals(before.height, after.height, 0.0001D);
    }

    // Exactly that part less the frame's two pixels on every side. On an odd screen the far half
    // takes the odd pixel, so neighbouring windows stand four pixels apart.
    @Test
    public void aWindowFillsTheHalfOrQuarterItIsSentTo() {
        TwoWindowLayout.reset();
        Window window = WindowLayout.windows().get(0);
        assertTrue(WindowLayout.setFill(window.getId(),
                Window.ScreenFill.LEFT, false));
        WindowPlacement.Box left = WindowPlacement.windowBounds(
                window, null, 1001, 601);
        int frame = WindowPlacement.FRAME_WIDTH;
        assertEquals(frame, left.x, 0.0001D);
        assertEquals(frame, left.y, 0.0001D);
        assertEquals(WindowPlacement.boxWidthForChatWidth(
                WindowPlacement.chatWidthForBox(500.0D - 2 * frame, null),
                null), left.width, 0.0001D);
        assertEquals(601.0D - frame, left.bottom(), 0.0001D);
        assertTrue(WindowLayout.setFill(window.getId(),
                Window.ScreenFill.RIGHT, false));
        WindowPlacement.Box right = WindowPlacement.windowBounds(
                window, null, 1001, 601);
        assertEquals(500.0D + frame, right.x, 0.0001D);
        assertEquals(WindowPlacement.boxWidthForChatWidth(
                WindowPlacement.chatWidthForBox(501.0D - 2 * frame, null),
                null), right.width, 0.0001D);
        assertTrue(WindowLayout.setFill(window.getId(),
                Window.ScreenFill.BOTTOM_RIGHT, false));
        WindowPlacement.Box quarter = WindowPlacement.windowBounds(
                window, null, 1001, 601);
        assertEquals(500.0D + frame, quarter.x, 0.0001D);
        assertEquals(300.0D + frame, quarter.y, 0.0001D);
        assertEquals(601.0D - frame, quarter.bottom(), 0.0001D);
        assertTrue(WindowLayout.setFill(window.getId(),
                Window.ScreenFill.TOP_LEFT, false));
        quarter = WindowPlacement.windowBounds(window, null, 1001, 601);
        assertEquals(frame, quarter.x, 0.0001D);
        assertEquals(frame, quarter.y, 0.0001D);
        assertEquals(300.0D - frame, quarter.bottom(), 0.0001D);
        assertEquals(WindowPlacement.chatWidthForBox(500.0D - 2 * frame,
                null), WindowPlacement.drawnChatWidth(window, null, 1001));
    }

    @Test
    public void theGlideMovesEveryEdgeAShareOfTheWay() {
        WindowPlacement.Box from = new WindowPlacement.Box(100.0D,
                300.0D, 200, 100.0D, 35, 40.0D);
        WindowPlacement.Box to = new WindowPlacement.Box(0.0D, 0.0D,
                1000, 600.0D, 35, 540.0D);
        WindowPlacement.Box half = WindowPlacement.between(from, to,
                600, 0.5D, null);
        assertEquals(50.0D, half.x, 0.0001D);
        assertEquals((from.baseline() + to.baseline()) / 2.0D,
                half.baseline(), 0.0001D);
        assertEquals(290.0D, half.room, 0.0001D);
        assertEquals(600, half.width);
    }

    // Without Minecraft a window is 160 wide, a line 12 tall, the tab row 22 with a 17 row tool
    // strip and the bar 23. So a window with one line is 39 + 2 + 12 + (12 + 23) = 88 tall.
    // A window may hang off the sides and bottom as long as a twentieth of it stays on screen,
    // eight pixels at least. Its strip never rises above the top.
    @Test
    public void theScreenHoldsOnlyAStripsWorthOfAWindow() {
        TwoWindowLayout.reset();
        Window dragged = WindowLayout.windows().get(0);
        WindowLayout.setWindowHeight(dragged.getId(),
                heightForLines(1.0D), false);
        WindowPlacement.Anchor anchor = WindowPlacement.constrainWindow(
                dragged, null, -50.0D, -50.0D, 1000, 600);
        assertEquals(-50.0D, anchor.x, 0.0001D);
        assertEquals(55.0D, anchor.baseline, 0.0001D);
        anchor = WindowPlacement.constrainWindow(dragged, null, -500.0D,
                300.0D, 1000, 600);
        assertEquals(-152.0D, anchor.x, 0.0001D);
        anchor = WindowPlacement.constrainWindow(dragged, null, 2000.0D,
                2000.0D, 1000, 600);
        assertEquals(992.0D, anchor.x, 0.0001D);
        assertEquals(645.0D, anchor.baseline, 0.0001D);
        WindowLayout.setPosition(dragged.getId(), -25.0D, 0.0D, false);
        assertEquals(-38.0D, WindowPlacement.windowBounds(dragged, null,
                1000, 600).x, 0.0001D);
        assertEquals(-38.0D, WindowPlacement.windowBounds(dragged, null,
                500, 600).x, 0.0001D);
        WindowLayout.setPosition(dragged.getId(), -100.0D, 0.0D, false);
        assertEquals(-100.0D, dragged.getOffsetX(), 0.0D);
        assertEquals(-152.0D, WindowPlacement.windowBounds(dragged, null,
                1000, 600).x, 0.0001D);
        WindowPlacement.Box other = WindowPlacement.windowBounds(
                WindowLayout.windows().get(1), null, 1000, 600);
        anchor = WindowPlacement.constrainWindow(dragged, null, other.x,
                other.baseline(), 1000, 600);
        assertEquals(other.x, anchor.x, 0.0001D);
        assertEquals(other.baseline(), anchor.baseline, 0.0001D);
        anchor = WindowPlacement.constrainWindow(null, null, 210.0D,
                80.0D, 1000, 600);
        assertEquals(210.0D, anchor.x, 0.0001D);
        assertEquals(80.0D, anchor.baseline, 0.0001D);
    }

    @Test
    public void aTallWindowOverlapsItsNeighbour() {
        TwoWindowLayout.reset();
        Window console = WindowLayout.windows().get(0);
        Window below = WindowLayout.windows().get(1);
        WindowLayout.setPosition(console.getId(), 0.0D, 10.0D, false);
        WindowLayout.setPosition(below.getId(), 0.0D, 22.0D, false);
        WindowLayout.setWindowHeight(console.getId(),
                heightForLines(1.0D), false);
        WindowLayout.setWindowHeight(below.getId(),
                heightForLines(8.0D), false);
        WindowPlacement.Box consoleBox =
                WindowPlacement.windowBounds(console, null, 1000, 592);
        WindowPlacement.Box belowBox =
                WindowPlacement.windowBounds(below, null, 1000, 592);
        assertEquals(105.0D, consoleBox.baseline(), 0.0001D);
        assertEquals(140.0D, consoleBox.bottom(), 0.0001D);
        assertEquals(96.0D, belowBox.room, 0.0001D);
        assertEquals(165.0D, belowBox.baseline(), 0.0001D);
        assertEquals(28.0D, belowBox.y, 0.0001D);
        assertTrue(belowBox.y < consoleBox.bottom());
    }

    @Test
    public void aWindowIsAsTallAsItsOwnHeightWhateverItHolds() {
        TwoWindowLayout.reset();
        Window window = WindowLayout.windows().get(0);
        assertEquals(0.0D, window.getOwnHeight(), 0.0D);
        ChatFrame frame = ChatFrame.of(window);
        try {
            double empty = WindowPlacement.currentHeight(window, null);
            List<net.minecraft.client.gui.ChatLine> lines =
                    new java.util.ArrayList<net.minecraft.client.gui.ChatLine>();
            for (int index = 0; index < 8; index++) {
                lines.add(new net.minecraft.client.gui.ChatLine(0,
                        new net.minecraft.util.ChatComponentText("x"), index));
            }
            frame.lines = lines;
            assertEquals(heightForLines(20.0D), empty,
                    0.0D);
            assertEquals(empty, WindowPlacement.currentHeight(window, null),
                    0.0D);
            WindowLayout.setWindowHeight(window.getId(),
                heightForLines(3.0D), false);
            assertEquals(heightForLines(3.0D),
                    WindowPlacement.currentHeight(window, null), 0.0D);
            frame.lines = lines.subList(0, 1);
            assertEquals(heightForLines(3.0D),
                    WindowPlacement.currentHeight(window, null), 0.0D);
        } finally {
            ChatFrame.clear();
        }
    }

    @Test
    public void movingAWindowLeavesEveryOtherWhereItStands() {
        TwoWindowLayout.reset();
        Window console = WindowLayout.windows().get(0);
        Window below = WindowLayout.windows().get(1);
        WindowLayout.setWindowHeight(console.getId(),
                heightForLines(3.0D), false);
        WindowLayout.setWindowHeight(below.getId(),
                heightForLines(3.0D), false);
        WindowPlacement.Box consoleBox = WindowPlacement.windowBounds(
                console, null, 1000, 600);
        WindowLayout.setPosition(below.getId(), 0.0D, 50.0D, false);
        WindowLayout.setPosition(below.getId(), 0.0D, 80.0D, false);
        WindowPlacement.Box after = WindowPlacement.windowBounds(console,
                null, 1000, 600);
        assertEquals(consoleBox.x, after.x, 0.0D);
        assertEquals(consoleBox.y, after.y, 0.0D);
    }

    @Test
    public void percentAndPositionRoundTripInsideAndPastTheMargins() {
        assertEquals(0.0D, WindowPlacement.position(0.0D, 1000, 200),
                0.0001D);
        assertEquals(800.0D, WindowPlacement.position(100.0D, 1000, 200),
                0.0001D);
        assertEquals(400.0D, WindowPlacement.position(50.0D, 1000, 200),
                0.0001D);
        assertEquals(50.0D, WindowPlacement.percent(400.0D, 1000, 200),
                0.0001D);
        assertEquals(-10.0D, WindowPlacement.percent(-20.0D, 1000, 200),
                0.0001D);
        assertEquals(-20.0D, WindowPlacement.position(-10.0D, 1000, 200),
                0.0001D);
        assertEquals(125.0D, WindowPlacement.percent(850.0D, 1000, 200),
                0.0001D);
        assertEquals(850.0D, WindowPlacement.position(125.0D, 1000, 200),
                0.0001D);
        assertEquals(200.0D, WindowPlacement.percent(5000.0D, 1000, 200),
                0.0001D);
        assertEquals(-100.0D, WindowPlacement.percent(-5000.0D, 1000, 200),
                0.0001D);
        assertEquals(0.0D, WindowPlacement.percent(0.0D, 100, 200),
                0.0001D);
        assertEquals(0.0D, WindowPlacement.position(100.0D, 100, 200),
                0.0001D);
        assertEquals(150.0D, WindowPlacement.percent(100.0D, 100, 200),
                0.0001D);
    }

    @Test
    public void heightIsContinuousBetweenWholeLines() {
        TwoWindowLayout.reset();
        assertEquals(39 + 2 + 144 + 35,
                heightForLines(12.0D), 0.0001D);
        assertEquals(39 + 2 + 148.44D + 35,
                heightForLines(12.37D), 0.0001D);
        for (int height = 220; height <= 232; height++) {
            double room = WindowPlacement.roomForHeight(height, null);
            assertEquals(height, WindowPlacement.heightForRoom(room, null),
                    0.0001D);
        }
        Window window = WindowLayout.windows().get(0);
        WindowLayout.setWindowHeight(window.getId(),
                heightForLines(12.37D), true);
        ChatFrame frame = ChatFrame.of(window);
        List<net.minecraft.client.gui.ChatLine> lines =
                new java.util.ArrayList<net.minecraft.client.gui.ChatLine>();
        for (int index = 0; index < 40; index++) {
            lines.add(new net.minecraft.client.gui.ChatLine(0,
                    new net.minecraft.util.ChatComponentText("x"), index));
        }
        frame.lines = lines;
        try {
            WindowPlacement.Box box = WindowPlacement.windowBounds(
                    window, null, 1000, 600);
            assertEquals(148.44D, box.room, 0.0001D);
            assertEquals(39 + 2 + 148.44D + 35, box.height, 0.0001D);
        } finally {
            ChatFrame.clear();
        }
    }

    @Test
    public void messagesFillTheirShareOfTheWindowAndNoMore() {
        assertEquals(304, WindowPlacement.wrapWidth(320, 1.0F));
        assertEquals(0.95D, WindowPlacement.TEXT_WIDTH_SHARE, 0.0D);
        assertEquals(608, WindowPlacement.wrapWidth(320, 0.5F));
        assertTrue(WindowPlacement.wrapWidth(1, 1.0F) >= 1);
    }

    @Test
    public void aWindowGrowingPastTheTopIsPushedDownNotOff() {
        assertEquals(38.0D, WindowPlacement.holdBaseline(20.0D, 60, 24,
                300), 0.0001D);
        assertEquals(150.0D, WindowPlacement.holdBaseline(150.0D, 60, 24,
                300), 0.0001D);
        assertEquals(378.0D, WindowPlacement.holdBaseline(10.0D, 400, 24,
                300), 0.0001D);
    }

    @Test
    public void aWindowMayGoNinetyFivePercentPastThreeEdges() {
        assertEquals(280.0D + 376.0D, WindowPlacement.holdBaseline(
                2000.0D, 400, 24, 300), 0.0001D);
        assertEquals(292.0D + 36.0D, WindowPlacement.holdBaseline(
                2000.0D, 60, 24, 300), 0.0001D);
        assertEquals(-285.0D, WindowPlacement.holdOnScreen(-1000.0D, 300,
                640), 0.0001D);
        assertEquals(625.0D, WindowPlacement.holdOnScreen(1000.0D, 300,
                640), 0.0001D);
        assertEquals(100.0D, WindowPlacement.holdOnScreen(100.0D, 300,
                640), 0.0001D);
    }

    @Test
    public void theSmallestWidthIsFixed() {
        assertEquals(166, WindowPlacement.MIN_BOX_WIDTH);
        assertEquals(WindowPlacement.MIN_BOX_WIDTH,
                WindowPlacement.minBoxWidth(null, null), 0.0D);
    }

    private static double heightForLines(double lines) {
        return WindowPlacement.heightForRoom(
                WindowPlacement.roomForLines(lines, null), null);
    }
}
