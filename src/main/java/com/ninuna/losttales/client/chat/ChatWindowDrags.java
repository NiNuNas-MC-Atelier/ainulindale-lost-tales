package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.mapmarker.LostTalesPointer;
import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowFrame;
import com.ninuna.losttales.client.window.WindowGestures;
import com.ninuna.losttales.client.window.WindowLayout;
import java.util.List;

final class ChatWindowDrags {
    private ChatWindowDrags() {}

    static boolean grabScrollbar(WindowGestures gestures, double mouseX,
                                 double mouseY) {
        List<WindowFrame> frames = WindowFrame.drawnFrames();
        for (int index = frames.size() - 1; index >= 0; index--) {
            ChatFrame frame = (ChatFrame)frames.get(index);
            if (!frame.scrollbarContains(mouseX, mouseY)) {
                continue;
            }
            float thumbHeight = frame.scrollbarThumbBottom
                    - frame.scrollbarThumbTop;
            float offset = frame.scrollbarThumbContains(mouseX, mouseY)
                    ? (float)(mouseY - frame.scrollbarThumbTop)
                    : thumbHeight / 2.0F;
            gestures.startContentDrag(new ScrollbarDrag(frame.windowId,
                    offset));
            return true;
        }
        return false;
    }

    static void markScrollbarsWanted(WindowGestures gestures, double mouseX,
                                     double mouseY) {
        ScrollbarDrag dragged = gestures.contentDrag() instanceof ScrollbarDrag
                ? (ScrollbarDrag)gestures.contentDrag() : null;
        WindowFrame pointed = dragged == null
                ? WindowFrame.drawnAt(mouseX, mouseY) : null;
        for (WindowFrame each : WindowFrame.drawnFrames()) {
            ChatFrame frame = (ChatFrame)each;
            frame.scrollbarWanted = dragged != null
                    ? frame.windowId.equals(dragged.windowId)
                    : frame == pointed;
        }
    }

    static void armMembersResize(WindowGestures gestures,
                                 ChatPageActions actions, ChatFrame frame,
                                 Window window, double mouseX) {
        if (frame == null || window == null) {
            return;
        }
        WindowLayout.raise(window.getId());
        actions.selectWindow(window);
        ConversationPage page = ConversationPage.frontOf(window);
        if (page == null) {
            return;
        }
        gestures.startContentDrag(new MembersResize(window.getId(), page,
                mouseX - frame.members.screenLeft,
                ChatLayout.getMembersWidth(page)));
    }

    private static final class ScrollbarDrag
            implements WindowGestures.ContentDrag {
        final String windowId;
        final float grabOffset;

        ScrollbarDrag(String windowId, float grabOffset) {
            this.windowId = windowId;
            this.grabOffset = grabOffset;
        }

        @Override
        public void move(double mouseX, double mouseY) {
            ChatFrame frame = ChatFrame.find(this.windowId);
            if (frame == null || frame.view == null || frame.lines == null) {
                return;
            }
            float thumbHeight = frame.scrollbarThumbBottom
                    - frame.scrollbarThumbTop;
            float travel = (frame.scrollbarTrackBottom
                    - frame.scrollbarTrackTop) - thumbHeight;
            if (travel <= 0.0F) {
                return;
            }
            float top = (float)(mouseY - this.grabOffset);
            float taken = (frame.scrollbarTrackBottom - thumbHeight - top)
                    / travel;
            ClientChatChannelViews.scrollTo(frame.view,
                    frame.scrollRowsForShare(taken), frame.contentRows(),
                    frame.roomLines());
        }

        @Override
        public void release() {}

        @Override
        public void cancel() {}

        @Override
        public boolean holdsPointer() {
            return false;
        }

        @Override
        public LostTalesPointer.Pose pose() {
            return null;
        }
    }

    private static final class MembersResize
            implements WindowGestures.ContentDrag {
        final String windowId;
        final ConversationPage page;
        final double grabOffset;
        final double storedWidth;

        MembersResize(String windowId, ConversationPage page, double grabOffset,
                      double storedWidth) {
            this.windowId = windowId;
            this.page = page;
            this.grabOffset = grabOffset;
            this.storedWidth = storedWidth;
        }

        @Override
        public void move(double mouseX, double mouseY) {
            ChatFrame frame = ChatFrame.find(this.windowId);
            Window window = WindowLayout.window(this.windowId);
            if (frame == null || window == null || frame.scale <= 0.0F) {
                return;
            }
            double edge = mouseX - this.grabOffset;
            float width = ChatMemberList.clampWidth(
                    (float)((frame.members.screenRight - edge) / frame.scale),
                    frame.members.minWidth, frame.members.maxWidth);
            ChatLayout.setMembersWidth(this.page, width, false);
        }

        @Override
        public void release() {
            WindowLayout.persist();
        }

        @Override
        public void cancel() {
            ChatLayout.setMembersWidth(this.page, this.storedWidth, false);
        }

        @Override
        public boolean holdsPointer() {
            return true;
        }

        @Override
        public LostTalesPointer.Pose pose() {
            return LostTalesPointer.Pose.RESIZE_HORIZONTAL;
        }
    }
}
