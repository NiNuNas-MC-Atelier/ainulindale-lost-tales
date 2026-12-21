package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.client.window.WindowStyle;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import com.ninuna.losttales.gui.style.LostTalesUiTheme;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
final class LostTalesMapMarkerTooltip {
    static final int MARKER_CLEARANCE = 4;
    private static final int EDGE_MARGIN = 2;

    private LostTalesMapMarkerTooltip() {}

    static void render(FontRenderer font, String title, String body,
                       float anchorX, float anchorY,
                       int mapXMin, int mapXMax,
                       int mapYMin, int mapYMax) {
        if (font == null || title == null || title.length() == 0) {
            return;
        }
        List<String> lines = layoutLines(font, title, body);
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, WindowStyle.popupLineWidth(font, line));
        }
        int height = WindowStyle.popupLinesHeight(lines.size());

        float x = clamp(anchorX - width / 2.0F,
                mapXMin + EDGE_MARGIN, mapXMax - EDGE_MARGIN - width);
        float y = clamp(anchorY + MARKER_CLEARANCE,
                mapYMin + EDGE_MARGIN, mapYMax - EDGE_MARGIN - height);

        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0.0F);
        try {
            WindowStyle.drawPopup(0, 0, width, height, 1.0F);
            LostTalesUiInk.beginContent();
            for (int index = 0; index < lines.size(); index++) {
                LostTalesUiInk.drawText(font, lines.get(index),
                        WindowStyle.POPUP_INSET,
                        WindowStyle.POPUP_INSET
                                + index * WindowStyle.LINE_HEIGHT,
                        index == 0 ? LostTalesUiTheme.accentRgb()
                                : LostTalesUiInk.IVORY, 255);
            }
        } finally {
            GL11.glPopMatrix();
        }
    }

    static List<String> layoutLines(
            FontRenderer font, String title, String body) {
        ArrayList<String> lines = new ArrayList<String>();
        lines.add(title);
        String trimmed = body == null ? "" : body.trim();
        if (trimmed.length() > 0) {
            lines.addAll(WindowStyle.tipLines(font, trimmed));
        }
        return lines;
    }

    static float clamp(float value, float minimum, float maximum) {
        return maximum < minimum
                ? minimum : Math.max(minimum, Math.min(maximum, value));
    }
}
