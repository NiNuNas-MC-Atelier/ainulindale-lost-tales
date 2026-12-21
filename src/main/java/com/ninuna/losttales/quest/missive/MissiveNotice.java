package com.ninuna.losttales.quest.missive;

public final class MissiveNotice {
    public static final long STAYS_UP = -1L;

    private final int slot;
    private final long ticksLeft;
    private final LostTalesMissiveData missive;
    private final String worldQuestId;

    public MissiveNotice(int slot, long ticksLeft,
                         LostTalesMissiveData missive) {
        this.slot = slot;
        this.ticksLeft = ticksLeft < 0L ? STAYS_UP : ticksLeft;
        this.missive = missive != null && missive.isValid() ? missive : null;
        this.worldQuestId = "";
    }

    private MissiveNotice(int slot, long ticksLeft, String worldQuestId) {
        this.slot = slot;
        this.ticksLeft = ticksLeft < 0L ? STAYS_UP : ticksLeft;
        this.missive = null;
        this.worldQuestId = worldQuestId == null ? "" : worldQuestId;
    }

    public static long ticksLeft(long postedAt, long expiration,
                                 long worldTime) {
        if (expiration <= 0L || postedAt <= 0L || worldTime < postedAt) {
            return STAYS_UP;
        }
        long stood = worldTime - postedAt;
        return stood >= expiration ? 0L : expiration - stood;
    }

    public static boolean isPast(long postedAt, long expiration,
                                 long worldTime) {
        return ticksLeft(postedAt, expiration, worldTime) == 0L;
    }

    public static MissiveNotice world(int slot, long ticksLeft, String questId) {
        return new MissiveNotice(slot, ticksLeft, questId);
    }

    public boolean isWorld() {
        return this.worldQuestId.length() > 0;
    }

    public int getSlot() {
        return this.slot;
    }

    public long getTicksLeft() {
        return this.ticksLeft;
    }

    public boolean staysUp() {
        return this.ticksLeft < 0L;
    }

    public LostTalesMissiveData getMissive() {
        return this.missive;
    }

    public boolean isReadable() {
        return this.missive != null;
    }

    public String getQuestId() {
        return isWorld() ? this.worldQuestId
                : this.missive == null ? "" : this.missive.getQuestId();
    }
}
