package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.character.identity.PlayableIdentity;
import com.ninuna.losttales.character.identity.PlayableIdentityResolver;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.chat.ChatBroadcastMarkers;
import com.ninuna.losttales.character.server.CharacterJoin;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatPresentationMode;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.chat.ChatSystemLineClassifier;
import com.ninuna.losttales.chat.ChatPageIds;
import com.ninuna.losttales.compat.discord.DiscordGameEventRelay;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import cpw.mods.fml.common.FMLLog;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.event.ClickEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

// Patched by the coremod into ServerConfigurationManager.sendChatMsg and
// EntityPlayerMP.addChatMessage. If anything fails, the line goes out unchanged.
public final class LostTalesServerBroadcastHook {
    private static volatile boolean failureLogged;

    private static final long JOIN_LINE_WAIT_MILLIS = 60000L;
    private static final int MAX_WAITING_JOIN_LINES = 64;
    private static final Map<String, JoinLine> JOIN_LINES =
            new LinkedHashMap<String, JoinLine>();
    private static final String WHISPER_SUGGESTION = "/msg ";
    private static final long SHARED_COPY_MILLIS = 1000L;
    private static final int MAX_SHARED_COPIES = 16;
    private static final Map<String, SharedCopy> SHARED_COPIES =
            new LinkedHashMap<String, SharedCopy>();

    private LostTalesServerBroadcastHook() {}

    public static IChatComponent onBroadcast(IChatComponent message) {
        if (message == null) {
            return null;
        }
        IChatComponent line = message;
        long messageId = ChatMessageIds.NONE;
        try {
            line = namingTheAccount(message);
            if (aboutFirstVisit(line) || aboutInvisiblePlayer(line)) {
                return null;
            }
            ChatChannel channel = ChatSystemLineClassifier.classify(line);
            if (channel != null) {
                messageId = stamp(line, channel);
            }
        } catch (Throwable throwable) {
            logOnce("name", throwable);
        }
        try {
            DiscordGameEventRelay.onServerBroadcast(line, messageId);
        } catch (Throwable throwable) {
            logOnce("relay", throwable);
        }
        return line;
    }

    private static boolean aboutFirstVisit(IChatComponent line) {
        for (String account : namedAccounts(line)) {
            if (CharacterJoin.isWaitingAccount(account)) {
                if (ChatSystemLineClassifier.kindOf(line)
                        == ChatSystemLineClassifier.Kind.JOIN) {
                    CharacterJoin.holdJoinLine(account, line);
                }
                return true;
            }
        }
        return false;
    }

    private static boolean aboutInvisiblePlayer(IChatComponent line) {
        ChatSystemLineClassifier.Kind kind = ChatSystemLineClassifier.kindOf(line);
        if (kind != ChatSystemLineClassifier.Kind.JOIN
                && kind != ChatSystemLineClassifier.Kind.LEAVE) {
            return false;
        }
        String account = announcedAccount(line);
        EntityPlayerMP player = LostTalesServerPlayers.findOnline(account);
        if (player != null) {
            return ChatPresenceService.playsInvisible(player);
        }
        return kind == ChatSystemLineClassifier.Kind.JOIN
                && ChatArrivals.arrivesInvisible(account);
    }

    // The account is read from vanilla's /msg click on the name.
    static IChatComponent namingTheAccount(IChatComponent message) {
        ChatSystemLineClassifier.Kind kind = ChatSystemLineClassifier.kindOf(message);
        if (kind != ChatSystemLineClassifier.Kind.JOIN
                && kind != ChatSystemLineClassifier.Kind.LEAVE) {
            return message;
        }
        if (!(message instanceof ChatComponentTranslation)) {
            return message;
        }
        ChatComponentTranslation translation = (ChatComponentTranslation)message;
        Object[] arguments = translation.getFormatArgs();
        if (arguments == null) {
            return message;
        }
        Object[] renamed = arguments.clone();
        boolean changed = false;
        for (int index = 0; index < renamed.length; index++) {
            if (!(renamed[index] instanceof IChatComponent)) {
                continue;
            }
            IChatComponent name = (IChatComponent)renamed[index];
            String account = whisperedAccount(name);
            if (account != null) {
                ChatComponentText accountName = new ChatComponentText(account);
                accountName.setChatStyle(name.getChatStyle().createShallowCopy());
                renamed[index] = accountName;
                changed = true;
            }
        }
        if (!changed) {
            return message;
        }
        ChatComponentTranslation rebuilt =
                new ChatComponentTranslation(translation.getKey(), renamed);
        rebuilt.setChatStyle(message.getChatStyle().createShallowCopy());
        for (Object argument : renamed) {
            if (argument instanceof IChatComponent) {
                ((IChatComponent)argument).getChatStyle()
                        .setParentStyle(rebuilt.getChatStyle());
            }
        }
        for (Object sibling : message.getSiblings()) {
            if (sibling instanceof IChatComponent) {
                rebuilt.appendSibling((IChatComponent)sibling);
            }
        }
        return rebuilt;
    }

