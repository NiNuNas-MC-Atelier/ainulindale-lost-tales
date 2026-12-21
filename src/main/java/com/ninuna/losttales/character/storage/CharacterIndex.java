package com.ninuna.losttales.character.storage;

import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// An id that shows up in more than one roster belongs to nobody, since fellowships, markers and
// bounties use it as their key.
public final class CharacterIndex {

    private final Map<UUID, RoleplayCharacter> characters;
    private final Set<UUID> ambiguousCharacterIds;

    private CharacterIndex(Map<UUID, RoleplayCharacter> characters,
                           Set<UUID> ambiguousCharacterIds) {
        this.characters = Collections.unmodifiableMap(characters);
        this.ambiguousCharacterIds = Collections.unmodifiableSet(ambiguousCharacterIds);
    }

    static CharacterIndex build(Collection<CharacterRoster> rosters) {
        Map<UUID, RoleplayCharacter> characters = new HashMap<UUID, RoleplayCharacter>();
        Set<UUID> ambiguous = new HashSet<UUID>();
        for (CharacterRoster roster : rosters) {
            if (roster == null) {
                continue;
            }
            for (RoleplayCharacter character : roster.getCharacters()) {
                UUID characterId = character.getCharacterId();
                if (ambiguous.contains(characterId)) {
                    continue;
                }
                if (characters.containsKey(characterId)) {
                    characters.remove(characterId);
                    ambiguous.add(characterId);
                } else {
                    characters.put(characterId, character);
                }
            }
        }
        return new CharacterIndex(characters, ambiguous);
    }

    public RoleplayCharacter find(UUID characterId) {
        return characterId == null ? null : this.characters.get(characterId);
    }

    public boolean isAmbiguous(UUID characterId) {
        return characterId != null && this.ambiguousCharacterIds.contains(characterId);
    }

    public boolean contains(UUID characterId) {
        return find(characterId) != null || isAmbiguous(characterId);
    }

    public int countOf(UUID characterId) {
        return isAmbiguous(characterId) ? 2 : find(characterId) == null ? 0 : 1;
    }

}
