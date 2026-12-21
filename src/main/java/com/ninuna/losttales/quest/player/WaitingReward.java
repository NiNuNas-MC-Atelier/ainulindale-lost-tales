package com.ninuna.losttales.quest.player;

import com.ninuna.losttales.quest.LostTalesQuestIds;

public final class WaitingReward {
    public static final int MAX_META = Short.MAX_VALUE;

    private final boolean starter;
    private final String id;
    private final int meta;
    private final int count;
    private final String relic;

    private WaitingReward(boolean starter, String id, int meta, int count, String relic) {
        this.starter = starter;
        this.id = id == null ? "" : id;
        this.meta = meta;
        this.count = count;
        this.relic = relic == null ? "" : relic;
    }

    public static WaitingReward item(String itemId, int meta, int count) {
        return new WaitingReward(false, itemId, meta, count, "");
    }

    public static WaitingReward relic(String itemId, String relicId, int count) {
        return new WaitingReward(false, itemId, 0, count, relicId);
    }

    public static WaitingReward starter(String questId, int count) {
        return new WaitingReward(true, questId, 0, count, "");
    }

    public String getRelic() {
        return this.relic;
    }

    public boolean isStarter() {
        return this.starter;
    }

    public String getId() {
        return this.id;
    }

    public int getMeta() {
        return this.meta;
    }

    public int getCount() {
        return this.count;
    }

    public WaitingReward withCount(int count) {
        return new WaitingReward(this.starter, this.id, this.meta, count, this.relic);
    }

    public boolean isSameKind(WaitingReward other) {
        return other != null && other.starter == this.starter
                && other.meta == this.meta && other.id.equals(this.id)
                && other.relic.equals(this.relic);
    }

    public boolean isValid() {
        return LostTalesQuestIds.fits(this.id)
                && this.meta >= 0 && this.meta <= MAX_META
                && (!this.starter || this.meta == 0 && this.relic.length() == 0)
                && (this.relic.length() == 0 || LostTalesQuestIds.fits(this.relic))
                && this.count >= 1 && this.count <= WaitingRewards.MAX_COUNT;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof WaitingReward)) {
            return false;
        }
        WaitingReward that = (WaitingReward) other;
        return isSameKind(that) && that.count == this.count;
    }

    @Override
    public int hashCode() {
        return (((this.id.hashCode() * 31 + this.meta) * 31 + this.count) * 31
                + this.relic.hashCode()) * 2 + (this.starter ? 1 : 0);
    }

    @Override
    public String toString() {
        return (this.starter ? "starter:" : "") + this.id
                + (this.meta != 0 ? "@" + this.meta : "")
                + (this.relic.length() > 0 ? "#" + this.relic : "") + "*" + this.count;
    }
}
