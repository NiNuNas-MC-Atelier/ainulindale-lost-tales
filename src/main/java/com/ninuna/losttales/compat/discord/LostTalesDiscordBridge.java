package com.ninuna.losttales.compat.discord;

import com.google.gson.JsonObject;
import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatCodeNames;
import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.chat.ChatDeliveryMark;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.chat.ChatPresence;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.chat.emoji.ChatForeignEmoji;
import com.ninuna.losttales.chat.profanity.ChatProfanityCatalog;
import com.ninuna.losttales.chat.profanity.ChatProfanityFilter;
import com.ninuna.losttales.chat.profanity.ChatProfanityMode;
import com.ninuna.losttales.chat.server.ChatChannelPolicy;
import com.ninuna.losttales.chat.server.ChatHistory;
import com.ninuna.losttales.chat.server.ChatIdentitySelection;
import com.ninuna.losttales.chat.server.ChatMemberWatches;
import com.ninuna.losttales.chat.server.ChatServerStatus;
import com.ninuna.losttales.chat.server.ChatReactions;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import com.ninuna.losttales.chat.server.LostTalesServerBroadcastHook;
import com.ninuna.losttales.compat.discord.gateway.DiscordGatewayClient;
import com.ninuna.losttales.compat.discord.gateway.DiscordGatewayProtocol;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.config.server.LostTalesServerConfigService;
import com.ninuna.losttales.config.server.ServerConfigApplyResult;
import com.ninuna.losttales.config.server.ServerConfigChange;
import com.ninuna.losttales.config.server.ServerConfigSnapshot;
import com.ninuna.losttales.core.LostTalesClassTransformer;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesChatDeliveryMarkPacket;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.network.packet.LostTalesChatPresenceSyncPacket;
import com.ninuna.losttales.util.LostTalesLangFile;
import com.ninuna.losttales.util.LostTalesLanguages;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import com.ninuna.losttales.util.LostTalesWords;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

// The server's own Discord bridge, without a library. The server thread only touches the worker's
// bounded queues. The token and webhook URLs are never logged, and any error fails closed.
public final class LostTalesDiscordBridge {
    private static final LostTalesDiscordBridge INSTANCE =
            new LostTalesDiscordBridge();
    private static final int MAX_QUEUED_INBOUND = 256;
    static final int MAX_QUEUED_OUTBOUND = 256;
    private static final long TYPING_INTERVAL_MILLIS = 8000L;
    private static final int MAX_INBOUND_PER_TICK = 8;
    private static final int MAX_MARKS_PER_TICK = 16;
    private static final int MAX_QUEUED_MARKS = 256;
    private static final int MAX_RECENT_AUTHORS = 256;
    private static final long MIN_BACKOFF_MILLIS =
            DiscordOutboundLanes.MIN_RETRY_MILLIS;
    private static final long MAX_BACKOFF_MILLIS =
            DiscordOutboundLanes.MAX_RETRY_MILLIS;
    private static final int MAX_SEND_ATTEMPTS = 5;
    private static final long MIN_PASS_GAP_MILLIS = 250L;
    private static final long SPENT = 0L;
    private static final long DELIVERED = -1L;
    private static final long STOP_JOIN_MILLIS = 5000L;

    private final Queue<Inbound> inbound = new ConcurrentLinkedQueue<Inbound>();
    private final AtomicInteger inboundCount = new AtomicInteger();
    private volatile DiscordMessageLinks links = new DiscordMessageLinks();
    // Lets an operator mute a member by the name they see. Written by the worker, read by the mute
    // command.
    private final LinkedHashMap<String, String> recentAuthors =
            new LinkedHashMap<String, String>();
    private final DiscordGameEventRelay relay = new DiscordGameEventRelay();
    private volatile DiscordChannelLinks channelLinks = DiscordChannelLinks.EMPTY;
    private Set<String> closedAtStart = Collections.emptySet();
    private final DiscordChannelCap channelCap = new DiscordChannelCap();
    private volatile DiscordGatewayClient gateway;
    private volatile boolean gatewayLive;
    private volatile String applicationId = "";
    private final Map<String, String> lastSeenByChannel =
            new ConcurrentHashMap<String, String>();
    private final LinkedHashSet<String> recentInboundIds = new LinkedHashSet<String>();
    private static final int MAX_RECENT_INBOUND_IDS = 512;
    private final DiscordHeardLines heard = new DiscordHeardLines();
    private final DiscordLiveReactions liveReactions = new DiscordLiveReactions();
    private volatile DiscordTopicMemory topics = new DiscordTopicMemory();
    private final AtomicBoolean connectedThisRun = new AtomicBoolean();
    private final AtomicInteger gatewayDrops = new AtomicInteger();
    private final AtomicInteger gatewayReturns = new AtomicInteger();
    private static final DiscordChannelLinks.Warnings LOG_WARNINGS =
            new DiscordChannelLinks.Warnings() {
                @Override
                public void warn(String message) {
                    FMLLog.warning("[%s] %s", LostTalesMetaData.MOD_ID, message);
                }

                @Override
                public void refuse(String message) {
                    FMLLog.severe("[%s] %s", LostTalesMetaData.MOD_ID, message);
                }
            };
    private static final DiscordCopyLiveness.Places HISTORY =
            new DiscordCopyLiveness.Places() {
                @Override
                public ChatChannel channelOf(long messageId) {
                    return ChatHistory.channelOf(messageId);
                }

                @Override
                public String factionScopeOf(long messageId) {
                    return ChatHistory.factionScopeOf(messageId);
                }
            };
    private volatile boolean statusRefreshRequested;
    private volatile Worker worker;
    private boolean registered;
    private boolean relayRegistered;
    private final List<Worker> retiring = new ArrayList<Worker>();
    private final Set<String> busySaid =
            Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    private final DiscordGuildDirectory directory = new DiscordGuildDirectory();
    private final DiscordTypers typers = new DiscordTypers();
    private final DiscordMemberDirectory members = new DiscordMemberDirectory();
    private final DiscordPingBudget pingBudget = new DiscordPingBudget();
    private final DiscordPingBudget inboundPingBudget = new DiscordPingBudget();
    private final DiscordMemberStatuses memberStatuses = new DiscordMemberStatuses();
    private final AtomicBoolean membersRefused = new AtomicBoolean();
    private int memberTicks;
    private static final int MEMBER_STEP_TICKS = 20;
    private volatile String commandsLanguage = "";
    private final Set<String> commandGuilds =
            Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    private final Queue<LinkResult> linkResults = new ConcurrentLinkedQueue<LinkResult>();
    static final String WEBHOOK_NAME_KEY = "chat.losttales.discord.webhook.name";
    private static final String LINKS_KEY = "channelLinks";

    private LostTalesDiscordBridge() {}

    public static LostTalesDiscordBridge getInstance() {
        return INSTANCE;
    }

    public synchronized void start() {
        this.closedAtStart = closedChannels();
        boolean enabled = LostTalesConfig.discordEnabled;
        boolean botPresent = LostTalesConfig.discordBotToken.trim().length() > 0;
        DiscordChannelLinks configured = enabled
                ? DiscordChannelLinks.parse(LostTalesConfig.discordChannelLinks,
                        botPresent, LOG_WARNINGS)
                : DiscordChannelLinks.EMPTY;
        boolean manages = enabled && LostTalesConfig.discordChannelStatus && botPresent
                && !configured.channels().isEmpty();
        releaseTopics(configured, manages, botPresent);
        keepSeenOfChannelsStillRead(this.lastSeenByChannel, this.channelLinks, configured);
        this.heard.keepOnly(channelsRead(configured));
        retire();
        if (!LostTalesConfig.discordLanguage.equals(this.commandsLanguage)) {
            this.commandGuilds.clear();
            this.commandsLanguage = LostTalesConfig.discordLanguage;
        }
        if (!enabled) {
            forgetInbound();
            return;
        }
        this.channelLinks = configured;
        boolean reads = configured.readsAnything();
        boolean posts = configured.sendsAnything();
        boolean pairs = botPresent && LostTalesConfig.discordGateway
                && LostTalesConfig.discordSlashCommands;
        if (!reads && !posts && !manages && !pairs) {
            FMLLog.warning("[%s] The Discord bridge is on, but no link reads a channel, posts"
                    + " to a webhook or keeps a topic, and without the bot's slash commands no"
                    + " channel can be linked. Nothing will be relayed", LostTalesMetaData.MOD_ID);
            forgetInbound();
            return;
        }
        if (!this.registered) {
            FMLCommonHandler.instance().bus().register(this);
            this.registered = true;
        }
        // Registered only while a worker runs, or the relay would queue notices nobody sends.
        FMLCommonHandler.instance().bus().register(this.relay);
        this.relayRegistered = true;
        if (posts && (LostTalesConfig.discordDeathMessages
                || LostTalesConfig.discordAchievements)
                && !Boolean.getBoolean(LostTalesClassTransformer
                        .SERVER_BROADCAST_ACTIVE_PROPERTY)) {
            // Deaths and achievements come from the broadcast seam, which only the coremod opens.
            FMLLog.warning("[%s] The server broadcast transformer is not active, so deaths and"
                    + " achievements will not reach Discord", LostTalesMetaData.MOD_ID);
        }
        Worker started = new Worker(configured, reads, posts, manages);
        this.worker = started;
        started.start();
        requestStatusRefresh();
        boolean listsMembers = LostTalesConfig.discordMemberList
                && !configured.channels().isEmpty();
        if (botPresent && LostTalesConfig.discordGateway
                && (reads || LostTalesConfig.discordSlashCommands || listsMembers)) {
            if (listsMembers) {
                this.members.watch(configured.channels());
            }
            GatewayListener listener = new GatewayListener(configured);
            DiscordGatewayClient client = new DiscordGatewayClient(
                    LostTalesConfig.discordBotToken.trim(), listsMembers, listener);
            listener.client = client;
            this.gateway = client;
            client.start();
        }
        FMLLog.info("[%s] Discord bridge started (%s%s): %s", LostTalesMetaData.MOD_ID,
                reads && posts ? "both ways" : reads ? "Discord to game"
                        : posts ? "game to Discord"
                        : manages ? "topic only" : "no links yet, ready to link",
                manages && (reads || posts) ? ", channel topic" : "",
                configured.describeForLog());
    }

    // An unlinked channel would keep showing the server as online, so it gets one offline update.
    private void releaseTopics(DiscordChannelLinks next, boolean nextManages,
                               boolean botPresent) {
        Worker running = this.worker;
        if (running == null || !botPresent) {
            return;
        }
        for (String channelId : topicsLeft(running.statuses.keySet(), next, nextManages)) {
            running.statuses.get(channelId).requestLast(DiscordServerNotices
                    .offlineTopic(wordsOf(running.channelLinks.linkOfChannel(channelId))));
        }
    }

    static List<String> topicsLeft(Collection<String> kept, DiscordChannelLinks next,
                                   boolean nextManages) {
        List<String> left = new ArrayList<String>();
        for (String channelId : kept) {
            if (!nextManages || !next.channels().contains(channelId)) {
                left.add(channelId);
            }
        }
        return left;
    }

    private void retire() {
        Worker running = this.worker;
        this.worker = null;
        DiscordGatewayClient client = this.gateway;
        this.gateway = null;
        this.gatewayLive = false;
        if (client != null) {
            client.shutdown();
        }
        this.applicationId = "";
        this.members.clear();
        this.membersRefused.set(false);
        this.memberTicks = 0;
        this.typers.clear();
        this.statusRefreshRequested = false;
        this.channelLinks = DiscordChannelLinks.EMPTY;
        if (this.relayRegistered) {
            FMLCommonHandler.instance().bus().unregister(this.relay);
            this.relayRegistered = false;
        }
        if (running != null) {
            running.shutdown();
            this.retiring.add(running);
        }
    }

