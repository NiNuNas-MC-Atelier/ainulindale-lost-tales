package com.ninuna.losttales.command;

import com.ninuna.losttales.chat.moderation.ChatMuteDurations;
import com.ninuna.losttales.chat.moderation.ChatMuteEntry;
import com.ninuna.losttales.chat.moderation.ChatMuteStorage;
import com.ninuna.losttales.chat.moderation.ChatMuteWorldData;
import com.ninuna.losttales.character.server.KnownAccounts;
import com.ninuna.losttales.chat.server.ChatAbsentReader;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import com.ninuna.losttales.compat.discord.LostTalesDiscordBridge;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissions;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import java.util.List;
import java.util.UUID;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;

public final class LostTalesCommandChatModeration extends LostTalesCommandBase {

    static final String SAY = "chat.losttales.command.chat.";

    public LostTalesCommandChatModeration() {
        super("chat");
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/losttales chat <mute|unmute|mutes>";
    }


    @Override
    public LostTalesCapability getCapability() {
        return LostTalesCapability.CHAT_MODERATE;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args == null || args.length == 0) {
            sendUsage(sender);
            return;
        }
        World world = resolveWorld(sender);
        if (world == null || world.isRemote) {
            say(sender, EnumChatFormatting.RED, SAY + "no_world");
            return;
        }
        ChatMuteWorldData mutes;
        try {
            mutes = ChatMuteStorage.get(world);
        } catch (RuntimeException exception) {
            say(sender, EnumChatFormatting.RED, SAY + "storage_failed",
                    exception.getClass().getSimpleName());
            return;
        }
        if (mutes.isReadOnlyForNewerVersion()) {
            say(sender, EnumChatFormatting.RED, SAY + "read_only",
                    Integer.valueOf(mutes.getUnsupportedDataVersion()));
            return;
        }
        String action = args[0];
        if ("mute".equalsIgnoreCase(action)) {
            mute(sender, mutes, args);
        } else if ("unmute".equalsIgnoreCase(action)) {
            unmute(sender, mutes, args);
        } else if ("mutes".equalsIgnoreCase(action)
                || "list".equalsIgnoreCase(action)) {
            list(sender, mutes);
        } else {
            sendUsage(sender);
        }
    }

    private void mute(ICommandSender sender, ChatMuteWorldData mutes,
                      String[] args) {
        if (args.length < 2) {
            usage(sender, "/losttales chat mute <player|discord:name|discord:id> "
                    + "[30s|15m|2h|7d] [reason]");
            return;
        }
        DiscordMember member = DiscordMember.parse(args[1]);
        LostTalesCommandSubject subject = null;
        if (member == null) {
            if (args[1].trim().regionMatches(true, 0, DiscordMember.PREFIX, 0,
                    DiscordMember.PREFIX.length())) {
                say(sender, EnumChatFormatting.RED, LostTalesCommandSubject.UNKNOWN, args[1]);
                return;
            }
            subject = LostTalesCommandSubject.account(sender, args[1]);
            if (subject == null) {
                return;
            }
        }
        EntityPlayerMP target = subject == null ? null : subject.online();
        UUID account = subject == null ? member.senderId : subject.owner;
        String accountName = subject == null ? member.label
                : accountName(account, target);
        if (sender instanceof EntityPlayerMP
                && account.equals(((EntityPlayerMP)sender).getUniqueID())) {
            say(sender, EnumChatFormatting.RED, SAY + "mute.self");
            return;
        }
        String withheld = subject == null ? null : target != null
                ? withheldPower(sender, target)
                : withheldPower(sender, ChatAbsentReader.of(account, accountName));
        if (withheld != null) {
            say(sender, EnumChatFormatting.RED, SAY + "mute.withheld",
                    accountName, withheld);
            return;
        }
        long now = System.currentTimeMillis();
        int reasonFrom = 2;
        long expiresAt = ChatMuteEntry.EXPIRES_NEVER;
        if (args.length > 2) {
            long duration = ChatMuteDurations.parse(args[2]);
            if (duration != ChatMuteDurations.NOT_A_DURATION) {
                expiresAt = now + duration;
                reasonFrom = 3;
            }
        }
        String reason = LostTalesCommandSubject.joinFrom(args, reasonFrom);
        ChatMuteEntry entry = new ChatMuteEntry(account, accountName,
                sender == null ? "" : sender.getCommandSenderName(),
                reason, now, expiresAt);
        if (!mutes.mute(entry)) {
            say(sender, EnumChatFormatting.RED, SAY + "mute.full");
            return;
        }
        if (target != null) {
            tellMuted(target, entry, now);
        }
        LostTalesChatService.sendAccessToModerators();
        boolean hasReason = reason.length() > 0;
        if (entry.isPermanent()) {
            say(sender, EnumChatFormatting.GREEN, hasReason
                    ? SAY + "muted.permanent.because" : SAY + "muted.permanent",
                    entry.getAccountName(), reason);
        } else {
            say(sender, EnumChatFormatting.GREEN, hasReason
                    ? SAY + "muted.timed.because" : SAY + "muted.timed",
                    entry.getAccountName(),
                    ChatMuteDurations.remaining(expiresAt - now).component(),
                    reason);
        }
    }

    // Only someone who has every permission the target has may mute them. Otherwise a mute could
    // silence someone who could lift it.
    static String withheldPower(ICommandSender sender, EntityPlayerMP target) {
        for (LostTalesCapability capability : LostTalesCapability.all()) {
            if (LostTalesPermissions.has(target, capability)
                    && !LostTalesPermissions.has(sender, capability)) {
                return capability.getId();
            }
        }
        return null;
    }

    static String withheldPower(ICommandSender sender, ChatAbsentReader target) {
        if (target == null) {
            return null;
        }
        for (LostTalesCapability capability : LostTalesCapability.all()) {
            if (target.holds(capability)
                    && !LostTalesPermissions.has(sender, capability)) {
                return capability.getId();
            }
        }
        return null;
    }

    private void unmute(ICommandSender sender, ChatMuteWorldData mutes,
                        String[] args) {
        if (args.length < 2) {
            usage(sender, "/losttales chat unmute <player|discord:name|discord:id>");
            return;
        }
        DiscordMember member = DiscordMember.parse(args[1]);
        ChatMuteEntry stored;
        if (member != null) {
            stored = mutes.find(member.senderId);
        } else {
            LostTalesCommandSubject subject = LostTalesCommandSubject.resolve(sender, args[1]);
            stored = subject.problem == null ? mutes.find(subject.owner) : null;
            if (stored == null && subject.problem != null) {
                stored = mutes.findByName(args[1]);
                if (stored == null) {
                    say(sender, EnumChatFormatting.RED, subject.problem,
                            subject.problemArguments);
                    return;
                }
            }
        }
        if (stored == null && member != null) {
            // The stored label still finds a mute after a name change.
            stored = mutes.findByName(args[1]);
        }
        if (stored == null) {
            say(sender, EnumChatFormatting.RED, SAY + "unmute.not_muted", args[1]);
            return;
        }
        EntityPlayerMP online = LostTalesServerPlayers.findOnline(stored.getAccountId());
        if (sender instanceof EntityPlayerMP && stored.getAccountId().equals(
                ((EntityPlayerMP)sender).getUniqueID())) {
            say(sender, EnumChatFormatting.RED, SAY + "unmute.self");
            return;
        }
        String withheld = online != null ? withheldPower(sender, online)
                : withheldPower(sender, ChatAbsentReader.of(
                        stored.getAccountId(), stored.getAccountName()));
        if (withheld != null) {
            say(sender, EnumChatFormatting.RED, SAY + "unmute.withheld",
                    stored.getAccountName(), withheld);
            return;
        }
        ChatMuteEntry lifted = mutes.unmute(stored.getAccountId());
        if (lifted == null) {
            say(sender, EnumChatFormatting.RED, SAY + "unmute.not_muted", args[1]);
            return;
        }
        LostTalesChatService.sendAccessToModerators();
        say(sender, EnumChatFormatting.GREEN, SAY + "unmuted", lifted.getAccountName());
        if (online != null) {
            online.addChatMessage(new ChatComponentTranslation(
                    "chat.losttales.unmuted"));
        }
    }

    private static String accountName(UUID account, EntityPlayerMP online) {
        String name = online != null ? online.getCommandSenderName()
                : KnownAccounts.nameOf(account);
        return name.length() > 0 ? name : account.toString();
    }

    private void list(ICommandSender sender, ChatMuteWorldData mutes) {
        long now = System.currentTimeMillis();
        List<ChatMuteEntry> active = mutes.getActiveMutes(now);
        if (active.isEmpty()) {
            say(sender, EnumChatFormatting.GRAY, SAY + "mutes.none");
            return;
        }
        say(sender, EnumChatFormatting.GOLD, SAY + "mutes.header",
                Integer.valueOf(active.size()));
        for (ChatMuteEntry mute : active) {
            String name = mute.getAccountName().length() > 0
                    ? mute.getAccountName() : mute.getAccountId().toString();
            Object left = mute.isPermanent() ? words(SAY + "mutes.permanent")
                    : words(SAY + "mutes.left", ChatMuteDurations.remaining(
                            mute.getExpiresAtMillis() - now).component());
            boolean hasReason = mute.getReason().length() > 0;
            boolean hasMuter = mute.getMutedByName().length() > 0;
            if (hasReason && hasMuter) {
                say(sender, EnumChatFormatting.GRAY, SAY + "mutes.entry.because.by", name,
                        left, mute.getReason(), mute.getMutedByName());
            } else if (hasReason) {
                say(sender, EnumChatFormatting.GRAY, SAY + "mutes.entry.because", name,
                        left, mute.getReason());
            } else if (hasMuter) {
                say(sender, EnumChatFormatting.GRAY, SAY + "mutes.entry.by", name, left,
                        mute.getMutedByName());
            } else {
                say(sender, EnumChatFormatting.GRAY, SAY + "mutes.entry", name, left);
            }
        }
    }

    private void tellMuted(EntityPlayerMP target, ChatMuteEntry mute,
                           long now) {
        boolean hasReason = mute.getReason().length() > 0;
        if (mute.isPermanent()) {
            target.addChatMessage(hasReason
                    ? new ChatComponentTranslation(
                            "chat.losttales.muted.because", mute.getReason())
                    : new ChatComponentTranslation("chat.losttales.muted"));
            return;
        }
        IChatComponent remaining = ChatMuteDurations.remaining(
                mute.getExpiresAtMillis() - now).component();
        target.addChatMessage(hasReason
                ? new ChatComponentTranslation(
                        "chat.losttales.muted.timed.because", remaining,
                        mute.getReason())
                : new ChatComponentTranslation(
                        "chat.losttales.muted.timed", remaining));
    }

    static final class DiscordMember {
        static final String PREFIX = "discord:";
        final UUID senderId;
        final String label;

        private DiscordMember(UUID senderId, String label) {
            this.senderId = senderId;
            this.label = label;
        }

        static DiscordMember parse(String argument) {
            String value = argument == null ? "" : argument.trim();
            if (value.length() <= PREFIX.length() || !value.substring(0,
                    PREFIX.length()).equalsIgnoreCase(PREFIX)) {
                return null;
            }
            String who = value.substring(PREFIX.length()).trim();
            String userId = who;
            if (!isDiscordId(who)) {
                userId = LostTalesDiscordBridge.getInstance()
                        .findDiscordUserId(who);
                if (userId.length() == 0) {
                    return null;
                }
            }
            return new DiscordMember(
                    LostTalesChatMessagePacket.discordSenderId(userId),
                    PREFIX + who);
        }

        private static boolean isDiscordId(String value) {
            if (value.length() < 15 || value.length() > 20) {
                return false;
            }
            for (int index = 0; index < value.length(); index++) {
                if (!Character.isDigit(value.charAt(index))) {
                    return false;
                }
            }
            return true;
        }
    }

    private World resolveWorld(ICommandSender sender) {
        if (sender instanceof EntityPlayerMP) {
            return ((EntityPlayerMP) sender).worldObj;
        }
        return sender == null ? null : sender.getEntityWorld();
    }

    private void sendUsage(ICommandSender sender) {
        usage(sender, getCommandUsage(sender));
        usage(sender, "/losttales chat mute <player|discord:name|discord:id> "
                + "[30s|15m|2h|7d] [reason]");
        usage(sender, "/losttales chat unmute <player|discord:name|discord:id>");
        usage(sender, "/losttales chat mutes");
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args == null) {
            return null;
        }
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args,
                    "mute", "unmute", "mutes");
        }
        if (args.length == 2 && ("mute".equalsIgnoreCase(args[0])
                || "unmute".equalsIgnoreCase(args[0]))) {
            MinecraftServer server = MinecraftServer.getServer();
            if (server != null) {
                return getListOfStringsMatchingLastWord(args,
                        server.getAllUsernames());
            }
        }
        if (args.length == 3 && "mute".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args,
                    "30s", "15m", "1h", "12h", "1d", "7d");
        }
        return null;
    }
}
