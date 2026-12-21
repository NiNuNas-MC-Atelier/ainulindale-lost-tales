package com.ninuna.losttales.character.kit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class StartingKit {
    private final String id;
    private final String raceId;
    private final String factionId;
    private final List<KitItem> items;

    public StartingKit(String id, String raceId, String factionId, List<KitItem> items) {
        this.id = id == null ? "" : id;
        this.raceId = raceId == null ? "" : raceId;
        this.factionId = factionId == null ? "" : factionId;
        this.items = Collections.unmodifiableList(items == null
                ? new ArrayList<KitItem>() : new ArrayList<KitItem>(items));
    }

    public String getId() {
        return this.id;
    }

    public String getRaceId() {
        return this.raceId;
    }

    public String getFactionId() {
        return this.factionId;
    }

    public List<KitItem> getItems() {
        return this.items;
    }

    public boolean fits(String raceId, String factionId) {
        if (this.raceId.length() == 0 && this.factionId.length() == 0) {
            return false;
        }
        return (this.raceId.length() == 0 || this.raceId.equals(raceId))
                && (this.factionId.length() == 0 || this.factionId.equals(factionId));
    }
}