    public synchronized void stop() {
        retire();
        if (this.registered) {
            FMLCommonHandler.instance().bus().unregister(this);
            this.registered = false;
        }
        long deadline = System.currentTimeMillis() + STOP_JOIN_MILLIS;
        for (Worker old : this.retiring) {
            try {
                old.join(Math.max(1L, deadline - System.currentTimeMillis()));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
            if (old.isAlive()) {
                FMLLog.warning("[%s] The Discord bridge did not finish its last posts within %d"
                        + " ms, leaving them", LostTalesMetaData.MOD_ID,
                        Long.valueOf(STOP_JOIN_MILLIS));
            }
            sendMarks(old, MAX_QUEUED_MARKS);
            old.forgetIntake();
        }
        this.retiring.clear();
        forgetRun();
        forgetReading();
        this.closedAtStart = Collections.emptySet();
    }

    private void forgetRun() {
        this.heard.clear();
        this.liveReactions.clear();
        this.connectedThisRun.set(false);
    }

    private void forgetReading() {
        this.lastSeenByChannel.clear();
        synchronized (this.recentInboundIds) {
            this.recentInboundIds.clear();
        }
        forgetInbound();
        synchronized (this.recentAuthors) {
            this.recentAuthors.clear();
        }
        this.busySaid.clear();
    }

    public synchronized boolean restartIfGatesMoved() {
        if (closedChannels().equals(this.closedAtStart)) {
            return false;
        }
        start();
        return true;
    }

    static Set<String> closedChannels() {
        Set<String> closed = new TreeSet<String>();
        for (ChatChannel channel : ChatChannel.values()) {
            if (channel.isBridgeable()
                    && !DiscordBridgePolicy.isOpenToTheBridge(channel)) {
                closed.add(channel.getId());
            }
        }
        return closed;
    }

    static void keepSeenOfChannelsStillRead(Map<String, String> lastSeen,
                                            DiscordChannelLinks before,
                                            DiscordChannelLinks after) {
        Set<String> stillRead = channelsRead(before);
        stillRead.retainAll(channelsRead(after));
        lastSeen.keySet().retainAll(stillRead);
    }

    static Set<String> channelsRead(DiscordChannelLinks channelLinks) {
        Set<String> read = new HashSet<String>();
        for (DiscordChannelLink channelLink : channelLinks.reading()) {
            read.add(channelLink.getDiscordChannelId());
        }
        return read;
    }

    private DiscordTopicPacing pacingOf(String channelId) {
        return this.topics.pacingOf(channelId);
    }

    static LostTalesWords defaultWords() {
        return LostTalesLanguages.words(LostTalesConfig.discordLanguage);
    }

    static LostTalesWords wordsOf(DiscordChannelLink channelLink) {
        return channelLink == null ? defaultWords()
                : LostTalesLanguages.words(channelLink.languageOr(LostTalesConfig.discordLanguage));
    }

    private LostTalesWords wordsOfChannel(String discordChannelId) {
        Worker running = this.worker;
        return wordsOf(running == null ? null
                : running.channelLinks.linkOfChannel(discordChannelId));
    }

    private void forgetInbound() {
        this.inbound.clear();
        this.inboundCount.set(0);
    }

    // After the chat history is restored, since only links to messages it still holds come back.
    public synchronized void restoreSaved(MinecraftServer server) {
        DiscordMessageLinks fresh = new DiscordMessageLinks();
        DiscordTopicMemory freshTopics = new DiscordTopicMemory();
        this.links = fresh;
        this.topics = freshTopics;
        DiscordMessageLinkStorage.restore(server, fresh, freshTopics);
    }

    public synchronized void releaseSaved() {
        DiscordMessageLinkStorage.release();
        this.links = new DiscordMessageLinks();
        this.topics = new DiscordTopicMemory();
    }

    public boolean isRunning() {
        Worker running = this.worker;
        return running != null && running.isAlive();
    }

    public boolean isPosting() {
        Worker running = this.worker;
        return running != null && running.posts;
    }

    public void relayToDiscord(ChatChannel channel, String factionId,
                               DiscordPostName name, String avatarUrl,
                               String message, long messageId,
                               ChatReplyReference reply, UUID senderId,
                               List<ChatNamedPlayer> named) {
        Worker running = this.worker;
        if (running == null || !running.posts || name == null || message == null
                || message.length() == 0) {
            return;
        }
        long queuedAt = System.currentTimeMillis();
        List<ChatNamedPlayer> pings = pingsOf(named);
        List<Outbound> copies = new ArrayList<Outbound>();
        for (DiscordChannelLink channelLink : running.channelLinks.forGame(channel, factionId)) {
            if (channelLink.sendsToDiscord()) {
                copies.add(new Outbound(Outbound.Kind.POST, name,
                        avatarUrl, message, messageId,
                        reply == null ? ChatReplyReference.NONE : reply, null,
                        channelLink.id(), channel, factionId, senderId, queuedAt,
                        "", pings));
            }
        }
        if (!copies.isEmpty() && !enqueueOutbound(running, copies)) {
            sendMark(new DiscordDeliveryTracker.Mark(senderId, messageId,
                    ChatDeliveryMark.State.FAILED,
                    ChatDeliveryMark.Reason.QUEUE_FULL));
        }
    }

    public void announce(DiscordNotice notice, long messageId,
                         ChatChannel channel) {
        Worker running = this.worker;
        if (running == null || notice == null || notice.isEmpty()
                || !isEnabled(notice.getKind())
                || !DiscordBridgePolicy.isOpenToTheBridge(channel)) {
            return;
        }
        Set<String> webhooks = new HashSet<String>();
        for (DiscordChannelLink destination : running.channelLinks.forGame(channel, "")) {
            if (destination.sendsToDiscord()
                    && webhooks.add(destination.getWebhookUrl())) {
                enqueueOutbound(running, new Outbound(Outbound.Kind.POST, null, "",
                        "", messageId, ChatReplyReference.NONE,
                        notice, destination.id(), channel, ""));
            }
        }
    }

    private static boolean isEnabled(DiscordNotice.Kind kind) {
        switch (kind) {
            case PLAYER_DIED:
                return LostTalesConfig.discordDeathMessages;
            case ACHIEVEMENT:
                return LostTalesConfig.discordAchievements;
            default:
                return LostTalesConfig.discordJoinsAndLeaves;
        }
    }

    // Queued behind everything outbound, so an edit always finds the link its own post registered.
    public void relayEdit(long messageId, String message) {
        if (message == null || message.length() == 0 || !isPosting()) {
            return;
        }
        ChatChannel channel = ChatHistory.channelOf(messageId);
        if (DiscordBridgePolicy.isOpenToTheBridge(channel)) {
            enqueueOutbound(new Outbound(Outbound.Kind.EDIT, null, "",
                    message, messageId, ChatReplyReference.NONE, null,
                    "", channel, ChatHistory.factionScopeOf(messageId), null,
                    0L, "", discordMembersOf(ChatHistory.namedPlayersOf(messageId)),
                    null, null, discordLineOf(messageId)));
        }
    }

    private static DiscordInboundLine discordLineOf(long messageId) {
        ChatNamedPlayer author = ChatHistory.authorOf(messageId);
        if (author == null || LostTalesChatMessagePacket
                .discordUserIdOf(author.getPlayerId()).length() == 0) {
            return null;
        }
        DiscordInboundLine line = DiscordInboundBody.lineOf(ChatHistory.bodyOf(messageId));
        return line == null || !line.hasMarks() ? null : line;
    }

    private static List<ChatNamedPlayer> pingsOf(List<ChatNamedPlayer> named) {
        return LostTalesConfig.discordPingMembers ? discordMembersOf(named)
                : Collections.<ChatNamedPlayer>emptyList();
    }

    private static List<ChatNamedPlayer> discordMembersOf(List<ChatNamedPlayer> named) {
        List<ChatNamedPlayer> members = new ArrayList<ChatNamedPlayer>();
        if (named != null) {
            for (ChatNamedPlayer player : named) {
                if (player != null && LostTalesChatMessagePacket
                        .discordUserIdOf(player.getPlayerId()).length() > 0) {
                    members.add(player);
                }
            }
        }
        return members;
    }

    public void relayDelete(long messageId, ChatChannel channel,
                            String factionScope) {
        if (DiscordBridgePolicy.isOpenToTheBridge(channel)) {
            enqueueOutbound(new Outbound(Outbound.Kind.DELETE, null, "", "",
                    messageId, ChatReplyReference.NONE, null, "", channel,
                    factionScope));
        }
    }

    public void relayReaction(long messageId, String emoji,
                              ChatReactions.Stand before,
                              ChatReactions.Stand after) {
        String form = ChatForeignEmoji.discordForm(emoji);
        if (form.length() == 0 || !isPosting()) {
            return;
        }
        ChatChannel channel = ChatHistory.channelOf(messageId);
        if (DiscordBridgePolicy.isOpenToTheBridge(channel)) {
            enqueueOutbound(new Outbound(Outbound.Kind.REACTION, null, "", form,
                    messageId, ChatReplyReference.NONE, null, "", channel,
                    ChatHistory.factionScopeOf(messageId), null, 0L, "",
                    Collections.<ChatNamedPlayer>emptyList(), before, after, null));
        }
    }

    private void enqueueOutbound(Outbound entry) {
        enqueueOutbound(this.worker, entry);
    }

    private boolean enqueueOutbound(Worker running, Outbound entry) {
        return enqueueOutbound(running, Collections.singletonList(entry));
    }

    // All or nothing, since the posts of one line belong together. Each worker has its own intake,
    // so one that finishes after a reload can't take the next worker's entries.
    private boolean enqueueOutbound(Worker running, List<Outbound> entries) {
        if (running == null || !running.posts || entries.isEmpty()
                || running.outboundCount.get() + entries.size()
                        > MAX_QUEUED_OUTBOUND) {
            return false;
        }
        running.outboundCount.addAndGet(entries.size());
        running.outbound.addAll(entries);
        running.wake();
        return true;
    }

    // Presence only, no text crosses. At most one ping per link per #TYPING_INTERVAL_MILLIS.
    public void relayTyping(ChatChannel channel, String factionId) {
        Worker running = this.worker;
        if (running == null) {
            return;
        }
        boolean asked = false;
        for (DiscordChannelLink channelLink : running.channelLinks.forGame(channel, factionId)) {
            if (channelLink.sendsToDiscord()) {
                running.typingRequests.add(channelLink.id());
                asked = true;
            }
        }
        if (asked) {
            running.wake();
        }
    }

    public String findDiscordUserId(String displayName) {
        String key = displayName == null ? ""
                : displayName.trim().toLowerCase(Locale.ROOT);
        if (key.length() == 0) {
            return "";
        }
        synchronized (this.recentAuthors) {
            String id = this.recentAuthors.get(key);
            return id == null ? "" : id;
        }
    }

    private void rememberAuthor(String displayName, String authorId) {
        if (authorId == null || authorId.length() == 0) {
            return;
        }
        String key = displayName.toLowerCase(Locale.ROOT);
        synchronized (this.recentAuthors) {
            this.recentAuthors.remove(key);
            this.recentAuthors.put(key, authorId);
            while (this.recentAuthors.size() > MAX_RECENT_AUTHORS) {
                Iterator<String> oldest =
                        this.recentAuthors.keySet().iterator();
                oldest.next();
                oldest.remove();
            }
        }
    }

    public void requestStatusRefresh() {
        this.statusRefreshRequested = true;
    }

    public void onServerStopping() {
        Worker running = this.worker;
        if (running != null && running.manages) {
            for (Map.Entry<String, DiscordChannelStatus> status : running.statuses.entrySet()) {
                status.getValue().requestLast(DiscordServerNotices.offlineTopic(
                        wordsOf(running.channelLinks.linkOfChannel(status.getKey()))));
            }
        }
        this.statusRefreshRequested = false;
    }

    private void requestTopics() {
        Worker running = this.worker;
        if (running == null) {
            return;
        }
        for (Map.Entry<String, DiscordChannelStatus> status : running.statuses.entrySet()) {
            LostTalesWords words = wordsOf(running.channelLinks.linkOfChannel(status.getKey()));
            List<String> parts = ChatServerStatus.topicParts(words);
            if (!parts.isEmpty()) {
                status.getValue().request(DiscordServerNotices.onlineTopic(words, parts));
            }
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event == null || event.phase != TickEvent.Phase.START) {
            return;
        }
        sendRetiringMarks();
        Worker running = this.worker;
        if (running == null) {
            return;
        }
        int delivered = 0;
        Inbound message;
        while (delivered < MAX_INBOUND_PER_TICK
                && (message = this.inbound.poll()) != null) {
            this.inboundCount.decrementAndGet();
            try {
                deliver(message);
            } catch (RuntimeException exception) {
                FMLLog.warning("[%s] Could not deliver a Discord message: %s",
                        LostTalesMetaData.MOD_ID, DiscordHttp.describe(exception));
            }
            delivered++;
        }
        for (DiscordTypers.Typer typer : this.typers.due(System.currentTimeMillis())) {
            tellTyping(typer, true);
        }
        sendMarks(running, MAX_MARKS_PER_TICK);
        if (this.statusRefreshRequested && running.manages) {
            this.statusRefreshRequested = false;
            requestTopics();
        }
        reportCappedLines();
        if (++this.memberTicks >= MEMBER_STEP_TICKS) {
            this.memberTicks = 0;
            stepMembers();
        }
        // Last, since saving a link restarts the bridge under this tick.
        LinkResult linked = this.linkResults.poll();
        if (linked != null) {
            completeLink(linked);
        }
    }

    private void reportCappedLines() {
        Map<String, Integer> dropped = this.channelCap.takeReport(monotonicMillis());
        for (Map.Entry<String, Integer> entry : dropped.entrySet()) {
            DiscordChannelLink channelLink = this.channelLinks.readerOf(entry.getKey());
            FMLLog.warning("[%s] Discord channel %s (%s) sent more than %d lines in five"
                    + " seconds. %d of its lines were dropped in the last minute",
                    LostTalesMetaData.MOD_ID, entry.getKey(),
                    channelLink == null ? "no longer linked" : channelLink.id(),
                    Integer.valueOf(linesPerChannel()), entry.getValue());
        }
    }

    private static int linesPerChannel() {
        return Math.max(1, Math.min(DiscordChannelCap.MOST_LINES,
                LostTalesConfig.discordLinesPerChannel));
    }

    private synchronized void sendRetiringMarks() {
        Iterator<Worker> each = this.retiring.iterator();
        while (each.hasNext()) {
            Worker old = each.next();
            boolean finished = !old.isAlive();
            sendMarks(old, MAX_MARKS_PER_TICK);
            if (finished && old.marks.isEmpty()) {
                each.remove();
            }
        }
    }

    private static void sendMarks(Worker from, int limit) {
        int handled = 0;
        DiscordDeliveryTracker.Mark mark;
        while (handled < limit && (mark = from.marks.poll()) != null) {
            from.markCount.decrementAndGet();
            sendMark(mark);
            handled++;
        }
    }

    private static void sendMark(DiscordDeliveryTracker.Mark mark) {
        if (mark.senderId == null || !ChatMessageIds.isServerId(mark.messageId)) {
            return;
        }
        EntityPlayerMP sender = LostTalesServerPlayers.findOnline(mark.senderId);
        if (sender == null) {
            return;
        }
        try {
            LostTalesNetworkHandler.CHANNEL.sendTo(new LostTalesChatDeliveryMarkPacket(
                    mark.messageId, mark.state, mark.reason), sender);
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Could not tell a player how their Discord post "
                    + "is going: %s", LostTalesMetaData.MOD_ID, DiscordHttp.describe(exception));
        }
    }

    private void deliver(Inbound message) {
        if (message.kind == Inbound.Kind.COMMAND) {
            answerCommand(message.interaction);
            return;
        }
        if (message.kind == Inbound.Kind.EDIT) {
            long target = liveTarget(message);
            if (target != ChatMessageIds.NONE) {
                LostTalesChatService.editFromDiscord(target, message.text,
                        message.body);
            }
            return;
        }
        if (message.kind == Inbound.Kind.REACT_ADD
                || message.kind == Inbound.Kind.REACT_REMOVE
                || message.kind == Inbound.Kind.REACT_CLEAR) {
            long target = liveTarget(message);
            if (target != ChatMessageIds.NONE) {
                String emoji = message.text.length() == 0 ? null
                        : message.text;
                if (message.kind == Inbound.Kind.REACT_CLEAR) {
                    LostTalesChatService.clearDiscordReactions(target, emoji,
                            message.emojiId, message.discordChannelId);
                } else {
                    LostTalesChatService.reactFromDiscord(target,
                            message.authorId, message.name, emoji,
                            message.emojiId, message.discordChannelId,
                            message.kind == Inbound.Kind.REACT_ADD);
                }
            }
            return;
        }
        if (message.kind == Inbound.Kind.REACT_SET) {
            long target = liveTarget(message);
            if (target != ChatMessageIds.NONE) {
                LostTalesChatService.setDiscordReactions(target,
                        message.text.length() == 0 ? null : message.text,
                        message.emojiId, message.discordChannelId,
                        message.reactors, message.complete);
            }
            return;
        }
        if (message.kind == Inbound.Kind.DELETE) {
            long target = liveTarget(message);
            if (target != ChatMessageIds.NONE) {
                LostTalesChatService.deleteFromDiscord(target);
            }
            return;
        }
        if (message.kind == Inbound.Kind.TYPING) {
            DiscordTypers.Typer typer = this.typers.typing(message.discordChannelId,
                    message.authorId, message.name, System.currentTimeMillis());
            if (typer != null) {
                tellTyping(typer, true);
            }
            return;
        }
        DiscordTypers.Typer stopped = this.typers.stopped(message.discordChannelId,
                message.authorId);
        if (stopped != null) {
            tellTyping(stopped, false);
        }
        DiscordChannelLink channelLink = this.channelLinks.readerOf(message.discordChannelId);
        if (channelLink == null) {
            return;
        }
        String destination = channelDestination(channelLink.getDiscordChannelId());
        long referenced = DiscordCopyLiveness.quotedBy(this.links, this.channelLinks,
                HISTORY, message.referencedDiscordId, message.discordChannelId);
        ChatReplyReference reply = referenced == ChatMessageIds.NONE
                ? ChatReplyReference.NONE
                : ChatHistory.quoteForDiscordChannel(referenced);
        String guild = this.directory.guildNameOfChannel(message.discordChannelId);
        long messageId = LostTalesChatService.sendFromDiscord(
                channelLink.getChannel(), channelLink.getFactionScope(),
                message.name, guild, message.authorId, message.text, message.body,
                reply);
        if (!ChatMessageIds.isServerId(messageId)) {
            return;
        }
        this.links.link(messageId, message.discordId, "", destination, "");
        relayBetweenDiscords(channelLink, messageId,
                DiscordPostName.discordMember(message.name, guild), message.avatarUrl,
                message.line, reply, message.discordChannelId);
    }

    // Skips the channel it came from.
    private void relayBetweenDiscords(DiscordChannelLink origin, long messageId,
                                      DiscordPostName name, String avatarUrl,
                                      DiscordInboundLine line, ChatReplyReference reply,
                                      String originChannelId) {
        Worker running = this.worker;
        if (running == null || !running.posts || line == null) {
            return;
        }
        String text = DiscordMessageSanitizer.outbound(line.getText());
        List<Outbound> copies = new ArrayList<Outbound>();
        for (DiscordChannelLink channelLink : running.channelLinks.forGame(
                origin.getChannel(), origin.getFactionScope())) {
            if (channelLink.sendsToDiscord()
                    && !originChannelId.equals(channelLink.getDiscordChannelId())) {
                copies.add(new Outbound(Outbound.Kind.POST, name, avatarUrl,
                        text, messageId, reply, null, channelLink.id(),
                        origin.getChannel(), origin.getFactionScope(), null,
                        System.currentTimeMillis(), originChannelId,
                        Collections.<ChatNamedPlayer>emptyList(), null, null,
                        line.hasMarks() ? line : null));
            }
        }
        if (!copies.isEmpty()) {
            enqueueOutbound(running, copies);
        }
    }

    private long liveTarget(Inbound message) {
        return DiscordCopyLiveness.inboundTarget(this.links, this.channelLinks,
                HISTORY, message.discordId, message.discordChannelId);
    }

    private static String channelDestination(String discordChannelId) {
        return DiscordCopyLiveness.CHANNEL_PREFIX + discordChannelId;
    }

    private DiscordMessageLinkRewriter.Resolver linkResolver(
            final DiscordChannelLinks bound) {
        return new DiscordMessageLinkRewriter.Resolver() {
            @Override
            public String jumpUrl(ChatChannel channel, long messageId) {
                return "";
            }

            @Override
            public String gameLink(String guildId, String channelId,
                                   String discordMessageId) {
                return DiscordCopyLiveness.gameLink(links, bound, HISTORY,
                        channelId, discordMessageId);
            }
        };
    }

    private void enqueueInbound(Inbound entry) {
        if (this.inboundCount.get() >= MAX_QUEUED_INBOUND) {
            return;
        }
        if (entry.kind == Inbound.Kind.TYPING
                && this.inboundCount.get() >= MAX_QUEUED_INBOUND / 2) {
            return;
        }
        if (entry.kind == Inbound.Kind.MESSAGE && !noteInboundId(entry.discordId)) {
            return;
        }
        if (entry.kind == Inbound.Kind.MESSAGE && !this.channelCap.admits(
                entry.discordChannelId, linesPerChannel(), monotonicMillis())) {
            return;
        }
        this.inboundCount.incrementAndGet();
        this.inbound.add(entry);
    }

    private boolean noteInboundId(String discordId) {
        if (discordId == null || discordId.length() == 0) {
            return true;
        }
        synchronized (this.recentInboundIds) {
            if (!this.recentInboundIds.add(discordId)) {
                return false;
            }
            while (this.recentInboundIds.size() > MAX_RECENT_INBOUND_IDS) {
                Iterator<String> oldest = this.recentInboundIds.iterator();
                oldest.next();
                oldest.remove();
            }
            return true;
        }
    }

    private void answerCommand(final DiscordJson.Interaction interaction) {
        final DiscordGatewayClient client = this.gateway;
        if (interaction == null || client == null) {
            return;
        }
        if (DiscordSlashCommands.LINK.equals(interaction.name)) {
            beginLink(interaction, client);
            return;
        }
        if (DiscordSlashCommands.UNLINK.equals(interaction.name)) {
            unlinkFromDiscord(interaction, client);
            return;
        }
        LostTalesWords words = wordsOfChannel(interaction.channelId);
        String content = isLinkedChannel(interaction.channelId)
                ? DiscordSlashCommands.answer(words,
                        interaction.name, interaction.options)
                : DiscordSlashCommands.notLinked(words);
        if (content.length() > 0) {
            answer(client, interaction, content);
        }
    }

