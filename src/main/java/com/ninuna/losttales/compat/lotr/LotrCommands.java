package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import lotr.common.LOTRReflection;
import lotr.common.command.LOTRCommandAllowStructures;
import lotr.common.command.LOTRCommandBanStructures;
import lotr.common.command.LOTRCommandFellowship;
import lotr.common.command.LOTRCommandFellowshipMessage;

// Removes LOTR commands the mod replaces, the way LOTR removes vanilla's /time and /msg.
// /fellowship, /fmsg, /fchat, /banStructures and /allowStructures all have their own versions in
// the mod. Run on every server start, after LOTR registers its commands.
public final class LotrCommands {
    private LotrCommands() {}

    public static void removeReplaced() {
        try {
            LOTRReflection.removeCommand(LOTRCommandFellowship.class);
            LOTRReflection.removeCommand(LOTRCommandFellowshipMessage.class);
            LOTRReflection.removeCommand(LOTRCommandBanStructures.class);
            LOTRReflection.removeCommand(LOTRCommandAllowStructures.class);
        } catch (LinkageError incompatible) {
            FMLLog.warning("[%s] Could not remove LOTR's replaced commands: %s",
                    LostTalesMetaData.MOD_ID, incompatible.toString());
        }
    }
}
