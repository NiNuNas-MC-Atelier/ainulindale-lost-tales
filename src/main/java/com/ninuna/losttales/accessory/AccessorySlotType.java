package com.ninuna.losttales.accessory;

import java.util.Locale;

public enum AccessorySlotType {
    RING;

    public String getName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static AccessorySlotType byName(String name) {
        for (AccessorySlotType slot : values()) {
            if (slot.getName().equals(name)) {
                return slot;
            }
        }
        return null;
    }
}
