package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.profanity.ChatProfanityCatalog;
import com.ninuna.losttales.chat.profanity.ChatProfanityFilter;
import com.ninuna.losttales.chat.profanity.ChatProfanityMode;
import com.ninuna.losttales.chat.profanity.ChatProfanityWords;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.config.LostTalesConfigFiles;
import com.ninuna.losttales.util.LostTalesTextFiles;
import cpw.mods.fml.common.FMLLog;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class ClientChatProfanity {
    static final String FILE_PATH = LostTalesConfigFiles.CHAT_PROFANITY;

    private static ChatProfanityWords local = ChatProfanityWords.NONE;
    private static ChatProfanityWords mergedOver;
    private static ChatProfanityWords merged;

    private ClientChatProfanity() {}

    public static synchronized void initialize(File configDirectory) {
        File file = configDirectory == null ? null
                : new File(configDirectory, FILE_PATH);
        List<String> warnings = new ArrayList<String>();
        local = ChatProfanityWords.parse(readLines(file),
                ChatProfanityWords.MAX_WORDS, warnings);
        for (String warning : warnings) {
            FMLLog.warning("[%s] %s: %s", LostTalesMetaData.MOD_ID,
                    FILE_PATH, warning);
        }
        merged = null;
    }

    public static String filter(String text) {
        return ChatProfanityFilter.filter(text, mode(), words());
    }

    public static String filterMessage(String message) {
        return ChatProfanityFilter.filterMessage(message, mode(), words());
    }

    public static String filterMessage(String message,
                                       List<ChatNamedPlayer> named) {
        return ChatProfanityFilter.filterMessage(message, mode(), words(), named);
    }

    static ChatProfanityMode mode() {
        return ChatProfanityMode.of(LostTalesConfig.chatProfanityFilter,
                ChatProfanityMode.OFF);
    }

    static synchronized ChatProfanityWords words() {
        ChatProfanityWords over = ChatProfanityCatalog.effective();
        if (merged == null || mergedOver != over) {
            mergedOver = over;
            merged = over.plus(local);
        }
        return merged;
    }

    private static String[] readLines(File file) {
        if (file == null || !file.isFile()) {
            return new String[0];
        }
        List<String> lines = LostTalesTextFiles.readLines(file,
                4 * ChatProfanityWords.MAX_WORDS);
        if (lines == null) {
            FMLLog.warning("[%s] Could not read %s",
                    LostTalesMetaData.MOD_ID, FILE_PATH);
            return new String[0];
        }
        return lines.toArray(new String[lines.size()]);
    }
}
