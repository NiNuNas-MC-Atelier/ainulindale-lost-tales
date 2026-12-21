package com.ninuna.losttales.accessory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AccessoryCatalogue {
    public static final int MAX_ACCESSORIES = 128;
    public static final AccessoryCatalogue EMPTY =
            new AccessoryCatalogue(new ArrayList<AccessoryDefinition>());

    private final List<AccessoryDefinition> definitions;
    private final Map<String, AccessoryDefinition> byId =
            new HashMap<String, AccessoryDefinition>();
    private final Map<String, AccessoryDefinition> byItem =
            new HashMap<String, AccessoryDefinition>();

    private AccessoryCatalogue(List<AccessoryDefinition> definitions) {
        this.definitions = Collections.unmodifiableList(
                new ArrayList<AccessoryDefinition>(definitions));
        for (AccessoryDefinition definition : this.definitions) {
            this.byId.put(definition.getId(), definition);
            this.byItem.put(key(definition.getSlotType(), definition.getItemId()), definition);
        }
    }

    public static AccessoryCatalogue of(List<AccessoryDefinition> definitions,
                                        List<String> problems) {
        List<AccessoryDefinition> kept = new ArrayList<AccessoryDefinition>();
        Map<String, String> ids = new HashMap<String, String>();
        Map<String, String> items = new HashMap<String, String>();
        if (definitions != null) {
            for (AccessoryDefinition definition : definitions) {
                String problem = null;
                String item = key(definition.getSlotType(), definition.getItemId());
                if (definition.getSlotType() == null) {
                    problem = "has no slot";
                } else if (ids.containsKey(definition.getId())) {
                    problem = "the id is already used by another accessory";
                } else if (items.containsKey(item)) {
                    problem = "uses the item " + definition.getItemId() + ", which the accessory "
                            + items.get(item) + " already uses";
                } else if (kept.size() >= MAX_ACCESSORIES) {
                    problem = "the catalogue is full (" + MAX_ACCESSORIES + " accessories)";
                }
                if (problem != null) {
                    if (problems != null) {
                        problems.add(definition.getId() + ": " + problem);
                    }
                    continue;
                }
                ids.put(definition.getId(), definition.getId());
                items.put(item, definition.getId());
                kept.add(definition);
            }
        }
        return new AccessoryCatalogue(kept);
    }

    public List<AccessoryDefinition> getDefinitions() {
        return this.definitions;
    }

    public AccessoryDefinition byId(String id) {
        return id == null ? null : this.byId.get(id);
    }

    public AccessoryDefinition find(AccessorySlotType slot, String itemId) {
        return slot == null || itemId == null ? null : this.byItem.get(key(slot, itemId));
    }

    private static String key(AccessorySlotType slot, String itemId) {
        return (slot == null ? "" : slot.getName()) + "|" + itemId;
    }
}
