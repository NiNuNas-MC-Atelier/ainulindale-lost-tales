package com.ninuna.losttales.progression;

// Like Skyrim's character level. Every skill level reached adds its number to progress, and the
// next level needs base + step * level. No cap. A race's starting skill levels add nothing.
public final class CharacterLevelRule {
    public static final int MAX_LEVEL = 10000;

    private final int base;
    private final int step;

    public CharacterLevelRule(int base, int step) {
        if (base < 1 || step < 0) {
            throw new IllegalArgumentException("a character level needs a"
                    + " base of at least 1 and a step of 0 or more");
        }
        this.base = base;
        this.step = step;
    }

    public long needed(int level) {
        return (long) this.base + (long) this.step * (long) Math.max(1, level);
    }

    public Standing add(int level, long into, long amount) {
        int at = Math.max(1, Math.min(MAX_LEVEL, level));
        long held = Math.max(0L, into) + Math.max(0L, amount);
        while (at < MAX_LEVEL && held >= needed(at)) {
            held -= needed(at);
            at++;
        }
        return new Standing(at, at >= MAX_LEVEL ? 0L : held);
    }

    public static long progressFor(int skillLevel) {
        return Math.max(0, skillLevel);
    }

    public static final class Standing {
        public final int level;
        public final long into;

        public Standing(int level, long into) {
            this.level = level;
            this.into = into;
        }
    }
}
