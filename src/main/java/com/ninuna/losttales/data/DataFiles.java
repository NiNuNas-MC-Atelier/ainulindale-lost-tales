package com.ninuna.losttales.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.ninuna.losttales.util.LostTalesCloseables;
import java.io.File;
import java.io.FileInputStream;
import java.io.FilterReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class DataFiles {
    public static final int MAX_FILES = 256;
    public static final long MAX_FILE_BYTES = 64L * 1024L;
    public static final long MAX_BUNDLED_FILE_BYTES = 1024L * 1024L;

    private DataFiles() {}

    public interface Source {
        Reader open(String path) throws IOException;
    }

    public interface Kind<T> {
        T parse(Reader reader, String file, List<String> said);

        String idOf(T value);

        List<String> warnings(T value);
    }

    public static final class Result<T> {
        public final List<T> values;
        public final List<String> problems;

        public Result(List<T> values, List<String> problems) {
            this.values = Collections.unmodifiableList(new ArrayList<T>(values));
            this.problems = Collections.unmodifiableList(new ArrayList<String>(problems));
        }
    }

    public static <T> Result<T> readBundled(Source source, String indexFile,
                                            String listKey, Kind<T> kind) {
        List<String> problems = new ArrayList<String>();
        Map<String, T> byId = new LinkedHashMap<String, T>();
        for (String file : index(source, indexFile, listKey, problems)) {
            if (!staysInAssets(file)) {
                problems.add(indexFile + " names " + file
                        + ", which is outside the mod's assets, skipped");
                continue;
            }
            Reader reader = null;
            try {
                reader = bounded(source.open(file), MAX_BUNDLED_FILE_BYTES);
                if (reader == null) {
                    problems.add(file + " is in the index but missing");
                    continue;
                }
                accept(kind, reader, file, byId, problems);
            } catch (IOException unreadable) {
                problems.add(file + " cannot be read: " + unreadable.getMessage());
            } catch (RuntimeException malformed) {
                problems.add(file + " cannot be read: " + malformed.getMessage());
            } finally {
                LostTalesCloseables.closeQuietly(reader);
            }
        }
        return new Result<T>(new ArrayList<T>(byId.values()), problems);
    }

    public static <T> Result<T> readFolder(File folder, Kind<T> kind) {
        List<String> problems = new ArrayList<String>();
        Map<String, T> byId = new LinkedHashMap<String, T>();
        if (folder == null) {
            return new Result<T>(new ArrayList<T>(), problems);
        }
        if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory()) {
            problems.add("cannot create the folder " + folder.getPath());
            return new Result<T>(new ArrayList<T>(), problems);
        }
        File[] candidates = folder.listFiles();
        if (candidates == null) {
            problems.add("cannot list the folder " + folder.getPath());
            return new Result<T>(new ArrayList<T>(), problems);
        }
        List<File> files = new ArrayList<File>();
        for (File candidate : candidates) {
            if (candidate != null && candidate.isFile() && candidate.getName()
                    .toLowerCase(Locale.ROOT).endsWith(".json")) {
                files.add(candidate);
            }
        }
        Collections.sort(files, new Comparator<File>() {
            @Override
            public int compare(File left, File right) {
                return left.getName().compareToIgnoreCase(right.getName());
            }
        });
        if (files.size() > MAX_FILES) {
            problems.add("the folder has " + files.size() + " files, only the first "
                    + MAX_FILES + " by name are read");
            files = new ArrayList<File>(files.subList(0, MAX_FILES));
        }
        for (File file : files) {
            String name = file.getName();
            if (!isDirectChild(folder, file)) {
                problems.add(name + " is outside the folder");
                continue;
            }
            if (file.length() > MAX_FILE_BYTES) {
                problems.add(name + " is larger than " + MAX_FILE_BYTES + " bytes");
                continue;
            }
            Reader reader = null;
            try {
                // Bounded while reading too, since the file may grow after its size was checked.
                reader = bounded(new InputStreamReader(new FileInputStream(file),
                        StandardCharsets.UTF_8), MAX_FILE_BYTES);
                accept(kind, reader, name, byId, problems);
            } catch (IOException unreadable) {
                problems.add(name + " cannot be read: " + unreadable.getMessage());
            } catch (RuntimeException malformed) {
                problems.add(name + " cannot be read: " + malformed.getMessage());
            } finally {
                LostTalesCloseables.closeQuietly(reader);
            }
        }
        return new Result<T>(new ArrayList<T>(byId.values()), problems);
    }

    public static <T> List<T> merge(List<T> bundled, List<T> server, Kind<T> kind) {
        Map<String, T> byId = new LinkedHashMap<String, T>();
        for (T value : bundled) {
            byId.put(kind.idOf(value), value);
        }
        for (T value : server) {
            byId.put(kind.idOf(value), value);
        }
        return new ArrayList<T>(byId.values());
    }

    private static <T> void accept(Kind<T> kind, Reader reader, String file,
                                   Map<String, T> byId, List<String> problems) {
        List<String> said = new ArrayList<String>();
        T value;
        try {
            value = kind.parse(reader, file, said);
        } catch (StackOverflowError tooDeep) {
            // Gson reads nested arrays by recursion, so a file with a few thousand brackets would
            // crash the start.
            problems.add(file + " is nested too deep to be read");
            return;
        }
        if (value == null) {
            problems.add(file + " is not a JSON object");
            return;
        }
        String id = kind.idOf(value);
        if (byId.containsKey(id)) {
            problems.add(file + ": the id " + id + " is already used by another file");
            return;
        }
        List<String> warnings = new ArrayList<String>(said);
        warnings.addAll(kind.warnings(value));
        if (!warnings.isEmpty()) {
            for (String warning : warnings) {
                problems.add(file + ": " + warning);
            }
            return;
        }
        byId.put(id, value);
    }

    private static List<String> index(Source source, String indexFile,
                                      String listKey, List<String> problems) {
        Reader reader = null;
        try {
            reader = bounded(source.open(indexFile), MAX_BUNDLED_FILE_BYTES);
            if (reader == null) {
                problems.add(indexFile + " is missing, so no bundled files are loaded");
                return Collections.emptyList();
            }
            JsonElement root = new JsonParser().parse(reader);
            JsonElement list = root != null && root.isJsonObject()
                    ? root.getAsJsonObject().get(listKey) : null;
            if (list == null || !list.isJsonArray()) {
                problems.add(indexFile + " has no \"" + listKey
                        + "\" list, so no bundled files are loaded");
                return Collections.emptyList();
            }
            List<String> files = new ArrayList<String>();
            JsonArray array = list.getAsJsonArray();
            for (JsonElement entry : array) {
                String file = entry != null && entry.isJsonPrimitive()
                        && entry.getAsJsonPrimitive().isString()
                        ? entry.getAsString().trim() : "";
                if (file.length() == 0) {
                    problems.add(indexFile + " names an empty file, so no bundled files are"
                            + " loaded");
                    return Collections.emptyList();
                }
                files.add(file);
            }
            if (files.size() > MAX_FILES) {
                problems.add(indexFile + " names " + files.size() + " files, only the first "
                        + MAX_FILES + " are read");
                files = new ArrayList<String>(files.subList(0, MAX_FILES));
            }
            return files;
        } catch (IOException unreadable) {
            problems.add(indexFile + " cannot be read, so no bundled files are loaded: "
                    + unreadable.getMessage());
        } catch (RuntimeException malformed) {
            problems.add(indexFile + " cannot be read, so no bundled files are loaded: "
                    + malformed.getMessage());
        } finally {
            LostTalesCloseables.closeQuietly(reader);
        }
        return Collections.emptyList();
    }

    static boolean staysInAssets(String path) {
        if (path == null || path.startsWith("/") || path.startsWith("\\")) {
            return false;
        }
        String steps = "/" + path.replace('\\', '/') + "/";
        return !steps.contains("/../");
    }

    static Reader bounded(Reader reader, long limit) {
        return reader == null ? null : new BoundedReader(reader, limit);
    }

    static final class BoundedReader extends FilterReader {
        private final long limit;
        private long count;

        BoundedReader(Reader reader, long limit) {
            super(reader);
            this.limit = limit;
        }

        @Override
        public int read() throws IOException {
            int character = super.read();
            if (character >= 0) {
                counted(1L);
            }
            return character;
        }

        @Override
        public int read(char[] buffer, int offset, int length) throws IOException {
            int read = super.read(buffer, offset, length);
            if (read > 0) {
                counted(read);
            }
            return read;
        }

        @Override
        public long skip(long characters) throws IOException {
            long skipped = super.skip(characters);
            if (skipped > 0L) {
                counted(skipped);
            }
            return skipped;
        }

        private void counted(long characters) throws IOException {
            this.count += characters;
            if (this.count > this.limit) {
                throw new IOException("it is longer than " + this.limit + " characters");
            }
        }
    }

    private static boolean isDirectChild(File folder, File file) {
        try {
            return folder.getCanonicalFile().equals(file.getCanonicalFile().getParentFile());
        } catch (IOException unknowable) {
            return false;
        }
    }
}
