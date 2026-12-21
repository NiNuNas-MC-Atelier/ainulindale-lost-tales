package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.quest.QuestChatAnswer;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.util.IChatComponent;
import com.ninuna.losttales.chat.share.QuestShareInvite;
import com.ninuna.losttales.fellowship.sync.FellowshipInvitationNotice;

// One rule for the cursor, underline and click, so they always agree.
final class ChatInteractions {

    enum Action {
        NONE,
        CONSUMED,
        PERSON,
        SPOILER,
        FOLD,
        CHANNEL_LINK,
        REPLY_JUMP,
        REACTION,
        ADD_REACTION,
        ACHIEVEMENT,
        MARKER_SHARE,
        QUEST_SHARE,
        FELLOWSHIP_INVITATION,
        QUEST_ANSWER,
        QUEST_INVITE,
        LINK,
        SUGGESTION,
        COMMAND
    }

    static FellowshipInvitationNotice.Answer invitationAnswer(IChatComponent part) {
        ClickEvent click = part == null || part.getChatStyle() == null ? null
                : part.getChatStyle().getChatClickEvent();
        return click == null ? null : FellowshipInvitationNotice.parse(click.getValue());
    }

    static QuestChatAnswer questAnswer(IChatComponent part) {
        ClickEvent click = part == null || part.getChatStyle() == null ? null
                : part.getChatStyle().getChatClickEvent();
        return click == null ? null : QuestChatAnswer.parse(click.getValue());
    }

    static QuestShareInvite.Answer questInvite(IChatComponent part) {
        ClickEvent click = part == null || part.getChatStyle() == null ? null
                : part.getChatStyle().getChatClickEvent();
        return click == null ? null : QuestShareInvite.parse(click.getValue());
    }

    private static final String LOTR_ACHIEVEMENT_ACTION = "show_lotr_achievement";

    private ChatInteractions() {}

    static Action actionOf(IChatComponent part, boolean chatLinks) {
        if (part == null || part.getChatStyle() == null) {
            return Action.NONE;
        }
        if (ChatSpoilerMarker.isMarker(part)) {
            return ChatSpoilerMarker.isRevealed(part) ? Action.CONSUMED
                    : Action.SPOILER;
        }
        if (ChatFoldMarker.isMarker(part)) {
            return Action.FOLD;
        }
        if (ChatChannelLinkMarker.isMarker(part)) {
            return Action.CHANNEL_LINK;
        }
        if (invitationAnswer(part) != null) {
            return Action.FELLOWSHIP_INVITATION;
        }
        if (questAnswer(part) != null) {
            return Action.QUEST_ANSWER;
        }
        if (questInvite(part) != null) {
            return Action.QUEST_INVITE;
        }
        if (ChatHeadMarker.isMarker(part)
                || ChatMentionMarker.decode(part) != null
                || ChatSenderSpan.isSenderName(part)) {
            return Action.PERSON;
        }
        if (ChatReplyMarker.isMarker(part)) {
            return Action.REPLY_JUMP;
        }
        if (ChatReactionMarker.isMarker(part)) {
            return Action.REACTION;
        }
        if (ChatReactionMarker.isAddButton(part)) {
            return Action.ADD_REACTION;
        }
        if (isAchievement(part)) {
            return Action.ACHIEVEMENT;
        }
        if (!chatLinks) {
            return Action.NONE;
        }
        ChatShowcaseMarker.Data share = ChatShowcaseMarker.decode(part);
        if (share != null) {
            return share.kind == ChatShareKind.MARKER ? Action.MARKER_SHARE
                    : share.kind == ChatShareKind.QUEST ? Action.QUEST_SHARE
                    : Action.CONSUMED;
        }
        if (ChatColorMarker.isMarker(part)
                || ChatPrefixMarker.isMarker(part)
                || ChatStampMarker.isMarker(part)
                || ChatEmojiMarker.isMarker(part)
                || ChatTitleMarker.isMarker(part)
                || ChatAccountMarker.isMarker(part)
                || ChatWorldMark.isMarker(part)
                || ChatBodyMarker.isMarker(part)
                || ChatLayoutMarker.isMarker(part)
                || ChatSpacerMarker.isMarker(part)) {
            return Action.CONSUMED;
        }
        ClickEvent event = part.getChatStyle().getChatClickEvent();
        if (event == null) {
            return Action.NONE;
        }
        if (event.getAction() == ClickEvent.Action.SUGGEST_COMMAND) {
            return Action.SUGGESTION;
        }
        if (event.getAction() == ClickEvent.Action.RUN_COMMAND) {
            return Action.COMMAND;
        }
        if (event.getAction() == ClickEvent.Action.OPEN_URL) {
            return Action.LINK;
        }
        return Action.CONSUMED;
    }

