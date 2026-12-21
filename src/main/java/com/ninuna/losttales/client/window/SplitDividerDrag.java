package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.mapmarker.LostTalesPointer;
import com.ninuna.losttales.gui.style.LostTalesUiHitBox;

final class SplitDividerDrag implements WindowGestures.ContentDrag {
    private final String windowId;
    private final WindowPage side;
    private final boolean stacked;
    private final double grabOffset;
    private final double storedShare;

    SplitDividerDrag(String windowId, WindowSplit split, double grabOffset) {
        this.windowId = windowId;
        this.side = split.first();
        this.stacked = split.isStacked();
        this.grabOffset = grabOffset;
        this.storedShare = split.share();
    }

    @Override
    public void move(double mouseX, double mouseY) {
        WindowFrame frame = WindowFrame.find(this.windowId);
        if (frame == null || !frame.drawn) {
            return;
        }
        LostTalesUiHitBox room = WindowDrawing.contentBox(frame);
        double share = this.stacked
                ? WindowSplit.shareAt(mouseY - this.grabOffset, room.top,
                        room.top + room.height)
                : WindowSplit.shareAt(mouseX - this.grabOffset, room.left,
                        room.left + room.width);
        WindowLayout.shareSplit(this.side, share, false);
    }

    @Override
    public void release() {
        WindowLayout.persist();
    }

    @Override
    public void cancel() {
        WindowLayout.shareSplit(this.side, this.storedShare, false);
    }

    @Override
    public boolean holdsPointer() {
        return true;
    }

    @Override
    public LostTalesPointer.Pose pose() {
        return this.stacked ? LostTalesPointer.Pose.RESIZE_VERTICAL
                : LostTalesPointer.Pose.RESIZE_HORIZONTAL;
    }
}