    private void answer(DiscordGatewayClient client,
                        final DiscordJson.Interaction interaction,
                        final String content) {
        final String appId = interaction.applicationId.length() > 0
                ? interaction.applicationId : this.applicationId;
        submit(client, "answer a slash command", new Runnable() {
            @Override
            public void run() {
                reply(appId, interaction, content);
            }
        });
    }

    private boolean submit(DiscordGatewayClient client, String job, Runnable work) {
        if (client != null && client.submit(work)) {
            return true;
        }
        if (this.busySaid.add(job)) {
            FMLLog.warning("[%s] The Discord bridge was too busy to %s, so it was skipped",
                    LostTalesMetaData.MOD_ID, job);
        }
        return false;
    }

    private static void reply(String appId, DiscordJson.Interaction interaction,
                              String content) {
        try {
            DiscordHttp.Reply reply = DiscordHttp.patchInteractionOriginal(
                    appId, interaction.token, DiscordJson.followUpBody(
                            DiscordSlashCommands.bound(content)));
            if (!reply.isSuccess()) {
                FMLLog.info("[%s] Discord did not accept the answer to /%s (HTTP %d)",
                        LostTalesMetaData.MOD_ID, interaction.name,
                        Integer.valueOf(reply.status));
            }
        } catch (IOException exception) {
            FMLLog.info("[%s] Could not answer /%s on Discord: %s",
                    LostTalesMetaData.MOD_ID, interaction.name,
                    DiscordHttp.describe(exception));
        }
    }

    private void beginLink(final DiscordJson.Interaction interaction,
                           DiscordGatewayClient client) {
        Worker running = this.worker;
        if (running == null) {
            return;
        }
        long now = System.currentTimeMillis();
        String code = interaction.options.get(DiscordSlashCommands.CODE);
        String typedLanguage = interaction.options.get(DiscordSlashCommands.LANGUAGE);
        boolean codeGiven = code != null && code.trim().length() > 0;
        boolean languageGiven = typedLanguage != null && typedLanguage.trim().length() > 0;
        final String language = languageGiven ? LostTalesLanguages.find(typedLanguage) : "";
        final LostTalesWords words = language.length() > 0
                ? LostTalesLanguages.words(language) : wordsOfChannel(interaction.channelId);
        String problem = null;
        if (interaction.guildId.length() == 0
                || !DiscordChannelLinks.isSnowflake(interaction.channelId)) {
            problem = DiscordSlashCommands.linkNeedsServer(words);
        } else if (!interaction.memberMay(DiscordJson.Interaction.MANAGE_WEBHOOKS)) {
            problem = DiscordSlashCommands.linkNeedsPermission(words);
        } else if (languageGiven && language.length() == 0) {
            problem = DiscordSlashCommands.linkUnknownLanguage(words, typedLanguage,
                    LostTalesLanguages.shipped());
        } else if (!codeGiven && !languageGiven) {
            problem = DiscordSlashCommands.linkNeedsCode(words);
        } else if (!codeGiven) {
            changeLanguage(interaction, running, language, client);
            return;
        } else {
            DiscordLinkCodes.Pending pending = DiscordLinkCodes.peek(code, now);
            String owner = ownerOfDiscordChannel(running, interaction.channelId);
            if (pending == null) {
                problem = DiscordSlashCommands.linkUnknownCode(words);
            } else if (owner.length() > 0) {
                problem = owner.equals(pending.gameKey)
                        ? DiscordSlashCommands.linkAlready(words,
                                gameChannelName(words, owner))
                        : DiscordSlashCommands.linkTaken(words,
                                gameChannelName(words, owner));
            } else if (!mayLink(pending.gameKey)) {
                problem = DiscordSlashCommands.linkClosed(words,
                        gameChannelName(words, pending.gameKey));
            }
        }
        if (problem != null) {
            answer(client, interaction, problem);
            return;
        }
        final String typed = code;
        final String token = LostTalesConfig.discordBotToken.trim();
        final String appId = interaction.applicationId.length() > 0
                ? interaction.applicationId : this.applicationId;
        final LostTalesWords linkWords = language.length() > 0 ? words : defaultWords();
        // The code is spent on the job thread, so a code the bridge was too busy for still works.
        submit(client, "link a Discord channel", new Runnable() {
            @Override
            public void run() {
                DiscordLinkCodes.Pending link = DiscordLinkCodes.take(typed,
                        System.currentTimeMillis());
                if (link == null) {
                    reply(appId, interaction,
                            DiscordSlashCommands.linkUnknownCode(linkWords));
                    return;
                }
                try {
                    DiscordHttp.Reply made = DiscordHttp.createWebhook(token,
                            interaction.channelId,
                            DiscordJson.createWebhookBody(
                                    linkWords.format(WEBHOOK_NAME_KEY)));
                    String url = made.isSuccess()
                            ? DiscordJson.parseCreatedWebhookUrl(made.body) : "";
                    if (url.length() > 0) {
                        linkResults.add(new LinkResult(link, interaction, url, language));
                        return;
                    }
                    reply(appId, interaction, made.status == 403
                            ? DiscordSlashCommands.linkBotNeedsPermission(linkWords)
                            : DiscordSlashCommands.linkFailed(linkWords, made.status));
                } catch (IOException exception) {
                    FMLLog.warning("[%s] Could not create a webhook to link a Discord channel: %s",
                            LostTalesMetaData.MOD_ID,
                            DiscordHttp.describe(exception));
                    reply(appId, interaction,
                            DiscordSlashCommands.linkFailed(linkWords, 0));
                }
            }
        });
    }

    private void changeLanguage(DiscordJson.Interaction interaction, Worker running,
                                String language, DiscordGatewayClient client) {
        LostTalesWords words = LostTalesLanguages.words(language);
        DiscordChannelLink channelLink = running.channelLinks.linkOfChannel(
                interaction.channelId);
        String[] before = LostTalesConfig.discordChannelLinks;
        List<String> after = DiscordLinkEntries.withLanguage(before,
                interaction.channelId, language);
        if (channelLink == null || DiscordLinkEntries.removeChannel(before,
                interaction.channelId).size() == before.length) {
            answer(client, interaction, DiscordSlashCommands.notLinked(words));
            return;
        }
        if (after.equals(java.util.Arrays.asList(before))) {
            answer(client, interaction, DiscordSlashCommands.languageSet(words, language));
            return;
        }
        String where = describeDiscordChannel(LostTalesLangFile.ENGLISH_WORDS,
                interaction.channelId);
        ServerConfigApplyResult applied = LostTalesServerConfigService.applyOwned(
                Collections.singletonList(new ServerConfigChange(
                        LostTalesConfig.CATEGORY_DISCORD, LINKS_KEY, true, after)),
                Collections.<String>emptySet(), ServerConfigSnapshot.COMMAND_KEYS);
        if (!applied.getRefused().isEmpty() || applied.getApplied().isEmpty()) {
            answerLater(interaction, DiscordSlashCommands.linkNotSaved(words));
            return;
        }
        answerLater(interaction, DiscordSlashCommands.languageSet(words, language));
        LostTalesChatService.console(ChatConsoleEvent.Kind.CONFIG,
                ChatConsoleEvent.Severity.NOTICE,
                LostTalesServerBroadcastHook.SERVER_NAME, "Discord channel " + where
                        + " of " + gameChannelName(LostTalesLangFile.ENGLISH_WORDS,
                                channelLink.key())
                        + " now uses " + language + ", set by "
                        + DiscordMessageSanitizer.inboundName(interaction.userName)
                        + " on Discord");
    }

    // A link that can't be saved any more says so, and its webhook is deleted again.
    private void completeLink(LinkResult result) {
        String channelId = result.interaction.channelId;
        Worker running = this.worker;
        String owner = running == null ? "" : ownerOfDiscordChannel(running, channelId);
        boolean open = mayLink(result.link.gameKey);
        boolean saved = false;
        if (open && (owner.length() == 0 || owner.equals(result.link.gameKey))) {
            List<String> entries = DiscordLinkEntries.link(
                    LostTalesConfig.discordChannelLinks, result.link.gameKey,
                    result.link.direction, channelId, result.webhookUrl,
                    result.language);
            ServerConfigApplyResult applied = LostTalesServerConfigService.applyOwned(
                    Collections.singletonList(new ServerConfigChange(
                            LostTalesConfig.CATEGORY_DISCORD, LINKS_KEY, true, entries)),
                    Collections.<String>emptySet(), ServerConfigSnapshot.COMMAND_KEYS);
            saved = applied.getRefused().isEmpty() && !applied.getApplied().isEmpty();
        }
        LostTalesWords words = result.language.length() > 0
                ? LostTalesLanguages.words(result.language) : defaultWords();
        String gameName = gameChannelName(words, result.link.gameKey);
        if (!saved) {
            retireWebhooks(Collections.singletonList(result.webhookUrl));
            answerLater(result.interaction, !open
                    ? DiscordSlashCommands.linkClosed(words, gameName)
                    : owner.length() > 0 && !owner.equals(result.link.gameKey)
                    ? DiscordSlashCommands.linkTaken(words,
                            gameChannelName(words, owner))
                    : DiscordSlashCommands.linkNotSaved(words));
            return;
        }
        ChatCodeNames.Named linkedChannel = ChatCodeNames.parse(result.link.gameKey);
        answerLater(result.interaction,
                DiscordSlashCommands.linked(words, gameName,
                        result.link.direction, linkedChannel != null
                                && DiscordBridgePolicy.isLimitedInGame(linkedChannel.channel)));
        String where = describeDiscordChannel(LostTalesLangFile.ENGLISH_WORDS, channelId);
        EntityPlayerMP issuer = result.link.issuer == null ? null
                : LostTalesServerPlayers.findOnline(result.link.issuer);
        if (issuer != null) {
            issuer.addChatMessage(new ChatComponentTranslation(LINKED_IN_GAME_KEY,
                    discordChannelComponent(channelId),
                    gameChannelComponent(result.link.gameKey)));
        }
        LostTalesChatService.console(ChatConsoleEvent.Kind.CONFIG,
                ChatConsoleEvent.Severity.NOTICE,
                result.link.issuerName.length() > 0 ? result.link.issuerName
                        : LostTalesServerBroadcastHook.SERVER_NAME,
                "linked Discord channel " + where + " to "
                        + gameChannelName(LostTalesLangFile.ENGLISH_WORDS,
                                result.link.gameKey));
    }

    private void unlinkFromDiscord(DiscordJson.Interaction interaction,
                                   DiscordGatewayClient client) {
        Worker running = this.worker;
        if (running == null) {
            return;
        }
        LostTalesWords words = wordsOfChannel(interaction.channelId);
        if (!interaction.memberMay(DiscordJson.Interaction.MANAGE_WEBHOOKS)) {
            answer(client, interaction,
                    DiscordSlashCommands.linkNeedsPermission(words));
            return;
        }
        String owner = ownerOfDiscordChannel(running, interaction.channelId);
        String[] before = LostTalesConfig.discordChannelLinks;
        List<String> after = DiscordLinkEntries.removeChannel(before,
                interaction.channelId);
        if (owner.length() == 0 || after.size() == before.length) {
            answer(client, interaction,
                    DiscordSlashCommands.notLinked(words));
            return;
        }
        String where = describeDiscordChannel(LostTalesLangFile.ENGLISH_WORDS,
                interaction.channelId);
        List<String> webhooks = DiscordLinkEntries.webhooksRemoved(before, after);
        ServerConfigApplyResult applied = LostTalesServerConfigService.applyOwned(
                Collections.singletonList(new ServerConfigChange(
                        LostTalesConfig.CATEGORY_DISCORD, LINKS_KEY, true, after)),
                Collections.<String>emptySet(), ServerConfigSnapshot.COMMAND_KEYS);
        if (!applied.getRefused().isEmpty() || applied.getApplied().isEmpty()) {
            answerLater(interaction,
                    DiscordSlashCommands.linkNotSaved(words));
            return;
        }
        answerLater(interaction, DiscordSlashCommands.unlinked(words,
                gameChannelName(words, owner)));
        retireWebhooks(webhooks);
        LostTalesChatService.console(ChatConsoleEvent.Kind.CONFIG,
                ChatConsoleEvent.Severity.NOTICE,
                LostTalesServerBroadcastHook.SERVER_NAME, "Discord channel " + where
                        + " was unlinked from "
                        + gameChannelName(LostTalesLangFile.ENGLISH_WORDS, owner) + " by "
                        + DiscordMessageSanitizer.inboundName(interaction.userName)
                        + " on Discord");
    }

    private void answerLater(DiscordJson.Interaction interaction, String content) {
        DiscordGatewayClient client = this.gateway;
        if (client != null) {
            answer(client, interaction, content);
        }
    }

    // A webhook address left in a channel is a way in for whoever finds it, so it's deleted.
    public void retireWebhooks(final List<String> webhookUrls) {
        if (webhookUrls == null || webhookUrls.isEmpty()) {
            return;
        }
        final List<String> urls = new ArrayList<String>(webhookUrls);
        Runnable deletion = new Runnable() {
            @Override
            public void run() {
                for (String url : urls) {
                    if (!DiscordChannelLinks.isDiscordWebhook(url)) {
                        continue;
                    }
                    try {
                        DiscordHttp.Reply reply = DiscordHttp.deleteWebhook(url);
                        if (!reply.isSuccess() && reply.status != 404) {
                            FMLLog.info("[%s] Discord did not delete the webhook of an unlinked"
                                    + " channel (HTTP %d). Delete it in the channel's settings",
                                    LostTalesMetaData.MOD_ID,
                                    Integer.valueOf(reply.status));
                        }
                    } catch (IOException exception) {
                        FMLLog.info("[%s] Could not delete the webhook of an unlinked channel: %s",
                                LostTalesMetaData.MOD_ID,
                                DiscordHttp.describe(exception));
                    }
                }
            }
        };
        DiscordGatewayClient client = this.gateway;
        if (client != null && client.submit(deletion)) {
            return;
        }
        Thread cleanup = new Thread(deletion, "Lost Tales Discord webhook cleanup");
        cleanup.setDaemon(true);
        cleanup.start();
    }

    private static final class LinkResult {
        final DiscordLinkCodes.Pending link;
        final DiscordJson.Interaction interaction;
        final String webhookUrl;
        final String language;

        LinkResult(DiscordLinkCodes.Pending link, DiscordJson.Interaction interaction,
                   String webhookUrl, String language) {
            this.link = link;
            this.interaction = interaction;
            this.webhookUrl = webhookUrl;
            this.language = language == null ? "" : language;
        }
    }

    private boolean isLinkedChannel(String discordChannelId) {
        Worker running = this.worker;
        return running != null
                && ownerOfDiscordChannel(running, discordChannelId).length() > 0;
    }

    private static String ownerOfDiscordChannel(Worker running, String discordChannelId) {
        if (discordChannelId == null || discordChannelId.length() == 0) {
            return "";
        }
        String owner = running.channelLinks.ownerOfChannel(discordChannelId);
        if (owner.length() > 0) {
            return owner;
        }
        String posting = running.postingChannels.get(discordChannelId);
        return posting == null ? "" : posting;
    }

    public enum Pairing {
        READY,
        NOT_SET_UP,
        CLOSED,
        CONNECTING,
        NO_COMMANDS
    }

    public Pairing pairing() {
        DiscordGatewayClient client = this.gateway;
        if (this.worker == null || client == null || !LostTalesConfig.discordSlashCommands
                || LostTalesConfig.discordBotToken.trim().length() == 0) {
            return Pairing.NOT_SET_UP;
        }
        if (client.isClosedForGood()) {
            return Pairing.CLOSED;
        }
        if (!this.gatewayLive) {
            return Pairing.CONNECTING;
        }
        return this.commandGuilds.isEmpty() ? Pairing.NO_COMMANDS : Pairing.READY;
    }

    // Checked when the code is typed and again when the link is saved, since the gates may have
    // changed by then.
    private static boolean mayLink(String key) {
        ChatCodeNames.Named named = ChatCodeNames.parse(key);
        return named != null && DiscordBridgePolicy.isOpenToTheBridge(named.channel);
    }

    public DiscordChannelLinks linksInForce() {
        Worker running = this.worker;
        if (running != null) {
            return running.channelLinks;
        }
        return DiscordChannelLinks.parse(LostTalesConfig.discordChannelLinks,
                LostTalesConfig.discordBotToken.trim().length() > 0, null);
    }

    static final String CHANNEL_OF_KEY = "chat.losttales.discord.where.of";
    static final String CHANNEL_ID_KEY = "chat.losttales.discord.where.id";
    static final String LINKED_IN_GAME_KEY = "chat.losttales.command.discord.linked";

    public String describeDiscordChannel(LostTalesWords words, String discordChannelId) {
        return describeDiscordChannel(words,
                this.directory.channelName(discordChannelId),
                this.directory.guildNameOfChannel(discordChannelId), discordChannelId);
    }

    public IChatComponent discordChannelComponent(String discordChannelId) {
        return discordChannelComponent(this.directory.channelName(discordChannelId),
                this.directory.guildNameOfChannel(discordChannelId), discordChannelId);
    }

    static String describeDiscordChannel(LostTalesWords words, String channelName,
                                         String guildName, String discordChannelId) {
        String named = channelName.length() > 0 ? "#" + channelName
                : words.format(CHANNEL_ID_KEY, discordChannelId);
        return guildName.length() > 0 ? words.format(CHANNEL_OF_KEY, named, guildName)
                : named;
    }

