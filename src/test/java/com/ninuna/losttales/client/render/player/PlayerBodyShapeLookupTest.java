package com.ninuna.losttales.client.render.player;

import com.ninuna.losttales.character.registry.CharacterBodyModelRegistry;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

// Two lookups on purpose. A check wants the null, a renderer wants a body, since a null there
// crashes.
public final class PlayerBodyShapeLookupTest {

    @Test
    public void aKnownModelAnswersTheSameEitherWay() {
        for (String modelId : new String[] {
                CharacterBodyModelRegistry.LOSTTALES_PLAYER,
                CharacterBodyModelRegistry.LOTR_HUMAN,
                CharacterBodyModelRegistry.LOTR_ELF,
                CharacterBodyModelRegistry.LOTR_DWARF,
                CharacterBodyModelRegistry.LOTR_HOBBIT,
                CharacterBodyModelRegistry.LOTR_ORC,
                CharacterBodyModelRegistry.LOTR_URUK}) {
            assertNotNull(modelId, PlayerBodyShape.forModelId(modelId));
            assertEquals(modelId, PlayerBodyShape.forModelId(modelId),
                    PlayerBodyShape.forModelIdOrDefault(modelId));
        }
    }

    @Test
    public void anUnknownModelIsNothingToOneAskerAndABipedToTheOther() {
        for (String modelId : new String[] {"", null, "lotr:ent", "lotr:half_troll"}) {
            assertNull(PlayerBodyShape.forModelId(modelId));
            assertEquals(PlayerBodyShape.PLAYER,
                    PlayerBodyShape.forModelIdOrDefault(modelId));
        }
    }
}
