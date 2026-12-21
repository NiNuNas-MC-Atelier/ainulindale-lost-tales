package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelSuggester;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatChannelScope;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.chat.ChatReactionSummary;
import com.ninuna.losttales.chat.ChatRecipientRule;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.chat.ChatPageIds;
import com.ninuna.losttales.chat.ChatUnseenVoice;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.chat.share.ChatShareKind;
import com.ninuna.losttales.chat.share.ChatShowcase;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// A reply only counts if the replier can read the message, otherwise an id could quote a private
// line anywhere.
public final class ChatHistory {
    public static final int MAX_TOTAL = 2000;
    public static final int MAX_PRIVATE = MAX_TOTAL / 5;
    public static final int MAX_OLDER_PER_REQUEST = 50;
    public static final int MAX_REPLAY_PER_CONVERSATION = 100;
    public static final int MAX_REPLAY_TOTAL = 400;
    public static final int CHANNEL_FLOOR = 50;
    public static final int MAX_WHISPER_KEPT = 4000;
    static final int MAX_FLOORED_CONVERSATIONS = 128;
    public static final int MAX_KEPT = MAX_TOTAL + CHANNEL_FLOOR * MAX_FLOORED_CONVERSATIONS
            + MAX_WHISPER_KEPT;

    private static final String ACCOUNT_BUDGET = "|account:";

    private static final LinkedHashMap<Long, Entry> ENTRIES =
            new LinkedHashMap<Long, Entry>();
    private static final Map<String, Integer> COUNT_BY_CHANNEL =
            new HashMap<String, Integer>();
    private static int privateCount;
    private static int whisperCount;
    private static ChatHistoryWorldData store;

    private ChatHistory() {}

    public static int perChannelCapacity() {
        return Math.max(1, Math.min(MAX_TOTAL, LostTalesConfig.chatHistoryPerChannel));
    }

    public static synchronized void attach(ChatHistoryWorldData data) {
        store = data;
    }

    static synchronized ChatHistoryWorldData attached() {
        return store;
    }

    public static synchronized List<Entry> snapshot() {
        return new ArrayList<Entry>(ENTRIES.values());
    }

    static synchronized Set<UUID> authorsIn(ChatChannel channel) {
        Set<UUID> authors = new HashSet<UUID>();
        if (channel == null) {
            return authors;
        }
        for (Entry entry : ENTRIES.values()) {
            if (entry.authorId != null
                    && channel.getId().equals(entry.channelId)) {
                authors.add(entry.authorId);
            }
        }
        return authors;
    }

    public static synchronized int restore(Collection<Entry> entries) {
        int kept = 0;
        long newest = ChatMessageIds.NONE;
        if (entries != null) {
            for (Entry entry : entries) {
                if (entry == null || entry.forOthers == null
                        || !ChatMessageIds.isServerId(
                                entry.forOthers.getMessageId())) {
                    continue;
                }
                Long id = Long.valueOf(entry.forOthers.getMessageId());
                if (ENTRIES.containsKey(id)) {
                    continue;
                }
                ENTRIES.put(id, entry);
                count(budgetKeyOf(entry), 1);
                trim(budgetKeyOf(entry));
                kept++;
                newest = Math.max(newest, id.longValue());
            }
        }
        ChatMessageIdAllocator.seed(newest);
        return kept;
    }

    static synchronized void changed() {
        if (store != null) {
            store.markDirty();
        }
    }

    public static synchronized void record(long messageId, UUID authorId,
                                           String author,
                                           LostTalesChatMessagePacket forSender,
                                           LostTalesChatMessagePacket forOthers,
                                           Collection<UUID> recipients,
                                           Audience audience) {
        record(messageId, authorId, author, forSender, forOthers, recipients,
                audience, null);
    }

    public static synchronized void record(long messageId, UUID authorId,
                                           String author,
                                           LostTalesChatMessagePacket forSender,
                                           LostTalesChatMessagePacket forOthers,
                                           Collection<UUID> recipients,
                                           Audience audience,
                                           Collection<UUID> quoteReaders) {
        record(messageId, authorId, author, forSender, forOthers, recipients,
                audience, quoteReaders, null, null);
    }

    public static synchronized void record(long messageId, UUID authorId,
                                           String author,
                                           LostTalesChatMessagePacket forSender,
                                           LostTalesChatMessagePacket forOthers,
                                           Collection<UUID> recipients,
                                           Audience audience,
                                           Collection<UUID> quoteReaders,
                                           Collection<UUID> nearReaders,
                                           Collection<UUID> farReaders) {
        if (!ChatMessageIds.isServerId(messageId) || author == null
                || author.trim().length() == 0 || forOthers == null
                || forOthers.getChannel() == null) {
            return;
        }
        Set<UUID> seenBy = new HashSet<UUID>();
        if (recipients != null) {
            for (UUID recipient : recipients) {
                if (recipient != null) {
                    seenBy.add(recipient);
                }
            }
        }
        String channelId = forOthers.getChannel().getId();
        Entry replaced = ENTRIES.put(Long.valueOf(messageId), new Entry(
                authorId, author.trim(),
                ChatReplyReference.excerptOf(forOthers.getMessage()), seenBy,
                channelId, forSender == null ? forOthers : forSender,
                forOthers, audience == null ? Audience.nobody() : audience,
                forOthers.getTimestampMillis(), new ChatReactions(),
                accountsOf(quoteReaders), accountsOf(nearReaders),
                accountsOf(farReaders)));
        if (replaced != null) {
            count(budgetKeyOf(replaced), -1);
        }
        Entry kept = ENTRIES.get(Long.valueOf(messageId));
        count(budgetKeyOf(kept), 1);
        trim(budgetKeyOf(kept));
        changed();
    }

