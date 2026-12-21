package com.ninuna.losttales.fellowship.model;

public final class FellowshipIcon {
    public static final int MAX_ITEM_NAME_LENGTH = 128;
    public static final int MAX_DAMAGE = Short.MAX_VALUE;

    private final String itemName;
    private final int damage;

    public FellowshipIcon(String itemName, int damage) {
        if (!isWellFormed(itemName, damage)) {
            throw new IllegalArgumentException("fellowship icon is not well formed");
        }
        this.itemName = itemName;
        this.damage = damage;
    }

    public static boolean isWellFormed(String itemName, int damage) {
        if (itemName == null || itemName.length() == 0
                || itemName.length() > MAX_ITEM_NAME_LENGTH
                || damage < 0 || damage > MAX_DAMAGE) {
            return false;
        }
        for (int index = 0; index < itemName.length(); index++) {
            char letter = itemName.charAt(index);
            if (letter <= ' ' || letter > '~') {
                return false;
            }
        }
        return true;
    }

    public String getItemName() {
        return this.itemName;
    }

    public int getDamage() {
        return this.damage;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof FellowshipIcon)) {
            return false;
        }
        FellowshipIcon icon = (FellowshipIcon)other;
        return this.damage == icon.damage && this.itemName.equals(icon.itemName);
    }

    @Override
    public int hashCode() {
        return this.itemName.hashCode() * 31 + this.damage;
    }
}
