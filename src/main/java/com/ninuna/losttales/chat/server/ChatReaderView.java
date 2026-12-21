package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import java.util.UUID;

final class ChatReaderView {
    private ChatReaderView() {}

    static LostTalesChatMessagePacket forReader(LostTalesChatMessagePacket line,
                                                UUID reader, boolean moderates,
                                                boolean heardQuoted) {
        if (line == null) {
            return null;
        }
        LostTalesChatMessagePacket shown = line;
        if (line.isUnseen()
                && !knowsSpeaker(reader, moderates, line.getSenderId())) {
            shown = shown.unseenForOthers();
        }
        ChatReplyReference reply = shown.getReply();
        if (reply.isAnchored() && !reply.isForward() && !heardQuoted) {
            return shown.withReply(ChatReplyReference.NONE);
        }
        if (reply.isUnseen()
                && !knowsSpeaker(reader, moderates, reply.getSenderId())) {
            shown = shown.withReply(reply.unseenVoice());
        }
        return shown;
    }

    static boolean knowsSpeaker(UUID reader, boolean moderates, UUID speaker) {
        return moderates || (reader != null && reader.equals(speaker));
    }
}