    static IChatComponent discordChannelComponent(String channelName, String guildName,
                                                  String discordChannelId) {
        IChatComponent named = channelName.length() > 0
                ? new ChatComponentText("#" + channelName)
                : new ChatComponentTranslation(CHANNEL_ID_KEY, discordChannelId);
        return guildName.length() > 0
                ? new ChatComponentTranslation(CHANNEL_OF_KEY, named, guildName)
                : named;
    }

    public static String gameChannelName(LostTalesWords words, String key) {
        String value = key == null ? "" : key.trim();
        ChatCodeNames.Named named = ChatCodeNames.parse(value);
        if (named == null) {
            return value;
        }
        if (named.channel != ChatChannel.FACTION) {
            return ChatNames.channel(words, named.channel);
        }
        String faction = LotrCharacterAdapter.getInstance()
                .getFactionDisplayName(named.scope);
        return faction == null || faction.length() == 0 ? value
                : ChatNames.factionChat(words, faction);
    }

    public static IChatComponent gameChannelComponent(String key) {
        String value = key == null ? "" : key.trim();
        ChatCodeNames.Named named = ChatCodeNames.parse(value);
        if (named == null) {
            return new ChatComponentText(value);
        }
        if (named.channel != ChatChannel.FACTION) {
            return ChatNames.channelComponent(named.channel);
        }
        LotrCharacterAdapter lotr = LotrCharacterAdapter.getInstance();
        String faction = lotr.getFactionDisplayName(named.scope);
        if (faction == null || faction.length() == 0) {
            return new ChatComponentText(value);
        }
        String factionKey = lotr.getFactionNameKey(named.scope);
        return new ChatComponentTranslation(ChatNames.FACTION_CHAT_KEY,
                factionKey == null ? faction : new ChatComponentTranslation(factionKey));
    }

    public static final class Link {
        public final ChatChannel channel;
        public final String factionScope;
        public final String key;

        public Link(ChatChannel channel, String factionScope, String key) {
            this.channel = channel;
            this.factionScope = factionScope == null ? "" : factionScope;
            this.key = key == null ? "" : key;
        }
    }

    public List<Link> links() {
        Worker running = this.worker;
        if (running == null) {
            return Collections.emptyList();
        }
        Map<String, Link> links = new LinkedHashMap<String, Link>();
        for (DiscordChannelLink channelLink : running.channelLinks.all()) {
            if ((channelLink.sendsToDiscord() || channelLink.readsFromDiscord())
                    && DiscordBridgePolicy.isOpenToTheBridge(channelLink.getChannel())
                    && !links.containsKey(channelLink.key())) {
                links.put(channelLink.key(), new Link(channelLink.getChannel(),
                        channelLink.getFactionScope(), channelLink.key()));
            }
        }
        return new ArrayList<Link>(links.values());
    }

    public List<ChatNamedPlayer> pingsFromDiscord(UUID senderId,
                                                  List<ChatNamedPlayer> named) {
        if (named == null || named.isEmpty()) {
            return Collections.<ChatNamedPlayer>emptyList();
        }
        long now = monotonicMillis();
        synchronized (this.inboundPingBudget) {
            if (!this.inboundPingBudget.allows(senderId, named.size(), now)) {
                return Collections.<ChatNamedPlayer>emptyList();
            }
            this.inboundPingBudget.spend(senderId, named.size(), now);
        }
        return named;
    }

    private static long monotonicMillis() {
        return System.nanoTime() / 1000000L;
    }

    public boolean followsMemberStatuses() {
        DiscordGatewayClient client = this.gateway;
        return LostTalesConfig.discordMemberList && client != null
                && client.followsMembers();
    }

    public List<DiscordMemberDirectory.Seen> membersSeeing(ChatChannel channel,
                                                           String factionId) {
        if (!followsMemberStatuses() || !DiscordBridgePolicy.isOpenToTheBridge(channel)) {
            return Collections.emptyList();
        }
        List<String> channels = new ArrayList<String>();
        for (DiscordChannelLink channelLink : this.channelLinks.forGame(channel, factionId)) {
            String discordChannelId = channelLink.getDiscordChannelId();
            if ((channelLink.readsFromDiscord() || channelLink.sendsToDiscord())
                    && discordChannelId.length() > 0
                    && !channels.contains(discordChannelId)) {
                channels.add(discordChannelId);
            }
        }
        return channels.isEmpty() ? Collections.<DiscordMemberDirectory.Seen>emptyList()
                : this.members.seeing(channels);
    }

    public void forgetPlayer(UUID playerId) {
        this.memberStatuses.forget(playerId);
    }

    // After Discord refuses the member intents, everyone's access is sent again, so no client keeps
    // showing statuses nobody follows.
    private void stepMembers() {
        if (this.membersRefused.getAndSet(false)) {
            LostTalesChatService.sendAccessToAll(null);
            ChatMemberWatches.markChanged();
        }
        final DiscordGatewayClient client = this.gateway;
        if (client == null || !followsMemberStatuses()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (final String guildId : this.members.dueRequests(now)) {
            if (!submit(client, "ask Discord for a server's members", new Runnable() {
                @Override
                public void run() {
                    client.requestMembers(guildId);
                }
            })) {
                this.members.askAgainLater(guildId, now);
            }
        }
        for (String server : this.members.takeOverflowed()) {
            FMLLog.info("[%s] Discord server %s has more than %d members. The member lists"
                    + " leave the rest out", LostTalesMetaData.MOD_ID, server,
                    Integer.valueOf(DiscordMemberDirectory.MAX_MEMBERS_PER_GUILD));
        }
        if (this.members.takeListsChanged()) {
            ChatMemberWatches.markChanged();
        }
        Map<UUID, Map<String, DiscordMemberStatuses.Shown>> sends =
                this.memberStatuses.step(linkedChannelsByPlayer(),
                        this.members.takeChangedStatuses(),
                        this.members.takeSeeingChanged(), this.members);
        for (Map.Entry<UUID, Map<String, DiscordMemberStatuses.Shown>> entry
                : sends.entrySet()) {
            sendStatuses(entry.getKey(), entry.getValue());
        }
    }

    private Map<UUID, List<String>> linkedChannelsByPlayer() {
        Map<UUID, List<String>> players = new LinkedHashMap<UUID, List<String>>();
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return players;
        }
        DiscordChannelLinks bound = this.channelLinks;
        for (Object value : server.getConfigurationManager().playerEntityList) {
            if (value instanceof EntityPlayerMP) {
                EntityPlayerMP player = (EntityPlayerMP)value;
                players.put(player.getUniqueID(), linkedChannelsReadBy(player, bound));
            }
        }
        return players;
    }

    private static List<String> linkedChannelsReadBy(EntityPlayerMP player,
                                                     DiscordChannelLinks bound) {
        int roles = ChatIdentitySelection.roles(player);
        Set<String> factionIds = ChatIdentitySelection.readFactions(player);
        Map<ChatChannel, Boolean> readable = new HashMap<ChatChannel, Boolean>();
        List<String> channels = new ArrayList<String>();
        for (DiscordChannelLink channelLink : bound.all()) {
            String discordChannelId = channelLink.getDiscordChannelId();
            ChatChannel channel = channelLink.getChannel();
            if ((!channelLink.readsFromDiscord() && !channelLink.sendsToDiscord())
                    || discordChannelId.length() == 0
                    || channels.contains(discordChannelId)
                    || !DiscordBridgePolicy.isOpenToTheBridge(channel)
                    || !boundForAny(bound, channel, factionIds, channelLink)) {
                continue;
            }
            Boolean may = readable.get(channel);
            if (may == null) {
                may = Boolean.valueOf(ChatChannelPolicy.canRead(player, channel, roles));
                readable.put(channel, may);
            }
            if (may.booleanValue()) {
                channels.add(discordChannelId);
            }
        }
        return channels;
    }

    private static boolean boundForAny(DiscordChannelLinks bound,
                                       ChatChannel channel,
                                       Set<String> factionIds,
                                       DiscordChannelLink channelLink) {
        for (String factionId : factionIds) {
            if (bound.forGame(channel, factionId).contains(channelLink)) {
                return true;
            }
        }
        return false;
    }

    private static void sendStatuses(UUID playerId,
                                     Map<String, DiscordMemberStatuses.Shown> members) {
        EntityPlayerMP player = LostTalesServerPlayers.findOnline(playerId);
        if (player == null) {
            return;
        }
        Map<UUID, Map<ChatPresenceIdentity, ChatPresence>> batch =
                new LinkedHashMap<UUID, Map<ChatPresenceIdentity, ChatPresence>>();
        Map<UUID, Map<ChatPresenceIdentity, String>> lines =
                new LinkedHashMap<UUID, Map<ChatPresenceIdentity, String>>();
        for (Map.Entry<String, DiscordMemberStatuses.Shown> entry : members.entrySet()) {
            UUID senderId = LostTalesChatMessagePacket.discordSenderId(entry.getKey());
            if (LostTalesChatMessagePacket.DISCORD_SENDER_ID.equals(senderId)) {
                continue;
            }
            DiscordMemberStatuses.Shown shown = entry.getValue();
            batch.put(senderId, shown == null
                    ? Collections.<ChatPresenceIdentity, ChatPresence>emptyMap()
                    : Collections.singletonMap(ChatPresenceIdentity.ACCOUNT, shown.status));
            if (shown != null && shown.line.length() > 0) {
                lines.put(senderId, Collections.singletonMap(ChatPresenceIdentity.ACCOUNT,
                        shown.line));
            }
            if (batch.size() == LostTalesChatPresenceSyncPacket.MAX_ACCOUNTS) {
                LostTalesNetworkHandler.CHANNEL.sendTo(
                        new LostTalesChatPresenceSyncPacket(batch, lines),
                        player);
                batch = new LinkedHashMap<UUID, Map<ChatPresenceIdentity, ChatPresence>>();
                lines = new LinkedHashMap<UUID, Map<ChatPresenceIdentity, String>>();
            }
        }
        if (!batch.isEmpty()) {
            LostTalesNetworkHandler.CHANNEL.sendTo(
                    new LostTalesChatPresenceSyncPacket(batch, lines),
                    player);
        }
    }

    public void resetSession() {
        forgetRun();
        forgetReading();
        this.channelCap.clear();
        this.directory.clear();
        this.typers.clear();
        this.memberStatuses.clear();
        this.pingBudget.clear();
        this.inboundPingBudget.clear();
        this.commandGuilds.clear();
        this.commandsLanguage = "";
        this.linkResults.clear();
        DiscordLinkCodes.clear();
    }

    private String authorNameIn(DiscordJson.Message message) {
        return this.directory.nameIn(message.channelId, message.authorId,
                message.authorName);
    }

    private DiscordInboundLine inboundLine(DiscordJson.Message message,
                                           DiscordMessageLinkRewriter.Resolver resolver,
                                           DiscordChannelLink readBy) {
        Map<String, String> mentions = mentionNamesIn(message);
        DiscordMessageSanitizer.Places places = this.directory.placesIn(guildOf(message));
        LostTalesWords words = wordsOf(readBy);
        return DiscordMessageSanitizer.inboundWithAttachments(
                LostTalesLangFile.ENGLISH_WORDS,
                DiscordMessageSanitizer.inbound(
                        DiscordMessageLinkRewriter.inbound(message.content, resolver),
                        mentions, places, words),
                DiscordMessageSanitizer.inbound(message.forwardedContent, mentions,
                        places, words),
                message.stickerNames, message.fileNames, messageLink(message));
    }

    private String guildOf(DiscordJson.Message message) {
        return message.guildId.length() > 0 ? message.guildId
                : this.directory.guildIdOfChannel(message.channelId);
    }

    private String messageLink(DiscordJson.Message message) {
        String guild = guildOf(message);
        return DiscordChannelLinks.isSnowflake(guild)
                && DiscordChannelLinks.isSnowflake(message.channelId)
                && DiscordChannelLinks.isSnowflake(message.id)
                ? "https://discord.com/channels/" + guild + "/" + message.channelId
                        + "/" + message.id
                : null;
    }

    private Map<String, String> mentionNamesIn(DiscordJson.Message message) {
        Map<String, String> names = new HashMap<String, String>();
        for (Map.Entry<String, String> entry : message.mentionNames.entrySet()) {
            names.put(entry.getKey(), this.directory.nameIn(message.channelId,
                    entry.getKey(), entry.getValue()));
        }
        return names;
    }

    static String newerId(String left, String right) {
        if (left == null || left.length() == 0) {
            return right == null ? "" : right;
        }
        if (right == null || right.length() == 0) {
            return left;
        }
        try {
            return Long.parseLong(left) >= Long.parseLong(right) ? left : right;
        } catch (NumberFormatException notASnowflake) {
            return left.compareTo(right) >= 0 ? left : right;
        }
    }

    private final class GatewayListener implements DiscordGatewayClient.Listener {
        private final DiscordChannelLinks bound;
        private boolean readRefusedLogged;
        volatile DiscordGatewayClient client;

        GatewayListener(DiscordChannelLinks bound) {
            this.bound = bound;
        }

        @Override
        public String fetchGatewayUrl() throws IOException {
            DiscordHttp.Reply reply = DiscordHttp.getGateway(
                    LostTalesConfig.discordBotToken.trim());
            if (reply.status == 401) {
                if (!this.readRefusedLogged) {
                    this.readRefusedLogged = true;
                    FMLLog.severe("[%s] Discord refused the bot (HTTP 401) when asking for its"
                            + " gateway. Check the token", LostTalesMetaData.MOD_ID);
                }
                return "";
            }
            return reply.isSuccess() ? DiscordJson.parseGatewayUrl(reply.body) : "";
        }

        @Override
        public void onReady(JsonObject ready) {
            applicationId = DiscordGatewayProtocol.applicationId(ready);
            for (String guildId : DiscordGatewayProtocol.guildIds(ready)) {
                offerCommands(guildId);
            }
        }

        private void offerCommands(final String guildId) {
            final DiscordGatewayClient client = gateway;
            if (!LostTalesConfig.discordSlashCommands || applicationId.length() == 0
                    || client == null || guildId == null || guildId.length() == 0
                    || !commandGuilds.add(guildId)) {
                return;
            }
            if (!submit(client, "register the slash commands", new Runnable() {
                @Override
                public void run() {
                    registerCommands(guildId);
                }
            })) {
                commandGuilds.remove(guildId);
            }
        }

        private void registerCommands(String guildId) {
            try {
                DiscordHttp.Reply reply = DiscordHttp.putGuildCommands(
                        LostTalesConfig.discordBotToken.trim(), applicationId, guildId,
                        DiscordSlashCommands.definitionsBody(defaultWords(),
                                LostTalesLanguages.shipped()));
                if (reply.isSuccess()) {
                    FMLLog.info("[%s] Discord slash commands registered in guild %s",
                            LostTalesMetaData.MOD_ID, guildId);
                } else {
                    commandGuilds.remove(guildId);
                    FMLLog.warning("[%s] Discord refused the slash commands for guild %s (HTTP"
                            + " %d). The bot may be missing the applications.commands scope"
                            + " there", LostTalesMetaData.MOD_ID, guildId,
                            Integer.valueOf(reply.status));
                }
            } catch (IOException exception) {
                commandGuilds.remove(guildId);
                FMLLog.warning("[%s] Could not register the slash commands in guild %s: %s",
                        LostTalesMetaData.MOD_ID, guildId, DiscordHttp.describe(exception));
            }
        }

