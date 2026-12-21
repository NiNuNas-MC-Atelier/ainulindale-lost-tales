package com.ninuna.losttales.compat.lotr.structure;

import java.util.UUID;

// A ban on an account covers every character it plays, or it can be on one character alone.
public final class LotrStructureBan {
    public enum Kind {
        ACCOUNT("account"),
        CHARACTER("character");

        private final String id;

        Kind(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        public static Kind byId(String id) {
            for (Kind kind : values()) {
                if (kind.id.equals(id)) {
                    return kind;
                }
            }
            return null;
        }
    }

    public static final int MAX_NAME_LENGTH = 64;

    private final Kind kind;
    private final UUID subjectId;
    private final String name;
    private final String bannedBy;
    private final long bannedAtMillis;

    public LotrStructureBan(Kind kind, UUID subjectId, String name,
                            String bannedBy, long bannedAtMillis) {
        if (kind == null || subjectId == null) {
            throw new IllegalArgumentException("a ban needs a target");
        }
        if (bannedAtMillis < 0L) {
            throw new IllegalArgumentException("a ban's time cannot be before 1970");
        }
        this.kind = kind;
        this.subjectId = subjectId;
        this.name = cut(name);
        this.bannedBy = cut(bannedBy);
        this.bannedAtMillis = bannedAtMillis;
    }

    public Kind getKind() { return this.kind; }
    public UUID getSubjectId() { return this.subjectId; }
    public String getName() { return this.name; }
    public String getBannedBy() { return this.bannedBy; }
    public long getBannedAtMillis() { return this.bannedAtMillis; }

    private static String cut(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.length() > MAX_NAME_LENGTH
                ? trimmed.substring(0, MAX_NAME_LENGTH) : trimmed;
    }
}
