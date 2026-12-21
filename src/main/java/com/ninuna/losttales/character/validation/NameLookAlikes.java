package com.ninuna.losttales.character.validation;

import com.ninuna.losttales.util.LostTalesLog;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

final class NameLookAlikes {
    static final String RESOURCE = "assets/losttales/names/look_alikes.txt";
    private static final int MAX_ENTRIES = 8192;
    private static final int MAX_TARGET_CODE_POINTS = 16;

    private NameLookAlikes() {}

    static String of(int codePoint) {
        return Holder.TABLE.get(Integer.valueOf(codePoint));
    }

    static Map<Integer, String> read(BufferedReader reader) throws IOException {
        Map<Integer, String> table = new HashMap<Integer, String>();
        String line;
        while (table.size() < MAX_ENTRIES && (line = reader.readLine()) != null) {
            line = line.trim();
            if (line.length() == 0 || line.charAt(0) == '#') {
                continue;
            }
            String[] fields = line.split(" +");
            if (fields.length > MAX_TARGET_CODE_POINTS + 1) {
                continue;
            }
            try {
                int source = Integer.parseInt(fields[0], 16);
                StringBuilder target = new StringBuilder();
                for (int index = 1; index < fields.length; index++) {
                    int codePoint = Integer.parseInt(fields[index], 16);
                    if (!Character.isValidCodePoint(codePoint)) {
                        target = null;
                        break;
                    }
                    target.appendCodePoint(codePoint);
                }
                if (target != null && Character.isValidCodePoint(source)) {
                    table.put(Integer.valueOf(source), target.toString());
                }
            } catch (NumberFormatException outOfShape) {
                // Skip this line and keep reading the rest of the list.
            }
        }
        return table;
    }

    private static Map<Integer, String> load() {
        InputStream input = NameLookAlikes.class.getClassLoader()
                .getResourceAsStream(RESOURCE);
        if (input == null) {
            LostTalesLog.warning("The look-alike letter list %s is missing, so character names"
                    + " are compared without folding look-alike letters", RESOURCE);
            return Collections.emptyMap();
        }
        try {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(input, Charset.forName("UTF-8")));
            try {
                return Collections.unmodifiableMap(read(reader));
            } finally {
                reader.close();
            }
        } catch (IOException e) {
            LostTalesLog.warning("Could not read the look-alike letter list %s, so character"
                    + " names are compared without folding look-alike letters: %s", RESOURCE, e);
        } catch (RuntimeException e) {
            LostTalesLog.warning("Could not read the look-alike letter list %s, so character"
                    + " names are compared without folding look-alike letters: %s", RESOURCE, e);
        }
        return Collections.emptyMap();
    }

    private static final class Holder {
        static final Map<Integer, String> TABLE = load();
    }
}