    private static Set<UUID> accountsOf(Collection<UUID> accounts) {
        if (accounts == null) {
            return null;
        }
        Set<UUID> kept = new HashSet<UUID>();
        for (UUID account : accounts) {
            if (account != null) {
                kept.add(account);
            }
        }
        return Collections.unmodifiableSet(kept);
    }

    // A quote may only show in the conversation it came from.
    public static synchronized ChatReplyReference quoteFor(
            long messageId, Requester replier,
            ChatChannel replyChannel, String replyScopeValue) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || replyChannel == null || !canRead(entry, replier)) {
            return ChatReplyReference.NONE;
        }
        if (!entry.channelId.equals(replyChannel.getId())) {
            return ChatReplyReference.NONE;
        }
        String quotedScope = entry.forOthers.getScopeValue();
        String replyScope = replyScopeValue == null ? "" : replyScopeValue;
        if (!(quotedScope == null ? "" : quotedScope).equals(replyScope)) {
            return ChatReplyReference.NONE;
        }
        return quoteOf(messageId, entry);
    }

    private static ChatReplyReference quoteOf(long messageId, Entry entry) {
        return withHead(ChatReplyReference.of(messageId, entry.author,
                entry.excerpt, entry.forOthers.getNameColor()), entry)
                .asAction(entry.forOthers.isAction())
                .asUnseen(entry.forOthers.isUnseen());
    }

    public static synchronized boolean mayQuoteIn(long messageId,
                                                  ChatChannel channel,
                                                  String scopeValue,
                                                  Requester sender,
                                                  Requester partner) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry != null && channel != null && sender != null
                && heardNearby(entry)
                && entry.channelId.equals(channel.getId())
                && sameScope(entry, scopeValue)) {
            return canRead(entry, sender);
        }
        return mayShowTo(messageId, channel, scopeValue, sender, partner);
    }

    public static synchronized boolean showsQuoteTo(ChatReplyReference quote,
                                                    Requester reader) {
        if (quote == null || !quote.isAnchored() || quote.isForward()) {
            return true;
        }
        Entry entry = ENTRIES.get(Long.valueOf(quote.getMessageId()));
        if (entry == null) {
            return false;
        }
        return !heardNearby(entry) || canRead(entry, reader);
    }

    public static synchronized boolean quotesNearby(ChatReplyReference quote) {
        if (quote == null || !quote.isAnchored() || quote.isForward()) {
            return false;
        }
        Entry entry = ENTRIES.get(Long.valueOf(quote.getMessageId()));
        return entry != null && heardNearby(entry);
    }

    private static boolean heardNearby(Entry entry) {
        ChatChannel source = ChatChannel.fromId(entry.channelId);
        return source != null
                && source.getRecipientRule() == ChatRecipientRule.PROXIMITY;
    }

    private static boolean sameScope(Entry entry, String scopeValue) {
        String scope = entry.forOthers.getScopeValue();
        return (scope == null ? "" : scope)
                .equals(scopeValue == null ? "" : scopeValue);
    }

    public static synchronized boolean quoteIsCut(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry != null && !ChatMessageValidator.oneLine(
                entry.forOthers.getMessage()).trim().equals(entry.excerpt);
    }

    public static synchronized boolean isAction(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry != null && entry.forOthers.isAction();
    }

    public static synchronized boolean mayShowTo(long messageId,
                                                 ChatChannel channel,
                                                 String scopeValue,
                                                 Requester sender,
                                                 Requester partner) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || channel == null || sender == null) {
            return false;
        }
        if (entry.audience.isOpen()) {
            return true;
        }
        if (channel == ChatChannel.WHISPER) {
            return partner != null && canRead(entry, sender) && canRead(entry, partner);
        }
        ChatChannel source = ChatChannel.fromId(entry.channelId);
        if (source == null || source == ChatChannel.WHISPER
                || source.getRecipientRule() == ChatRecipientRule.PROXIMITY
                || !entry.channelId.equals(channel.getId())) {
            return false;
        }
        String sourceScope = entry.forOthers.getScopeValue();
        return (sourceScope == null ? "" : sourceScope)
                .equals(scopeValue == null ? "" : scopeValue);
    }

    private static boolean canRead(Entry entry, Requester requester) {
        if (requester == null || requester.accountId == null) {
            return false;
        }
        return entry.audience.admits(requester, entry)
                || (entry.seenBy.contains(requester.accountId)
                        && entry.audience.stillReaches(requester, entry));
    }

    public static synchronized boolean mayRead(long messageId,
                                               Requester requester) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry != null && canRead(entry, requester);
    }

    public static synchronized boolean asksCurrentAccess(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry != null && entry.audience.asksCurrentAccess();
    }

    public static synchronized QuestShareClaim questShareFor(
            long messageId, int tokenIndex, Requester requester) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || tokenIndex < 0 || !canRead(entry, requester)) {
            return null;
        }
        for (ChatShowcase showcase : entry.forOthers.getShowcases()) {
            if (showcase != null && showcase.getKind() == ChatShareKind.QUEST
                    && showcase.getTokenIndex() == tokenIndex
                    && showcase.isQuestJoinable()) {
                return new QuestShareClaim(entry.authorId, showcase);
            }
        }
        return null;
    }

    public static synchronized Forwardable forwardable(long messageId,
                                                       Requester requester) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || !canRead(entry, requester)
                || LostTalesChatMessagePacket.isSystemSender(
                        entry.forOthers.getSenderId())) {
            return null;
        }
        ChatChannel channel = ChatChannel.fromId(entry.channelId);
        String link = channel == null ? null : ChatChannelSuggester.messageLink(
                channel, entry.forOthers.getScopeValue(), messageId);
        ChatReplyReference reference = ChatReplyReference.forward(messageId,
                entry.author, entry.forOthers.getNameColor(), link);
        if (!reference.exists()) {
            return null;
        }
        reference = reference.asUnseen(entry.forOthers.isUnseen());
        return new Forwardable(messageId, entry.forOthers.getMessage(),
                entry.forOthers.isAction(),
                forwardedShowcases(entry.forOthers.getShowcases()),
                withHead(reference, entry));
    }

    private static List<ChatShowcase> forwardedShowcases(
            List<ChatShowcase> showcases) {
        List<ChatShowcase> carried =
                new ArrayList<ChatShowcase>(showcases.size());
        for (ChatShowcase showcase : showcases) {
            carried.add(showcase.withoutJoin());
        }
        return carried;
    }

    public static final class Forwardable {
        public final long messageId;
        public final String text;
        public final boolean action;
        public final List<ChatShowcase> showcases;
        public final ChatReplyReference reference;

        Forwardable(long messageId, String text, boolean action,
                    List<ChatShowcase> showcases,
                    ChatReplyReference reference) {
            this.messageId = messageId;
            this.text = text;
            this.action = action;
            this.showcases = Collections.unmodifiableList(showcases);
            this.reference = reference;
        }
    }

    public static synchronized Reportable reportable(long messageId,
                                                     Requester reporter) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || !canRead(entry, reporter)
                || reporter.accountId.equals(entry.authorId)
                || LostTalesChatMessagePacket.isSystemSender(
                        entry.forOthers.getSenderId())) {
            return null;
        }
        ChatChannel channel = ChatChannel.fromId(entry.channelId);
        return channel == null ? null : new Reportable(channel,
                entry.forOthers.getScopeValue(), shownAuthorOf(entry),
                staffAuthorOf(entry), entry.forOthers.isUnseen()
                        ? ChatUnseenVoice.color() : entry.forOthers.getNameColor(),
                entry.excerpt);
    }

    private static String shownAuthorOf(Entry entry) {
        return entry.forOthers.isUnseen() ? ChatUnseenVoice.NAME
                : staffAuthorOf(entry);
    }

    private static String staffAuthorOf(Entry entry) {
        if (entry.forOthers.isNarrator() && entry.forSender != null) {
            String account = entry.forSender.getAccountName();
            if (account != null && account.trim().length() > 0
                    && !LostTalesChatMessagePacket.isSystemSender(
                            entry.forSender.getSenderId())) {
                return account.trim();
            }
        }
        return entry.author;
    }

    public static final class Reportable {
        public final ChatChannel channel;
        public final String scope;
        public final String author;
        public final String staffAuthor;
        public final int authorColor;
        public final String excerpt;

        Reportable(ChatChannel channel, String scope, String author,
                   String staffAuthor, int authorColor, String excerpt) {
            this.channel = channel;
            this.scope = scope == null ? "" : scope;
            this.author = author;
            this.staffAuthor = staffAuthor;
            this.authorColor = authorColor;
            this.excerpt = excerpt;
        }
    }

    public static final class QuestShareClaim {
        public final UUID authorId;
        public final ChatShowcase showcase;

        QuestShareClaim(UUID authorId, ChatShowcase showcase) {
            this.authorId = authorId;
            this.showcase = showcase;
        }
    }

    private static ChatReplyReference withHead(ChatReplyReference quote,
                                               Entry entry) {
        return quote.withHead(entry.forOthers.getSenderId(),
                entry.forOthers.isAccountLine(),
                entry.forOthers.getSkinId());
    }

    public static synchronized ChatReplyReference quoteForDiscordChannel(
            long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry == null ? ChatReplyReference.NONE
                : quoteOf(messageId, entry);
    }

    public static synchronized Set<UUID> applyEdit(long messageId,
                                                   UUID editor,
                                                   String message,
                                                   String bodyJson,
                                                   List<ChatNamedPlayer> named,
                                                   List<String> roleIds) {
        return applyEdit(messageId, editor, message, bodyJson, named, roleIds, "");
    }

    public static synchronized Set<UUID> applyEdit(long messageId,
                                                   UUID editor,
                                                   String message,
                                                   String bodyJson,
                                                   List<ChatNamedPlayer> named,
                                                   List<String> roleIds,
                                                   String typed) {
        Entry entry = authored(messageId, editor);
        // Forwards can't be edited, since that would put words in the author's mouth.
        if (entry == null || message == null
                || entry.forOthers.getReply().isForward()) {
            return null;
        }
        LostTalesChatMessagePacket forSender;
        LostTalesChatMessagePacket forOthers;
        try {
            forSender = entry.forSender.withMessage(message)
                    .withServerBody(bodyJson, named).withMentionedRoles(roleIds)
                    .withTyped(typed);
            forOthers = entry.forOthers.withMessage(message)
                    .withServerBody(bodyJson, named).withMentionedRoles(roleIds);
        } catch (RuntimeException refused) {
            return null;
        }
        if (message.equals(entry.forOthers.getMessage())
                && forOthers.getBodyJson().equals(entry.forOthers.getBodyJson())) {
            return null;
        }
        ENTRIES.put(Long.valueOf(messageId), new Entry(entry.authorId,
                entry.author, ChatReplyReference.excerptOf(message),
                entry.seenBy, entry.channelId, forSender, forOthers,
                entry.audience, entry.timestampMillis, entry.reactions,
                entry.quoteReaders, entry.nearReaders, entry.farReaders));
        changed();
        return Collections.unmodifiableSet(new HashSet<UUID>(entry.seenBy));
    }

    public static synchronized void namePlayer(long messageId,
                                               ChatNamedPlayer named) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || named == null || !named.isValid()
                || !LostTalesChatMessagePacket.isSystemSender(entry.authorId)) {
            return;
        }
        List<ChatNamedPlayer> players = new ArrayList<ChatNamedPlayer>();
        players.add(named);
        for (ChatNamedPlayer player : entry.forOthers.getNamedPlayers()) {
            if (!player.getAccount().equalsIgnoreCase(named.getAccount())) {
                players.add(player);
            }
        }
        LostTalesChatMessagePacket forOthers;
        LostTalesChatMessagePacket forSender;
        try {
            forOthers = entry.forOthers.withServerBody(
                    entry.forOthers.getBodyJson(), players);
            forSender = entry.forSender == entry.forOthers ? forOthers
                    : entry.forSender.withServerBody(
                            entry.forSender.getBodyJson(), players);
        } catch (RuntimeException refused) {
            return;
        }
        ENTRIES.put(Long.valueOf(messageId), new Entry(entry.authorId,
                entry.author, entry.excerpt, entry.seenBy, entry.channelId,
                forSender, forOthers, entry.audience, entry.timestampMillis,
                entry.reactions, entry.quoteReaders, entry.nearReaders,
                entry.farReaders));
        changed();
    }

    public static final class ReactionChange {
        public final Set<UUID> readers;
        public final String emoji;
        public final ChatReactions.Stand before;
        public final ChatReactions.Stand after;

        ReactionChange(Set<UUID> readers, String emoji,
                       ChatReactions.Stand before, ChatReactions.Stand after) {
            this.readers = readers;
            this.emoji = emoji;
            this.before = before;
            this.after = after;
        }
    }

    public static final class ReactionClear {
        public final Set<UUID> readers;
        public final List<ReactionChange> changes;

        ReactionClear(Set<UUID> readers, List<ReactionChange> changes) {
            this.readers = readers;
            this.changes = Collections.unmodifiableList(changes);
        }
    }

    public static synchronized ReactionChange react(long messageId,
                                                    Requester requester,
                                                    UUID reactor, String name,
                                                    String emoji, boolean add) {
        return react(messageId, requester, reactor, name, emoji, "", add, false);
    }

    public static synchronized ReactionChange react(long messageId,
                                                    Requester requester,
                                                    UUID reactor, String name,
                                                    String emoji, boolean add,
                                                    boolean asUnseenVoice) {
        return react(messageId, requester, reactor, name, emoji, "", add,
                asUnseenVoice);
    }

    private static ReactionChange react(long messageId, Requester requester,
                                        UUID reactor, String name,
                                        String emoji, String origin,
                                        boolean add, boolean asUnseenVoice) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || reactor == null) {
            return null;
        }
        if (requester != null && !canRead(entry, requester)) {
            return null;
        }
        if (add && requester != null && entry.reactions.countBy(
                requester.identityIds) >= ChatReactions.MAX_PER_PLAYER) {
            return null;
        }
        ChatReactions.Stand before = entry.reactions.standOf(emoji);
        if (!entry.reactions.set(emoji, reactor, name, origin, add,
                asUnseenVoice)) {
            return null;
        }
        if (requester != null && requester.accountId != null) {
            entry.seenBy.add(requester.accountId);
        }
        changed();
        return new ReactionChange(
                Collections.unmodifiableSet(new HashSet<UUID>(entry.seenBy)),
                emoji, before, entry.reactions.standOf(emoji));
    }

    public static synchronized ReactionChange reactFromDiscord(
            long messageId, UUID reactor, String name, String emoji,
            String customId, String origin, boolean add) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || reactor == null) {
            return null;
        }
        String key = entry.reactions.discordKeyOf(emoji, customId, reactor,
                add);
        return key == null ? null
                : react(messageId, null, reactor, name, key, origin, add, false);
    }

    public static synchronized ReactionClear clearDiscordReactions(
            long messageId, String emoji, String customId, String origin) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null) {
            return null;
        }
        Map<String, ChatReactions.Stand> before =
                new LinkedHashMap<String, ChatReactions.Stand>();
        for (String key : entry.reactions.emoji()) {
            before.put(key, entry.reactions.standOf(key));
        }
        if (!entry.reactions.clearDiscord(emoji, customId, origin)) {
            return null;
        }
        changed();
        Set<UUID> readers =
                Collections.unmodifiableSet(new HashSet<UUID>(entry.seenBy));
        List<ReactionChange> changes = new ArrayList<ReactionChange>();
        for (Map.Entry<String, ChatReactions.Stand> kind : before.entrySet()) {
            ChatReactions.Stand after = entry.reactions.standOf(kind.getKey());
            if (!after.equals(kind.getValue())) {
                changes.add(new ReactionChange(readers, kind.getKey(),
                        kind.getValue(), after));
            }
        }
        return new ReactionClear(readers, changes);
    }

    public static synchronized ReactionChange setDiscordReactions(
            long messageId, String emoji, String customId, String origin,
            Map<UUID, String> listed, Set<UUID> refused, boolean complete) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null) {
            return null;
        }
        String key = entry.reactions.discordKeyOf(emoji, customId, null, true);
        if (key == null) {
            return null;
        }
        ChatReactions.Stand before = entry.reactions.standOf(key);
        if (!entry.reactions.setDiscord(emoji, customId, origin, listed, refused,
                complete)) {
            return null;
        }
        changed();
        return new ReactionChange(
                Collections.unmodifiableSet(new HashSet<UUID>(entry.seenBy)),
                key, before, entry.reactions.standOf(key));
    }

    public static synchronized Map<String, Integer> discordReactionCounts(
            long messageId, String origin) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry == null ? Collections.<String, Integer>emptyMap()
                : entry.reactions.discordCountsIn(origin);
    }

    public static synchronized ChatReactionSummary reactionsFor(
            long messageId, Set<UUID> viewerIds) {
        return reactionsFor(messageId, viewerIds, false);
    }

    public static synchronized ChatReactionSummary reactionsFor(
            long messageId, Set<UUID> viewerIds, boolean moderates) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry == null ? ChatReactionSummary.EMPTY
                : entry.reactions.summaryFor(viewerIds, moderates);
    }

    public static synchronized List<ChatNamedPlayer> namedPlayersOf(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry == null || entry.forOthers == null
                ? Collections.<ChatNamedPlayer>emptyList()
                : entry.forOthers.getNamedPlayers();
    }

    public static synchronized Set<UUID> recipientsOf(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry == null ? Collections.<UUID>emptySet()
                : Collections.unmodifiableSet(new HashSet<UUID>(entry.seenBy));
    }

    public static synchronized ChatNamedPlayer authorOf(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry == null || entry.authorId == null ? null
                : ChatNamedPlayer.account(entry.authorId, entry.author);
    }

    public static synchronized String bodyOf(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry == null ? "" : entry.forOthers.getBodyJson();
    }

    public static synchronized ChatChannel channelOf(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry == null ? null : entry.forOthers.getChannel();
    }

    public static synchronized UUID partnerCharacterOf(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry == null ? null : entry.forSender.getPartnerCharacterId();
    }

    public static synchronized String scopeOf(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        String scope = entry == null ? null : entry.forOthers.getScopeValue();
        return scope == null ? "" : scope;
    }

    public static synchronized String factionScopeOf(long messageId) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        ChatChannel channel = entry == null ? null : entry.forOthers.getChannel();
        if (channel == null || channel.getScope() != ChatChannelScope.FACTION) {
            return "";
        }
        String scope = entry.forOthers.getScopeValue();
        return scope == null ? "" : scope;
    }

    private static LostTalesChatMessagePacket shownTo(Requester requester,
                                                      Entry entry) {
        LostTalesChatMessagePacket line = ChatReaderView.forReader(
                copyFor(requester, entry), requester.accountId,
                requester.moderates, entry.quoteReaders == null
                        || entry.quoteReaders.contains(requester.accountId));
        if (requester.accountId != null
                && entry.seenBy.add(requester.accountId)) {
            changed();
        }
        int step = stepFor(entry, requester.accountId);
        if (step != line.getDistanceStep()) {
            line = line.withDistanceStep(step);
        }
        return entry.reactions.isEmpty() ? line
                : line.withReactions(entry.reactions.summaryFor(
                        requester.identityIds, requester.moderates));
    }

    static int stepFor(Entry entry, UUID reader) {
        if (reader == null) {
            return ChatSpeechRange.USUAL_STEP;
        }
        if (entry.nearReaders != null && entry.nearReaders.contains(reader)) {
            return ChatSpeechRange.NEAR_STEP;
        }
        return entry.farReaders != null && entry.farReaders.contains(reader)
                ? ChatSpeechRange.FAR_STEP : ChatSpeechRange.USUAL_STEP;
    }

    private static LostTalesChatMessagePacket copyFor(Requester requester, Entry entry) {
        return requester.accountId != null && requester.accountId.equals(entry.authorId)
                ? entry.forSender : entry.forOthers;
    }

    private static String conversationIdOf(LostTalesChatMessagePacket copy) {
        return ChatPageIds.whisperConversationId(copy.getPartner(),
                copy.getPartnerIdentity(), copy.getOwnCharacterId());
    }

    public static synchronized Set<UUID> remove(long messageId,
                                                UUID remover) {
        Entry entry = authored(messageId, remover);
        if (entry == null) {
            return null;
        }
        forget(messageId);
        return Collections.unmodifiableSet(new HashSet<UUID>(entry.seenBy));
    }

    public static synchronized Removal removeByOperator(long messageId,
                                                        Requester moderator) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        if (entry == null || !canRead(entry, moderator)) {
            return null;
        }
        forget(messageId);
        return new Removal(shownAuthorOf(entry), staffAuthorOf(entry),
                Collections.unmodifiableSet(new HashSet<UUID>(entry.seenBy)));
    }

    public static synchronized List<LostTalesChatMessagePacket> replayFor(
            Requester requester, long sinceMessageId) {
        if (requester == null) {
            return Collections.emptyList();
        }
        List<Entry> admitted = new ArrayList<Entry>();
        List<Entry> all = new ArrayList<Entry>(ENTRIES.values());
        Map<String, Integer> taken = new HashMap<String, Integer>();
        for (int index = all.size() - 1; index >= 0
                && admitted.size() < MAX_REPLAY_TOTAL; index--) {
            Entry entry = all.get(index);
            if (entry.forOthers.getMessageId() <= sinceMessageId
                    || !entry.audience.admits(requester, entry)) {
                continue;
            }
            String conversation = replayConversationOf(entry);
            Integer count = taken.get(conversation);
            int soFar = count == null ? 0 : count.intValue();
            if (soFar >= MAX_REPLAY_PER_CONVERSATION) {
                continue;
            }
            taken.put(conversation, Integer.valueOf(soFar + 1));
            admitted.add(entry);
        }
        List<LostTalesChatMessagePacket> lines =
                new ArrayList<LostTalesChatMessagePacket>(admitted.size());
        for (int index = admitted.size() - 1; index >= 0; index--) {
            Entry entry = admitted.get(index);
            lines.add(shownTo(requester, entry));
        }
        return lines;
    }

    public static synchronized List<LostTalesChatMessagePacket> replayForContext(
            Requester requester, ChatChannel channel, String scopeValue,
            long sinceMessageId) {
        if (requester == null || channel == null || scopeValue == null
                || scopeValue.length() == 0) {
            return Collections.emptyList();
        }
        String channelId = channel.getId();
        List<Entry> admitted = new ArrayList<Entry>();
        List<Entry> all = new ArrayList<Entry>(ENTRIES.values());
        for (int index = all.size() - 1; index >= 0
                && admitted.size() < MAX_REPLAY_PER_CONVERSATION; index--) {
            Entry entry = all.get(index);
            if (entry.forOthers.getMessageId() <= sinceMessageId
                    || !channelId.equals(entry.channelId)
                    || !scopeValue.equals(entry.forOthers.getScopeValue())
                    || !entry.audience.admits(requester, entry)) {
                continue;
            }
            admitted.add(entry);
        }
        List<LostTalesChatMessagePacket> lines =
                new ArrayList<LostTalesChatMessagePacket>(admitted.size());
        for (int index = admitted.size() - 1; index >= 0; index--) {
            Entry entry = admitted.get(index);
            lines.add(shownTo(requester, entry));
        }
        return lines;
    }

    public static synchronized List<LostTalesChatMessagePacket> replayBefore(
            Requester requester, ChatChannel channel, String scopeValue,
            long beforeMessageId) {
        if (requester == null || channel == null
                || !ChatMessageIds.isServerId(beforeMessageId)) {
            return Collections.emptyList();
        }
        String channelId = channel.getId();
        String scope = scopeValue == null ? "" : scopeValue;
        List<LostTalesChatMessagePacket> lines =
                new ArrayList<LostTalesChatMessagePacket>();
        List<Entry> all = new ArrayList<Entry>(ENTRIES.values());
        for (int index = all.size() - 1; index >= 0
                && lines.size() < MAX_OLDER_PER_REQUEST; index--) {
            Entry entry = all.get(index);
            if (entry.forOthers.getMessageId() >= beforeMessageId
                    || !channelId.equals(entry.channelId)
                    || (channel.isScoped()
                            && !scope.equals(entry.forOthers.getScopeValue()))
                    || !entry.audience.admits(requester, entry)
                    || (channel == ChatChannel.WHISPER
                            && !conversationIdOf(copyFor(requester, entry))
                                    .equalsIgnoreCase(scope))) {
                continue;
            }
            lines.add(shownTo(requester, entry));
        }
        return lines;
    }

    public static final class Removal {
        public final String author;
        public final String staffAuthor;
        public final Set<UUID> recipients;

        Removal(String author, String staffAuthor, Set<UUID> recipients) {
            this.author = author;
            this.staffAuthor = staffAuthor;
            this.recipients = recipients;
        }
    }

    public static final class Audience {
        private final Set<UUID> accounts;
        private final UUID fellowshipId;
        private final String factionId;
        private final boolean gated;

        private Audience(Collection<UUID> accounts, UUID fellowshipId,
                         String factionId, boolean gated) {
            this.accounts = accounts == null ? null
                    : Collections.unmodifiableSet(new HashSet<UUID>(accounts));
            this.fellowshipId = fellowshipId;
            this.factionId = factionId == null || factionId.length() == 0
                    ? null : factionId;
            this.gated = gated;
        }

        public static Audience everyone() {
            return new Audience(null, null, null, false);
        }

        public static Audience readers() {
            return new Audience(null, null, null, true);
        }

        boolean isOpen() {
            return this.accounts == null && this.fellowshipId == null
                    && this.factionId == null && !this.gated;
        }

        public static Audience accounts(Collection<UUID> accounts, boolean gated) {
            return new Audience(accounts == null
                    ? Collections.<UUID>emptySet() : accounts, null, null, gated);
        }

        public static Audience fellowship(UUID fellowshipId, Collection<UUID> memberOwners) {
            return new Audience(memberOwners == null
                    ? Collections.<UUID>emptySet() : memberOwners, fellowshipId, null,
                    false);
        }

        public static Audience faction(String factionId, boolean gated) {
            return new Audience(null, null, factionId, gated);
        }

        static Audience nobody() {
            return new Audience(Collections.<UUID>emptySet(), null, null, false);
        }

        static Audience restore(Collection<UUID> accounts, UUID fellowshipId,
                                String factionId, boolean gated) {
            return new Audience(accounts, fellowshipId, factionId, gated);
        }

        Set<UUID> accounts() {
            return this.accounts;
        }

        UUID fellowshipId() {
            return this.fellowshipId;
        }

        String factionId() {
            return this.factionId;
        }

        boolean isGated() {
            return this.gated;
        }

        boolean admits(Requester requester, Entry entry) {
            ChatChannel channel = ChatChannel.fromId(entry.channelId);
            if (this.accounts == null && channel != null
                    && channel.getRecipientRule() == ChatRecipientRule.SELF) {
                return false;
            }
            if (this.accounts != null && (requester.accountId == null
                    || !this.accounts.contains(requester.accountId))) {
                return false;
            }
            if (this.fellowshipId != null && !joinedBefore(requester, entry)) {
                return false;
            }
            if (this.factionId != null) {
                Long earliest = requester.earliestCharacterIn(this.factionId);
                if (earliest == null
                        || earliest.longValue() > entry.timestampMillis) {
                    return false;
                }
            }
            return !this.gated || requester.readableChannels.contains(entry.channelId);
        }

        boolean stillReaches(Requester requester, Entry entry) {
            if (this.fellowshipId != null && !joinedBefore(requester, entry)) {
                return false;
            }
            if (this.factionId != null
                    && !requester.ownedFactions.containsKey(this.factionId)) {
                return false;
            }
            return !this.gated || requester.readableChannels.contains(entry.channelId);
        }

        private boolean joinedBefore(Requester requester, Entry entry) {
            Long joined = requester.joinedFellowship(this.fellowshipId);
            return joined != null && joined.longValue() <= entry.timestampMillis;
        }

        boolean asksCurrentAccess() {
            return this.gated || this.fellowshipId != null || this.factionId != null;
        }

        UUID soleAccount() {
            return this.accounts != null && this.accounts.size() == 1
                    && this.fellowshipId == null && this.factionId == null
                    ? this.accounts.iterator().next() : null;
        }
    }

    public static final class Requester {
        final UUID accountId;
        final Map<String, Long> ownedFactions;
        final Map<UUID, Long> fellowships;
        final Set<String> readableChannels;
        final Set<UUID> identityIds;
        final boolean moderates;

        public Requester(UUID accountId, Map<String, Long> ownedFactions,
                         Map<UUID, Long> fellowships, Collection<ChatChannel> readable,
                         Collection<UUID> identityIds) {
            this.accountId = accountId;
            Set<UUID> identities = new HashSet<UUID>();
            if (accountId != null) {
                identities.add(accountId);
            }
            if (identityIds != null) {
                identities.addAll(identityIds);
            }
            identities.remove(null);
            this.identityIds = Collections.unmodifiableSet(identities);
            this.ownedFactions = ownedFactions == null
                    ? Collections.<String, Long>emptyMap()
                    : Collections.unmodifiableMap(
                            new HashMap<String, Long>(ownedFactions));
            Map<UUID, Long> joined = new HashMap<UUID, Long>();
            if (fellowships != null) {
                for (Map.Entry<UUID, Long> fellowship : fellowships.entrySet()) {
                    if (fellowship.getKey() != null && fellowship.getValue() != null) {
                        joined.put(fellowship.getKey(), fellowship.getValue());
                    }
                }
            }
            this.fellowships = Collections.unmodifiableMap(joined);
            Set<String> ids = new HashSet<String>();
            if (readable != null) {
                for (ChatChannel channel : readable) {
                    if (channel != null) {
                        ids.add(channel.getId());
                    }
                }
            }
            this.readableChannels = Collections.unmodifiableSet(ids);
            this.moderates = false;
        }

        private Requester(Requester player, boolean moderates) {
            this.accountId = player.accountId;
            this.ownedFactions = player.ownedFactions;
            this.fellowships = player.fellowships;
            this.readableChannels = player.readableChannels;
            this.identityIds = player.identityIds;
            this.moderates = moderates;
        }

        public Requester moderating(boolean moderates) {
            return moderates == this.moderates ? this
                    : new Requester(this, moderates);
        }

        Long earliestCharacterIn(String factionId) {
            return factionId == null ? null : this.ownedFactions.get(factionId);
        }

        Long joinedFellowship(UUID fellowshipId) {
            return fellowshipId == null ? null : this.fellowships.get(fellowshipId);
        }

        boolean inFellowship(UUID fellowshipId) {
            return joinedFellowship(fellowshipId) != null;
        }
    }

    private static Entry authored(long messageId, UUID account) {
        Entry entry = ENTRIES.get(Long.valueOf(messageId));
        return entry == null || account == null || entry.authorId == null
                || !account.equals(entry.authorId) ? null : entry;
    }

    private static void forget(long messageId) {
        Entry gone = ENTRIES.remove(Long.valueOf(messageId));
        if (gone != null) {
            count(budgetKeyOf(gone), -1);
            changed();
        }
    }

    private static void count(String channelId, int delta) {
        Integer current = COUNT_BY_CHANNEL.get(channelId);
        int next = (current == null ? 0 : current.intValue()) + delta;
        if (next <= 0) {
            COUNT_BY_CHANNEL.remove(channelId);
        } else {
            COUNT_BY_CHANNEL.put(channelId, Integer.valueOf(next));
        }
        if (isPrivateBudget(channelId)) {
            privateCount = Math.max(0, privateCount + delta);
        }
        if (isWhisperBudget(channelId)) {
            whisperCount = Math.max(0, whisperCount + delta);
        }
    }

    private static boolean isWhisperBudget(String budgetKey) {
        return budgetKey != null
                && budgetKey.startsWith(ChatChannel.WHISPER.getId() + ":");
    }

    private static boolean isPrivateBudget(String budgetKey) {
        return budgetKey != null && budgetKey.startsWith(ACCOUNT_BUDGET);
    }

    private static String budgetKeyOf(Entry entry) {
        UUID sole = entry.audience.soleAccount();
        if (sole != null) {
            return ACCOUNT_BUDGET + sole;
        }
        LostTalesChatMessagePacket copy = entry.forSender;
        if (!ChatChannel.WHISPER.getId().equals(entry.channelId)) {
            String scope = copy.getScopeValue();
            return scope.length() == 0 ? entry.channelId
                    : entry.channelId + ":" + scope.toLowerCase(Locale.ROOT);
        }
        UUID partnerAccount = null;
        for (UUID reader : entry.seenBy) {
            if (!reader.equals(entry.authorId)) {
                partnerAccount = reader;
            }
        }
        String one = identityKey(entry.authorId, copy.getIdentityCharacterId());
        String other = identityKey(partnerAccount, copy.getPartnerCharacterId());
        return entry.channelId + ":" + (one.compareTo(other) <= 0
                ? one + "|" + other : other + "|" + one);
    }

    private static String replayConversationOf(Entry entry) {
        if (ChatChannel.WHISPER.getId().equals(entry.channelId)
                && entry.audience.soleAccount() == null) {
            return budgetKeyOf(entry);
        }
        return entry.channelId + ChatPageIds.SEPARATOR
                + entry.forOthers.getScopeValue();
    }

    private static String identityKey(UUID account, UUID character) {
        return (account == null ? "-" : account.toString()) + "/"
                + (character == null ? "-" : character.toString());
    }

    static boolean keepsFloor(String budgetKey) {
        if (budgetKey == null || isPrivateBudget(budgetKey)) {
            return false;
        }
        String channel = budgetKey.indexOf(':') < 0 ? budgetKey
                : budgetKey.substring(0, budgetKey.indexOf(':'));
        return !ChatChannel.FELLOWSHIP.getId().equals(channel)
                && (!ChatChannel.WHISPER.getId().equals(channel)
                        || whisperFloor() > 0);
    }

    static int floorOf(String budgetKey) {
        return isWhisperBudget(budgetKey) ? whisperFloor() : CHANNEL_FLOOR;
    }

    static int whisperFloor() {
        return Math.max(0, Math.min(perChannelCapacity(),
                LostTalesConfig.chatWhisperHistoryFloor));
    }

    private static void trim(String budgetKey) {
        Integer count = COUNT_BY_CHANNEL.get(budgetKey);
        if (count != null && count.intValue() > perChannelCapacity()) {
            dropOldest(budgetKey, false);
        }
        boolean privateLine = isPrivateBudget(budgetKey);
        while (privateCount > MAX_PRIVATE && dropOldest(null, true)) {
        }
        while (ENTRIES.size() > MAX_TOTAL && dropOldest(null, privateLine)) {
        }
    }

    private static boolean dropOldest(String budgetKey, boolean privateOnly) {
        Iterator<Map.Entry<Long, Entry>> oldest = ENTRIES.entrySet().iterator();
        while (oldest.hasNext()) {
            String key = budgetKeyOf(oldest.next().getValue());
            if ((budgetKey == null || budgetKey.equals(key))
                    && (!privateOnly || isPrivateBudget(key))
                    && (budgetKey != null || privateOnly || !atFloor(key))) {
                oldest.remove();
                count(key, -1);
                return true;
            }
        }
        return false;
    }

    private static boolean atFloor(String budgetKey) {
        if (!keepsFloor(budgetKey)) {
            return false;
        }
        if (isWhisperBudget(budgetKey) && whisperCount > MAX_WHISPER_KEPT) {
            return false;
        }
        Integer count = COUNT_BY_CHANNEL.get(budgetKey);
        return count == null || count.intValue() <= floorOf(budgetKey);
    }

    public static synchronized void clear() {
        ENTRIES.clear();
        COUNT_BY_CHANNEL.clear();
        privateCount = 0;
        whisperCount = 0;
    }

    static synchronized int size() {
        return ENTRIES.size();
    }

    static synchronized int privateSize() {
        return privateCount;
    }

    static final class Entry {
        final UUID authorId;
        final String author;
        final String excerpt;
        final Set<UUID> seenBy;
        final String channelId;
        final LostTalesChatMessagePacket forSender;
        final LostTalesChatMessagePacket forOthers;
        final Audience audience;
        final long timestampMillis;
        final ChatReactions reactions;
        final Set<UUID> quoteReaders;
        final Set<UUID> nearReaders;
        final Set<UUID> farReaders;

        Entry(UUID authorId, String author, String excerpt, Set<UUID> seenBy,
              String channelId, LostTalesChatMessagePacket forSender,
              LostTalesChatMessagePacket forOthers, Audience audience,
              long timestampMillis) {
            this(authorId, author, excerpt, seenBy, channelId, forSender,
                    forOthers, audience, timestampMillis, new ChatReactions(),
                    null);
        }

        Entry(UUID authorId, String author, String excerpt, Set<UUID> seenBy,
              String channelId, LostTalesChatMessagePacket forSender,
              LostTalesChatMessagePacket forOthers, Audience audience,
              long timestampMillis, ChatReactions reactions,
              Set<UUID> quoteReaders) {
            this(authorId, author, excerpt, seenBy, channelId, forSender,
                    forOthers, audience, timestampMillis, reactions,
                    quoteReaders, null, null);
        }

        Entry(UUID authorId, String author, String excerpt, Set<UUID> seenBy,
              String channelId, LostTalesChatMessagePacket forSender,
              LostTalesChatMessagePacket forOthers, Audience audience,
              long timestampMillis, ChatReactions reactions,
              Set<UUID> quoteReaders, Set<UUID> nearReaders,
              Set<UUID> farReaders) {
            this.nearReaders = nearReaders == null || nearReaders.isEmpty()
                    ? null : nearReaders;
            this.farReaders = farReaders == null || farReaders.isEmpty()
                    ? null : farReaders;
            this.quoteReaders = quoteReaders;
            this.reactions = reactions == null ? new ChatReactions() : reactions;
            this.authorId = authorId;
            this.author = author;
            this.excerpt = excerpt;
            this.seenBy = seenBy;
            this.channelId = channelId;
            this.forSender = forSender;
            this.forOthers = forOthers;
            this.audience = audience;
            this.timestampMillis = timestampMillis;
        }
    }
}
