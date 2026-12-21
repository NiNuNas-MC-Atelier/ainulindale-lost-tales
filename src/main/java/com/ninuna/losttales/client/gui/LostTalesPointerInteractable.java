package com.ninuna.losttales.client.gui;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public interface LostTalesPointerInteractable {
    boolean isPointerOverInteractable(int mouseX, int mouseY);
}
