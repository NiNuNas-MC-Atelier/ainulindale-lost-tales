package com.ninuna.losttales.gui.hud.quest;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class LostTalesQuestTrackerRendererTest {

    @Test
    public void theBoxHoldsTwoQuestsOfOneLine() {
        assertEquals(73, LostTalesQuestTrackerRenderer.boxHeight(4));
        assertEquals(73, LostTalesQuestTrackerRenderer.boxHeight(8));
        assertEquals(73, LostTalesQuestTrackerRenderer.boxHeight(
                LostTalesQuestTrackerRenderer.BOX_QUESTS));
    }

    @Test
    public void oneQuestTrackedHasABoxOfOne() {
        assertEquals(40, LostTalesQuestTrackerRenderer.boxHeight(1));
        assertEquals(40, LostTalesQuestTrackerRenderer.boxHeight(0));
    }
}
