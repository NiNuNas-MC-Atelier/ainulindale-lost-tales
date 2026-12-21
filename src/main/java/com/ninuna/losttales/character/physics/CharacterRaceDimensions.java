package com.ninuna.losttales.character.physics;

import com.ninuna.losttales.character.registry.CharacterRaceDefinition;
import com.ninuna.losttales.character.registry.CharacterRaceGameplayProfile;
import com.ninuna.losttales.character.registry.CharacterRaceRegistry;
import com.ninuna.losttales.util.LostTalesIdentifiers;

// Heights here are measured from the bottom of the player's box, not eyeHeight values or world Y.
public final class CharacterRaceDimensions {

    private static final float MINIMUM_PHYSICAL_SIZE = 0.1F;

    private final String raceId;
    private final float width;
    private final float height;
    private final float standingEyeHeight;
    private final float sneakingEyeHeight;

    private CharacterRaceDimensions(
            String raceId,
            float width,
            float height,
            float standingEyeHeight,
            float sneakingEyeHeight) {
        this.raceId = LostTalesIdentifiers.normalize(raceId);
        this.width = width;
        this.height = height;
        this.standingEyeHeight = standingEyeHeight;
        this.sneakingEyeHeight = sneakingEyeHeight;
    }

    public static CharacterRaceDimensions fromProfile(
            String raceId, CharacterRaceGameplayProfile profile) {
        if (profile == null) {
            throw new IllegalArgumentException("profile must not be null");
        }

        String canonicalRaceId = LostTalesIdentifiers.normalize(raceId);
        CharacterRaceDefinition definition =
                CharacterRaceRegistry.get(canonicalRaceId);
        float width = positiveOr(definition == null
                ? profile.getWidth() : definition.getWidth(),
                MINIMUM_PHYSICAL_SIZE);
        float height = positiveOr(definition == null
                ? profile.getHeight() : definition.getHeight(),
                MINIMUM_PHYSICAL_SIZE);
        float standingEyeHeight = clampEyeHeight(
                definition == null ? profile.getStandingEyeHeight()
                        : definition.getStandingEyeHeight(),
                height, height);
        float sneakingEyeHeight = clampEyeHeight(
                definition == null ? profile.getSneakingEyeHeight()
                        : definition.getSneakingEyeHeight(),
                standingEyeHeight,
                standingEyeHeight);

        return new CharacterRaceDimensions(
                canonicalRaceId,
                width,
                height,
                standingEyeHeight,
                sneakingEyeHeight);
    }

    public String getRaceId() {
        return this.raceId;
    }

    public float getWidth() {
        return this.width;
    }

    public float getHeight() {
        return this.height;
    }

    public float getStandingEyeHeight() {
        return this.standingEyeHeight;
    }

    public float getSneakingEyeHeight() {
        return this.sneakingEyeHeight;
    }

    public float getEyeHeight(boolean sneaking) {
        return sneaking ? this.sneakingEyeHeight : this.standingEyeHeight;
    }

    public float getProjectileEyeReferenceHeight(boolean sneaking) {
        return getEyeHeight(sneaking);
    }

    public float getItemDropEyeReferenceHeight(boolean sneaking) {
        return getEyeHeight(sneaking);
    }

    private static float positiveOr(float value, float fallback) {
        return isPositiveFinite(value) ? value : fallback;
    }

    private static float clampEyeHeight(
            float value, float maximum, float fallback) {
        float safeMaximum = Math.max(MINIMUM_PHYSICAL_SIZE, maximum);
        float safeFallback = Math.max(
                MINIMUM_PHYSICAL_SIZE, Math.min(fallback, safeMaximum));
        if (!isPositiveFinite(value)) {
            return safeFallback;
        }
        return Math.max(MINIMUM_PHYSICAL_SIZE, Math.min(value, safeMaximum));
    }

    private static boolean isPositiveFinite(float value) {
        return !Float.isNaN(value)
                && !Float.isInfinite(value)
                && value > 0.0F;
    }
}
