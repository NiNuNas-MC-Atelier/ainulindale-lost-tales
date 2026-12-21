package com.ninuna.losttales.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class LostTalesTextFiles {
    public static final int MAX_LINE_CHARACTERS = 16384;
    public static final int MAX_FILE_CHARACTERS = 1024 * 1024;
    private static final Charset UTF_8 = Charset.forName("UTF-8");
    // Only keeps the log quiet, so it lasts as long as the game.
    private static final Set<String> FAILING = new HashSet<String>();

    private LostTalesTextFiles() {}

    public static List<String> readLines(File file, int maxLines) {
        if (file == null || !file.isFile()) {
            return null;
        }
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(file), UTF_8));
            return linesOf(reader, maxLines);
        } catch (IOException unreadable) {
            return null;
        } finally {
            LostTalesCloseables.closeQuietly(reader);
        }
    }

    static List<String> linesOf(Reader reader, int maxLines) throws IOException {
        List<String> lines = new ArrayList<String>();
        StringBuilder line = new StringBuilder();
        boolean tooLong = false;
        boolean afterReturn = false;
        long read = 0L;
        int next;
        while (lines.size() < maxLines && read < MAX_FILE_CHARACTERS
                && (next = reader.read()) >= 0) {
            read++;
            char letter = (char)next;
            if (letter == '\n' && afterReturn) {
                afterReturn = false;
                continue;
            }
            afterReturn = letter == '\r';
            if (letter == '\n' || letter == '\r') {
                if (!tooLong) {
                    lines.add(line.toString());
                }
                line.setLength(0);
                tooLong = false;
            } else if (!tooLong) {
                if (line.length() < MAX_LINE_CHARACTERS) {
                    line.append(letter);
                } else {
                    tooLong = true;
                    line.setLength(0);
                }
            }
        }
        if (lines.size() < maxLines && read < MAX_FILE_CHARACTERS
                && !tooLong && line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }

    public static boolean writeLines(File file, Iterable<String> lines) {
        if (file == null) {
            return false;
        }
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            writeFailed(file, "its folder could not be created");
            return false;
        }
        Writer writer = null;
        try {
            writer = new OutputStreamWriter(
                    new FileOutputStream(file), UTF_8);
            for (String line : lines) {
                writer.write(line == null ? ""
                        : line.replace('\n', ' ').replace('\r', ' '));
                writer.write('\n');
            }
            writer.close();
        } catch (IOException unwritable) {
            writeFailed(file, unwritable.toString());
            return false;
        } finally {
            LostTalesCloseables.closeQuietly(writer);
        }
        writeSucceeded(file);
        return true;
    }

    public static synchronized boolean writeFailed(File file, String reason) {
        if (file == null || !FAILING.add(file.getAbsolutePath())) {
            return false;
        }
        LostTalesLog.warning("Could not write %s (%s). Check that the file and its folder can"
                + " be written. This is not logged again until a write works.",
                file.getAbsolutePath(),
                reason);
        return true;
    }

    public static synchronized void writeSucceeded(File file) {
        if (file != null) {
            FAILING.remove(file.getAbsolutePath());
        }
    }
}
