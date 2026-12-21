package com.ninuna.losttales.accessory;

import java.util.ArrayList;
import java.util.List;

public enum AccessoryEffect {
    CONCEALMENT("losttales:concealment"),
    WRAITH_WORLD("losttales:wraith_world");

    private final String id;

    AccessoryEffect(String id) {
        this.id = id;
    }

    public String getId() {
        return this.id;
    }

    public static AccessoryEffect byId(String id) {
        for (AccessoryEffect effect : values()) {
            if (effect.id.equals(id)) {
                return effect;
            }
        }
        return null;
    }

    public static List<String> ids() {
        List<String> ids = new ArrayList<String>();
        for (AccessoryEffect effect : values()) {
            ids.add(effect.id);
        }
        return ids;
    }
}
