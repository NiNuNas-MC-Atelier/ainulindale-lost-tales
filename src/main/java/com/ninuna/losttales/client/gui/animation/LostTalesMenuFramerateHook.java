package com.ninuna.losttales.client.gui.animation;

import net.minecraft.client.Minecraft;

// Coremod hook in place of the 30 in Minecraft.getLimitFramerate, so menus follow the player's
// framerate limit. Without the patch vanilla's 30 stays.
public final class LostTalesMenuFramerateHook {
    private static final int VANILLA_MENU_FRAMERATE = 30;

    private LostTalesMenuFramerateHook() {}

    public static int menuFramerateLimit() {
        try {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft != null && minecraft.gameSettings != null) {
                return minecraft.gameSettings.limitFramerate;
            }
        } catch (RuntimeException ignored) {
            // The vanilla cap is always a safe answer.
        }
        return VANILLA_MENU_FRAMERATE;
    }
}
