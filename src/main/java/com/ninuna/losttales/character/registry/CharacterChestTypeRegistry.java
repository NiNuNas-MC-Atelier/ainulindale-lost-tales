package com.ninuna.losttales.character.registry;

import com.ninuna.losttales.util.LostTalesIdentifiers;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CharacterChestTypeRegistry {

    public enum Shape {
        NONE,
        CLASSIC,
        ROUNDED,
        FULL
    }

    public static final String NONE = "losttales:none";
    public static final String CLASSIC = "losttales:classic";
    public static final String ROUNDED_SMALL = "losttales:rounded_small";
    public static final String ROUNDED_MEDIUM = "losttales:rounded_medium";
    public static final String ROUNDED_LARGE = "losttales:rounded_large";
    public static final String FULL_SMALL = "losttales:full_small";
    public static final String FULL_MEDIUM = "losttales:full_medium";
    public static final String FULL_LARGE = "losttales:full_large";

    private static final Map<String, CharacterChestTypeDefinition> DEFINITIONS;

    static {
        LinkedHashMap<String, CharacterChestTypeDefinition> definitions =
                new LinkedHashMap<String, CharacterChestTypeDefinition>();
        register(definitions, new CharacterChestTypeDefinition(NONE, Shape.NONE, 0.0F));
        register(definitions, new CharacterChestTypeDefinition(CLASSIC, Shape.CLASSIC, 1.0F));
        register(definitions, new CharacterChestTypeDefinition(ROUNDED_SMALL, Shape.ROUNDED, 0.6F));
        register(definitions, new CharacterChestTypeDefinition(ROUNDED_MEDIUM, Shape.ROUNDED, 0.85F));
        register(definitions, new CharacterChestTypeDefinition(ROUNDED_LARGE, Shape.ROUNDED, 1.1F));
        register(definitions, new CharacterChestTypeDefinition(FULL_SMALL, Shape.FULL, 0.35F));
        register(definitions, new CharacterChestTypeDefinition(FULL_MEDIUM, Shape.FULL, 0.65F));
        register(definitions, new CharacterChestTypeDefinition(FULL_LARGE, Shape.FULL, 1.0F));
        DEFINITIONS = Collections.unmodifiableMap(definitions);
    }

    private CharacterChestTypeRegistry() {}

    public static CharacterChestTypeDefinition get(String id) {
        return DEFINITIONS.get(LostTalesIdentifiers.normalize(id));
    }

    public static boolean contains(String id) {
        return DEFINITIONS.containsKey(LostTalesIdentifiers.normalize(id));
    }

    public static Collection<CharacterChestTypeDefinition> getAll() {
        return DEFINITIONS.values();
    }

    public static String defaultFor(String bodyTypeId) {
        return CharacterBodyTypeRegistry.FEMININE.equals(
                LostTalesIdentifiers.normalize(bodyTypeId)) ? ROUNDED_MEDIUM : NONE;
    }

    public static String normalizeOrNone(String id) {
        String normalized = LostTalesIdentifiers.normalize(id);
        return DEFINITIONS.containsKey(normalized) ? normalized : NONE;
    }

    private static void register(Map<String, CharacterChestTypeDefinition> definitions,
                                 CharacterChestTypeDefinition definition) {
        if (definitions.put(definition.getId(), definition) != null) {
            throw new IllegalStateException("Duplicate chest type ID: " + definition.getId());
        }
    }
}
