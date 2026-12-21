package com.ninuna.losttales.fellowship.sync;

import java.util.UUID;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

public final class FellowshipInvitationNotice {
    private static final String KEY = "chat.losttales.fellowship.invitation";
    private static final String PREFIX = "losttales-fellowship-invitation:";
    private static final String ACCEPT = "accept";
    private static final String DECLINE = "decline";

    private FellowshipInvitationNotice() {}

    public static IChatComponent line(Object inviterName, String fellowshipName,
                                      UUID invitationId) {
        ChatComponentTranslation line = new ChatComponentTranslation(KEY,
                inviterName, fellowshipName, answer(true, invitationId),
                answer(false, invitationId));
        line.getChatStyle().setColor(EnumChatFormatting.YELLOW);
        return line;
    }

    public static boolean isNotice(IChatComponent line) {
        return line instanceof ChatComponentTranslation
                && KEY.equals(((ChatComponentTranslation)line).getKey());
    }

    public static UUID invitationIdOf(IChatComponent line) {
        if (!isNotice(line)) {
            return null;
        }
        for (Object argument : ((ChatComponentTranslation) line).getFormatArgs()) {
            if (argument instanceof IChatComponent) {
                IChatComponent part = (IChatComponent) argument;
                ClickEvent click = part.getChatStyle() == null ? null
                        : part.getChatStyle().getChatClickEvent();
                Answer answer = click == null ? null : parse(click.getValue());
                if (answer != null) {
                    return answer.invitationId;
                }
            }
        }
        return null;
    }

    private static IChatComponent answer(boolean accept, UUID invitationId) {
        ChatComponentTranslation word = new ChatComponentTranslation(accept
                ? "chat.losttales.fellowship.invitation.accept"
                : "chat.losttales.fellowship.invitation.decline");
        word.getChatStyle()
                .setColor(accept ? EnumChatFormatting.GREEN : EnumChatFormatting.RED)
                .setChatClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        PREFIX + (accept ? ACCEPT : DECLINE) + ":" + invitationId));
        return word;
    }

    public static Answer parse(String value) {
        if (value == null || !value.startsWith(PREFIX)) {
            return null;
        }
        String[] fields = value.substring(PREFIX.length()).split(":", 2);
        if (fields.length != 2
                || !(ACCEPT.equals(fields[0]) || DECLINE.equals(fields[0]))) {
            return null;
        }
        try {
            return new Answer(ACCEPT.equals(fields[0]), UUID.fromString(fields[1]));
        } catch (IllegalArgumentException notAnId) {
            return null;
        }
    }

    public static final class Answer {
        public final boolean accept;
        public final UUID invitationId;

        Answer(boolean accept, UUID invitationId) {
            this.accept = accept;
            this.invitationId = invitationId;
        }
    }
}
