package com.ninuna.losttales.util;

import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.IllegalFormatException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Pattern;

// For readers with no game of their own, like a linked Discord channel. Players never read these,
// since each game uses its own language. Only a game-style code like de_DE reaches the resources,
// never a path. Missing lines fall back to English, then to the key.
public final class LostTalesLanguages {
    public static final String ENGLISH = "en_US";
    static final String FOLDER = "/assets/losttales/lang/";
    private static final String SUFFIX = ".lang";
    private static final Pattern CODE = Pattern.compile("[a-z]{2,3}_[A-Z0-9]{2,3}");
    static final int MAX_LANGUAGES = 64;
    static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
    private static final int SHOWN_LENGTH = 32;

    interface LangFiles {
        boolean has(String language);

        Map<String, String> read(String language) throws IOException;

        List<String> listed() throws IOException;
    }

    static final LangFiles MOD_FILES = new LangFiles() {
        @Override
        public boolean has(String language) {
            return LostTalesLanguages.class.getResource(FOLDER + language + SUFFIX) != null;
        }

        @Override
        public Map<String, String> read(String language) throws IOException {
            InputStream in = LostTalesLanguages.class.getResourceAsStream(
                    FOLDER + language + SUFFIX);
            if (in == null) {
                throw new IOException("no lang file " + language + SUFFIX);
            }
            return LostTalesLangFile.read(new Capped(in, MAX_FILE_BYTES));
        }

        @Override
        public List<String> listed() throws IOException {
            return filesBeside(LostTalesLanguages.class.getResource(
                    FOLDER + ENGLISH + SUFFIX));
        }
    };

    interface Warnings {
        void warn(String message);
    }

    private static final Warnings LOG = new Warnings() {
        @Override
        public void warn(String message) {
            LostTalesLog.warning("%s", message);
        }
    };

    private static final Map<String, LostTalesWords> HELD =
            new HashMap<String, LostTalesWords>();
    private static List<String> shipped;

    private LostTalesLanguages() {}

    public static String spelled(String typed) {
        String text = typed == null ? "" : typed.trim().replace('-', '_');
        int split = text.indexOf('_');
        if (split <= 0 || split != text.lastIndexOf('_')) {
            return "";
        }
        String code = text.substring(0, split).toLowerCase(Locale.ROOT) + "_"
                + text.substring(split + 1).toUpperCase(Locale.ROOT);
        return CODE.matcher(code).matches() ? code : "";
    }

    public static boolean has(String language) {
        return has(language, MOD_FILES);
    }

    static boolean has(String language, LangFiles files) {
        return language != null && CODE.matcher(language).matches()
                && files.has(language);
    }

    public static String find(String typed) {
        return find(typed, MOD_FILES);
    }

    static String find(String typed, LangFiles files) {
        String code = spelled(typed);
        return code.length() > 0 && has(code, files) ? code : "";
    }

    public static String resolve(String configured, String option) {
        return resolve(configured, option, MOD_FILES, LOG);
    }

    static String resolve(String configured, String option, LangFiles files,
                          Warnings warnings) {
        if (configured == null || configured.trim().length() == 0) {
            return ENGLISH;
        }
        String code = find(configured, files);
        if (code.length() > 0) {
            return code;
        }
        if (warnings != null) {
            warnings.warn(option + " is set to '" + shown(configured)
                    + "', but the mod has no lang file for that language, so " + ENGLISH
                    + " is used instead");
        }
        return ENGLISH;
    }

    public static LostTalesWords words(String language) {
        return words(language, MOD_FILES);
    }

    static synchronized LostTalesWords words(String language, LangFiles files) {
        if (language == null || ENGLISH.equals(language) || !has(language, files)) {
            return LostTalesLangFile.ENGLISH_WORDS;
        }
        LostTalesWords held = HELD.get(language);
        if (held != null) {
            return held;
        }
        Map<String, String> lines;
        try {
            lines = files.read(language);
        } catch (IOException unreadable) {
            LostTalesLog.warning("Could not read the lang file %s%s (%s), using English instead",
                    language, SUFFIX, unreadable);
            lines = Collections.emptyMap();
        }
        LostTalesWords words = new Over(lines);
        if (HELD.size() < MAX_LANGUAGES) {
            HELD.put(language, words);
        }
        return words;
    }

