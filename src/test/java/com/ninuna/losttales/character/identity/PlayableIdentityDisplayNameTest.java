package com.ninuna.losttales.character.identity;

import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.registry.CharacterBodyTypeRegistry;
import com.ninuna.losttales.character.registry.CharacterRaceRegistry;
import com.ninuna.losttales.character.registry.CharacterSkinRegistry;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;

public final class PlayableIdentityDisplayNameTest {

    private static final UUID OWNER =
            UUID.fromString("f0000000-0000-0000-0000-00000000000f");

    @Test
    public void theDisplayNameCarriesTheCharacterInTheAccountsPlace() {
        assertEquals("[Mod] Aldric",
                PlayableIdentity.formatDisplayName("[Mod] Steve", "Steve", "Aldric"));
        assertEquals("Aldric",
                PlayableIdentity.formatDisplayName("Somebody", "Steve", "Aldric"));
        assertEquals("Aldric",
                PlayableIdentity.formatDisplayName(null, "Steve", "Aldric"));
        assertEquals("[Mod] Steve",
                PlayableIdentity.formatDisplayName("[Mod] Steve", "Steve", ""));
    }

    @Test
    public void aCharacterGoesByItsOwnName() {
        assertEquals("Aldric",
                PlayableIdentity.displayName(named("Aldric"), "Steve"));
    }

    @Test
    public void anIdentityWithNoCharacterGoesByTheAccount() {
        assertEquals("Steve", PlayableIdentity.displayName(null, "Steve"));
    }

    @Test
    public void aCharacterWhoseNameIsBlankGoesByTheAccount() {
        assertEquals("Steve", PlayableIdentity.displayName(named("   "), "Steve"));
        assertEquals("Steve", PlayableIdentity.displayName(named(""), "Steve"));
    }

    @Test
    public void aNameIsTrimmed() {
        assertEquals("Aldric",
                PlayableIdentity.displayName(named("  Aldric  "), "Steve"));
        assertEquals("Steve", PlayableIdentity.displayName(null, "  Steve  "));
    }

    @Test
    public void withNothingToGoByTheAnswerIsEmpty() {
        assertEquals("", PlayableIdentity.displayName(null, null));
        assertEquals("", PlayableIdentity.displayName(null, ""));
        assertEquals("", PlayableIdentity.displayName(named(" "), "  "));
    }

    private static RoleplayCharacter named(String name) {
        return RoleplayCharacter.builder(UUID.randomUUID(), OWNER)
                .slot(0)
                .name(name)
                .race(CharacterRaceRegistry.HUMAN)
                .bodyType(CharacterBodyTypeRegistry.MASCULINE)
                .skin(CharacterSkinRegistry.ACCOUNT_SKIN_ID)
                .startingFaction("lotr:gondor")
                .build();
    }
}
