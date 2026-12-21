package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatMentionCandidate;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class ChatInputMentionsTest {
    private static final ChatMentionCandidate ALDRIC = ChatMentionCandidate.player(
            "1", "Aldric", "1", "", Arrays.asList("nori", "Aldric"));
    private static final ChatMentionCandidate ALDRIC_OF_BREE =
            ChatMentionCandidate.player("2", "Aldric of Bree", "2", "",
                    Arrays.asList("rw", "Aldric of Bree"));
    private static final ChatMentionCandidate OPERATOR =
            ChatMentionCandidate.role("role:operator", "Operator", null, 0xA94B54);
    private static final List<ChatMentionCandidate> NAMES =
            Arrays.asList(OPERATOR, ALDRIC, ALDRIC_OF_BREE);

    @Test
    public void theLongestNameWins() {
        String text = "hi @aldric of bree!";
        ChatInputMentions.Found found = ChatInputMentions.at(text, 3, NAMES);
        assertEquals(ALDRIC_OF_BREE, found.candidate);
        assertEquals(text.indexOf('!'), found.end);
    }

    @Test
    public void anAccountNameAndARoleAreMentionsToo() {
        List<ChatMentionCandidate> names = NAMES;
        List<ChatInputMentions.Found> found =
                ChatInputMentions.find("@nori and @Operator", names);
        assertEquals(2, found.size());
        assertEquals(ALDRIC, found.get(0).candidate);
        assertEquals(OPERATOR, found.get(1).candidate);
    }

    @Test
    public void aNameRunningOnOrNotOfferedIsNoMention() {
        assertTrue(ChatInputMentions.find("@Aldricson @Nobody", NAMES).isEmpty());
        assertNull(ChatInputMentions.at("mail@Aldric", 4, NAMES));
    }
}
