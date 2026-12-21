package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.gui.style.LostTalesColors;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.gui.FontRenderer;

// LOTR writes region names in plain white, so the transformer sends its label pass here for our
// ivory.
@SideOnly(Side.CLIENT)
public final class LostTalesLotrMapLabelStyle {
    static final int LABEL_RGB =
            LostTalesColors.rgb(LostTalesColors.HUD_LABEL);
    private static final int PLAIN_WHITE = 0x00FFFFFF;

    private LostTalesLotrMapLabelStyle() {
    }

    // Called in place of FontRenderer.drawString from LOTR's map label pass.
    public static int drawMapLabel(FontRenderer font, String text,
                                   int x, int y, int colour) {
        if (font == null) {
            return 0;
        }
        return font.drawString(text, x, y, restyle(colour));
    }

    public static int restyleMapSubtitle(int colour) {
        return restyle(colour);
    }

    // Only white is swapped. The same pass draws the shadow and the old-school map's amber.
    static int restyle(int colour) {
        return (colour & 0x00FFFFFF) == PLAIN_WHITE
                ? (colour & 0xFF000000) | LABEL_RGB
                : colour;
    }
}
