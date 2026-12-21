package com.ninuna.losttales.compat.lotr.hired;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;

public final class LotrHiredUnitCustodyHandler {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (event == null || event.entity == null || event.world == null
                || event.world.isRemote) {
            return;
        }
        LotrHiredUnitCustody.settleJoined(event.entity);
    }
}
