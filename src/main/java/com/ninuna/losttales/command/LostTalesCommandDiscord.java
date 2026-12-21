package com.ninuna.losttales.command;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatCodeNames;
import com.ninuna.losttales.compat.discord.DiscordLinkEntries;
import com.ninuna.losttales.compat.discord.DiscordBridgePolicy;
import com.ninuna.losttales.compat.discord.DiscordBridgeDirection;
import com.ninuna.losttales.compat.discord.DiscordChannelLink;
import com.ninuna.losttales.compat.discord.DiscordLinkCodes;
import com.ninuna.losttales.compat.discord.LostTalesDiscordBridge;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.config.server.LostTalesServerConfigService;
import com.ninuna.losttales.config.server.ServerConfigChange;
import com.ninuna.losttales.config.server.ServerConfigSnapshot;
import com.ninuna.losttales.permission.LostTalesCapability;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

public final class LostTalesCommandDiscord extends LostTalesCommandBase {

    private static final String LINKS_KEY = "channelLinks";
    static final String SAY = "chat.losttales.command.discord.";

    public LostTalesCommandDiscord() {
        super("discord");
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/losttales discord <list|link|unlink> ...";
    }

    @Override
    public LostTalesCapability getCapability() {
        return LostTalesCapability.SERVER_CONFIG;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args == null || args.length == 0) {
            sendUsage(sender);
            return;
        }
        String action = args[0];
        if ("list".equalsIgnoreCase(action)) {
            list(sender);
        } else if ("link".equalsIgnoreCase(action)) {
            link(sender, args);
        } else if ("unlink".equalsIgnoreCase(action)) {
            unlink(sender, args);
        } else {
            sendUsage(sender);
        }
    }

    private void list(ICommandSender sender) {
        LostTalesDiscordBridge bridge = LostTalesDiscordBridge.getInstance();
        List<IChatComponent> lines = new ArrayList<IChatComponent>();
        for (DiscordChannelLink channelLink : bridge.linksInForce().all()) {
            IChatComponent line = new ChatComponentText("  ");
            line.getChatStyle().setColor(EnumChatFormatting.WHITE);
            line.appendSibling(words(SAY + "list.entry",
                    LostTalesDiscordBridge.gameChannelComponent(channelLink.key()),
                    bridge.discordChannelComponent(channelLink.getDiscordChannelId()),
                    describe(channelLink.getDirection()), language(channelLink)));
            lines.add(line);
        }
        String heading;
        if (bridge.isRunning()) {
            heading = lines.isEmpty() ? SAY + "list.running.none" : SAY + "list.running";
        } else {
            heading = lines.isEmpty() ? SAY + "list.stopped.none" : SAY + "list.stopped";
        }
        say(sender, EnumChatFormatting.GRAY, heading);
        for (IChatComponent line : lines) {
            sender.addChatMessage(line);
        }
    }

    private void link(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            usage(sender, "/losttales discord link <channel> "
                    + "[BIDIRECTIONAL|GAME_TO_DISCORD|DISCORD_TO_GAME]");
            return;
        }
        String key = args[1].toLowerCase(Locale.ROOT);
        String refusal = linkRefusal(args[1]);
        if (refusal != null) {
            say(sender, EnumChatFormatting.RED, refusal, args[1]);
            return;
        }
        ChatCodeNames.Named named = ChatCodeNames.parse(key);
        boolean directionTyped = args.length > 2;
        DiscordBridgeDirection direction = linkDirection(named.channel,
                directionTyped ? args[2] : null);
        if (direction == null) {
            say(sender, EnumChatFormatting.RED, SAY + "unknown_direction", args[2]);
            return;
        }
        LostTalesDiscordBridge.Pairing pairing = LostTalesDiscordBridge.getInstance().pairing();
        if (pairing != LostTalesDiscordBridge.Pairing.READY) {
            say(sender, EnumChatFormatting.RED, notConnectedKey(pairing));
            return;
        }
        UUID issuer = sender instanceof EntityPlayerMP
                ? ((EntityPlayerMP)sender).getUniqueID() : null;
        String code = DiscordLinkCodes.issue(key, direction, issuer,
                sender.getCommandSenderName(), System.currentTimeMillis());
        say(sender, EnumChatFormatting.GREEN, SAY + "code", code,
                LostTalesDiscordBridge.gameChannelComponent(key), describe(direction),
                String.valueOf(DiscordLinkCodes.LIFETIME_MILLIS / 60000L));
        if (!directionTyped && !direction.readsFromDiscord()) {
            say(sender, EnumChatFormatting.GRAY, SAY + "one_way",
                    LostTalesDiscordBridge.gameChannelComponent(key));
        }
        if (DiscordBridgePolicy.isLimitedInGame(named.channel)) {
            say(sender, EnumChatFormatting.YELLOW, SAY + "limited",
                    LostTalesDiscordBridge.gameChannelComponent(key));
        }
    }

    static DiscordBridgeDirection linkDirection(ChatChannel channel, String typed) {
        if (typed == null) {
            return DiscordBridgePolicy.defaultDirection(channel);
        }
        DiscordBridgeDirection direction = DiscordBridgeDirection.parse(typed);
        return direction == DiscordBridgeDirection.DISABLED ? null : direction;
    }

    // Private channels and channels heard only nearby never leave the game.
    static String linkRefusal(String typed) {
        String key = typed == null ? "" : typed.toLowerCase(Locale.ROOT);
        ChatCodeNames.Named named = ChatCodeNames.parse(key);
        if (named == null || !named.channel.isBridgeable()) {
            return SAY + "refused.channel";
        }
        if (DiscordBridgePolicy.isHeardNearby(named.channel)) {
            return SAY + "refused.nearby";
        }
        if (!DiscordBridgePolicy.isOpenToTheBridge(named.channel)) {
            return SAY + "refused.gate";
        }
        return null;
    }

    private void unlink(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            usage(sender, "/losttales discord unlink <channel> [<Discord channel id>]");
            return;
        }
        String key = args[1].toLowerCase(Locale.ROOT);
        String[] before = LostTalesConfig.discordChannelLinks;
        List<String> after;
        if (args.length > 2) {
            List<String> ofKey = new ArrayList<String>();
            for (String entry : before) {
                if (!key.equalsIgnoreCase(DiscordLinkEntries.keyOf(entry))
                        || !args[2].equals(DiscordLinkEntries.optionOf(entry, "channel"))) {
                    ofKey.add(entry);
                }
            }
            after = ofKey;
        } else {
            after = DiscordLinkEntries.removeKey(before, key);
        }
        if (after.size() == before.length) {
            say(sender, EnumChatFormatting.RED, args.length > 2
                    ? SAY + "unlink.nothing_there" : SAY + "unlink.nothing", args[1]);
            return;
        }
        List<String> webhooks = DiscordLinkEntries.webhooksRemoved(before, after);
        LostTalesCommandConfig.report(sender, LostTalesServerConfigService.applyOwned(
                Collections.singletonList(new ServerConfigChange(
                        LostTalesConfig.CATEGORY_DISCORD, LINKS_KEY, true, after)),
                Collections.<String>emptySet(), ServerConfigSnapshot.COMMAND_KEYS));
        LostTalesDiscordBridge.getInstance().retireWebhooks(webhooks);
    }

    static String notConnectedKey(LostTalesDiscordBridge.Pairing pairing) {
        switch (pairing) {
            case CLOSED:
                return SAY + "not_connected.closed";
            case CONNECTING:
                return SAY + "not_connected.connecting";
            case NO_COMMANDS:
                return SAY + "not_connected.commands";
            default:
                return SAY + "not_connected.setup";
        }
    }

    static IChatComponent language(DiscordChannelLink channelLink) {
        return channelLink.getLanguage().length() > 0
                ? new ChatComponentText(channelLink.getLanguage())
                : words(SAY + "list.language_default", LostTalesConfig.discordLanguage);
    }

    private static IChatComponent describe(DiscordBridgeDirection direction) {
        return words(directionKey(direction));
    }

    static String directionKey(DiscordBridgeDirection direction) {
        if (direction == null || direction == DiscordBridgeDirection.DISABLED) {
            return SAY + "direction.off";
        }
        return direction == DiscordBridgeDirection.GAME_TO_DISCORD ? SAY + "direction.to_discord"
                : direction == DiscordBridgeDirection.DISCORD_TO_GAME ? SAY + "direction.to_game"
                : SAY + "direction.both";
    }

    private void sendUsage(ICommandSender sender) {
        usage(sender, getCommandUsage(sender));
        usage(sender, "/losttales discord list");
        usage(sender, "/losttales discord link <channel> [direction]");
        usage(sender, "/losttales discord unlink <channel> [<Discord channel id>]");
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args == null) {
            return null;
        }
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "list", "link", "unlink");
        }
        if (args.length == 2 && ("link".equalsIgnoreCase(args[0])
                || "unlink".equalsIgnoreCase(args[0]))) {
            List<String> keys = new ArrayList<String>();
            for (ChatChannel channel : ChatChannel.values()) {
                if (DiscordBridgePolicy.mayCross(channel) && channel != ChatChannel.FACTION) {
                    keys.add(channel.getId());
                }
            }
            keys.addAll(ChatCodeNames.factionCodes());
            return getListOfStringsMatchingLastWord(args, keys.toArray(new String[keys.size()]));
        }
        if (args.length == 3 && "link".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args,
                    DiscordBridgeDirection.BIDIRECTIONAL.name(),
                    DiscordBridgeDirection.GAME_TO_DISCORD.name(),
                    DiscordBridgeDirection.DISCORD_TO_GAME.name());
        }
        return null;
    }
}
