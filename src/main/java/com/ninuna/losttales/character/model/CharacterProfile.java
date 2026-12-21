package com.ninuna.losttales.character.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class CharacterProfile {
    public static final int MAX_FACT_LENGTH = 24;
    public static final int MAX_GLANCES = 5;
    public static final int MAX_GLANCE_TITLE_LENGTH = 24;
    public static final int MAX_GLANCE_LINE_LENGTH = 120;

    public enum Section {
        APPEARANCE("appearance", 512),
        PERSONALITY("personality", 512),
        HISTORY("history", 2048);

        private final String id;
        private final int maxLength;

        Section(String id, int maxLength) {
            this.id = id;
            this.maxLength = maxLength;
        }

        public String getId() {
            return this.id;
        }

        public int getMaxLength() {
            return this.maxLength;
        }
    }

    public enum Fact {
        HEIGHT("height"),
        BUILD("build"),
        EYES("eyes"),
        HAIR("hair"),
        BIRTHPLACE("birthplace"),
        HOME("home");

        private final String id;

        Fact(String id) {
            this.id = id;
        }

        public String getId() {
            return this.id;
        }
    }

    public static final class Glance {
        private final String emoji;
        private final String title;
        private final String line;

        public Glance(String emoji, String title, String line) {
            this.emoji = emoji == null ? "" : emoji;
            this.title = title == null ? "" : title;
            this.line = line == null ? "" : line;
        }

        public String getEmoji() {
            return this.emoji;
        }

        public String getTitle() {
            return this.title;
        }

        public String getLine() {
            return this.line;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Glance)) {
                return false;
            }
            Glance glance = (Glance)other;
            return this.emoji.equals(glance.emoji)
                    && this.title.equals(glance.title)
                    && this.line.equals(glance.line);
        }

        @Override
        public int hashCode() {
            return (this.emoji.hashCode() * 31 + this.title.hashCode()) * 31
                    + this.line.hashCode();
        }
    }

    public static final CharacterProfile EMPTY = new CharacterProfile(
            new String[Section.values().length],
            new String[Fact.values().length],
            Collections.<Glance>emptyList());

    private final String[] sections;
    private final String[] facts;
    private final List<Glance> glances;

    private CharacterProfile(String[] sections, String[] facts,
                             List<Glance> glances) {
        this.sections = new String[Section.values().length];
        for (int index = 0; index < this.sections.length; index++) {
            this.sections[index] = sections[index] == null ? ""
                    : sections[index];
        }
        this.facts = new String[Fact.values().length];
        for (int index = 0; index < this.facts.length; index++) {
            this.facts[index] = facts[index] == null ? "" : facts[index];
        }
        List<Glance> kept = new ArrayList<Glance>();
        if (glances != null) {
            for (Glance glance : glances) {
                if (glance != null) {
                    kept.add(glance);
                }
            }
        }
        this.glances = Collections.unmodifiableList(kept);
    }

    public String section(Section section) {
        return this.sections[section.ordinal()];
    }

    public String fact(Fact fact) {
        return this.facts[fact.ordinal()];
    }

    public List<Glance> glances() {
        return this.glances;
    }

    public CharacterProfile withSection(Section section, String text) {
        String[] changed = this.sections.clone();
        changed[section.ordinal()] = text;
        return new CharacterProfile(changed, this.facts, this.glances);
    }

    public CharacterProfile withFact(Fact fact, String value) {
        String[] changed = this.facts.clone();
        changed[fact.ordinal()] = value;
        return new CharacterProfile(this.sections, changed, this.glances);
    }

    public CharacterProfile withGlances(List<Glance> glances) {
        return new CharacterProfile(this.sections, this.facts, glances);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof CharacterProfile)) {
            return false;
        }
        CharacterProfile profile = (CharacterProfile)other;
        return Arrays.equals(this.sections, profile.sections)
                && Arrays.equals(this.facts, profile.facts)
                && this.glances.equals(profile.glances);
    }

    @Override
    public int hashCode() {
        return (Arrays.hashCode(this.sections) * 31
                + Arrays.hashCode(this.facts)) * 31 + this.glances.hashCode();
    }
}