    public static IChatComponent onPlayerLine(EntityPlayerMP player,
                                              IChatComponent message) {
        if (player == null || message == null) {
            return message;
        }
        try {
            UUID account = player.getUniqueID();
            if (account == null
                    || (player.worldObj != null && player.worldObj.isRemote)) {
                return message;
            }
            if (ChatSystemLineClassifier.isAdminNotice(message)
                    && ChatConsoleCommandHandler.recordedJustNow(
                            ChatSystemLineClassifier.adminNoticeActor(message),
                            System.currentTimeMillis())
                    && ChatChannelPolicy.readsConsole(player)) {
                return null;
            }
            ChatChannel shared = ChatSystemLineClassifier.classify(message);
            if (shared == ChatChannel.GLOBAL || shared == ChatChannel.OOC) {
                stampCopy(message, shared);
                return message;
            }
            if (shared != ChatChannel.CONSOLE) {
                return message;
            }
            String typedIn = ChatCommandContexts.answerLine(account,
                    System.currentTimeMillis());
            if (typedIn.length() == 0) {
                return message;
            }
            String pageId = answerPage(typedIn,
                    LostTalesChatService.requesterFor(player));
            ChatChannel channel = ChatPageIds.channelOf(pageId);
            if (channel == null) {
                channel = ChatChannel.CONSOLE;
            }
            List<UUID> self = Collections.singletonList(account);
            List<ChatNamedPlayer> named = namedPlayers(message, channel);
            long messageId = record(message, channel, pageId, self,
                    ChatHistory.Audience.accounts(self, false), named);
            if (messageId != ChatMessageIds.NONE) {
                mark(message, messageId, named);
            }
        } catch (Throwable throwable) {
            logOnce("keep", throwable);
        }
        return message;
    }

    static String answerPage(String typedIn, ChatHistory.Requester reader) {
        String pageId = typedIn == null ? "" : typedIn.trim();
        String lower = pageId.toLowerCase(Locale.ROOT);
        if (reader == null || pageId.length() == 0) {
            return "";
        }
        if (lower.startsWith(ChatPageIds.NPC_PREFIX)) {
            return pageId;
        }
        if (lower.startsWith(ChatPageIds.WHISPER_PREFIX)) {
            return LostTalesChatService.readsConversation(reader,
                    ChatChannel.WHISPER, "") ? pageId : "";
        }
        ChatChannel channel = ChatPageIds.channelOf(pageId);
        return channel != null && LostTalesChatService.readsConversation(reader,
                channel, ChatPageIds.scopeOf(pageId)) ? pageId : "";
    }

    private static long stamp(IChatComponent message, ChatChannel channel) {
        List<UUID> recipients = onlineAccounts();
        if (recipients == null) {
            return ChatMessageIds.NONE;
        }
        List<ChatNamedPlayer> named = namedPlayers(message, channel);
        long messageId = record(message, channel, "", recipients,
                channel == ChatChannel.CONSOLE
                        ? ChatHistory.Audience.accounts(recipients, false)
                        : ChatHistory.Audience.everyone(), named);
        if (messageId == ChatMessageIds.NONE) {
            return ChatMessageIds.NONE;
        }
        if (ChatSystemLineClassifier.kindOf(message)
                == ChatSystemLineClassifier.Kind.JOIN) {
            noteJoinLine(announcedAccount(message), messageId);
        }
        mark(message, messageId, named);
        return messageId;
    }

    private static void stampCopy(IChatComponent message, ChatChannel channel) {
        String json = componentJson(message);
        if (json.length() == 0) {
            return;
        }
        long now = System.currentTimeMillis();
        SharedCopy copy;
        synchronized (SHARED_COPIES) {
            copy = SHARED_COPIES.get(json);
            if (copy != null && now - copy.stampedMillis > SHARED_COPY_MILLIS) {
                SHARED_COPIES.remove(json);
                copy = null;
            }
        }
        if (copy != null) {
            mark(message, copy.messageId, copy.named);
            return;
        }
        List<ChatNamedPlayer> named = namedPlayers(message, channel);
        List<UUID> recipients = onlineAccounts();
        if (recipients == null) {
            return;
        }
        long messageId = record(message, channel, "", recipients,
                ChatHistory.Audience.everyone(), named);
        if (messageId == ChatMessageIds.NONE) {
            return;
        }
        mark(message, messageId, named);
        synchronized (SHARED_COPIES) {
            SHARED_COPIES.put(json, new SharedCopy(messageId, named, now));
            Iterator<String> oldest = SHARED_COPIES.keySet().iterator();
            while (SHARED_COPIES.size() > MAX_SHARED_COPIES && oldest.hasNext()) {
                oldest.next();
                oldest.remove();
            }
        }
    }

