package com.ninuna.losttales.client.motion;

import com.ninuna.losttales.client.window.PageSearch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class MotionLabList {
    enum Kind { FAMILY, MOTION }

    static final class Line {
        final Kind kind;
        final String family;
        final String id;

        private Line(Kind kind, String family, String id) {
            this.kind = kind;
            this.family = family;
            this.id = id;
        }

        boolean isMotion() {
            return this.kind == Kind.MOTION;
        }
    }

    interface Source {
        List<String> ids();

        String family(String id);

        String about(String id);
    }

    private MotionLabList() {}

    static List<Line> of(List<String> families, Source source, String query) {
        List<Line> lines = new ArrayList<Line>();
        if (families == null || source == null) {
            return lines;
        }
        PageSearch search = PageSearch.of(query);
        List<String> ids = source.ids();
        for (String family : families) {
            boolean headed = false;
            for (String id : ids) {
                if (!family.equals(source.family(id))
                        || !search.matches(id, source.about(id))) {
                    continue;
                }
                if (!headed) {
                    lines.add(new Line(Kind.FAMILY, family, ""));
                    headed = true;
                }
                lines.add(new Line(Kind.MOTION, family, id));
            }
        }
        return lines;
    }

    static List<String> motions(List<Line> lines) {
        if (lines == null || lines.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<String>();
        for (Line line : lines) {
            if (line.isMotion()) {
                ids.add(line.id);
            }
        }
        return ids;
    }

    static boolean holds(List<Line> lines, String id) {
        return id != null && motions(lines).contains(id);
    }

    static String step(List<Line> lines, String from, int step) {
        List<String> ids = motions(lines);
        if (ids.isEmpty()) {
            return null;
        }
        int at = ids.indexOf(from);
        if (at < 0) {
            return ids.get(0);
        }
        return ids.get(Math.max(0, Math.min(ids.size() - 1, at + step)));
    }

    static String shortName(String id) {
        if (id == null) {
            return "";
        }
        int dot = id.indexOf('.');
        return dot < 0 || dot == id.length() - 1 ? id : id.substring(dot + 1);
    }
}
