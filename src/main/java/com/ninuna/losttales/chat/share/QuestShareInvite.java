package com.ninuna.losttales.chat.share;

import com.ninuna.losttales.chat.ChatMessageIds;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

public final class QuestShareInvite {
    private static final String KEY = "chat.losttales.quest.share_invite";
    private static final String PREFIX = "losttales-quest-join:";
    private static final String JOIN = "join";
    private static final String LATER = "later";

    private QuestShareInvite() {}

    public static IChatComponent line(String authorName, String questTitle,
                                      long messageId, int tokenIndex) {
        ChatComponentTranslation line = new ChatComponentTranslation(KEY,
                authorName, questTitle, answer(true, messageId, tokenIndex),
                answer(false, messageId, tokenIndex));
        line.getChatStyle().setColor(EnumChatFormatting.YELLOW);
        return line;
    }

    public static boolean isNotice(IChatComponent line) {
        return line instanceof ChatComponentTranslation
                && KEY.equals(((ChatComponentTranslation) line).getKey());
    }

    private static IChatComponent answer(boolean join, long messageId, int tokenIndex) {
        ChatComponentTranslation word = new ChatComponentTranslation(join
                ? "chat.losttales.quest.share_invite.join"
                : "chat.losttales.quest.share_invite.not_now");
        word.getChatStyle()
                .setColor(join ? EnumChatFormatting.GREEN : EnumChatFormatting.GRAY)
                .setChatClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                        join ? PREFIX + JOIN + ":" + messageId + ":" + tokenIndex
                                : PREFIX + LATER));
        return word;
    }

    public static Answer parse(String value) {
        if (value == null || !value.startsWith(PREFIX)) {
            return null;
        }
        String rest = value.substring(PREFIX.length());
        if (LATER.equals(rest)) {
            return new Answer(false, ChatMessageIds.NONE, 0);
        }
        String[] fields = rest.split(":", 3);
        if (fields.length != 3 || !JOIN.equals(fields[0])) {
            return null;
        }
        try {
            long messageId = Long.parseLong(fields[1]);
            int tokenIndex = Integer.parseInt(fields[2]);
            if (!ChatMessageIds.isServerId(messageId) || tokenIndex < 0
                    || tokenIndex >= ChatShareTokenParser.MAX_TOKENS) {
                return null;
            }
            return new Answer(true, messageId, tokenIndex);
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }

    public static final class Answer {
        public final boolean join;
        public final long messageId;
        public final int tokenIndex;

        Answer(boolean join, long messageId, int tokenIndex) {
            this.join = join;
            this.messageId = messageId;
            this.tokenIndex = tokenIndex;
        }
    }
}
