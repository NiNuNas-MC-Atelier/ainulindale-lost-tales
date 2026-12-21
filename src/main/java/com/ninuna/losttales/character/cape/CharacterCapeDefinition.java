package com.ninuna.losttales.character.cape;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

// If no races or factions are listed, every character can wear it. A bundled cape's lang keys are
// gui.losttales.character.cape.<path>.
public final class CharacterCapeDefinition {

    private final String id;
    private final String name;
    private final String picture;
    private final Set<String> races;
    private final Set<String> factions;

    public CharacterCapeDefinition(String id, String name, String picture,
                                   Set<String> races, Set<String> factions) {
        this.id = id == null ? "" : id;
        this.name = name == null ? "" : name;
        this.picture = picture == null ? "" : picture;
        this.races = races == null ? Collections.<String>emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<String>(races));
        this.factions = factions == null ? Collections.<String>emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<String>(factions));
    }

    public String getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public String getTranslationKey() {
        int colon = this.id.indexOf(':');
        return "gui.losttales.character.cape." + (colon < 0 ? this.id : this.id.substring(colon + 1));
    }

    public String getPicture() {
        return this.picture;
    }

    public Set<String> getRaces() {
        return this.races;
    }

    public Set<String> getFactions() {
        return this.factions;
    }

    public boolean mayWear(String raceId, String factionId) {
        return (this.races.isEmpty() || this.races.contains(raceId))
                && (this.factions.isEmpty() || this.factions.contains(factionId));
    }
}
