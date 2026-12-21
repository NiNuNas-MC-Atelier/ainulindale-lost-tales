package com.ninuna.losttales.command;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissions;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

// A command naming a capability is open to whoever holds it, by op level or role. Answers go
// through #say as lang keys, so each player reads them in their own language.
public abstract class LostTalesCommandBase extends CommandBase {

    static final String PLAYER_REQUIRED = "chat.losttales.command.player_required";

    private final String commandName;

    public LostTalesCommandBase(String commandName) {
        this.commandName = commandName;
    }

    @Override
    public String getCommandName() {
        return this.commandName;
    }

    public LostTalesCapability getCapability() {
        return null;
    }

    // The capability's own level, so the two can't disagree.
    @Override
    public int getRequiredPermissionLevel() {
        LostTalesCapability capability = getCapability();
        return capability == null ? super.getRequiredPermissionLevel()
                : capability.getRequiredOpLevel();
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        LostTalesCapability capability = getCapability();
        if (capability == null) {
            return super.canCommandSenderUseCommand(sender);
        }
        return LostTalesPermissions.has(sender, capability);
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {}

    static void say(ICommandSender sender, EnumChatFormatting color, String key,
                    Object... arguments) {
        if (sender != null) {
            sender.addChatMessage(line(color, key, arguments));
        }
    }

    static IChatComponent line(EnumChatFormatting color, String key, Object... arguments) {
        IChatComponent line = new ChatComponentTranslation(key, arguments);
        line.getChatStyle().setColor(color);
        return line;
    }

    static IChatComponent words(String key, Object... arguments) {
        return new ChatComponentTranslation(key, arguments);
    }

    static void usage(ICommandSender sender, String syntax) {
        if (sender != null) {
            IChatComponent line = new ChatComponentText(syntax);
            line.getChatStyle().setColor(EnumChatFormatting.GRAY);
            sender.addChatMessage(line);
        }
    }
}
