package com.ninuna.losttales.armour;

import java.util.Locale;

public enum ArmourSlot {
    HELMET(3, 0),
    CHESTPLATE(2, 1),
    LEGGINGS(1, 2),
    BOOTS(0, 3);

    private final int inventoryIndex;
    private final int armourType;

    ArmourSlot(int inventoryIndex, int armourType) {
        this.inventoryIndex = inventoryIndex;
        this.armourType = armourType;
    }

    public int getInventoryIndex() {
        return this.inventoryIndex;
    }

    public int getArmourType() {
        return this.armourType;
    }

    public boolean isSmall() {
        return this == HELMET || this == BOOTS;
    }

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static ArmourSlot fromWord(String word) {
        if (word == null) {
            return null;
        }
        for (ArmourSlot slot : values()) {
            if (slot.word().equals(word)) {
                return slot;
            }
        }
        return null;
    }

    public static ArmourSlot ofInventoryIndex(int index) {
        for (ArmourSlot slot : values()) {
            if (slot.inventoryIndex == index) {
                return slot;
            }
        }
        return null;
    }

    public static ArmourSlot ofArmourType(int type) {
        for (ArmourSlot slot : values()) {
            if (slot.armourType == type) {
                return slot;
            }
        }
        return null;
    }
}