    static boolean isClick(Action action) {
        return action != null && action != Action.NONE
                && action != Action.CONSUMED && action != Action.PERSON;
    }

    static boolean answersClick(IChatComponent part, boolean chatLinks) {
        Action action = actionOf(part, chatLinks);
        if (action == Action.PERSON) {
            return ChatMentionMarker.decode(part) != null;
        }
        return isClick(action);
    }

    static boolean isAchievement(IChatComponent part) {
        HoverEvent hover = part == null || part.getChatStyle() == null
                ? null : part.getChatStyle().getChatHoverEvent();
        if (hover == null || hover.getAction() == null) {
            return false;
        }
        return hover.getAction() == HoverEvent.Action.SHOW_ACHIEVEMENT
                || LOTR_ACHIEVEMENT_ACTION.equals(
                        hover.getAction().getCanonicalName());
    }

    static boolean sameElement(IChatComponent one, IChatComponent other) {
        if (one == null || other == null) {
            return false;
        }
        if (ChatReplyMarker.isMarker(one)) {
            return ChatReplyMarker.isMarker(other);
        }
        if (ChatChannelLinkMarker.isMarker(one)) {
            return ChatChannelLinkMarker.sameLink(one, other);
        }
        if (ChatSpoilerMarker.isMarker(one)) {
            return ChatSpoilerMarker.sameSpoiler(one, other);
        }
        ChatShowcaseMarker.Data share = ChatShowcaseMarker.decode(one);
        if (share != null) {
            ChatShowcaseMarker.Data theirs = ChatShowcaseMarker.decode(other);
            return theirs != null && theirs.kind == share.kind
                    && theirs.showcaseId == share.showcaseId;
        }
        if (isAchievement(one)) {
            return isAchievement(other) && sameHover(one, other);
        }
        ClickEvent own = genuineClick(one);
        ClickEvent theirs = genuineClick(other);
        return own != null && theirs != null
                && own.getAction() == theirs.getAction()
                && own.getValue() != null
                && own.getValue().equals(theirs.getValue());
    }

    private static boolean sameHover(IChatComponent one,
                                     IChatComponent other) {
        HoverEvent own = one.getChatStyle().getChatHoverEvent();
        HoverEvent theirs = other.getChatStyle().getChatHoverEvent();
        return own != null && theirs != null
                && own.getAction() == theirs.getAction()
                && own.getValue() != null && theirs.getValue() != null
                && own.getValue().getUnformattedText().equals(
                        theirs.getValue().getUnformattedText());
    }

    static ClickEvent genuineClick(IChatComponent part) {
        if (part == null || part.getChatStyle() == null) {
            return null;
        }
        ClickEvent click = part.getChatStyle().getChatClickEvent();
        if (click == null || ChatColorMarker.isMarker(part)
                || ChatPrefixMarker.isMarker(part)
                || ChatStampMarker.isMarker(part)
                || ChatEmojiMarker.isMarker(part)
                || ChatTitleMarker.isMarker(part)
                || ChatAccountMarker.isMarker(part)
                || ChatWorldMark.isMarker(part)
                || ChatReplyMarker.isMarker(part)
                || ChatChannelLinkMarker.isMarker(part)
                || ChatBodyMarker.isMarker(part)
                || ChatLayoutMarker.isMarker(part)
                || ChatSpacerMarker.isMarker(part)
                || ChatSpoilerMarker.isMarker(part)
                || ChatFoldMarker.isMarker(part)
                || ChatHeadMarker.isMarker(part)
                || ChatShowcaseMarker.decode(part) != null
                || ChatMentionMarker.decode(part) != null
                || ChatReactionMarker.isMarker(part)
                || ChatReactionMarker.isAddButton(part)) {
            return null;
        }
        return click;
    }
}
