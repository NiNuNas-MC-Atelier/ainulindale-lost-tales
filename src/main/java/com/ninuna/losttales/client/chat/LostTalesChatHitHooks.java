package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.WindowScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.IChatComponent;

// Coremod hook at the head of GuiNewChat.func_146236_a. Vanilla's 9px math doesn't match our lines,
// so LOTR's hover card and other mods get their answer from what we drew. Any failure falls back to
// vanilla.
public final class LostTalesChatHitHooks {
    private LostTalesChatHitHooks() {}

    public static boolean isActive(GuiNewChat chat) {
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            return minecraft != null && chat != null
                    && minecraft.ingameGUI != null
                    && minecraft.ingameGUI.getChatGUI() == chat
                    && minecraft.currentScreen instanceof WindowScreen;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    // Raw coordinates become GUI ones the same way EntityRenderer does it.
    public static IChatComponent componentAt(GuiNewChat chat,
                                             int rawMouseX, int rawMouseY) {
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (!isActive(chat) || minecraft.displayWidth <= 0
                    || minecraft.displayHeight <= 0) {
                return null;
            }
            WindowScreen screen = (WindowScreen)minecraft.currentScreen;
            float guiX = rawMouseX * (float)screen.width
                    / minecraft.displayWidth;
            float guiY = screen.height
                    - rawMouseY * (float)screen.height
                            / minecraft.displayHeight - 1.0F;
            LostTalesChatOverlayRenderer.Hit hit =
                    ChatScreenPart.lineHitAt(screen, guiX, guiY);
            return hit == null ? null : hit.component;
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