    private static List<UUID> onlineAccounts() {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return null;
        }
        List<UUID> accounts = new ArrayList<UUID>();
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online = server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP player : online) {
            if (player != null && player.getUniqueID() != null) {
                accounts.add(player.getUniqueID());
            }
        }
        return accounts;
    }

    private static long record(IChatComponent message, ChatChannel channel,
                               String pageId, List<UUID> recipients,
                               ChatHistory.Audience audience,
                               List<ChatNamedPlayer> named) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return ChatMessageIds.NONE;
        }
        String text = ChatMessageValidator.cleaned(message.getUnformattedText());
        if (text.length() == 0) {
            return ChatMessageIds.NONE;
        }
        long messageId = ChatMessageIdAllocator.next();
        LostTalesChatMessagePacket record = new LostTalesChatMessagePacket(
                channel, LostTalesChatMessagePacket.SERVER_SENDER_ID,
                SERVER_NAME, SERVER_NAME, "",
                LostTalesColors.rgb(LostTalesColors.HUD_LABEL),
                ChatChannel.CONSOLE.getDisplayColor(), text,
                System.currentTimeMillis(), "", null, "", "", 0, true,
                messageId, ChatReplyReference.NONE, "")
                .withServerBody(componentJson(message), named)
                .withPageId(pageId);
        ChatHistory.record(messageId, LostTalesChatMessagePacket.SERVER_SENDER_ID,
                SERVER_NAME, null, record, recipients, audience);
        return messageId;
    }

    private static void mark(IChatComponent message, long messageId,
                             List<ChatNamedPlayer> named) {
        appendMark(message, ChatBroadcastMarkers.value(messageId));
        for (ChatNamedPlayer player : named) {
            String value = ChatBroadcastMarkers.namedValue(player);
            if (value != null) {
                appendMark(message, value);
            }
        }
    }

    private static void appendMark(IChatComponent message, String value) {
        ChatComponentText mark = new ChatComponentText("");
        mark.setChatStyle(mark.getChatStyle().setChatClickEvent(new ClickEvent(
                ClickEvent.Action.SUGGEST_COMMAND, value)));
        message.appendSibling(mark);
    }

    public static final String SERVER_NAME = "Server";

    public static synchronized long takeJoinLine(String account) {
        if (account == null) {
            return ChatMessageIds.NONE;
        }
        JoinLine line = JOIN_LINES.remove(account.toLowerCase(Locale.ROOT));
        if (line == null || System.currentTimeMillis() - line.notedMillis
                > JOIN_LINE_WAIT_MILLIS) {
            return ChatMessageIds.NONE;
        }
        return line.messageId;
    }

    public static synchronized void clear() {
        JOIN_LINES.clear();
        synchronized (SHARED_COPIES) {
            SHARED_COPIES.clear();
        }
    }

    static synchronized void noteJoinLine(String account, long messageId) {
        if (account == null || account.length() == 0) {
            return;
        }
        String key = account.toLowerCase(Locale.ROOT);
        JOIN_LINES.remove(key);
        JOIN_LINES.put(key, new JoinLine(messageId, System.currentTimeMillis()));
        Iterator<String> oldest = JOIN_LINES.keySet().iterator();
        while (JOIN_LINES.size() > MAX_WAITING_JOIN_LINES && oldest.hasNext()) {
            oldest.next();
            oldest.remove();
        }
    }

    static String announcedAccount(IChatComponent message) {
        if (!(message instanceof ChatComponentTranslation)) {
            return null;
        }
        Object[] args = ((ChatComponentTranslation)message).getFormatArgs();
        if (args == null || args.length == 0 || args[0] == null) {
            return null;
        }
        if (!(args[0] instanceof IChatComponent)) {
            return String.valueOf(args[0]).trim();
        }
        IChatComponent name = (IChatComponent)args[0];
        String account = whisperedAccount(name);
        return account != null ? account : name.getUnformattedText().trim();
    }

    static List<String> namedAccounts(IChatComponent message) {
        List<String> accounts = new ArrayList<String>();
        if (!(message instanceof ChatComponentTranslation)) {
            return accounts;
        }
        Object[] arguments = ((ChatComponentTranslation)message).getFormatArgs();
        if (arguments == null) {
            return accounts;
        }
        for (Object argument : arguments) {
            String account = argument instanceof IChatComponent
                    ? whisperedAccount((IChatComponent)argument) : null;
            if (account != null && !accounts.contains(account)) {
                accounts.add(account);
            }
        }
        return accounts;
    }

    private static String whisperedAccount(IChatComponent name) {
        ClickEvent click = name.getChatStyle() == null ? null
                : name.getChatStyle().getChatClickEvent();
        String suggestion = click == null
                || click.getAction() != ClickEvent.Action.SUGGEST_COMMAND
                ? null : click.getValue();
        if (suggestion == null || !suggestion.startsWith(WHISPER_SUGGESTION)) {
            return null;
        }
        String account = suggestion.substring(WHISPER_SUGGESTION.length()).trim();
        return account.length() > 0 ? account : null;
    }

    private static String componentJson(IChatComponent message) {
        try {
            String json = IChatComponent.Serializer.func_150696_a(message);
            return json == null ? "" : json;
        } catch (RuntimeException unwritable) {
            return "";
        }
    }

    private static List<ChatNamedPlayer> namedPlayers(IChatComponent message,
                                                      ChatChannel channel) {
        List<ChatNamedPlayer> named = new ArrayList<ChatNamedPlayer>();
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return named;
        }
        String text = ChatMessageValidator.cleaned(message.getUnformattedText());
        boolean asAccounts = channel.getPresentation()
                == ChatPresentationMode.OUT_OF_CHARACTER;
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online = server.getConfigurationManager().playerEntityList;
        for (EntityPlayerMP player : online) {
            if (named.size() >= ChatNamedPlayer.MAX_PER_LINE) {
                break;
            }
            if (player != null && (ChatNamedPlayer.names(text, accountOf(player))
                    || ChatNamedPlayer.names(text, player.getDisplayName()))) {
                named.add(asAccounts ? namedAccount(player) : namedPlayer(player));
            }
        }
        if (ChatSystemLineClassifier.kindOf(message)
                == ChatSystemLineClassifier.Kind.JOIN
                && named.size() < ChatNamedPlayer.MAX_PER_LINE) {
            ChatNamedPlayer joiner = ChatArrivals.take(announcedAccount(message));
            if (joiner != null
                    && ChatNamedPlayer.find(named, joiner.getAccount()) == null) {
                named.add(joiner);
            }
        }
        return named;
    }

    public static ChatNamedPlayer namedPlayer(EntityPlayerMP player) {
        String account = accountOf(player);
        PlayableIdentityResolver.Resolution identity =
                PlayableIdentityResolver.resolve(player);
        RoleplayCharacter character = identity.isAvailable()
                ? identity.getCharacter() : null;
        String identityName = character == null ? account
                : PlayableIdentity.displayName(character, account);
        return new ChatNamedPlayer(player.getUniqueID(), account,
                character == null ? null : character.getCharacterId(),
                identityName,
                character == null ? "" : character.getSkinId());
    }

    public static ChatNamedPlayer namedAs(EntityPlayerMP player,
                                          RoleplayCharacter character) {
        String account = accountOf(player);
        return new ChatNamedPlayer(player.getUniqueID(), account,
                character == null ? null : character.getCharacterId(),
                character == null ? account
                        : PlayableIdentity.displayName(character, account),
                character == null ? "" : character.getSkinId());
    }

    public static ChatNamedPlayer namedAccount(EntityPlayerMP player) {
        return ChatNamedPlayer.account(player.getUniqueID(), accountOf(player));
    }

    private static String accountOf(EntityPlayerMP player) {
        return player.getGameProfile() == null
                ? player.getCommandSenderName()
                : player.getGameProfile().getName();
    }

    private static void logOnce(String what, Throwable throwable) {
        if (!failureLogged) {
            failureLogged = true;
            FMLLog.warning("[losttales] Could not %s a server broadcast: %s",
                    what, throwable);
        }
    }

    private static final class SharedCopy {
        final long messageId;
        final List<ChatNamedPlayer> named;
        final long stampedMillis;

        SharedCopy(long messageId, List<ChatNamedPlayer> named,
                   long stampedMillis) {
            this.messageId = messageId;
            this.named = named;
            this.stampedMillis = stampedMillis;
        }
    }

    private static final class JoinLine {
        final long messageId;
        final long notedMillis;

        JoinLine(long messageId, long notedMillis) {
            this.messageId = messageId;
            this.notedMillis = notedMillis;
        }
    }
}