        @Override
        public void onEvent(String name, JsonObject data) {
            directory.onEvent(name, data);
            final DiscordGatewayClient client = gateway;
            if (members.onEvent(name, data, System.currentTimeMillis())
                    && client != null) {
                client.requestMembers(DiscordJson.stringOf(data, "id"));
            }
            if ("GUILD_CREATE".equals(name)) {
                offerCommands(DiscordJson.stringOf(data, "id"));
                return;
            }
            if ("TYPING_START".equals(name)) {
                DiscordJson.Typing typing = DiscordJson.parseTyping(data);
                String typist = typing == null || typing.bot ? ""
                        : DiscordMessageSanitizer.inboundName(typing.name);
                if (typist.length() > 0 && readingLinkOf(typing.channelId) != null) {
                    enqueueInbound(new Inbound(Inbound.Kind.TYPING, typist,
                            typing.userId, "", "", "", typing.channelId));
                }
                return;
            }
            if ("MESSAGE_CREATE".equals(name)) {
                DiscordJson.Message message = DiscordJson.parseMessage(data);
                if (message != null) {
                    directory.noteChannel(message.channelId,
                            DiscordJson.stringOf(data, "guild_id"));
                }
                DiscordChannelLink channelLink = message == null ? null
                        : readingLinkOf(message.channelId);
                if (channelLink == null) {
                    return;
                }
                lastSeenByChannel.put(message.channelId,
                        newerId(lastSeenByChannel.get(message.channelId), message.id));
                if (message.bot) {
                    return;
                }
                String author = DiscordMessageSanitizer.inboundName(authorNameIn(message));
                DiscordInboundLine line = inboundLine(message, linkResolver(this.bound),
                        channelLink);
                if (author.length() > 0 && line.getText().length() > 0) {
                    rememberAuthor(author, message.authorId);
                    enqueueInbound(Inbound.message(author, message.authorId,
                            message.authorAvatarUrl, line, message.id,
                            message.referencedMessageId, message.channelId));
                    heard.heard(message.channelId, message.id,
                            message.editedTimestamp);
                }
            } else if ("MESSAGE_UPDATE".equals(name)) {
                DiscordJson.Message message = DiscordJson.parseMessage(data);
                DiscordChannelLink channelLink = message == null ? null
                        : readingLinkOf(message.channelId);
                if (channelLink == null || message.bot || !message.isEdited()) {
                    return;
                }
                DiscordInboundLine line = inboundLine(message, linkResolver(this.bound),
                        channelLink);
                if (line.getText().length() > 0) {
                    enqueueInbound(Inbound.edit(line, message.id, message.channelId));
                    heard.heard(message.channelId, message.id,
                            message.editedTimestamp);
                }
            } else if ("MESSAGE_DELETE".equals(name)) {
                String id = data.has("id") && data.get("id").isJsonPrimitive()
                        ? data.get("id").getAsString() : "";
                String channelId = data.has("channel_id")
                        && data.get("channel_id").isJsonPrimitive()
                        ? data.get("channel_id").getAsString() : "";
                DiscordChannelLink channelLink = readingLinkOf(channelId);
                if (channelLink != null && id.length() > 0) {
                    enqueueInbound(new Inbound(Inbound.Kind.DELETE, "", "", "", id, "",
                            channelId));
                    heard.forget(channelId, id);
                }
            } else if (name != null && name.startsWith("MESSAGE_REACTION_")) {
                // A custom emoji crosses with its id. Discord keeps the id through a rename and
                // sends a deleted one without its name.
                DiscordJson.Reaction reaction = DiscordJson.parseReaction(data);
                DiscordChannelLink channelLink = reaction == null ? null
                        : readingLinkOf(reaction.channelId);
                if (channelLink == null || reaction.bot) {
                    return;
                }
                Inbound.Kind kind;
                if ("MESSAGE_REACTION_ADD".equals(name)) {
                    kind = Inbound.Kind.REACT_ADD;
                } else if ("MESSAGE_REACTION_REMOVE".equals(name)) {
                    kind = Inbound.Kind.REACT_REMOVE;
                } else if ("MESSAGE_REACTION_REMOVE_ALL".equals(name)
                        || "MESSAGE_REACTION_REMOVE_EMOJI".equals(name)) {
                    kind = Inbound.Kind.REACT_CLEAR;
                } else {
                    return;
                }
                String emoji = reaction.reactionKey();
                boolean all = "MESSAGE_REACTION_REMOVE_ALL".equals(name);
                String emojiId = !all
                        && ChatForeignEmoji.isCustomId(reaction.emojiId)
                        ? reaction.emojiId : "";
                if (!all && emoji == null && emojiId.length() == 0) {
                    return;
                }
                String key = all || emoji == null ? "" : emoji;
                String member = DiscordMessageSanitizer.inboundName(reaction.memberName);
                synchronized (liveReactions) {
                    liveReactions.heard(all ? DiscordLiveReactions.Change.ALL_CLEARED
                            : kind == Inbound.Kind.REACT_CLEAR
                                    ? DiscordLiveReactions.Change.EMOJI_CLEARED
                                    : kind == Inbound.Kind.REACT_ADD
                                            ? DiscordLiveReactions.Change.ADDED
                                            : DiscordLiveReactions.Change.REMOVED,
                            reaction.messageId, key, emojiId, reaction.userId, member);
                    enqueueInbound(new Inbound(kind, member, reaction.userId, key,
                            reaction.messageId, "", reaction.channelId, emojiId));
                }
            } else if ("INTERACTION_CREATE".equals(name)) {
                final DiscordJson.Interaction interaction = DiscordJson.parseInteraction(data);
                if (interaction == null || client == null
                        || !LostTalesConfig.discordSlashCommands) {
                    return;
                }
                // Discord gives three seconds, so the deferred answer goes out now.
                boolean acknowledged = submit(client, "answer a slash command",
                        new Runnable() {
                    @Override
                    public void run() {
                        try {
                            DiscordHttp.postInteractionCallback(interaction.id,
                                    interaction.token, DiscordJson.deferredReplyBody());
                        } catch (IOException exception) {
                            FMLLog.info("[%s] Could not acknowledge /%s on Discord: %s",
                                    LostTalesMetaData.MOD_ID, interaction.name,
                                    DiscordHttp.describe(exception));
                        }
                    }
                });
                if (acknowledged) {
                    enqueueInbound(new Inbound(interaction));
                }
            }
        }

        private DiscordChannelLink readingLinkOf(String channelId) {
            return this.bound.readerOf(channelId);
        }

        @Override
        public void onConnected() {
            if (this.client != gateway) {
                return;
            }
            if (!gatewayLive) {
                gatewayLive = true;
                FMLLog.info("[%s] Discord gateway connected, messages arrive as they are sent",
                        LostTalesMetaData.MOD_ID);
                if (connectedThisRun.getAndSet(true)) {
                    gatewayReturns.incrementAndGet();
                }
                Worker running = worker;
                if (running != null) {
                    running.wake();
                }
            }
        }

        @Override
        public void onDisconnected() {
            if (this.client != gateway) {
                return;
            }
            if (gatewayLive) {
                gatewayLive = false;
                gatewayDrops.incrementAndGet();
                FMLLog.info("[%s] Discord gateway disconnected, polling for messages until it"
                        + " is back", LostTalesMetaData.MOD_ID);
                Worker running = worker;
                if (running != null) {
                    running.wake();
                }
            }
        }

        @Override
        public void onMembersRefused() {
            members.clear();
            membersRefused.set(true);
        }
    }

    static String quoteAuthor(ChatReplyReference reply, LostTalesWords words) {
        if (reply == null) {
            return "";
        }
        return reply.isUnkept() ? words.format(ChatReplyReference.UNKEPT_KEY)
                : reply.getAuthor();
    }

    private static final class Inbound {
        enum Kind { MESSAGE, EDIT, DELETE, COMMAND, REACT_ADD, REACT_REMOVE,
            REACT_CLEAR, REACT_SET, TYPING }

        final Kind kind;
        final String name;
        final String authorId;
        final String text;
        final DiscordInboundLine line;
        final String body;
        final String discordId;
        final String referencedDiscordId;
        final String discordChannelId;
        final String emojiId;
        final DiscordJson.Interaction interaction;
        final String avatarUrl;
        final Map<String, String> reactors;
        final boolean complete;

        Inbound(Kind kind, String name, String authorId, String text,
                String discordId, String referencedDiscordId,
                String discordChannelId) {
            this(kind, name, authorId, text, "", discordId, referencedDiscordId,
                    discordChannelId, "", null, "", null);
        }

        Inbound(Kind kind, String name, String authorId, String text,
                String discordId, String referencedDiscordId,
                String discordChannelId, String emojiId) {
            this(kind, name, authorId, text, "", discordId, referencedDiscordId,
                    discordChannelId, emojiId, null, "", null);
        }

        Inbound(DiscordJson.Interaction interaction) {
            this(Kind.COMMAND, interaction.name, "", "", "", "", "", "", "",
                    interaction, "", null);
        }

        static Inbound message(String name, String authorId, String avatarUrl,
                               DiscordInboundLine line, String discordId,
                               String referencedDiscordId, String discordChannelId) {
            return new Inbound(Kind.MESSAGE, name, authorId, line.getText(),
                    DiscordInboundBody.jsonOf(line), discordId,
                    referencedDiscordId, discordChannelId, "", null, avatarUrl, line);
        }

        static Inbound edit(DiscordInboundLine line, String discordId,
                            String discordChannelId) {
            return new Inbound(Kind.EDIT, "", "", line.getText(),
                    DiscordInboundBody.jsonOf(line), discordId, "",
                    discordChannelId, "", null, "", null);
        }

        static Inbound reactionsListed(String discordId, String discordChannelId,
                                       String key, String emojiId,
                                       Map<String, String> reactors,
                                       boolean complete) {
            return new Inbound(discordId, discordChannelId, key, emojiId,
                    reactors, complete);
        }

        private Inbound(String discordId, String discordChannelId, String key,
                        String emojiId, Map<String, String> reactors,
                        boolean complete) {
            this.kind = Kind.REACT_SET;
            this.name = "";
            this.authorId = "";
            this.text = key == null ? "" : key;
            this.line = null;
            this.body = "";
            this.discordId = discordId;
            this.referencedDiscordId = "";
            this.discordChannelId = discordChannelId == null ? "" : discordChannelId;
            this.emojiId = emojiId == null ? "" : emojiId;
            this.interaction = null;
            this.avatarUrl = "";
            this.reactors = reactors == null ? Collections.<String, String>emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<String, String>(reactors));
            this.complete = complete;
        }

