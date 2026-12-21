package com.ninuna.losttales.client.mapmarker;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class LostTalesLotrMapSubtitleFilterTest {
    private static final String TELEPORT = "Press '%s' to /tp";

    @Test
    public void aRenderedTemplateIsRecognisedWhateverKeyItNames() {
        assertTrue(LostTalesLotrMapLayout.matchesTemplate(
                "Press 'M' to /tp", TELEPORT));
        assertTrue(LostTalesLotrMapLayout.matchesTemplate(
                "Press 'NUMPAD 0' to /tp", TELEPORT));
        assertTrue(LostTalesLotrMapLayout.matchesTemplate(
                "Press '' to /tp", TELEPORT));
    }

    @Test
    public void otherSubtitlesAreLeftAlone() {
        assertFalse(LostTalesLotrMapLayout.matchesTemplate(
                "Press 'M' to fast travel to the selected waypoint",
                TELEPORT));
        assertFalse(LostTalesLotrMapLayout.matchesTemplate(
                "x: 100, z: -200", TELEPORT));
        assertFalse(LostTalesLotrMapLayout.matchesTemplate("", TELEPORT));
        assertFalse(LostTalesLotrMapLayout.matchesTemplate(
                null, TELEPORT));
    }

    @Test
    public void aLineTooShortToHoldBothEndsIsNotAMatch() {
        assertFalse(LostTalesLotrMapLayout.matchesTemplate(
                "Press '/tp", TELEPORT));
    }

    @Test
    public void aTemplateWithoutAPlaceholderMatchesExactly() {
        assertTrue(LostTalesLotrMapLayout.matchesTemplate(
                "Teleport", "Teleport"));
        assertFalse(LostTalesLotrMapLayout.matchesTemplate(
                "Teleport now", "Teleport"));
        assertFalse(LostTalesLotrMapLayout.matchesTemplate(
                "Press 'M' to /tp", null));
    }
}
