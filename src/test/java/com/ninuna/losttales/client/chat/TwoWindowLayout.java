package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.client.window.Unlocking;
import com.ninuna.losttales.client.window.ViewFileFixtures;
import com.ninuna.losttales.client.window.WindowLayout;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// w1 has the two consoles and Operator, w2 every other channel. Both are unlocked so pages can be
// moved.
public final class TwoWindowLayout {
    private static final List<ConversationPage> CONSOLES = Arrays.asList(
            ConversationPage.of(ChatChannel.CONSOLE),
            ConversationPage.of(ChatChannel.SERVER_LOG),
            ConversationPage.of(ChatChannel.OPERATOR));

    private static final Runnable TWO_WINDOWS = new Runnable() {
        @Override
        public void run() {
            WindowLayout.addWindow(CONSOLES, CONSOLES.get(0));
            List<ConversationPage> conversations = new ArrayList<ConversationPage>();
            for (ChatChannel channel : ChatChannel.presentationOrder()) {
                if (!CONSOLES.contains(ConversationPage.of(channel))) {
                    conversations.add(ConversationPage.of(channel));
                }
            }
            WindowLayout.addWindow(conversations,
                    ConversationPage.of(ChatChannel.GLOBAL));
        }
    };

    private TwoWindowLayout() {}

    public static void reset() {
        ViewFileFixtures.useBundled();
        ChatLayout.reset();
        WindowLayout.setDefaults(TWO_WINDOWS);
        try {
            ChatLayout.reset();
        } finally {
            WindowLayout.setDefaults(ChatLayout.DEFAULT_WINDOWS);
        }
        Unlocking.all();
    }
}
