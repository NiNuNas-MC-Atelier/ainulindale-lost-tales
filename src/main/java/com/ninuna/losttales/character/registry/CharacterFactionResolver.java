package com.ninuna.losttales.character.registry;

public interface CharacterFactionResolver {

    boolean isAvailable();

    CharacterFactionDefinition resolve(String factionId);

    String resolveStartingWaypointId(String factionId, String waypointId,
                                     boolean allowAnyRegion);
}
