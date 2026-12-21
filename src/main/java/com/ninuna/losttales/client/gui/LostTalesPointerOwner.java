package com.ninuna.losttales.client.gui;

import com.ninuna.losttales.client.mapmarker.LostTalesPointer;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public interface LostTalesPointerOwner {
    LostTalesPointer.Pose pointerPose(int mouseX, int mouseY);
}
