package com.ninuna.losttales.armour;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class WeightFile {
    private final String id;
    private final Map<String, ArmourWeight> materials;
    private final Map<String, ArmourWeight> items;

    public WeightFile(String id, Map<String, ArmourWeight> materials,
                      Map<String, ArmourWeight> items) {
        this.id = id == null ? "" : id;
        this.materials = Collections.unmodifiableMap(materials == null
                ? new LinkedHashMap<String, ArmourWeight>()
                : new LinkedHashMap<String, ArmourWeight>(materials));
        this.items = Collections.unmodifiableMap(items == null
                ? new LinkedHashMap<String, ArmourWeight>()
                : new LinkedHashMap<String, ArmourWeight>(items));
    }

    public String getId() {
        return this.id;
    }

    public Map<String, ArmourWeight> getMaterials() {
        return this.materials;
    }

    public Map<String, ArmourWeight> getItems() {
        return this.items;
    }
}
