package com.ninuna.losttales.mapmarker;

import java.util.UUID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class LostTalesMapMarkerEditableSettingsTest {

    @Test
    public void everyPageSettingChangesAndThePlaceAndLinkStay() {
        UUID token = UUID.randomUUID();
        LostTalesMapMarkerRecord original =
                LostTalesMapMarkerRecord.createPlayerMarker(
                        "losttales:player/editor",
                        UUID.randomUUID(), 100,
                        4, 70, 8, token);
        LostTalesMapMarkerEditableSettings settings =
                new LostTalesMapMarkerEditableSettings(
                        "New", "tavern", "orange", "City",
                        "Updated description", true,
                        320.0D, 18.0D,
                        true, true, false,
                        LostTalesMapMarkerRelevance.VERY_HIGH.getRank(),
                        LostTalesMapMarkerVisibility.SHARED);

        LostTalesMapMarkerRecord updated =
                original.withEditableSettings(settings);

        assertEquals(original.getId(), updated.getId());
        assertEquals(original.getLinkToken(), updated.getLinkToken());
        assertEquals(original.getLinkedX(), updated.getLinkedX());
        assertEquals("tavern", updated.getIconName());
        assertEquals("City", updated.getCategoryName());
        assertEquals("Updated description",
                updated.getDescription());
        assertEquals(100, updated.getDimensionId());
        assertEquals(4.0D, updated.getX(), 0.0D);
        assertEquals(70.0D, updated.getY(), 0.0D);
        assertEquals(8.0D, updated.getZ(), 0.0D);
        assertEquals(320.0D,
                updated.getCompassFadeInRadius(), 0.0D);
        assertTrue(updated.isHiddenUntilDiscovered());
        assertTrue(updated.hasWaystone());
        assertEquals("losttales:player_placed",
                updated.getWaystoneStructureType());
        assertEquals(LostTalesMapMarkerRelevance.VERY_HIGH.getRank(),
                updated.getPriority());
        assertEquals(original.getRevision() + 1L,
                updated.getRevision());
    }

    @Test
    public void aPlacedWaystoneWearsTheShack() {
        assertEquals("shack", LostTalesMapMarkerRecord.createPlayerMarker(
                "losttales:player/icon", UUID.randomUUID(), 100,
                4, 70, 8, UUID.randomUUID()).getIconName());
    }

    @Test
    public void aRecordIsLinkedOnlyToItsBlockByItsToken() {
        UUID token = UUID.randomUUID();
        LostTalesMapMarkerRecord record =
                LostTalesMapMarkerRecord.createPlayerMarker(
                        "losttales:player/link", UUID.randomUUID(),
                        100, 4, 70, 8, token);
        assertTrue(record.isLinkedTo(100, 4, 70, 8, token));
        assertEquals(false, record.isLinkedTo(100, 4, 70, 8,
                UUID.randomUUID()));
        assertEquals(false, record.isLinkedTo(0, 4, 70, 8, token));
        assertEquals(false, record.isLinkedTo(100, 5, 70, 8, token));
        assertEquals(false, record.isLinkedTo(100, 4, 70, 8, null));
    }
}