    public static synchronized List<String> shipped() {
        if (shipped == null) {
            shipped = shipped(MOD_FILES);
        }
        return shipped;
    }

    static List<String> shipped(LangFiles files) {
        Set<String> found = new TreeSet<String>();
        try {
            for (String name : files.listed()) {
                String code = spelled(name);
                if (code.equals(name) && found.size() < MAX_LANGUAGES
                        && has(code, files)) {
                    found.add(code);
                }
            }
        } catch (IOException unlisted) {
            LostTalesLog.warning("Could not list the mod's lang files (%s), only %s is offered",
                    unlisted, ENGLISH);
        } catch (RuntimeException unlisted) {
            LostTalesLog.warning("Could not list the mod's lang files (%s), only %s is offered",
                    unlisted, ENGLISH);
        }
        Set<String> ordered = new LinkedHashSet<String>();
        ordered.add(ENGLISH);
        ordered.addAll(found);
        List<String> listed = new ArrayList<String>(ordered);
        return Collections.unmodifiableList(listed.size() > MAX_LANGUAGES
                ? listed.subList(0, MAX_LANGUAGES) : listed);
    }

    private static List<String> filesBeside(URL english) throws IOException {
        List<String> names = new ArrayList<String>();
        if (english == null) {
            return names;
        }
        if ("jar".equals(english.getProtocol())) {
            URLConnection connection = english.openConnection();
            if (!(connection instanceof JarURLConnection)) {
                return names;
            }
            connection.setUseCaches(false);
            JarFile jar = ((JarURLConnection)connection).getJarFile();
            try {
                String folder = FOLDER.substring(1);
                Enumeration<JarEntry> entries = jar.entries();
                while (entries.hasMoreElements()) {
                    String name = entries.nextElement().getName();
                    if (name.startsWith(folder) && name.endsWith(SUFFIX)
                            && name.indexOf('/', folder.length()) < 0) {
                        names.add(name.substring(folder.length(),
                                name.length() - SUFFIX.length()));
                    }
                }
            } finally {
                jar.close();
            }
        } else if ("file".equals(english.getProtocol())) {
            File[] files;
            try {
                files = new File(english.toURI()).getParentFile().listFiles();
            } catch (URISyntaxException unreadable) {
                throw new IOException(unreadable);
            }
            for (File file : files == null ? new File[0] : files) {
                String name = file.getName();
                if (file.isFile() && name.endsWith(SUFFIX)) {
                    names.add(name.substring(0, name.length() - SUFFIX.length()));
                }
            }
        }
        return names;
    }

    private static String shown(String configured) {
        String text = configured.trim();
        StringBuilder shown = new StringBuilder(Math.min(text.length(), SHOWN_LENGTH));
        for (int index = 0; index < text.length() && index < SHOWN_LENGTH; index++) {
            char character = text.charAt(index);
            shown.append(character < ' ' || character == 127 || character == '§'
                    ? '?' : character);
        }
        return text.length() > SHOWN_LENGTH ? shown.append("...").toString()
                : shown.toString();
    }

    static synchronized void forget() {
        HELD.clear();
        shipped = null;
    }

    private static final class Over implements LostTalesWords {
        private final Map<String, String> lines;

        Over(Map<String, String> lines) {
            this.lines = lines;
        }

        @Override
        public String format(String key, Object... arguments) {
            String line = this.lines.get(key);
            if (line == null) {
                line = LostTalesLangFile.english().get(key);
            }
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
    }

    private static final class Capped extends FilterInputStream {
        private long left;

        Capped(InputStream in, long most) {
            super(in);
            this.left = most;
        }

        @Override
        public int read() throws IOException {
            int read = super.read();
            if (read >= 0) {
                spend(1);
            }
            return read;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int read = super.read(buffer, offset, length);
            if (read > 0) {
                spend(read);
            }
            return read;
        }

        private void spend(int bytes) throws IOException {
            this.left -= bytes;
            if (this.left < 0L) {
                throw new IOException("the lang file is longer than "
                        + MAX_FILE_BYTES + " bytes");
            }
        }
    }
}
