package com.ninuna.losttales.config;

import com.ninuna.losttales.gui.style.LostTalesColors;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class ClientConfigChoicesTest {

    private static ConfigCategory definedClientOptions() {
        Configuration definitions = new Configuration();
        LostTalesConfig.defineOptions(definitions);
        return definitions.getCategory(LostTalesConfig.CATEGORY_CLIENT);
    }

    @Test
    public void aFewWordOptionIsDefinedWithItsWords() {
        ConfigCategory client = definedClientOptions();
        assertArrayEquals(new String[] {"LEFT", "CENTRE", "RIGHT"},
                client.get("chatFeedAlignment").getValidValues());
        String[] layouts = client.get("hudPanelLayout").getValidValues();
        assertTrue(layouts == null || layouts.length == 0);
        for (String colour : new String[] {"windowPrimaryColor",
                "windowSecondaryColor", "windowAccentColor",
                "chatMentionLineColor", "chatReplyHighlightColor"}) {
            assertArrayEquals(LostTalesColors.paletteNames(),
                    client.get(colour).getValidValues());
        }
        assertArrayEquals(new String[] {"broad", "slender"},
                client.get("devSkinOverrideArms").getValidValues());
        String[] anySound = client.get("chatPingSound").getValidValues();
        assertTrue(anySound == null || anySound.length == 0);
    }

    @Test
    public void everyWordIsOneItsOptionReadsAsItself() {
        ConfigCategory client = definedClientOptions();
        for (String alignment : client.get("chatFeedAlignment").getValidValues()) {
            assertEquals(alignment, LostTalesConfig.normalizeFeedAlignment(alignment));
        }
        for (String colour : client.get("chatReplyHighlightColor").getValidValues()) {
            assertTrue(LostTalesColors.isPaletteName(colour));
        }
        String[] selectedMention =
                client.get("chatSelectedMentionColor").getValidValues();
        assertEquals(LostTalesColors.paletteNames().length + 1,
                selectedMention.length);
        for (String colour : selectedMention) {
            assertEquals(colour, LostTalesConfig.automaticOrPaletteName(colour));
        }
    }
}
