package com.ninuna.losttales.chat.profanity;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

public final class ChatProfanityCatalog {
    static final String RESOURCE = "assets/losttales/chat/profanity.txt";
    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final int BUNDLED_LIMIT = 1024;

    private static ChatProfanityWords bundled;
    private static ChatProfanityWords serverWords = ChatProfanityWords.NONE;
    private static ChatProfanityWords effective;

    private ChatProfanityCatalog() {}

    public static synchronized ChatProfanityWords bundled() {
        if (bundled == null) {
            List<String> warnings = new ArrayList<String>();
            bundled = ChatProfanityWords.parse(readResource(RESOURCE),
                    BUNDLED_LIMIT, warnings);
            for (String warning : warnings) {
                FMLLog.warning("[%s] Bundled profanity list: %s",
                        LostTalesMetaData.MOD_ID, warning);
            }
        }
        return bundled;
    }

    public static synchronized ChatProfanityWords serverWords() {
        return serverWords;
    }

    public static synchronized void installServerWords(ChatProfanityWords words) {
        serverWords = words == null ? ChatProfanityWords.NONE : words;
        effective = null;
    }

    public static synchronized void resetToBundled() {
        installServerWords(ChatProfanityWords.NONE);
    }

    public static synchronized ChatProfanityWords effective() {
        if (effective == null) {
            effective = bundled().plus(serverWords);
        }
        return effective;
    }

    static String[] readResource(String resource) {
        InputStream input = ChatProfanityCatalog.class.getClassLoader()
                .getResourceAsStream(resource);
        if (input == null) {
            FMLLog.warning("[%s] The bundled profanity list %s is missing",
                    LostTalesMetaData.MOD_ID, resource);
            return new String[0];
        }
        List<String> lines = new ArrayList<String>();
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(input, UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException exception) {
            FMLLog.warning("[%s] The bundled profanity list %s could not be "
                    + "read: %s", LostTalesMetaData.MOD_ID, resource,
                    exception.getMessage());
        } finally {
            try {
                if (reader != null) {
                    reader.close();
                } else {
                    input.close();
                }
            } catch (IOException ignored) {
                // Nothing left to do with a stream that won't close.
            }
        }
        return lines.toArray(new String[lines.size()]);
    }
}
