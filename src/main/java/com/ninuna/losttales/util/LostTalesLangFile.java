package com.ninuna.losttales.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Collections;
import java.util.HashMap;
import java.util.IllegalFormatException;
import java.util.Map;

// The mod's English lang file, key=words per line and # for comments. Used where text must be
// English, like the config file comments and the Server Log channel names.
public final class LostTalesLangFile {
    public static final String ENGLISH = "/assets/losttales/lang/en_US.lang";

    public static final LostTalesWords ENGLISH_WORDS = new LostTalesWords() {
        @Override
        public String format(String key, Object... arguments) {
            String line = english().get(key);
            if (line == null) {
                return key;
            }
            if (arguments == null || arguments.length == 0) {
                return line;
            }
            try {
                return String.format(line, arguments);
            } catch (IllegalFormatException wrong) {
                return line;
            }
        }
    };

    private static Map<String, String> english;

    private LostTalesLangFile() {}

    public static synchronized Map<String, String> english() {
        if (english == null) {
            Map<String, String> lines = Collections.emptyMap();
            InputStream in = LostTalesLangFile.class.getResourceAsStream(ENGLISH);
            if (in == null) {
                LostTalesLog.warning("The English lang file %s is missing, so the config files"
                        + " show keys instead of text.",
                        ENGLISH);
            } else {
                try {
                    lines = read(in);
                } catch (IOException unreadable) {
                    LostTalesLog.warning("Could not read the English lang file %s (%s), so the"
                            + " config files show keys instead of text.", ENGLISH, unreadable);
                }
            }
            english = Collections.unmodifiableMap(lines);
        }
        return english;
    }

    public static Map<String, String> read(InputStream in) throws IOException {
        Map<String, String> lines = new HashMap<String, String>();
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                int equals = line.indexOf('=');
                if (equals > 0 && !line.startsWith("#")) {
                    lines.put(line.substring(0, equals), line.substring(equals + 1));
                }
            }
        } finally {
            reader.close();
        }
        return lines;
    }
}
