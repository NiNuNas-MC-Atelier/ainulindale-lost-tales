package com.ninuna.losttales.client.window;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ninuna.losttales.data.JsonReading;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// {"view": "quest_journal", "locked": true, "place": "middle", "stage": false, "pages": ["journal", "map"]}
// view is a view id or custom. pages are page ids, set:<name> or category. place is middle or a
// screen part like left_third.
// stage turns the camera to face the character.
final class ViewFile {
    static final String CUSTOM = "custom";
    static final String CATEGORY = "category";
    static final String SET_PREFIX = "set:";
    static final int MAX_PAGES = 32;
    static final String MIDDLE = "middle";

    static final Set<String> KEYS = JsonReading.keys("view", "pages", "locked",
            "place", "stage");

    enum Kind {
        PAGE, SET, CATEGORY
    }

    static final class Entry {
        final Kind kind;
        final String name;

        Entry(Kind kind, String name) {
            this.kind = kind;
            this.name = name == null ? "" : name;
        }

        static Entry page(String id) {
            return new Entry(Kind.PAGE, id);
        }

        static Entry set(String name) {
            return new Entry(Kind.SET, name);
        }

        static Entry category() {
            return new Entry(Kind.CATEGORY, "");
        }

        String written() {
            switch (this.kind) {
                case SET:
                    return SET_PREFIX + this.name;
                case CATEGORY:
                    return CATEGORY;
                default:
                    return this.name;
            }
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Entry)) {
                return false;
            }
            Entry entry = (Entry)other;
            return this.kind == entry.kind && this.name.equals(entry.name);
        }

        @Override
        public int hashCode() {
            return this.kind.hashCode() * 31 + this.name.hashCode();
        }

        @Override
        public String toString() {
            return written();
        }
    }

    interface Known {
        boolean isPage(String id);

        boolean opensByGame(String id);

        boolean isSet(String name);
    }

    final String view;
    final List<Entry> pages;
    final boolean locked;
    final String place;
    final boolean stage;

    ViewFile(String view, List<Entry> pages, boolean locked, String place,
             boolean stage) {
        this.view = view == null ? "" : view;
        this.pages = Collections.unmodifiableList(new ArrayList<Entry>(
                pages == null ? Collections.<Entry>emptyList() : pages));
        this.locked = locked;
        this.place = place == null ? "" : place;
        this.stage = stage;
    }

    Window.ScreenFill fill() {
        Window.ScreenFill part = Window.ScreenFill.part(this.place);
        return part == null ? Window.ScreenFill.NONE : part;
    }

    PageCategory category() {
        for (PageCategory category : PageCategory.values()) {
            if (category.id().equals(this.view)) {
                return category;
            }
        }
        return null;
    }

    boolean isCustom() {
        return CUSTOM.equals(this.view);
    }

    static ViewFile parse(Reader reader, String file, List<String> said) {
        if (reader == null) {
            return null;
        }
        JsonElement root = new JsonParser().parse(reader);
        if (root == null || !root.isJsonObject()) {
            return null;
        }
        JsonObject object = root.getAsJsonObject();
        JsonReading where = new JsonReading(said, file);
        where.unknownKeys(object, KEYS);
        String view = where.string(object, "view", "");
        if (view.length() == 0) {
            where.say("has no view");
        }
        if (!object.has("locked")) {
            where.say("does not say whether the window is locked");
        }
        boolean locked = where.bool(object, "locked", false);
        String place = where.string(object, "place", "");
        if (place.length() == 0) {
            where.say("does not say where the window is");
        }
        if (!object.has("stage")) {
            where.say("does not say whether the view is a stage");
        }
        boolean stage = where.bool(object, "stage", false);
        if (!object.has("pages")) {
            where.say("has no 'pages'");
        }
        List<Entry> pages = new ArrayList<Entry>();
        for (String written : where.strings(object, "pages")) {
            pages.add(entryOf(written));
        }
        return new ViewFile(view, pages, locked, place, stage);
    }

    static Entry entryOf(String written) {
        String text = written == null ? "" : written;
        if (CATEGORY.equals(text)) {
            return Entry.category();
        }
        if (text.startsWith(SET_PREFIX)) {
            return Entry.set(text.substring(SET_PREFIX.length()));
        }
        return Entry.page(text);
    }

    static List<String> warningsOf(ViewFile file, Known known) {
        List<String> warnings = new ArrayList<String>();
        PageCategory category = file.category();
        boolean custom = file.isCustom();
        if (file.view.length() > 0 && !custom
                && (category == null || !category.isView())) {
            warnings.add("names the view " + file.view + ", which is not a view. Use a category"
                    + " or " + CUSTOM);
        }
        if (file.place.length() > 0 && !MIDDLE.equals(file.place)
                && Window.ScreenFill.part(file.place) == null) {
            warnings.add("names the place " + file.place + ", which is not a place. Use "
                    + MIDDLE + " or a part of the"
                    + " screen, such as left_third");
        }
        if (file.pages.isEmpty()) {
            warnings.add("has no pages");
        }
        if (file.pages.size() > MAX_PAGES) {
            warnings.add("lists " + file.pages.size() + " pages, but a window opens with "
                    + MAX_PAGES + " at most");
        }
        Set<Entry> seen = new HashSet<Entry>();
        for (Entry entry : file.pages) {
            if (!seen.add(entry)) {
                warnings.add("lists " + entry.written() + " twice");
                continue;
            }
            switch (entry.kind) {
                case CATEGORY:
                    if (custom) {
                        warnings.add("lists " + CATEGORY + ", but a custom view"
                                + " has no category of its own");
                    }
                    break;
                case SET:
                    if (!known.isSet(entry.name)) {
                        warnings.add("lists the set " + entry.name
                                + ", which no system has");
                    }
                    break;
                default:
                    if (!known.isPage(entry.name)) {
                        warnings.add("lists the page " + entry.name
                                + ", which is not a page");
                    } else if (known.opensByGame(entry.name)) {
                        warnings.add("lists the page " + entry.name
                                + ", which only the game opens");
                    }
                    break;
            }
        }
        return warnings;
    }
}
