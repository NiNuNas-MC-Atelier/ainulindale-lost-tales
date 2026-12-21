package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.mapmarker.LostTalesPointer;
import com.ninuna.losttales.client.window.WindowHover;

public final class ChatHover extends WindowHover {
    public enum Kind {
        SUGGESTION,
        SUGGESTIONS,
        PICKER_CELL,
        PICKER_LABEL,
        PICKER,
        OTHER_BAR,
        CHARACTER_BUTTON,
        RANGE_BUTTON,
        INDICATOR,
        SEND_BUTTON,
        TOOLBAR_TOGGLE,
        PICKER_BUTTON,
        JUMP_PILL,
        REPLY_CHIP,
        MESSAGE_TOOLBAR,
        SCROLLBAR,
        LINE,
        MEMBER_LIST,
        MEMBER_LIST_EDGE,
        WINDOW
    }

    final Kind chatKind;
    ChatPickerPanel picker;
    ChatPickerPanel.Entry pickerEntry;
    ChatInputCompletion.Slot suggestion;
    int toolbarKind = -1;
    int markLineId;
    LostTalesChatOverlayRenderer.Hit line;
    LostTalesChatCard.Found person;
    com.ninuna.losttales.network.packet.LostTalesChatMembersPacket.Member member;

    public ChatHover(Kind kind) {
        super(WindowHover.Kind.CONTENT);
        this.chatKind = kind;
    }

    public boolean is(Kind kind) {
        return this.chatKind == kind;
    }

    static boolean is(WindowHover hover, Kind kind) {
        return hover instanceof ChatHover && ((ChatHover)hover).chatKind == kind;
    }

    static ChatHover of(WindowHover hover) {
        return hover instanceof ChatHover ? (ChatHover)hover : null;
    }

    ChatFrame chatFrame() {
        return (ChatFrame)this.frame;
    }

    @Override
    public boolean acts() {
        switch (this.chatKind) {
            case SUGGESTION:
            case PICKER_CELL:
            case PICKER_LABEL:
            case OTHER_BAR:
            case CHARACTER_BUTTON:
            case RANGE_BUTTON:
            case INDICATOR:
            case SEND_BUTTON:
            case TOOLBAR_TOGGLE:
            case PICKER_BUTTON:
            case JUMP_PILL:
            case REPLY_CHIP:
            case SCROLLBAR:
                return true;
            case MESSAGE_TOOLBAR:
                return this.frame == null || chatFrame().toolbarWhy(
                        this.toolbarKind).length() == 0;
            case LINE:
            case MEMBER_LIST:
            case WINDOW:
                return this.acts;
            default:
                return false;
        }
    }

    @Override
    public LostTalesPointer.Pose pose() {
        if (this.chatKind == Kind.MEMBER_LIST_EDGE) {
            return LostTalesPointer.Pose.RESIZE_HORIZONTAL;
        }
        return super.pose();
    }
}
