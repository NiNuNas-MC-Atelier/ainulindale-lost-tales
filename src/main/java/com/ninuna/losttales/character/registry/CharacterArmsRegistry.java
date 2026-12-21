package com.ninuna.losttales.character.registry;

import com.ninuna.losttales.util.LostTalesIdentifiers;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public final class CharacterArmsRegistry {

    public static final String BROAD = "losttales:broad";
    public static final String SLENDER = "losttales:slender";

    private static final Set<String> IDENTIFIERS = Collections.unmodifiableSet(
            new LinkedHashSet<String>(Arrays.asList(BROAD, SLENDER)));

    private CharacterArmsRegistry() {}

    public static boolean contains(String id) {
        return IDENTIFIERS.contains(LostTalesIdentifiers.normalize(id));
    }

    public static Collection<String> getAll() {
        return IDENTIFIERS;
    }

    public static String defaultFor(String bodyTypeId) {
        return CharacterBodyTypeRegistry.FEMININE.equals(
                LostTalesIdentifiers.normalize(bodyTypeId)) ? SLENDER : BROAD;
    }

    public static String normalizeOrBroad(String id) {
        String normalized = LostTalesIdentifiers.normalize(id);
        return IDENTIFIERS.contains(normalized) ? normalized : BROAD;
    }
}