        private Inbound(Kind kind, String name, String authorId, String text,
                        String body, String discordId, String referencedDiscordId,
                        String discordChannelId, String emojiId,
                        DiscordJson.Interaction interaction, String avatarUrl,
                        DiscordInboundLine line) {
            this.reactors = Collections.emptyMap();
            this.complete = false;
            this.kind = kind;
            this.name = name;
            this.authorId = authorId;
            this.text = text;
            this.line = line;
            this.body = body == null ? "" : body;
            this.discordId = discordId;
            this.referencedDiscordId = referencedDiscordId;
            this.discordChannelId = discordChannelId == null ? "" : discordChannelId;
            this.emojiId = emojiId == null ? "" : emojiId;
            this.interaction = interaction;
            this.avatarUrl = avatarUrl == null ? "" : avatarUrl;
        }
    }

    private static final class Outbound {
        enum Kind { POST, EDIT, DELETE, REACTION }

        final Kind kind;
        final DiscordPostName name;
        final String avatarUrl;
        final String message;
        final DiscordInboundLine line;
        final long messageId;
        final ChatReplyReference reply;
        final DiscordNotice notice;
        final String bindingKey;
        final ChatChannel channel;
        final String factionScope;
        final UUID senderId;
        final long queuedAtMillis;
        final String originChannelId;
        final List<ChatNamedPlayer> pings;
        final ChatReactions.Stand standBefore;
        final ChatReactions.Stand standAfter;

        Outbound(Kind kind, DiscordPostName name, String avatarUrl,
                 String message, long messageId, ChatReplyReference reply,
                 DiscordNotice notice, String bindingKey, ChatChannel channel,
                 String factionScope) {
            this(kind, name, avatarUrl, message, messageId, reply, notice,
                    bindingKey, channel, factionScope, null, 0L, "",
                    Collections.<ChatNamedPlayer>emptyList(), null, null, null);
        }

        Outbound(Kind kind, DiscordPostName name, String avatarUrl,
                 String message, long messageId,
                 ChatReplyReference reply, DiscordNotice notice,
                 String bindingKey, ChatChannel channel,
                 String factionScope, UUID senderId,
                 long queuedAtMillis, String originChannelId,
                 List<ChatNamedPlayer> pings) {
            this(kind, name, avatarUrl, message, messageId, reply, notice,
                    bindingKey, channel, factionScope, senderId,
                    queuedAtMillis, originChannelId, pings, null, null, null);
        }

        Outbound(Kind kind, DiscordPostName name, String avatarUrl,
                 String message, long messageId,
                 ChatReplyReference reply, DiscordNotice notice,
                 String bindingKey, ChatChannel channel,
                 String factionScope, UUID senderId,
                 long queuedAtMillis, String originChannelId,
                 List<ChatNamedPlayer> pings, ChatReactions.Stand standBefore,
                 ChatReactions.Stand standAfter, DiscordInboundLine line) {
            this.kind = kind;
            this.name = name;
            this.avatarUrl = avatarUrl;
            this.message = message;
            this.line = line;
            this.messageId = messageId;
            this.reply = reply;
            this.notice = notice;
            this.bindingKey = bindingKey == null ? "" : bindingKey;
            this.channel = channel;
            this.factionScope = factionScope == null ? "" : factionScope;
            this.senderId = senderId;
            this.queuedAtMillis = queuedAtMillis;
            this.originChannelId = originChannelId == null ? "" : originChannelId;
            this.pings = pings == null ? Collections.<ChatNamedPlayer>emptyList()
                    : pings;
            this.standBefore = standBefore;
            this.standAfter = standAfter;
        }

        boolean isTracked() {
            return this.kind == Kind.POST && this.notice == null
                    && this.senderId != null;
        }
    }

    private static final class ChannelCursor {
        String after = "";
        final DiscordMessageSweep sweep = new DiscordMessageSweep();
        boolean primed;
        boolean disabled;
    }

    private final class Worker extends Thread {
        final boolean reads;
        final boolean posts;
        final boolean manages;
        private final DiscordChannelLinks channelLinks;
        private final DiscordMessageLinks links;
        final Queue<Outbound> outbound = new ConcurrentLinkedQueue<Outbound>();
        final AtomicInteger outboundCount = new AtomicInteger();
        final Set<String> typingRequests =
                Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
        final Map<String, DiscordChannelStatus> statuses;
        private volatile boolean running = true;
        private final Map<String, ChannelCursor> cursors =
                new HashMap<String, ChannelCursor>();
        private final Set<String> postingDisabled = new HashSet<String>();
        private boolean reactionRefusalLogged;
        private boolean unknownEmojiLogged;
        private final DiscordOutboundLanes<Outbound> lanes =
                new DiscordOutboundLanes<Outbound>();
        private final DiscordRateBuckets buckets = new DiscordRateBuckets();
        private final DiscordDeliveryTracker tracker = new DiscordDeliveryTracker();
        final Queue<DiscordDeliveryTracker.Mark> marks =
                new ConcurrentLinkedQueue<DiscordDeliveryTracker.Mark>();
        final AtomicInteger markCount = new AtomicInteger();
        private boolean markDropLogged;
        private final Map<String, Long> typingSentMillis = new HashMap<String, Long>();
        private boolean readingDisabled;
        private boolean readsHealthy = true;
        private final Set<String> failingLanes = new HashSet<String>();
        private long backoffMillis = MIN_BACKOFF_MILLIS;
        private long nextReadMillis;
        private final Semaphore wake = new Semaphore(0);
        private final Map<String, DiscordJson.ChannelInfo> webhookInfos =
                new HashMap<String, DiscordJson.ChannelInfo>();
        final Map<String, String> postingChannels =
                new ConcurrentHashMap<String, String>();
        private final DiscordRetryClock webhookLookups = new DiscordRetryClock();
        private final DiscordCopyLiveness.Webhooks known =
                new DiscordCopyLiveness.Webhooks() {
                    @Override
                    public String channelOf(String webhookUrl) {
                        if (webhookUrl == null || webhookUrl.length() == 0) {
                            return "";
                        }
                        DiscordJson.ChannelInfo info = webhookInfo(webhookUrl);
                        return info == null || info.channelId == null
                                ? "" : info.channelId;
                    }

                    @Override
                    public boolean refused(String webhookUrl) {
                        return postingDisabled.contains(webhookUrl);
                    }
                };
        private final Map<String, DiscordJson.ChannelInfo> readerInfos =
                new ConcurrentHashMap<String, DiscordJson.ChannelInfo>();
        private boolean patchWarned;
        private int dropsSeen;
        private int returnsSeen;
        private DiscordReturnCheck returnCheck;
        private long returnCheckNotBefore;
        private boolean returnCheckFailureLogged;
        private final Set<String> dropLoggedLanes = new HashSet<String>();
        private final Set<String> refusalsLogged = new HashSet<String>();

        Worker(DiscordChannelLinks channelLinks, boolean reads, boolean posts,
               boolean manages) {
            super("LostTales-Discord");
            setDaemon(true);
            this.links = LostTalesDiscordBridge.this.links;
            this.channelLinks = channelLinks;
            this.reads = reads;
            this.posts = posts;
            this.manages = manages;
            LinkedHashMap<String, DiscordChannelStatus> kept =
                    new LinkedHashMap<String, DiscordChannelStatus>();
            if (manages) {
                for (String channelId : channelLinks.channels()) {
                    kept.put(channelId, new DiscordChannelStatus(channelId,
                            pacingOf(channelId)));
                }
            }
            this.statuses = Collections.unmodifiableMap(kept);
            this.dropsSeen = gatewayDrops.get();
            this.returnsSeen = gatewayReturns.get();
        }

        void shutdown() {
            this.running = false;
            interrupt();
        }

        void wake() {
            this.wake.release();
        }

        void forgetIntake() {
            while (this.outbound.poll() != null) {
                this.outboundCount.decrementAndGet();
            }
            this.typingRequests.clear();
        }

        @Override
        public void run() {
            probe();
            while (this.running) {
                long readMillis = Math.max(2L, Math.min(60L,
                        LostTalesConfig.discordPollIntervalSeconds)) * 1000L;
                boolean reading = this.reads && !this.readingDisabled
                        && !gatewayLive;
                if (reading) {
                    int drops = gatewayDrops.get();
                    if (drops != this.dropsSeen) {
                        this.dropsSeen = drops;
                        takeUpHeardLines();
                    }
                    this.returnCheck = null;
                }
                if (reading && System.currentTimeMillis()
                        >= this.nextReadMillis) {
                    long wait = read(readMillis);
                    this.nextReadMillis = System.currentTimeMillis() + wait;
                }
                if (this.reads && !this.readingDisabled && gatewayLive) {
                    int returns = gatewayReturns.get();
                    if (returns != this.returnsSeen) {
                        this.returnsSeen = returns;
                        startReturnCheck();
                    }
                    if (this.returnCheck != null && System.currentTimeMillis()
                            >= this.returnCheckNotBefore) {
                        stepReturnCheck();
                    }
                }
                if (this.posts) {
                    try {
                        drainOutbound();
                        flushTyping();
                        flushOutbound(false);
                        postSucceeded("");
                    } catch (RuntimeException exception) {
                        postFailed("", DiscordHttp.describe(exception));
                    }
                    emitMarks(this.tracker.due(System.currentTimeMillis()));
                }
                // The topic has its own clock, so a limit on it doesn't hold the chat back.
                if (this.manages) {
                    flushStatus(false);
                }
                if (!this.running) {
                    break;
                }
                long now = System.currentTimeMillis();
                long sleepMillis = readMillis;
                if (reading) {
                    sleepMillis = Math.min(sleepMillis,
                            this.nextReadMillis - now);
                }
                long nextLane = this.lanes.nextDueMillis();
                if (nextLane != Long.MAX_VALUE) {
                    sleepMillis = Math.min(sleepMillis, nextLane - now);
                }
                long nextClock = this.tracker.nextDueMillis();
                if (nextClock != Long.MAX_VALUE) {
                    sleepMillis = Math.min(sleepMillis, nextClock - now);
                }
                if (this.returnCheck != null) {
                    sleepMillis = Math.min(sleepMillis,
                            this.returnCheckNotBefore - now);
                }
                if (this.manages) {
                    long nextTopic = nextStatusMillis();
                    if (nextTopic != Long.MAX_VALUE) {
                        sleepMillis = Math.min(sleepMillis, nextTopic - now);
                    }
                }
                try {
                    if (this.wake.tryAcquire(Math.max(MIN_PASS_GAP_MILLIS,
                            sleepMillis), TimeUnit.MILLISECONDS)) {
                        this.wake.drainPermits();
                    }
                } catch (InterruptedException interrupted) {
                    break;
                }
            }
            sendLast();
            emitMarks(this.tracker.abandon());
        }

        private long read(long readMillis) {
            try {
                poll();
                sweepChannels();
                readSucceeded();
                return readMillis;
            } catch (RateLimited limited) {
                return Math.max(readMillis, limited.retryAfterMillis);
            } catch (IOException exception) {
                return readFailed(DiscordHttp.describe(exception));
            } catch (RuntimeException exception) {
                return readFailed(DiscordHttp.describe(exception));
            }
        }

        // Dropped if refused. Presence is only worth sending while it's still true.
        private void flushTyping() {
            if (typingRequests.isEmpty()) {
                return;
            }
            String token = LostTalesConfig.discordBotToken.trim();
            Set<String> posting = postingLinks();
            for (String key : new ArrayList<String>(typingRequests)) {
                typingRequests.remove(key);
                DiscordChannelLink channelLink = this.channelLinks.byId(key);
                if (channelLink == null || token.length() == 0
                        // A webhook post doesn't end the bot's typing on Discord, so a typing ping
                        // sent now would outlast the message.
                        || posting.contains(key)
                        || this.postingDisabled.contains(channelLink.getWebhookUrl())) {
                    continue;
                }
                long now = System.currentTimeMillis();
                Long last = this.typingSentMillis.get(key);
                if (last != null && now - last.longValue() < TYPING_INTERVAL_MILLIS) {
                    continue;
                }
                this.typingSentMillis.put(key, Long.valueOf(now));
                try {
                    DiscordHttp.Reply reply = DiscordHttp.postTyping(token,
                            channelLink.getDiscordChannelId());
                    if (!reply.isSuccess() && reply.status != 429) {
                        noteTypingRefused(reply.status);
                    }
                } catch (IOException exception) {
                    noteTypingFailure(exception);
                } catch (RuntimeException exception) {
                    noteTypingFailure(exception);
                }
            }
        }

        private Set<String> postingLinks() {
            Set<String> posting = new HashSet<String>();
            for (String webhook : this.lanes.webhooks()) {
                for (Outbound waiting : this.lanes.items(webhook)) {
                    if (waiting.kind == Outbound.Kind.POST
                            && waiting.notice == null) {
                        posting.add(waiting.bindingKey);
                    }
                }
            }
            return posting;
        }

        private void sendLast() {
            try {
                if (this.posts) {
                    flushOutbound(true);
                }
            } catch (RuntimeException exception) {
                FMLLog.info("[%s] Discord bridge could not send its last "
                        + "post: %s", LostTalesMetaData.MOD_ID,
                        DiscordHttp.describe(exception));
            }
            if (this.manages) {
                flushStatus(true);
            }
        }

        private void flushStatus(boolean finalAttempt) {
            String token = LostTalesConfig.discordBotToken.trim();
            long interval = statusIntervalMillis();
            for (DiscordChannelStatus status : statuses.values()) {
                status.flush(token, interval, finalAttempt);
            }
        }

        private long nextStatusMillis() {
            long interval = statusIntervalMillis();
            long next = Long.MAX_VALUE;
            for (DiscordChannelStatus status : statuses.values()) {
                next = Math.min(next, status.nextDueMillis(interval));
            }
            return next;
        }

        private long statusIntervalMillis() {
            return Math.max(DiscordTopicPacing.WINDOW_MILLIS,
                    Math.min(3600L, LostTalesConfig.discordChannelStatusIntervalSeconds)
                            * 1000L);
        }

        private void probe() {
            if (this.reads && !this.readingDisabled) {
                probeReaders();
            }
            if (this.posts) {
                probeDestinations();
            }
        }

        private void probeReaders() {
            String token = LostTalesConfig.discordBotToken.trim();
            for (DiscordChannelLink channelLink : this.channelLinks.reading()) {
                ChannelCursor cursor = cursorFor(channelLink);
                DiscordHttp.Reply reply;
                try {
                    reply = DiscordHttp.getChannel(token, channelLink.getDiscordChannelId());
                } catch (IOException exception) {
                    FMLLog.warning("[%s] Could not check Discord reader '%s' (%s), trying to"
                            + " read it anyway",
                            LostTalesMetaData.MOD_ID, channelLink.id(),
                            DiscordHttp.describe(exception));
                    continue;
                } catch (RuntimeException exception) {
                    FMLLog.warning("[%s] Could not check Discord reader '%s' (%s), trying to"
                            + " read it anyway",
                            LostTalesMetaData.MOD_ID, channelLink.id(),
                            DiscordHttp.describe(exception));
                    continue;
                }
                if (readRefused(reply.status, channelLink, cursor)) {
                    if (this.readingDisabled) {
                        return;
                    }
                    continue;
                }
                DiscordJson.ChannelInfo info = reply.isSuccess()
                        ? DiscordJson.parseChannelInfo(reply.body) : null;
                if (info == null) {
                    FMLLog.warning("[%s] Discord reader '%s' did not say where channel %s is"
                            + " (HTTP %d), trying to read it anyway",
                            LostTalesMetaData.MOD_ID, channelLink.id(),
                            channelLink.getDiscordChannelId(),
                            Integer.valueOf(reply.status));
                    continue;
                }
                FMLLog.info("[%s] Discord reader '%s' reads guild %s, channel %s",
                        LostTalesMetaData.MOD_ID, channelLink.id(), info.guildId,
                        info.channelId);
                readerInfos.put(info.channelId, info);
            }
        }

        private DiscordMessageLinkRewriter.Resolver outboundResolver(
                final String webhookUrl) {
            return new DiscordMessageLinkRewriter.Resolver() {
                @Override
                public String jumpUrl(ChatChannel channel, long messageId) {
                    DiscordMessageLinks.Copy chosen = DiscordCopyLiveness.jumpTarget(
                            Worker.this.links, Worker.this.channelLinks, HISTORY,
                            messageId, destinationOf(webhookUrl), Worker.this.known);
                    if (chosen == null) {
                        return "";
                    }
                    DiscordJson.ChannelInfo info = channelInfoOf(chosen);
                    return info == null ? ""
                            : DiscordMessageLinkRewriter.jumpUrl(info.guildId,
                                    info.channelId, chosen.discordId);
                }

                @Override
                public String gameLink(String guildId, String channelId,
                                       String discordMessageId) {
                    return "";
                }
            };
        }

        // A Discord channel can only belong to one game channel, so a webhook posting there from
        // another game channel is turned off.
        private void probeDestinations() {
            Map<String, String> byChannel = new HashMap<String, String>();
            for (DiscordChannelLink destination : this.channelLinks.destinations()) {
                String webhook = destination.getWebhookUrl();
                DiscordHttp.Reply reply;
                try {
                    reply = DiscordHttp.getWebhookInfo(webhook);
                } catch (IOException exception) {
                    FMLLog.warning("[%s] Could not ask Discord destination '%s' where it posts"
                            + " (%s), trying to post anyway", LostTalesMetaData.MOD_ID,
                            destination.id(), DiscordHttp.describe(exception));
                    continue;
                } catch (RuntimeException exception) {
                    FMLLog.warning("[%s] Could not ask Discord destination '%s' where it posts"
                            + " (%s), trying to post anyway", LostTalesMetaData.MOD_ID,
                            destination.id(), DiscordHttp.describe(exception));
                    continue;
                }
                if (reply.status == 401 || reply.status == 404) {
                    this.postingDisabled.add(webhook);
                    FMLLog.severe("[%s] Discord refused the webhook of link %s (HTTP %d). The"
                            + " webhook was deleted or its URL is wrong. Posting there is off"
                            + " until the bridge is reloaded", LostTalesMetaData.MOD_ID,
                            destination.id(), Integer.valueOf(reply.status));
                    continue;
                }
                DiscordJson.ChannelInfo info = reply.isSuccess()
                        ? DiscordJson.parseWebhookInfo(reply.body) : null;
                if (info == null) {
                    FMLLog.warning("[%s] Discord destination '%s' did not say where it posts"
                            + " (HTTP %d), trying to post anyway", LostTalesMetaData.MOD_ID,
                            destination.id(), Integer.valueOf(reply.status));
                    continue;
                }
                this.webhookInfos.put(webhook, info);
                FMLLog.info("[%s] Discord destination '%s' posts to guild %s, "
                        + "channel %s", LostTalesMetaData.MOD_ID,
                        destination.id(), info.guildId, info.channelId);
                String named = destination.getDiscordChannelId();
                if (named.length() > 0 && !named.equals(info.channelId)) {
                    this.postingDisabled.add(webhook);
                    FMLLog.severe("[%s] Discord destination '%s' names channel %s, but its"
                            + " webhook posts into channel %s. Posting there is off until the"
                            + " bridge is reloaded",
                            LostTalesMetaData.MOD_ID, destination.id(), named,
                            info.channelId);
                    continue;
                }
                String owner = this.channelLinks.ownerOfChannel(info.channelId);
                String earlier = byChannel.get(info.channelId);
                if (owner.length() > 0 && !owner.equals(destination.key())) {
                    this.postingDisabled.add(webhook);
                    FMLLog.severe("[%s] Discord destination '%s' posts into channel %s, which"
                            + " '%s' already uses. A Discord channel can only belong to one"
                            + " game channel. Posting there is off until the bridge is reloaded",
                            LostTalesMetaData.MOD_ID, destination.id(),
                            info.channelId, owner);
                } else if (earlier != null
                        && !this.channelLinks.byId(earlier).key().equals(destination.key())) {
                    this.postingDisabled.add(webhook);
                    FMLLog.severe("[%s] Discord destinations '%s' and '%s' are two webhooks"
                            + " into channel %s. A Discord channel can only belong to one game"
                            + " channel. Posting through the second one is off until the bridge"
                            + " is reloaded",
                            LostTalesMetaData.MOD_ID, earlier, destination.id(),
                            info.channelId);
                } else if (earlier != null) {
                    this.postingDisabled.add(webhook);
                    FMLLog.warning("[%s] Discord destinations '%s' and '%s' are two webhooks of"
                            + " one game channel into channel %s, so every line would post"
                            + " twice. The second one is off until the bridge is reloaded",
                            LostTalesMetaData.MOD_ID, earlier, destination.id(),
                            info.channelId);
                } else {
                    byChannel.put(info.channelId, destination.id());
                    this.postingChannels.put(info.channelId, destination.key());
                }
            }
        }

        private String destinationOf(String webhookUrl) {
            DiscordJson.ChannelInfo info = webhookInfo(webhookUrl);
            if (info != null) {
                return channelDestination(info.channelId);
            }
            for (DiscordChannelLink channelLink : this.channelLinks.destinations()) {
                if (channelLink.getWebhookUrl().equals(webhookUrl)) {
                    return channelDestination(channelLink.getDiscordChannelId());
                }
            }
            return webhookUrl;
        }

        // The first read only learns the newest id, so history from before the server started isn't
        // replayed.
        private void poll() throws IOException {
            String token = LostTalesConfig.discordBotToken.trim();
            for (DiscordChannelLink channelLink : this.channelLinks.reading()) {
                ChannelCursor cursor = cursorFor(channelLink);
                if (cursor.disabled) {
                    continue;
                }
                String seen = lastSeenByChannel.get(channelLink.getDiscordChannelId());
                if (seen != null && seen.length() > 0) {
                    cursor.after = newerId(cursor.after, seen);
                    cursor.primed = true;
                }
                DiscordHttp.Reply reply = DiscordHttp.getMessages(token,
                        channelLink.getDiscordChannelId(),
                        cursor.primed ? cursor.after : "",
                        cursor.primed ? DiscordJson.PAGE_SIZE : 1);
                if (readRefused(reply.status, channelLink, cursor)) {
                    continue;
                }
                if (reply.status == 429) {
                    throw new RateLimited(DiscordJson.retryAfterMillis(reply.body));
                }
                if (!reply.isSuccess()) {
                    throw new IOException("Discord replied HTTP " + reply.status
                            + " when reading " + channelLink.id());
                }
                List<DiscordJson.Message> messages =
                        DiscordJson.parseMessages(reply.body);
                if (messages == null) {
                    throw new IOException("Discord answered a read of "
                            + channelLink.id() + " with a page that could not be read");
                }
                if (!messages.isEmpty()) {
                    cursor.after = messages.get(messages.size() - 1).id;
                    lastSeenByChannel.put(channelLink.getDiscordChannelId(), newerId(
                            lastSeenByChannel.get(channelLink.getDiscordChannelId()),
                            cursor.after));
                }
                if (!cursor.primed) {
                    cursor.primed = true;
                    continue;
                }
                for (DiscordJson.Message message : messages) {
                    relayRead(channelLink, cursor, message);
                }
            }
        }

        private void relayRead(DiscordChannelLink channelLink, ChannelCursor cursor,
                               DiscordJson.Message message) {
            if (message.bot) {
                return;
            }
            String name = DiscordMessageSanitizer.inboundName(authorNameIn(message));
            DiscordInboundLine line = inboundLine(message, linkResolver(this.channelLinks),
                    channelLink);
            if (name.length() > 0 && line.getText().length() > 0) {
                rememberAuthor(name, message.authorId);
                enqueueInbound(Inbound.message(name, message.authorId,
                        message.authorAvatarUrl, line, message.id,
                        message.referencedMessageId, channelLink.getDiscordChannelId()));
                cursor.sweep.track(message);
                heard.heard(channelLink.getDiscordChannelId(), message.id,
                        message.editedTimestamp);
            }
        }

        private void relaySweep(DiscordChannelLink channelLink,
                                DiscordMessageSweep.Changes changes) {
            String channelId = channelLink.getDiscordChannelId();
            for (DiscordJson.Message message : changes.edited) {
                heard.heard(channelId, message.id, message.editedTimestamp);
                DiscordInboundLine line = inboundLine(message, linkResolver(this.channelLinks),
                        channelLink);
                if (line.getText().length() > 0) {
                    enqueueInbound(Inbound.edit(line, message.id, channelId));
                }
            }
            for (int index = 0; index < changes.deletedIds.size(); index++) {
                heard.forget(channelId, changes.deletedIds.get(index));
                enqueueInbound(new Inbound(Inbound.Kind.DELETE, "", "", "",
                        changes.deletedIds.get(index), "", channelId));
            }
        }

        private ChannelCursor cursorFor(DiscordChannelLink channelLink) {
            ChannelCursor cursor = this.cursors.get(channelLink.getDiscordChannelId());
            if (cursor == null) {
                cursor = new ChannelCursor();
                for (String discordId : links.discordLinesIn(channelDestination(
                        channelLink.getDiscordChannelId()))) {
                    if (DiscordCopyLiveness.inboundTarget(links, this.channelLinks,
                            HISTORY, discordId, channelLink.getDiscordChannelId())
                            != ChatMessageIds.NONE) {
                        cursor.sweep.watch(discordId);
                    }
                }
                takeUpHeardLines(channelLink.getDiscordChannelId(), cursor);
                this.cursors.put(channelLink.getDiscordChannelId(), cursor);
            }
            return cursor;
        }

        private void takeUpHeardLines() {
            for (DiscordChannelLink channelLink : this.channelLinks.reading()) {
                ChannelCursor cursor = cursorFor(channelLink);
                if (!cursor.disabled) {
                    takeUpHeardLines(channelLink.getDiscordChannelId(), cursor);
                }
            }
        }

        private void takeUpHeardLines(String channelId, ChannelCursor cursor) {
            for (Map.Entry<String, String> line : heard.linesIn(channelId).entrySet()) {
                cursor.sweep.track(line.getKey(), line.getValue());
            }
        }

        private String webhookOf(DiscordMessageLinks.Copy copy, Outbound next) {
            return DiscordCopyLiveness.correctionWebhook(this.channelLinks,
                    next.channel, next.factionScope, copy, this.known);
        }

        private DiscordMessageLinks.Copy copyThrough(Outbound next,
                                                     String webhook) {
            for (DiscordMessageLinks.Copy copy : links.copiesOf(next.messageId)) {
                if (webhook.equals(webhookOf(copy, next))) {
                    return copy;
                }
            }
            return null;
        }

        private DiscordJson.ChannelInfo channelInfoOf(DiscordMessageLinks.Copy copy) {
            if (copy.webhookUrl.length() > 0) {
                return webhookInfo(copy.webhookUrl);
            }
            String channelId = DiscordCopyLiveness.channelIdOf(copy.destination);
            if (channelId.length() == 0) {
                return null;
            }
            DiscordJson.ChannelInfo info = readerInfos.get(channelId);
            if (info != null) {
                return info;
            }
            for (DiscordJson.ChannelInfo known : this.webhookInfos.values()) {
                if (known != null && channelId.equals(known.channelId)) {
                    return known;
                }
            }
            return null;
        }

        private void sweepChannels() throws IOException {
            String token = LostTalesConfig.discordBotToken.trim();
            for (DiscordChannelLink channelLink : this.channelLinks.reading()) {
                ChannelCursor cursor = cursorFor(channelLink);
                if (cursor.disabled || cursor.sweep.isEmpty()) {
                    continue;
                }
                DiscordHttp.Reply reply = DiscordHttp.getMessages(token,
                        channelLink.getDiscordChannelId(), "", DiscordJson.PAGE_SIZE);
                if (readRefused(reply.status, channelLink, cursor)) {
                    continue;
                }
                if (reply.status == 429) {
                    throw new RateLimited(DiscordJson.retryAfterMillis(reply.body));
                }
                if (!reply.isSuccess()) {
                    throw new IOException("Discord replied HTTP " + reply.status
                            + " when sweeping " + channelLink.id());
                }
                List<DiscordJson.Message> page =
                        DiscordJson.parseMessages(reply.body);
                if (page == null) {
                    throw new IOException("Discord answered a sweep of "
                            + channelLink.id() + " with a page that could not be read");
                }
                relaySweep(channelLink, cursor.sweep.apply(page));
            }
        }

        private void startReturnCheck() {
            takeUpHeardLines();
            List<String> channels = new ArrayList<String>();
            for (DiscordChannelLink channelLink : this.channelLinks.reading()) {
                if (!cursorFor(channelLink).disabled) {
                    channels.add(channelLink.getDiscordChannelId());
                }
            }
            this.returnCheck = channels.isEmpty() ? null
                    : new DiscordReturnCheck(channels);
            this.returnCheckNotBefore = 0L;
        }

        private void stepReturnCheck() {
            DiscordReturnCheck check = this.returnCheck;
            String token = LostTalesConfig.discordBotToken.trim();
            if (check == null || token.length() == 0) {
                this.returnCheck = null;
                return;
            }
            try {
                DiscordReturnCheck.Fix fix;
                while ((fix = check.peekFix()) != null && !fix.reads()) {
                    check.pollFix();
                    queueListed(fix, fix.heardMark, new LinkedHashMap<String, String>(),
                            fix.alone);
                }
                if (fix != null) {
                    readReactors(token, fix);
                    check.pollFix();
                } else {
                    String channelId = check.nextChannel();
                    if (channelId != null) {
                        readReturnPage(token, check, channelId);
                    }
                }
            } catch (RateLimited limited) {
                this.returnCheckNotBefore = System.currentTimeMillis()
                        + limited.retryAfterMillis;
                return;
            } catch (RuntimeException exception) {
                returnCheckFailed(DiscordHttp.describe(exception));
                this.returnCheck = null;
                return;
            }
            if (check.isDone()) {
                this.returnCheck = null;
            }
        }

        private void readReturnPage(String token, DiscordReturnCheck check,
                                    String channelId) {
            DiscordChannelLink channelLink = this.channelLinks.readerOf(channelId);
            if (channelLink == null) {
                return;
            }
            ChannelCursor cursor = cursorFor(channelLink);
            if (cursor.disabled) {
                return;
            }
            long heardMark = liveReactions.mark();
            DiscordHttp.Reply reply;
            try {
                reply = DiscordHttp.getMessages(token, channelId, "",
                        DiscordJson.PAGE_SIZE);
            } catch (IOException exception) {
                returnCheckFailed(DiscordHttp.describe(exception));
                return;
            }
            if (readRefused(reply.status, channelLink, cursor)) {
                return;
            }
            if (reply.status == 429) {
                check.readAgain(channelId);
                throw new RateLimited(DiscordJson.retryAfterMillis(reply.body));
            }
            List<DiscordJson.Message> page = reply.isSuccess()
                    ? DiscordJson.parseMessages(reply.body) : null;
            Map<String, List<DiscordJson.ReactionCount>> counts = page == null
                    ? null : DiscordJson.parseReactionCounts(reply.body);
            if (page == null || counts == null) {
                returnCheckFailed("Discord answered a read of " + channelLink.id()
                        + " with HTTP " + reply.status + " or a page that could "
                        + "not be read");
                return;
            }
            if (cursor.primed) {
                String after = cursor.after;
                for (DiscordJson.Message message : page) {
                    if (!message.id.equals(after)
                            && message.id.equals(newerId(message.id, after))) {
                        relayRead(channelLink, cursor, message);
                    }
                }
                if (!page.isEmpty()) {
                    cursor.after = newerId(cursor.after, page.get(page.size() - 1).id);
                    lastSeenByChannel.put(channelId, newerId(
                            lastSeenByChannel.get(channelId), cursor.after));
                }
            }
            relaySweep(channelLink, cursor.sweep.apply(page));
            for (int index = page.size() - 1; index >= 0; index--) {
                DiscordJson.Message message = page.get(index);
                long target = DiscordCopyLiveness.inboundTarget(links, this.channelLinks,
                        HISTORY, message.id, channelId);
                if (target == ChatMessageIds.NONE) {
                    continue;
                }
                for (DiscordReturnCheck.Fix fix : DiscordReturnCheck.fixesFor(
                        channelId, message.id, counts.get(message.id),
                        ChatHistory.discordReactionCounts(target, channelId),
                        heardMark)) {
                    if (!check.offer(fix)) {
                        return;
                    }
                }
            }
        }

        // A list at Discord's MAX_REACTORS_READ may be missing members, so nobody is removed
        // because of it.
        private void readReactors(String token, DiscordReturnCheck.Fix fix) {
            long heardMark = liveReactions.mark();
            Map<String, String> listed = new LinkedHashMap<String, String>();
            boolean complete = fix.alone;
            for (int kind = 0; kind < (fix.burst ? 2 : 1); kind++) {
                DiscordHttp.Reply reply;
                try {
                    reply = DiscordHttp.getReactors(token, fix.channelId,
                            fix.messageId, fix.pathForm, kind == 1);
                } catch (IOException exception) {
                    returnCheckFailed(DiscordHttp.describe(exception));
                    return;
                }
                if (reply.status == 429) {
                    throw new RateLimited(DiscordJson.retryAfterMillis(reply.body));
                }
                if (!reply.isSuccess()) {
                    if (reply.status != 404) {
                        returnCheckFailed("Discord replied HTTP " + reply.status
                                + " to a read of a message's reactions");
                    }
                    return;
                }
                List<DiscordJson.Reactor> reactors = DiscordJson.parseReactors(reply.body);
                if (reactors == null) {
                    returnCheckFailed("Discord answered a read of a message's "
                            + "reactions with a list that could not be read");
                    return;
                }
                if (reactors.size() >= DiscordJson.MAX_REACTORS_READ) {
                    complete = false;
                }
                for (DiscordJson.Reactor reactor : reactors) {
                    if (!reactor.bot && DiscordChannelLinks.isSnowflake(reactor.userId)) {
                        listed.put(reactor.userId, DiscordMessageSanitizer.inboundName(
                                directory.nameIn(fix.channelId, reactor.userId,
                                        reactor.name)));
                    }
                }
            }
            queueListed(fix, heardMark, listed, complete);
        }

        private void queueListed(DiscordReturnCheck.Fix fix, long heardMark,
                                 Map<String, String> listed, boolean complete) {
            synchronized (liveReactions) {
                if (liveReactions.overlay(heardMark, fix.messageId, fix.key,
                        fix.customId, listed)) {
                    enqueueInbound(Inbound.reactionsListed(fix.messageId,
                            fix.channelId, fix.key, fix.customId, listed, complete));
                }
            }
        }

        private void returnCheckFailed(String reason) {
            if (!this.returnCheckFailureLogged) {
                this.returnCheckFailureLogged = true;
                FMLLog.warning("[%s] The Discord bridge could not check a channel after the"
                        + " connection came back. Changes made meanwhile stay as the game has"
                        + " them: %s", LostTalesMetaData.MOD_ID,
                        reason);
            }
        }

        private boolean readRefused(int status, DiscordChannelLink channelLink,
                                    ChannelCursor cursor) {
            if (status == 401) {
                this.readingDisabled = true;
                FMLLog.severe("[%s] Discord refused the bot (HTTP 401). Check the token."
                        + " Relaying from Discord to the game is off until the bridge is"
                        + " reloaded", LostTalesMetaData.MOD_ID);
                return true;
            }
            if (status == 403 || status == 404) {
                cursor.disabled = true;
                FMLLog.severe("[%s] Discord refused a read of channel %s for link %s (HTTP %d)."
                        + " Check that the bot is in the server, can see that channel and has"
                        + " the Message Content intent, and that the channel still exists."
                        + " Reading it is off until the bridge is reloaded",
                        LostTalesMetaData.MOD_ID, channelLink.getDiscordChannelId(),
                        channelLink.id(), Integer.valueOf(status));
                return true;
            }
            return false;
        }

        private void flushOutbound(boolean finalAttempt) {
            drainOutbound();
            long now = System.currentTimeMillis();
            for (String webhook : this.lanes.due(finalAttempt ? Long.MAX_VALUE : now)) {
                if (this.postingDisabled.contains(webhook)) {
                    dropLane(webhook);
                    continue;
                }
                Outbound next;
                while ((next = this.lanes.peek(webhook)) != null) {
                    if (!finalAttempt) {
                        long held = heldUntil(webhook, next,
                                System.currentTimeMillis());
                        if (held > 0L) {
                            this.lanes.delay(webhook, held);
                            if (next.isTracked()) {
                                this.tracker.limited(next.messageId);
                            }
                            break;
                        }
                    }
                    long outcome;
                    try {
                        outcome = send(webhook, next);
                    } catch (IOException exception) {
                        sendFailed(webhook, next, exception, finalAttempt);
                        break;
                    } catch (RuntimeException exception) {
                        sendFailed(webhook, next, exception, finalAttempt);
                        break;
                    }
                    if (outcome > 0L) {
                        if (finalAttempt) {
                            FMLLog.info("[%s] Discord rate-limited the bridge's last post,"
                                    + " leaving it", LostTalesMetaData.MOD_ID);
                        }
                        this.lanes.delay(webhook,
                                System.currentTimeMillis() + outcome);
                        if (next.isTracked()) {
                            this.tracker.limited(next.messageId);
                        }
                        break;
                    }
                    this.lanes.poll(webhook);
                    if (outcome == DELIVERED) {
                        this.lanes.succeeded(webhook);
                        postSucceeded(webhook);
                        if (next.isTracked()) {
                            emitMark(this.tracker.delivered(next.messageId));
                        }
                    }
                    if (this.postingDisabled.contains(webhook)) {
                        dropLane(webhook);
                        break;
                    }
                }
            }
        }

        private void sendFailed(String webhook, Outbound entry,
                                Exception exception, boolean finalAttempt) {
            if (finalAttempt) {
                FMLLog.info("[%s] Discord bridge could not send its last "
                        + "post: %s", LostTalesMetaData.MOD_ID,
                        DiscordHttp.describe(exception));
                return;
            }
            postFailed(webhook, DiscordHttp.describe(exception));
            this.lanes.failed(webhook, System.currentTimeMillis());
            if (entry.isTracked()) {
                this.tracker.failed(entry.messageId);
            }
            if (this.lanes.headFailures(webhook) >= MAX_SEND_ATTEMPTS) {
                this.lanes.poll(webhook);
                FMLLog.warning("[%s] The Discord bridge gave up on a %s after %d tries: %s",
                        LostTalesMetaData.MOD_ID,
                        entryKind(entry), Integer.valueOf(MAX_SEND_ATTEMPTS),
                        DiscordHttp.describe(exception));
                if (entry.isTracked()) {
                    emitMark(this.tracker.lost(entry.messageId,
                            ChatDeliveryMark.Reason.GAVE_UP));
                }
            }
        }

        private void dropLane(String webhook) {
            for (Outbound waiting : this.lanes.items(webhook)) {
                if (waiting.isTracked()) {
                    emitMark(this.tracker.lost(waiting.messageId,
                            ChatDeliveryMark.Reason.WEBHOOK_OFF));
                }
            }
            this.lanes.drop(webhook);
        }

        private long heldUntil(String lane, Outbound next, long nowMillis) {
            String route = routeOf(next);
            long held = this.buckets.holdUntil(route, lane, nowMillis);
            if (DiscordRateBuckets.ROUTE_REACTION.equals(route)) {
                held = Math.max(held, this.buckets.globalHoldUntil(nowMillis));
            }
            return held;
        }

        private String routeOf(Outbound entry) {
            switch (entry.kind) {
                case POST:
                    return DiscordRateBuckets.ROUTE_WEBHOOK_POST;
                case EDIT:
                    return DiscordRateBuckets.ROUTE_WEBHOOK_EDIT;
                case DELETE:
                    return DiscordRateBuckets.ROUTE_WEBHOOK_DELETE;
                default:
                    return DiscordRateBuckets.ROUTE_REACTION;
            }
        }

        private void emitMark(DiscordDeliveryTracker.Mark mark) {
            if (mark == null) {
                return;
            }
            if (this.markCount.get() >= MAX_QUEUED_MARKS) {
                if (!this.markDropLogged) {
                    this.markDropLogged = true;
                    FMLLog.warning("[%s] The Discord bridge has %d delivery marks waiting for"
                            + " the server. Newer ones are dropped until it catches up",
                            LostTalesMetaData.MOD_ID,
                            Integer.valueOf(MAX_QUEUED_MARKS));
                }
                return;
            }
            this.markCount.incrementAndGet();
            this.marks.add(mark);
        }

        private void emitMarks(List<DiscordDeliveryTracker.Mark> batch) {
            for (DiscordDeliveryTracker.Mark mark : batch) {
                emitMark(mark);
            }
        }

        private String entryKind(Outbound entry) {
            switch (entry.kind) {
                case POST:
                    return entry.notice != null ? "notice" : "post";
                case EDIT:
                    return "edit";
                case DELETE:
                    return "removal";
                default:
                    return "reaction";
            }
        }

        private void drainOutbound() {
            Outbound next;
            while ((next = outbound.poll()) != null) {
                outboundCount.decrementAndGet();
                if (next.kind == Outbound.Kind.POST) {
                    DiscordChannelLink channelLink = this.channelLinks.byId(next.bindingKey);
                    String webhook = channelLink == null ? "" : channelLink.getWebhookUrl();
                    if (next.isTracked()) {
                        this.tracker.queued(next.messageId, next.senderId,
                                next.queuedAtMillis);
                    }
                    if (webhook.length() == 0 || this.postingDisabled.contains(webhook)) {
                        if (next.isTracked()) {
                            emitMark(this.tracker.lost(next.messageId,
                                    ChatDeliveryMark.Reason.WEBHOOK_OFF));
                        }
                    } else if (!queueOnLane(webhook, next) && next.isTracked()) {
                        emitMark(this.tracker.lost(next.messageId,
                                ChatDeliveryMark.Reason.QUEUE_FULL));
                    }
                    continue;
                }
                if (next.kind == Outbound.Kind.REACTION) {
                    routeReaction(next);
                    continue;
                }
                Set<String> webhooks = new HashSet<String>();
                for (DiscordMessageLinks.Copy copy : links.copiesOf(next.messageId)) {
                    String webhook = webhookOf(copy, next);
                    if (webhook.length() > 0) {
                        webhooks.add(webhook);
                    }
                }
                for (String webhook : this.lanes.webhooks()) {
                    for (Outbound waiting : this.lanes.items(webhook)) {
                        if (waiting.kind == Outbound.Kind.POST
                                && waiting.messageId == next.messageId) {
                            webhooks.add(webhook);
                            break;
                        }
                    }
                }
                for (String webhook : webhooks) {
                    if (!this.postingDisabled.contains(webhook)) {
                        queueOnLane(webhook, next);
                    }
                }
            }
        }

        private void routeReaction(Outbound next) {
            Set<String> lanesFor = new LinkedHashSet<String>();
            for (DiscordMessageLinks.Copy copy : DiscordCopyLiveness.liveCopies(
                    links, this.channelLinks, next.messageId, next.channel,
                    next.factionScope,
                    DiscordCopyLiveness.Crossing.TO_DISCORD, this.known)) {
                lanesFor.add(copy.webhookUrl.length() > 0 ? copy.webhookUrl
                        : copy.destination);
            }
            for (String webhook : this.lanes.webhooks()) {
                for (Outbound waiting : this.lanes.items(webhook)) {
                    if (waiting.kind == Outbound.Kind.POST
                            && waiting.messageId == next.messageId) {
                        lanesFor.add(webhook);
                        break;
                    }
                }
            }
            for (String lane : lanesFor) {
                if (lane.length() > 0 && !this.postingDisabled.contains(lane)) {
                    queueOnLane(lane, next);
                }
            }
        }

        private long sendReaction(String lane, Outbound next) throws IOException {
            DiscordMessageLinks.Copy copy = null;
            for (DiscordMessageLinks.Copy candidate : links.copiesOf(next.messageId)) {
                if ((lane.equals(candidate.webhookUrl)
                        || (candidate.webhookUrl.length() == 0
                                && lane.equals(candidate.destination)))
                        && DiscordCopyLiveness.isLive(this.channelLinks, next.channel,
                                next.factionScope, candidate,
                                DiscordCopyLiveness.Crossing.TO_DISCORD, this.known)) {
                    copy = candidate;
                    break;
                }
            }
            if (copy == null) {
                return SPENT;
            }
            String channelId = DiscordCopyLiveness.channelIdOf(copy.destination);
            if (channelId.length() == 0 && copy.webhookUrl.length() > 0) {
                DiscordJson.ChannelInfo info = webhookInfo(copy.webhookUrl);
                channelId = info == null ? "" : info.channelId;
            }
            String token = LostTalesConfig.discordBotToken.trim();
            if (channelId.length() == 0 || token.length() == 0) {
                return SPENT;
            }
            boolean stands = next.standAfter.standsFor(channelId);
            if (stands == next.standBefore.standsFor(channelId)) {
                return SPENT;
            }
            DiscordHttp.Reply reply = stands
                    ? DiscordHttp.putOwnReaction(token, channelId,
                            copy.discordId, next.message)
                    : DiscordHttp.deleteOwnReaction(token, channelId,
                            copy.discordId, next.message);
            long now = System.currentTimeMillis();
            this.buckets.observe(DiscordRateBuckets.ROUTE_REACTION, lane,
                    reply.limit, now);
            if (reply.status == 429) {
                long asked = DiscordJson.retryAfterMillis(reply.body);
                long wait = asked > 0L ? asked : MIN_BACKOFF_MILLIS;
                if (reply.limit.global) {
                    this.buckets.holdGlobal(now + wait);
                }
                return wait;
            }
            if (reply.status == 400 && DiscordJson.errorCode(reply.body)
                    == DiscordJson.ERROR_UNKNOWN_EMOJI) {
                if (!this.unknownEmojiLogged) {
                    this.unknownEmojiLogged = true;
                    FMLLog.warning("[%s] Discord refused a reaction with an emoji the bot"
                            + " cannot use (Unknown Emoji). A custom emoji from a server the"
                            + " bot is not in stays a game-only reaction",
                            LostTalesMetaData.MOD_ID);
                }
                return SPENT;
            }
            if (reply.status == 400 || reply.status == 403
                    || reply.status == 404) {
                if (!this.reactionRefusalLogged) {
                    this.reactionRefusalLogged = true;
                    FMLLog.warning("[%s] Discord refused a reaction (HTTP %d). The bot needs"
                            + " Add Reactions and Read Message History in the linked channel",
                            LostTalesMetaData.MOD_ID,
                            Integer.valueOf(reply.status));
                }
                return SPENT;
            }
            if (!reply.isSuccess()) {
                throw new IOException("Discord replied HTTP " + reply.status
                        + " to a reaction");
            }
            return DELIVERED;
        }

        private boolean queueOnLane(String webhook, Outbound entry) {
            if (this.lanes.add(webhook, entry)) {
                return true;
            }
            if (this.dropLoggedLanes.add(webhook)) {
                FMLLog.warning("[%s] A Discord webhook has %d posts waiting and is not taking"
                        + " more. Newer posts to it are dropped until it catches up",
                        LostTalesMetaData.MOD_ID,
                        Integer.valueOf(DiscordOutboundLanes.MAX_PER_LANE));
            }
            return false;
        }

        private long send(String webhook, Outbound next) throws IOException {
            if (next.kind == Outbound.Kind.REACTION) {
                return sendReaction(webhook, next);
            }
            DiscordHttp.Reply reply;
            String header = "";
            List<String> pinged = Collections.<String>emptyList();
            if (next.kind == Outbound.Kind.POST && next.notice != null) {
                reply = DiscordHttp.postWebhook(webhook,
                        DiscordJson.webhookEmbedBody(next.notice, wordsOfWebhook(webhook)));
            } else if (next.kind == Outbound.Kind.POST
                    && next.originChannelId.length() > 0
                    && next.originChannelId.equals(channelOfWebhook(webhook))) {
                return SPENT;
            } else if (next.kind == Outbound.Kind.POST) {
                header = replyHeader(next, webhook);
                DiscordMentions.Post post = postFor(next, webhook, true);
                if (!post.pinged.isEmpty() && !pingBudget.allows(next.senderId,
                        post.pinged.size(), monotonicMillis())) {
                    post = postFor(next, webhook, false);
                }
                pinged = post.pinged;
                reply = DiscordHttp.postWebhook(webhook,
                        DiscordJson.webhookLineBody(next.name == null ? ""
                                        : next.name.in(wordsOfWebhook(webhook)),
                                next.avatarUrl, DiscordMessageSanitizer.fitted(
                                        header + post.content),
                                post.pinged));
            } else {
                DiscordMessageLinks.Copy copy = copyThrough(next, webhook);
                if (copy == null || (next.kind == Outbound.Kind.EDIT
                        && !patchSupported())) {
                    return SPENT;
                }
                reply = next.kind == Outbound.Kind.EDIT
                        ? DiscordHttp.editWebhookMessage(webhook, copy.discordId,
                                DiscordJson.webhookLineEditBody(
                                        DiscordMessageSanitizer.fitted(copy.header
                                                + postFor(next, webhook, true).content)))
                        : DiscordHttp.deleteWebhookMessage(webhook, copy.discordId);
            }
            this.buckets.observe(routeOf(next), webhook, reply.limit,
                    System.currentTimeMillis());
            if (next.kind != Outbound.Kind.POST && reply.status == 404) {
                return SPENT;
            }
            if (reply.status == 429) {
                long asked = DiscordJson.retryAfterMillis(reply.body);
                return asked > 0L ? asked : MIN_BACKOFF_MILLIS;
            }
            if (next.kind == Outbound.Kind.POST
                    && (reply.status == 401 || reply.status == 404)) {
                this.postingDisabled.add(webhook);
                DiscordChannelLink channelLink = this.channelLinks.byId(next.bindingKey);
                FMLLog.severe("[%s] Discord refused the webhook of link %s (HTTP %d). The"
                        + " webhook was deleted or its URL is wrong. Posting there is off until"
                        + " the bridge is reloaded", LostTalesMetaData.MOD_ID,
                        channelLink == null ? next.bindingKey : channelLink.id(),
                        Integer.valueOf(reply.status));
                if (next.isTracked()) {
                    emitMark(this.tracker.lost(next.messageId,
                            ChatDeliveryMark.Reason.WEBHOOK_OFF));
                }
                return SPENT;
            }
            if (reply.status >= 400 && reply.status < 500) {
                noteRefused(next, reply);
                if (next.isTracked()) {
                    emitMark(this.tracker.lost(next.messageId,
                            ChatDeliveryMark.Reason.REFUSED));
                }
                return SPENT;
            }
            if (!reply.isSuccess()) {
                throw new IOException("Discord replied HTTP " + reply.status
                        + " to a webhook " + (next.kind == Outbound.Kind.POST
                                ? "post" : next.kind == Outbound.Kind.EDIT
                                        ? "edit" : "delete"));
            }
            if (!pinged.isEmpty()) {
                pingBudget.spend(next.senderId, pinged.size(),
                        monotonicMillis());
            }
            if (next.kind == Outbound.Kind.POST
                    && ChatMessageIds.isServerId(next.messageId)) {
                links.link(next.messageId,
                        DiscordJson.parseCreatedMessageId(reply.body),
                        header, destinationOf(webhook), webhook,
                        next.bindingKey);
            }
            return DELIVERED;
        }

        private void noteRefused(Outbound entry, DiscordHttp.Reply reply) {
            String kind = entryKind(entry);
            if (!this.refusalsLogged.add(kind + ':' + reply.status)) {
                return;
            }
            FMLLog.warning("[%s] Discord refused a webhook %s (HTTP %d, error %s), so it was"
                    + " not sent. Discord refuses posts with a name or text it will not take."
                    + " Further refusals like this are not logged", LostTalesMetaData.MOD_ID,
                    kind, Integer.valueOf(reply.status),
                    String.valueOf(DiscordJson.errorCode(reply.body)));
        }

        private boolean patchSupported() {
            if (DiscordHttpPatch.isAvailable()) {
                return true;
            }
            if (!this.patchWarned) {
                this.patchWarned = true;
                FMLLog.warning("[%s] This JVM cannot send a PATCH, so in-game edits will not"
                        + " reach Discord. Removals still do", LostTalesMetaData.MOD_ID);
            }
            return false;
        }

        private String replyHeader(Outbound next, String webhookUrl) {
            if (next.reply == null || !next.reply.exists()) {
                return "";
            }
            LostTalesWords words = wordsOfWebhook(webhookUrl);
            if (next.reply.isForward()) {
                return DiscordMessageSanitizer.forwardHeader(words,
                        next.reply.getAuthor(), next.reply.getForwardedFrom());
            }
            String jumpUrl = "";
            String destination = destinationOf(webhookUrl);
            String discordId = links.discordIdOf(next.reply.getMessageId(),
                    destination);
            if (discordId.length() > 0 && DiscordCopyLiveness.isLive(this.channelLinks,
                    next.channel, next.factionScope,
                    DiscordCopyLiveness.channelIdOf(destination), webhookUrl,
                    DiscordCopyLiveness.Crossing.TO_DISCORD, this.known)) {
                DiscordJson.ChannelInfo info = webhookInfo(webhookUrl);
                if (info != null) {
                    jumpUrl = "https://discord.com/channels/" + info.guildId
                            + "/" + info.channelId + "/" + discordId;
                }
            }
            String excerpt = next.reply.getExcerpt();
            if (ChatHistory.quoteIsCut(next.reply.getMessageId())) {
                excerpt = excerpt + "...";
            }
            return DiscordMessageSanitizer.replyHeader(
                    quoteAuthor(next.reply, words), filtered(excerpt,
                            Collections.<ChatNamedPlayer>emptyList()),
                    next.reply.isAction(), jumpUrl);
        }

        private LostTalesWords wordsOfWebhook(String webhookUrl) {
            return wordsOf(this.channelLinks.posterOf(webhookUrl));
        }

        private String filtered(String text, List<ChatNamedPlayer> named) {
            return ChatProfanityFilter.filterMessage(text,
                    ChatProfanityMode.of(LostTalesConfig.discordProfanityFilter,
                            ChatProfanityMode.OFF),
                    ChatProfanityCatalog.effective(), named);
        }

        private DiscordMentions.Post postFor(Outbound next, String webhook,
                                             boolean mentions) {
            String said = next.line == null ? next.message
                    : DiscordMessageSanitizer.outbound(
                            next.line.textIn(wordsOfWebhook(webhook)));
            String text = DiscordMessageLinkRewriter.outbound(
                    filtered(said, ChatHistory.namedPlayersOf(next.messageId)),
                    outboundResolver(webhook));
            String channelId = !mentions || next.pings.isEmpty()
                    || !followsMemberStatuses() ? "" : channelOfWebhook(webhook);
            return DiscordMentions.rewrite(text, next.pings,
                    channelId.length() == 0 ? Collections.<String>emptySet()
                            : members.usersSeeing(Collections.singletonList(channelId)));
        }

        private String channelOfWebhook(String webhookUrl) {
            DiscordJson.ChannelInfo info = webhookInfo(webhookUrl);
            return info == null || info.channelId == null ? "" : info.channelId;
        }

        private DiscordJson.ChannelInfo webhookInfo(String webhookUrl) {
            if (this.webhookInfos.containsKey(webhookUrl)) {
                return this.webhookInfos.get(webhookUrl);
            }
            long now = System.currentTimeMillis();
            if (!this.webhookLookups.mayAsk(webhookUrl, now)) {
                return null;
            }
            String cause;
            try {
                DiscordHttp.Reply reply = DiscordHttp.getWebhookInfo(webhookUrl);
                if (reply.status == 401 || reply.status == 404) {
                    this.webhookInfos.put(webhookUrl, null);
                    noteWebhookInfoFailure("HTTP " + reply.status, false);
                    return null;
                }
                DiscordJson.ChannelInfo info = reply.isSuccess()
                        ? DiscordJson.parseWebhookInfo(reply.body) : null;
                if (info != null) {
                    this.webhookInfos.put(webhookUrl, info);
                    this.webhookLookups.answered(webhookUrl);
                    return info;
                }
                cause = "HTTP " + reply.status;
            } catch (IOException exception) {
                cause = DiscordHttp.describe(exception);
            } catch (RuntimeException exception) {
                cause = DiscordHttp.describe(exception);
            }
            this.webhookLookups.failed(webhookUrl, now);
            noteWebhookInfoFailure(cause, true);
            return null;
        }

        private boolean typingFailureLogged;
        private boolean typingRefusalLogged;
        private boolean webhookInfoFailureLogged;

        private void noteTypingFailure(Exception exception) {
            if (this.typingFailureLogged) {
                return;
            }
            this.typingFailureLogged = true;
            FMLLog.warning("[%s] The Discord bot could not show that it is typing, it keeps"
                    + " trying quietly: %s",
                    LostTalesMetaData.MOD_ID, DiscordHttp.describe(exception));
        }

        private void noteTypingRefused(int status) {
            if (this.typingRefusalLogged) {
                return;
            }
            this.typingRefusalLogged = true;
            FMLLog.warning("[%s] Discord refused the bot's typing (HTTP %d). The bot needs Send"
                    + " Messages in the linked channel. Typing is not shown there, and it keeps"
                    + " trying quietly",
                    LostTalesMetaData.MOD_ID, Integer.valueOf(status));
        }

        private void noteWebhookInfoFailure(String cause, boolean askedAgain) {
            if (this.webhookInfoFailureLogged) {
                return;
            }
            this.webhookInfoFailureLogged = true;
            FMLLog.warning("[%s] Discord did not say where a webhook posts (%s). Until it does,"
                    + " edits and deletions of messages restored from the save are not sent"
                    + " through it, and reply quotes posted through it have no jump link. %s",
                    LostTalesMetaData.MOD_ID, cause,
                    askedAgain ? "It is asked again after a pause."
                            : "Discord refused the webhook, so it is not asked again.");
        }

        private long readFailed(String reason) {
            if (this.readsHealthy) {
                this.readsHealthy = false;
                FMLLog.warning("[%s] The Discord bridge cannot read, retrying with backoff: %s",
                        LostTalesMetaData.MOD_ID, reason);
            }
            long wait = this.backoffMillis;
            this.backoffMillis = Math.min(MAX_BACKOFF_MILLIS,
                    this.backoffMillis * 2L);
            return wait;
        }

        private void readSucceeded() {
            if (!this.readsHealthy) {
                this.readsHealthy = true;
                FMLLog.info("[%s] The Discord bridge is reading again",
                        LostTalesMetaData.MOD_ID);
            }
            this.backoffMillis = MIN_BACKOFF_MILLIS;
        }

        private void postFailed(String lane, String reason) {
            if (this.failingLanes.add(lane)) {
                FMLLog.warning("[%s] The Discord bridge cannot post%s, retrying with backoff: %s",
                        LostTalesMetaData.MOD_ID,
                        laneName(lane), reason);
            }
        }

        private void postSucceeded(String lane) {
            if (this.failingLanes.remove(lane)) {
                FMLLog.info("[%s] The Discord bridge is posting again%s",
                        LostTalesMetaData.MOD_ID, laneName(lane));
            }
        }

        private String laneName(String lane) {
            DiscordJson.ChannelInfo info = lane.length() == 0 ? null
                    : this.webhookInfos.get(lane);
            return info == null || info.channelId == null
                    || info.channelId.length() == 0 ? ""
                    : " to channel " + info.channelId;
        }
    }

    private static final class RateLimited extends RuntimeException {
        private static final long serialVersionUID = 1L;
        final long retryAfterMillis;

        RateLimited(long retryAfterMillis) {
            super("rate limited");
            this.retryAfterMillis = retryAfterMillis > 0L
                    ? retryAfterMillis : MIN_BACKOFF_MILLIS;
        }
    }

    private void tellTyping(DiscordTypers.Typer typer, boolean typing) {
        DiscordChannelLink channelLink = this.channelLinks.readerOf(typer.discordChannelId);
        if (channelLink != null) {
            LostTalesChatService.typingFromDiscord(channelLink.getChannel(),
                    channelLink.getFactionScope(), typer.name, typer.authorId, typing);
        }
    }
}
