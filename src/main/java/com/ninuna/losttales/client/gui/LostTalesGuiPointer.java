package com.ninuna.losttales.client.gui;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Mouse;

@SideOnly(Side.CLIENT)
public final class LostTalesGuiPointer {

    private LostTalesGuiPointer() {}

    public static double x(Minecraft minecraft, int screenWidth) {
        return minecraft == null || minecraft.displayWidth <= 0 ? 0.0D
                : Mouse.getX() * (double)screenWidth / minecraft.displayWidth;
    }

    public static double y(Minecraft minecraft, int screenHeight) {
        return minecraft == null || minecraft.displayHeight <= 0 ? 0.0D
                : screenHeight - Mouse.getY() * (double)screenHeight
                        / minecraft.displayHeight - 1.0D;
    }
}
