package com.ninuna.losttales.block.vessel;

import java.util.ArrayList;
import java.util.List;

public final class VesselTooltip {
    public static final int COLUMNS = 4;
    public static final int MAX_ROWS = 3;
    public static final int MAX_SLOTS = COLUMNS * MAX_ROWS;
    public static final int MAX_LINES = 5;

    public interface Words {
        String item(String name, int count);

        String more(int count);
    }

    public static final class Entry {
        public final String name;
        public final int count;

        public Entry(String name, int count) {
            this.name = name == null ? "" : name;
            this.count = count;
        }
    }

    public static final class Grid {
        public final int slots;
        public final int columns;
        public final int rows;
        public final int size;
        public final int gap;
        public final int width;
        public final int height;

        Grid(int slots, int size, int gap) {
            this.slots = slots;
            this.columns = Math.min(slots, COLUMNS);
            this.rows = slots == 0 ? 0 : (slots + COLUMNS - 1) / COLUMNS;
            this.size = size;
            this.gap = gap;
            this.width = span(this.columns, size, gap);
            this.height = span(this.rows, size, gap);
        }

        public int slotX(int slot) {
            return slot % COLUMNS * (this.size + this.gap);
        }

        public int slotY(int slot) {
            return slot / COLUMNS * (this.size + this.gap);
        }

        private static int span(int count, int size, int gap) {
            return count <= 0 ? 0 : count * size + (count - 1) * gap;
        }
    }

    private VesselTooltip() {}

    public static int shownSlots(int capacity) {
        return Math.max(0, Math.min(capacity, MAX_SLOTS));
    }

    public static int hiddenItems(int[] counts, int shown) {
        int hidden = 0;
        if (counts == null) {
            return hidden;
        }
        for (int slot = Math.max(0, shown); slot < counts.length; slot++) {
            if (counts[slot] > 0) {
                hidden++;
            }
        }
        return hidden;
    }

    public static Grid grid(int slots, int size, int gap) {
        return new Grid(Math.max(0, Math.min(slots, MAX_SLOTS)),
                Math.max(0, size), Math.max(0, gap));
    }

    public static List<String> lines(List<Entry> entries, Words words) {
        List<String> lines = new ArrayList<String>();
        if (entries == null || words == null) {
            return lines;
        }
        int shown = entries.size() > MAX_LINES ? MAX_LINES - 1 : entries.size();
        for (int index = 0; index < shown; index++) {
            Entry entry = entries.get(index);
            lines.add(words.item(entry.name, Math.max(1, entry.count)));
        }
        if (shown < entries.size()) {
            lines.add(words.more(entries.size() - shown));
        }
        return lines;
    }
}
