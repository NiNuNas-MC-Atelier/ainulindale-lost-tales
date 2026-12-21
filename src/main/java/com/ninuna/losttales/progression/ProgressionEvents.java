package com.ninuna.losttales.progression;
import com.ninuna.losttales.progression.deed.DeedService;

import net.minecraft.entity.player.EntityPlayerMP;

final class ProgressionEvents {
    private ProgressionEvents() {}

    static void levelsReached(EntityPlayerMP player, ProgressionState state,
                              ProgressionRules.Gain gain) {
        DeedService.evaluate(player);
    }
}
