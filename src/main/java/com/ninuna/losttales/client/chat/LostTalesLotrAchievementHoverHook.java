package com.ninuna.losttales.client.chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

// Coremod hook at the head of LOTR's hovering text routine, so its achievement card uses our
// palette. If this doesn't draw, LOTR's own drawing runs.
public final class LostTalesLotrAchievementHoverHook {

    private LostTalesLotrAchievementHoverHook() {}

    // Returning false lets LOTR draw it.
    public static boolean drawLines(GuiScreen screen, List<?> lines,
                                    int mouseX, int mouseY) {
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (screen == null || lines == null || lines.isEmpty()
                    || minecraft == null || minecraft.fontRenderer == null) {
                return false;
            }
            List<String> text = new ArrayList<String>(lines.size());
            for (Object line : lines) {
                text.add(line == null ? "" : line.toString());
            }
            LostTalesChatCard.drawTextCard(minecraft, text, mouseX,
                    mouseY, screen.width, screen.height);
            return true;
        } catch (RuntimeException failed) {
            return false;
        }
    }

    public static boolean drawLine(GuiScreen screen, String line,
                                   int mouseX, int mouseY) {
        return line != null && drawLines(screen,
                Collections.singletonList(line), mouseX, mouseY);
    }
}
