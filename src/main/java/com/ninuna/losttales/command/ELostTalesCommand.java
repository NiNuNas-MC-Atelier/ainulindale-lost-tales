package com.ninuna.losttales.command;

import com.ninuna.losttales.compat.lotr.LotrCommands;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import lotr.common.command.LOTRCommandStrScan;
import net.minecraft.command.CommandBase;

public enum ELostTalesCommand {
    ROOT(new LostTalesCommandRoot());

    private final CommandBase command;

    ELostTalesCommand(CommandBase command) {
        this.command = command;
    }

    // LOTR's fellowship commands are removed. LOTR's structure scanner stays, since our structures
    // are scanned with it.
    public static void initAndRegisterCommands(FMLServerStartingEvent event) {
        LotrCommands.removeReplaced();
        for (ELostTalesCommand c : ELostTalesCommand.values()) {
            event.registerServerCommand(c.getCommand());
        }
        event.registerServerCommand(new LOTRCommandStrScan());
    }

    public CommandBase getCommand() {
        return command;
    }
}
