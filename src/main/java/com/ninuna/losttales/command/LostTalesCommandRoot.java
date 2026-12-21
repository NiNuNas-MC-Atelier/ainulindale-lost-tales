package com.ninuna.losttales.command;

import com.ninuna.losttales.LostTalesMetaData;
import java.util.Arrays;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.EnumChatFormatting;

// Each sub-command is checked for itself, so the root never opens more than its sub-commands do.
// Commands from other threads, like RCON's, are refused.
public class LostTalesCommandRoot extends LostTalesCommandBase {

    static final String SAY = "chat.losttales.command.root.";
    // The name vanilla gives its server thread in MinecraftServer.startServerThread. FML's side
    // check reads the same name.
    static final String SERVER_THREAD = "Server thread";

    public LostTalesCommandRoot() {
        super(LostTalesMetaData.MOD_ID);
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        StringBuilder names = new StringBuilder();
        for (String name : sender == null ? ELostTalesSubCommand.primaryNames()
                : ELostTalesSubCommand.primaryNamesFor(sender)) {
            names.append(names.length() == 0 ? "" : "|").append(name);
        }
        return names.length() == 0 ? "/" + getCommandName()
                : "/" + getCommandName() + " <" + names + "> ...";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        if (super.canCommandSenderUseCommand(sender)) {
            return true;
        }
        for (ELostTalesSubCommand subCommand : ELostTalesSubCommand.values()) {
            CommandBase command = subCommand.getCommand();
            if (command instanceof LostTalesCommandBase
                    && ((LostTalesCommandBase)command).getCapability() != null
                    && command.canCommandSenderUseCommand(sender)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (!onServerThread(Thread.currentThread())) {
            say(sender, EnumChatFormatting.RED, SAY + "server_thread");
            return;
        }
        if (args.length == 0 || "help".equalsIgnoreCase(args[0])) {
            sendUsage(sender);
            return;
        }

        ELostTalesSubCommand subCommand = ELostTalesSubCommand.byName(args[0]);
        if (subCommand == null) {
            say(sender, EnumChatFormatting.RED, SAY + "unknown", args[0]);
            sendUsage(sender);
            return;
        }
        // The handler never sees the sub-command, so its level is checked here.
        CommandBase command = subCommand.getCommand();
        if (!command.canCommandSenderUseCommand(sender)) {
            say(sender, EnumChatFormatting.RED, "commands.generic.permission");
            return;
        }

        command.processCommand(sender, shift(args));
    }

    static boolean onServerThread(Thread thread) {
        return thread != null && SERVER_THREAD.equals(thread.getName());
    }

    private String[] shift(String[] args) {
        if (args == null || args.length <= 1) {
            return new String[0];
        }
        return Arrays.copyOfRange(args, 1, args.length);
    }

    private void sendUsage(ICommandSender sender) {
        say(sender, EnumChatFormatting.GOLD, SAY + "header");
        for (ELostTalesSubCommand subCommand : ELostTalesSubCommand.values()) {
            if (subCommand.getCommand().canCommandSenderUseCommand(sender)) {
                usage(sender, "/" + getCommandName() + " " + subCommand.getUsage());
            }
        }
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args,
                    ELostTalesSubCommand.primaryNamesFor(sender));
        }

        ELostTalesSubCommand subCommand = ELostTalesSubCommand.byName(args[0]);
        if (subCommand == null || !subCommand.getCommand().canCommandSenderUseCommand(sender)) {
            return null;
        }
        return subCommand.getCommand().addTabCompletionOptions(sender, shift(args));
    }
}
