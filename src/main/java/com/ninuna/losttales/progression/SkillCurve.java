package com.ninuna.losttales.progression;

public final class SkillCurve {
    public static final int FIRST_LEVEL = 1;
    public static final int TOP_LEVEL = 100;

    private final double first;
    private final double growth;

    public SkillCurve(double first, double growthPercent) {
        if (!(first > 0.0D) || Double.isInfinite(first)
                || !(growthPercent >= 0.0D) || Double.isInfinite(growthPercent)) {
            throw new IllegalArgumentException("a skill curve needs a first"
                    + " level above 0 and a growth of 0 or more");
        }
        this.first = first;
        this.growth = 1.0D + growthPercent / 100.0D;
    }

    public double needed(int level) {
        if (level < FIRST_LEVEL || level >= TOP_LEVEL) {
            return 0.0D;
        }
        return this.first * Math.pow(this.growth, level - 1);
    }

    public double total(int level) {
        double total = 0.0D;
        int top = Math.min(level, TOP_LEVEL);
        for (int step = FIRST_LEVEL; step < top; step++) {
            total += needed(step);
        }
        return total;
    }

    public Standing add(int level, double into, double amount) {
        int at = Math.max(FIRST_LEVEL, Math.min(TOP_LEVEL, level));
        double held = Math.max(0.0D, into) + Math.max(0.0D, amount);
        while (at < TOP_LEVEL && held >= needed(at)) {
            held -= needed(at);
            at++;
        }
        return new Standing(at, at >= TOP_LEVEL ? 0.0D : held);
    }

    public static final class Standing {
        public final int level;
        public final double into;

        public Standing(int level, double into) {
            this.level = level;
            this.into = into;
        }
    }
}
