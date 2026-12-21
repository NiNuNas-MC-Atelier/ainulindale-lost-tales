package com.ninuna.losttales.client.armour;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.InventoryEffectRenderer;
import net.minecraftforge.client.event.GuiScreenEvent;

public final class SetBonusColumnEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    @SuppressWarnings("unchecked")
    public void onInitGui(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.gui instanceof InventoryEffectRenderer && event.buttonList != null) {
            event.buttonList.add(new SetBonusColumn((GuiContainer) event.gui));
        }
    }
}
