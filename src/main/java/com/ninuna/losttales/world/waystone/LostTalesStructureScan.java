package com.ninuna.losttales.world.waystone;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// One line per block, x.y.z."block".meta, from the scan's origin, vanilla blocks without
// minecraft:. A waystone house only takes plain blocks. LOTR's aliases (#alias#, ~alias~), fill
// down (v) and lowest ground (_) lines are reported.
public final class LostTalesStructureScan {
    public static final int MAX_CHARACTERS = 128 * 1024;
    public static final int MAX_BLOCKS = 6144;
    private static final Pattern STEP = Pattern.compile(
            "(-?\\d{1,4})\\.(-?\\d{1,4})([v_]?)\\.(-?\\d{1,4})\\.\"([^\"]+)\"\\.(\\d{1,2})");

    private LostTalesStructureScan() {}

    public static final class Block {
        public final int x;
        public final int y;
        public final int z;
        public final String name;
        public final int metadata;

        public Block(int x, int y, int z, String name, int metadata) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.name = name;
            this.metadata = metadata;
        }
    }

    public static List<Block> read(Reader reader, String place, List<String> said) {
        List<Block> blocks = new ArrayList<Block>();
        if (reader == null) {
            said.add(place + " cannot be read");
            return blocks;
        }
        BufferedReader lines = new BufferedReader(reader);
        int characters = 0;
        int number = 0;
        try {
            String line;
            while ((line = lines.readLine()) != null) {
                number++;
                characters += line.length() + 1;
                if (characters > MAX_CHARACTERS) {
                    said.add(place + " is longer than " + MAX_CHARACTERS + " characters");
                    return Collections.emptyList();
                }
                String text = line.trim();
                if (text.length() == 0) {
                    continue;
                }
                if (text.startsWith("#") || text.startsWith("~")
                        || text.indexOf('#') >= 0 || text.indexOf('~') >= 0) {
                    said.add(place + " line " + number + " uses one of LOTR's block aliases,"
                            + " which a waystone house cannot place. Scan plain blocks instead");
                    continue;
                }
                Matcher step = STEP.matcher(text);
                if (!step.matches()) {
                    said.add(place + " line " + number + " is not x.y.z.\"block\".meta");
                    continue;
                }
                if (step.group(3).length() > 0) {
                    said.add(place + " line " + number + " marks a block to fill down or to"
                            + " find the lowest ground, but the house's foundation already does"
                            + " that");
                    continue;
                }
                int metadata = Integer.parseInt(step.group(6));
                if (metadata > 15) {
                    said.add(place + " line " + number + " has metadata " + metadata
                            + ", but it must be 0 to 15");
                    continue;
                }
                if (blocks.size() >= MAX_BLOCKS) {
                    said.add(place + " places more than " + MAX_BLOCKS + " blocks");
                    return Collections.emptyList();
                }
                blocks.add(new Block(Integer.parseInt(step.group(1)),
                        Integer.parseInt(step.group(2)), Integer.parseInt(step.group(4)),
                        step.group(5), metadata));
            }
        } catch (IOException unreadable) {
            said.add(place + " cannot be read: " + unreadable.getMessage());
        }
        return blocks;
    }
}
