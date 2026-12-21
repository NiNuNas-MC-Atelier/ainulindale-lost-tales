package com.ninuna.losttales.character.kit;

public final class KitItem {
    private final String itemId;
    private final int count;
    private final int damage;
    private final String relic;

    public KitItem(String itemId, int count, int damage) {
        this(itemId, count, damage, "");
    }

    public KitItem(String itemId, int count, int damage, String relic) {
        this.itemId = itemId == null ? "" : itemId;
        this.count = count;
        this.damage = damage;
        this.relic = relic == null ? "" : relic;
    }

    public String getItemId() {
        return this.itemId;
    }

    public int getCount() {
        return this.count;
    }

    public int getDamage() {
        return this.damage;
    }

    public String getRelic() {
        return this.relic;
    }

    public boolean stacksWith(KitItem other) {
        return other != null && this.damage == other.damage
                && this.itemId.equals(other.itemId) && this.relic.equals(other.relic);
    }

    public KitItem withCount(int amount) {
        return new KitItem(this.itemId, amount, this.damage, this.relic);
    }

    @Override
    public String toString() {
        return this.itemId + "@" + this.damage + (this.relic.length() > 0 ? "#" + this.relic : "")
                + "*" + this.count;
    }
}
