package com.ninuna.losttales.character.state;

// Health needs its maximum first, so it's applied after the race attributes.
public enum CharacterStateApplyPhase {
    BEFORE_ATTRIBUTES,
    AFTER_ATTRIBUTES,
    COORDINATOR_ONLY
}
