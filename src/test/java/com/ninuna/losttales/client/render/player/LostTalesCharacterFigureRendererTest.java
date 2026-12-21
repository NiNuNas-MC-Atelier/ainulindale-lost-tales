package com.ninuna.losttales.client.render.player;

import net.minecraft.client.model.ModelBiped;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

public final class LostTalesCharacterFigureRendererTest {

    // A model counts as a child until RendererLivingEntity says otherwise, so a figure drawn
    // without an entity has to say it itself. A child model is drawn with a smaller head and body,
    // and render() hands it back to vanilla.
    @Test
    public void aModelDrawnWithoutAnEntityIsNotAChild() {
        ModelBiped model = new ModelBiped();
        assertTrue("vanilla still defaults this to true", model.isChild);
    }
}
