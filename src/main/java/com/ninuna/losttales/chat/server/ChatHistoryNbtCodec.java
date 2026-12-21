package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.chat.ChatReplyReference;
import com.ninuna.losttales.chat.ChatReportReason;
import com.ninuna.losttales.chat.ChatMessageIds;
import com.ninuna.losttales.chat.ChatNamedPlayer;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.storage.NbtQuarantine;
import com.ninuna.losttales.storage.NbtTags;
import com.ninuna.losttales.util.LostTalesLog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

// Entries that can't be read are quarantined, never shown. An unknown version makes the store
// read-only.
public final class ChatHistoryNbtCodec {

    public static final int CURRENT_ROOT_DATA_VERSION = 1;
    public static final int CURRENT_ENTRY_DATA_VERSION = 7;
    public static final int MAX_ENTRIES = ChatHistory.MAX_KEPT;

    private static final String TAG_DATA_VERSION = "DataVersion";
    private static final String TAG_ENTRIES = "Entries";
    private static final String TAG_ENTRY_INDEX = "EntryIndex";

    private static final String TAG_MESSAGE_ID = "MessageId";
    private static final String TAG_AUTHOR_UUID = "Author";
    private static final String TAG_AUTHOR_NAME = "AuthorName";
    private static final String TAG_EXCERPT = "Excerpt";
    private static final String TAG_CHANNEL = "Channel";
    private static final String TAG_TIMESTAMP = "Timestamp";
    private static final String TAG_SEEN_BY = "SeenBy";
    private static final String TAG_FOR_SENDER = "ForSender";
    private static final String TAG_FOR_OTHERS = "ForOthers";
    private static final String TAG_AUDIENCE = "Audience";
    private static final String TAG_AUDIENCE_HAS_ACCOUNTS = "HasAccounts";
    private static final String TAG_AUDIENCE_ACCOUNTS = "Accounts";
    private static final String TAG_AUDIENCE_FELLOWSHIP = "Fellowship";
    private static final String TAG_AUDIENCE_FACTION = "Faction";
    private static final String TAG_AUDIENCE_GATED = "Gated";
    private static final String TAG_REACTIONS = "Reactions";
    private static final String TAG_QUOTE_READERS = "QuoteReaders";
    private static final String TAG_NEAR_READERS = "NearReaders";
    private static final String TAG_FAR_READERS = "FarReaders";
    private static final String TAG_REACTOR_UNSEEN = "Unseen";
    private static final String TAG_EVENT_STAFF_TEXT = "StaffText";
    private static final String TAG_REPORT_STAFF_AUTHOR = "StaffAuthor";
    private static final String TAG_REACTION_EMOJI = "Emoji";
    private static final String TAG_REACTION_REACTORS = "Reactors";
    private static final String TAG_REACTOR_ID = "Id";
    private static final String TAG_REACTOR_NAME = "Name";
    private static final String TAG_REACTOR_ORIGIN = "Origin";
    private static final String TAG_UUID_MOST = "Most";
    private static final String TAG_UUID_LEAST = "Least";
    private static final String TAG_CONSOLE_EVENTS = "ConsoleEvents";
    private static final String TAG_EVENT_ID = "Id";
    private static final String TAG_EVENT_TIMESTAMP = "Timestamp";
    private static final String TAG_EVENT_KIND = "Kind";
    private static final String TAG_EVENT_SEVERITY = "Severity";
    private static final String TAG_EVENT_ACTOR = "Actor";
    private static final String TAG_EVENT_ACTOR_ID = "ActorId";
    private static final String TAG_EVENT_TEXT = "Text";
    private static final String TAG_EVENT_CONTEXT = "Context";
    private static final String TAG_EVENT_REPORT = "Report";
    private static final String TAG_REPORT_REASON = "Reason";
    private static final String TAG_REPORT_NOTE = "Note";
    private static final String TAG_REPORT_MESSAGE = "MessageId";
    private static final String TAG_REPORT_AUTHOR = "Author";
    private static final String TAG_REPORT_AUTHOR_COLOR = "AuthorColor";
    private static final String TAG_REPORT_EXCERPT = "Excerpt";
    private static final String TAG_REPORT_LINK = "Link";
    static final int MAX_CONSOLE_EVENTS = ChatConsoleStream.MAX_EVENTS;

    static final int MAX_ACCOUNTS_PER_ENTRY = 4096;

    private ChatHistoryNbtCodec() {}

    public static void write(NBTTagCompound output,
                             Collection<ChatHistory.Entry> entries,
                             Collection<ChatConsoleEvent> consoleEvents,
                             Map<Long, ChatReactions> consoleReactions,
                             Collection<NBTTagCompound> quarantinedEntries) {
        output.setInteger(TAG_DATA_VERSION, CURRENT_ROOT_DATA_VERSION);
        List<ChatHistory.Entry> ordered = new ArrayList<ChatHistory.Entry>();
        if (entries != null) {
            for (ChatHistory.Entry entry : entries) {
                if (entry != null) {
                    ordered.add(entry);
                }
            }
        }
        Collections.sort(ordered, ENTRY_ORDER);
        NBTTagList list = new NBTTagList();
        List<NBTTagCompound> quarantine = new ArrayList<NBTTagCompound>();
        if (quarantinedEntries != null) {
            quarantine.addAll(quarantinedEntries);
        }
        for (ChatHistory.Entry entry : ordered) {
            list.appendTag(writeEntry(entry));
        }
        output.setTag(TAG_ENTRIES, list);
        output.setTag(TAG_CONSOLE_EVENTS, writeConsoleEvents(consoleEvents,
                consoleReactions));
        NbtQuarantine.write(output, quarantine);
    }

    private static NBTTagList writeConsoleEvents(
            Collection<ChatConsoleEvent> events,
            Map<Long, ChatReactions> reactions) {
        List<ChatConsoleEvent> ordered = new ArrayList<ChatConsoleEvent>();
        if (events != null) {
            for (ChatConsoleEvent event : events) {
                if (event != null) {
                    ordered.add(event);
                }
            }
        }
        Collections.sort(ordered, EVENT_ORDER);
        NBTTagList list = new NBTTagList();
        for (ChatConsoleEvent event : ordered) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setLong(TAG_EVENT_ID, event.getId());
            tag.setLong(TAG_EVENT_TIMESTAMP, event.getTimestampMillis());
            tag.setString(TAG_EVENT_KIND, event.getKind().name());
            tag.setString(TAG_EVENT_SEVERITY, event.getSeverity().name());
            tag.setString(TAG_EVENT_ACTOR, event.getActor());
            tag.setString(TAG_EVENT_TEXT, event.getText());
            tag.setString(TAG_EVENT_CONTEXT, event.getContext());
            if (event.getStaffText().length() > 0) {
                tag.setString(TAG_EVENT_STAFF_TEXT, event.getStaffText());
            }
            if (event.getActorIdentity() != null) {
                NbtTags.writeUuid(tag, TAG_EVENT_ACTOR_ID,
                        event.getActorIdentity().getPlayerId());
            }
            if (event.getReport() != null) {
                tag.setTag(TAG_EVENT_REPORT, writeReport(event.getReport()));
            }
            ChatReactions reacted = reactions == null ? null
                    : reactions.get(Long.valueOf(event.getId()));
            if (reacted != null && !reacted.isEmpty()) {
                tag.setTag(TAG_REACTIONS, writeReactions(reacted));
            }
            list.appendTag(tag);
        }
        return list;
    }

    private static ChatConsoleEvent readConsoleEvent(NBTTagCompound raw,
                                                     String[] failureReason) {
        if (!raw.hasKey(TAG_EVENT_ID, Constants.NBT.TAG_LONG)
                || !raw.hasKey(TAG_EVENT_TIMESTAMP, Constants.NBT.TAG_LONG)
                || !raw.hasKey(TAG_EVENT_KIND, Constants.NBT.TAG_STRING)
                || !raw.hasKey(TAG_EVENT_SEVERITY, Constants.NBT.TAG_STRING)
                || !raw.hasKey(TAG_EVENT_ACTOR, Constants.NBT.TAG_STRING)
                || !raw.hasKey(TAG_EVENT_TEXT, Constants.NBT.TAG_STRING)
                || !raw.hasKey(TAG_EVENT_CONTEXT, Constants.NBT.TAG_STRING)) {
            failureReason[0] = "missing_event_field";
            return null;
        }
        long id = raw.getLong(TAG_EVENT_ID);
        ChatConsoleEvent.Kind kind = kindOf(raw.getString(TAG_EVENT_KIND));
        ChatConsoleEvent.Severity severity =
                severityOf(raw.getString(TAG_EVENT_SEVERITY));
        String actor = raw.getString(TAG_EVENT_ACTOR);
        String text = raw.getString(TAG_EVENT_TEXT);
        String context = raw.getString(TAG_EVENT_CONTEXT);
        String staffText = raw.getString(TAG_EVENT_STAFF_TEXT);
        if (staffText.length() > ChatConsoleEvent.MAX_TEXT_LENGTH) {
            failureReason[0] = "invalid_event";
            return null;
        }
        if (id <= 0L || kind == null || severity == null
                || actor.length() > ChatConsoleEvent.MAX_ACTOR_LENGTH
                || text.trim().length() == 0
                || text.length() > ChatConsoleEvent.MAX_TEXT_LENGTH
                || context.length() > ChatConsoleEvent.MAX_CONTEXT_LENGTH
                || !ChatConsoleEvent.isContext(context)) {
            failureReason[0] = "invalid_event";
            return null;
        }
        UUID actorId = NbtTags.readUuid(raw, TAG_EVENT_ACTOR_ID);
        ChatNamedPlayer actorIdentity = actorId == null ? null
                : ChatNamedPlayer.account(actorId, actor);
        ChatConsoleEvent.Report report = null;
        if (raw.hasKey(TAG_EVENT_REPORT, Constants.NBT.TAG_COMPOUND)) {
            report = readReport(raw.getCompoundTag(TAG_EVENT_REPORT));
            if (report == null) {
                failureReason[0] = "invalid_report";
                return null;
            }
        }
        if ((kind == ChatConsoleEvent.Kind.REPORT) != (report != null)) {
            failureReason[0] = "invalid_report";
            return null;
        }
        return new ChatConsoleEvent(id, raw.getLong(TAG_EVENT_TIMESTAMP),
                kind, severity, actor, text, context, actorIdentity, report)
                .withStaffText(staffText);
    }

    private static NBTTagCompound writeReport(ChatConsoleEvent.Report report) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(TAG_REPORT_REASON, report.getReason().name());
        tag.setString(TAG_REPORT_NOTE, report.getNote());
        tag.setLong(TAG_REPORT_MESSAGE, report.getMessageId());
        tag.setString(TAG_REPORT_AUTHOR, report.getAuthor());
        tag.setInteger(TAG_REPORT_AUTHOR_COLOR, report.getAuthorColor());
        tag.setString(TAG_REPORT_EXCERPT, report.getExcerpt());
        tag.setString(TAG_REPORT_LINK, report.getLink());
        if (report.getStaffAuthor().length() > 0) {
            tag.setString(TAG_REPORT_STAFF_AUTHOR, report.getStaffAuthor());
        }
        return tag;
    }

    private static ChatConsoleEvent.Report readReport(NBTTagCompound raw) {
        ChatReportReason reason = null;
        for (ChatReportReason known : ChatReportReason.values()) {
            if (known.name().equals(raw.getString(TAG_REPORT_REASON))) {
                reason = known;
            }
        }
        String note = raw.getString(TAG_REPORT_NOTE);
        String author = raw.getString(TAG_REPORT_AUTHOR);
        String excerpt = raw.getString(TAG_REPORT_EXCERPT);
        String link = raw.getString(TAG_REPORT_LINK);
        String staffAuthor = raw.getString(TAG_REPORT_STAFF_AUTHOR);
        if (reason == null || !raw.hasKey(TAG_REPORT_MESSAGE, Constants.NBT.TAG_LONG)
                || note.length() > ChatConsoleEvent.Report.MAX_NOTE_LENGTH
                || author.length() > ChatConsoleEvent.Report.MAX_AUTHOR_LENGTH
                || staffAuthor.length() > ChatConsoleEvent.Report.MAX_AUTHOR_LENGTH
                || excerpt.length() > ChatReplyReference.MAX_EXCERPT_CHARACTERS
                || link.length() > ChatConsoleEvent.Report.MAX_LINK_LENGTH) {
            return null;
        }
        try {
            return new ChatConsoleEvent.Report(reason, note,
                    raw.getLong(TAG_REPORT_MESSAGE), author,
                    raw.getInteger(TAG_REPORT_AUTHOR_COLOR), excerpt, link)
                    .withStaffAuthor(staffAuthor);
        } catch (IllegalArgumentException unfit) {
            return null;
        }
    }

    private static ChatConsoleEvent.Kind kindOf(String name) {
        for (ChatConsoleEvent.Kind kind : ChatConsoleEvent.Kind.values()) {
            if (kind.name().equals(name)) {
                return kind;
            }
        }
        return null;
    }

    private static ChatConsoleEvent.Severity severityOf(String name) {
        for (ChatConsoleEvent.Severity severity
                : ChatConsoleEvent.Severity.values()) {
            if (severity.name().equals(name)) {
                return severity;
            }
        }
        return null;
    }

    public static ReadResult read(NBTTagCompound source) {
        NBTTagCompound safeSource = source == null ? new NBTTagCompound() : source;
        if (!safeSource.hasKey(TAG_DATA_VERSION, Constants.NBT.TAG_INT)) {
            LostTalesLog.warning("Chat history data has no version, so it stays read-only");
            return ReadResult.unsupported(safeSource, -1);
        }
        int version = safeSource.getInteger(TAG_DATA_VERSION);
        if (version != CURRENT_ROOT_DATA_VERSION) {
            LostTalesLog.warning("Chat history data uses unsupported version %d, so it stays"
                    + " read-only",
                    Integer.valueOf(version));
            return ReadResult.unsupported(safeSource, version);
        }
        if (!safeSource.hasKey(TAG_ENTRIES, Constants.NBT.TAG_LIST)
                || !safeSource.hasKey(TAG_CONSOLE_EVENTS, Constants.NBT.TAG_LIST)) {
            LostTalesLog.warning("Chat history data has no lines or Server Log, so it stays"
                    + " read-only");
            return ReadResult.unsupported(safeSource, -1);
        }
        boolean repaired = false;
        NbtQuarantine.Read quarantine = NbtQuarantine.read(safeSource);
        if (!quarantine.isSupported()) {
            return ReadResult.unsupported(safeSource, quarantine.getUnsupportedVersion());
        }
        List<NBTTagCompound> quarantinedEntries =
                new ArrayList<NBTTagCompound>(quarantine.getEntries());
        List<ChatHistory.Entry> entries = new ArrayList<ChatHistory.Entry>();
        Set<Long> seenIds = new HashSet<Long>();
        NBTTagList list = safeSource.getTagList(TAG_ENTRIES,
                Constants.NBT.TAG_COMPOUND);
        for (int index = 0; index < list.tagCount(); index++) {
            NBTTagCompound raw = list.getCompoundTagAt(index);
            EntryReadResult result = readEntry(raw);
            if (result.unsupportedVersion != Integer.MIN_VALUE) {
                return ReadResult.unsupported(safeSource, result.unsupportedVersion);
            }
            if (result.entry == null) {
                quarantinedEntries.add(NbtQuarantine.entry(
                        result.failureReason, TAG_ENTRY_INDEX, index, raw));
                repaired = true;
                continue;
            }
            Long id = Long.valueOf(result.entry.forOthers.getMessageId());
            if (!seenIds.add(id)) {
                quarantinedEntries.add(NbtQuarantine.entry(
                        "duplicate_message", TAG_ENTRY_INDEX, index, raw));
                repaired = true;
            } else if (entries.size() >= MAX_ENTRIES) {
                quarantinedEntries.add(NbtQuarantine.entry(
                        "over_capacity", TAG_ENTRY_INDEX, index, raw));
                repaired = true;
            } else {
                entries.add(result.entry);
                repaired |= result.repaired;
            }
        }
        Collections.sort(entries, ENTRY_ORDER);
        List<ChatConsoleEvent> events = new ArrayList<ChatConsoleEvent>();
        Map<Long, ChatReactions> eventReactions = new HashMap<Long, ChatReactions>();
        Set<Long> seenEventIds = new HashSet<Long>();
        NBTTagList eventList = safeSource.getTagList(TAG_CONSOLE_EVENTS,
                Constants.NBT.TAG_COMPOUND);
        for (int index = 0; index < eventList.tagCount(); index++) {
            NBTTagCompound raw = eventList.getCompoundTagAt(index);
            String[] failureReason = new String[1];
            ChatConsoleEvent event = readConsoleEvent(raw, failureReason);
            ChatReactions reactions = event == null ? null
                    : readReactions(raw);
            if (event == null || reactions == null) {
                quarantinedEntries.add(NbtQuarantine.entry(
                        event == null ? failureReason[0] : "invalid_reactions", TAG_ENTRY_INDEX,
                        index, raw));
                repaired = true;
            } else if (!seenEventIds.add(Long.valueOf(event.getId()))) {
                quarantinedEntries.add(NbtQuarantine.entry(
                        "duplicate_event", TAG_ENTRY_INDEX, index, raw));
                repaired = true;
            } else if (events.size() >= MAX_CONSOLE_EVENTS) {
                quarantinedEntries.add(NbtQuarantine.entry(
                        "over_capacity", TAG_ENTRY_INDEX, index, raw));
                repaired = true;
            } else {
                events.add(event);
                if (!reactions.isEmpty()) {
                    eventReactions.put(Long.valueOf(event.getId()), reactions);
                }
            }
        }
        Collections.sort(events, EVENT_ORDER);
        return ReadResult.success(entries, events, eventReactions, repaired,
                quarantinedEntries);
    }

    static NBTTagCompound writeEntry(ChatHistory.Entry entry) {
        NBTTagCompound tag = new NBTTagCompound();
        boolean reacted = entry.reactions != null && !entry.reactions.isEmpty();
        tag.setInteger(TAG_DATA_VERSION, CURRENT_ENTRY_DATA_VERSION);
        tag.setLong(TAG_MESSAGE_ID, entry.forOthers.getMessageId());
        if (entry.authorId != null) {
            NbtTags.writeUuid(tag, TAG_AUTHOR_UUID, entry.authorId);
        }
        tag.setString(TAG_AUTHOR_NAME, entry.author == null ? "" : entry.author);
        tag.setString(TAG_EXCERPT, entry.excerpt == null ? "" : entry.excerpt);
        tag.setString(TAG_CHANNEL, entry.channelId == null ? "" : entry.channelId);
        tag.setLong(TAG_TIMESTAMP, entry.timestampMillis);
        tag.setTag(TAG_SEEN_BY, writeUuids(entry.seenBy));
        tag.setTag(TAG_FOR_OTHERS, ChatLineNbtCodec.write(entry.forOthers));
        if (entry.forSender != null && entry.forSender != entry.forOthers) {
            tag.setTag(TAG_FOR_SENDER, ChatLineNbtCodec.write(entry.forSender));
        }
        NBTTagCompound audience = new NBTTagCompound();
        Set<UUID> accounts = entry.audience.accounts();
        audience.setBoolean(TAG_AUDIENCE_HAS_ACCOUNTS, accounts != null);
        if (accounts != null) {
            audience.setTag(TAG_AUDIENCE_ACCOUNTS, writeUuids(accounts));
        }
        if (entry.audience.fellowshipId() != null) {
            NbtTags.writeUuid(audience, TAG_AUDIENCE_FELLOWSHIP, entry.audience.fellowshipId());
        }
        audience.setString(TAG_AUDIENCE_FACTION, entry.audience.factionId() == null
                ? "" : entry.audience.factionId());
        audience.setBoolean(TAG_AUDIENCE_GATED, entry.audience.isGated());
        tag.setTag(TAG_AUDIENCE, audience);
        if (reacted) {
            tag.setTag(TAG_REACTIONS, writeReactions(entry.reactions));
        }
        if (entry.quoteReaders != null) {
            tag.setTag(TAG_QUOTE_READERS, writeUuids(entry.quoteReaders));
        }
        if (entry.nearReaders != null) {
            tag.setTag(TAG_NEAR_READERS, writeUuids(entry.nearReaders));
        }
        if (entry.farReaders != null) {
            tag.setTag(TAG_FAR_READERS, writeUuids(entry.farReaders));
        }
        return tag;
    }

    private static NBTTagList writeReactions(ChatReactions reactions) {
        NBTTagList kinds = new NBTTagList();
        for (Map.Entry<String, Map<UUID, String>> kind
                : reactions.snapshot().entrySet()) {
            NBTTagCompound kindTag = new NBTTagCompound();
            kindTag.setString(TAG_REACTION_EMOJI, kind.getKey());
            NBTTagList reactors = new NBTTagList();
            for (Map.Entry<UUID, String> reactor : kind.getValue().entrySet()) {
                NBTTagCompound reactorTag = new NBTTagCompound();
                NbtTags.writeUuid(reactorTag, TAG_REACTOR_ID, reactor.getKey());
                reactorTag.setString(TAG_REACTOR_NAME, reactor.getValue());
                String origin = reactions.originOf(kind.getKey(),
                        reactor.getKey());
                if (origin.length() > 0) {
                    reactorTag.setString(TAG_REACTOR_ORIGIN, origin);
                }
                if (reactions.isUnseen(kind.getKey(), reactor.getKey())) {
                    reactorTag.setBoolean(TAG_REACTOR_UNSEEN, true);
                }
                reactors.appendTag(reactorTag);
            }
            kindTag.setTag(TAG_REACTION_REACTORS, reactors);
            kinds.appendTag(kindTag);
        }
        return kinds;
    }

    private static ChatReactions readReactions(NBTTagCompound raw) {
        ChatReactions reactions = new ChatReactions();
        if (!raw.hasKey(TAG_REACTIONS)) {
            return reactions;
        }
        if (!raw.hasKey(TAG_REACTIONS, Constants.NBT.TAG_LIST)) {
            return null;
        }
        NBTTagList kinds = raw.getTagList(TAG_REACTIONS, Constants.NBT.TAG_COMPOUND);
        if (kinds.tagCount() > ChatReactions.MAX_KINDS) {
            return null;
        }
        for (int kindIndex = 0; kindIndex < kinds.tagCount(); kindIndex++) {
            NBTTagCompound kind = kinds.getCompoundTagAt(kindIndex);
            String emoji = kind.getString(TAG_REACTION_EMOJI);
            if (!kind.hasKey(TAG_REACTION_REACTORS, Constants.NBT.TAG_LIST)) {
                return null;
            }
            NBTTagList reactors = kind.getTagList(TAG_REACTION_REACTORS,
                    Constants.NBT.TAG_COMPOUND);
            if (reactors.tagCount() == 0) {
                return null;
            }
            for (int index = 0; index < reactors.tagCount(); index++) {
                NBTTagCompound reactor = reactors.getCompoundTagAt(index);
                UUID id = reactor.hasKey(TAG_REACTOR_ID + TAG_UUID_MOST)
                        ? NbtTags.readUuid(reactor, TAG_REACTOR_ID) : null;
                String origin = reactor.getString(TAG_REACTOR_ORIGIN);
                if (id == null || (origin.length() > 0
                        && !(isDiscordChannelId(origin)
                                && LostTalesChatMessagePacket.isDiscordSender(id)))
                        || !reactions.restore(emoji, id,
                                reactor.getString(TAG_REACTOR_NAME), origin)
                        || (reactor.getBoolean(TAG_REACTOR_UNSEEN)
                                && (origin.length() > 0
                                        || !reactions.restoreUnseen(emoji, id)))) {
                    return null;
                }
            }
        }
        return reactions;
    }

    private static boolean isDiscordChannelId(String value) {
        if (value.length() == 0 || value.length() > 20) {
            return false;
        }
        for (int index = 0; index < value.length(); index++) {
            char each = value.charAt(index);
            if (each < '0' || each > '9') {
                return false;
            }
        }
        return true;
    }

    private static EntryReadResult readEntry(NBTTagCompound raw) {
        if (raw == null) {
            return EntryReadResult.failure("missing_entry");
        }
        int version = raw.hasKey(TAG_DATA_VERSION, Constants.NBT.TAG_INT)
                ? raw.getInteger(TAG_DATA_VERSION) : 0;
        if (version != CURRENT_ENTRY_DATA_VERSION) {
            return EntryReadResult.unsupported(version);
        }
        if (!raw.hasKey(TAG_MESSAGE_ID, Constants.NBT.TAG_LONG)
                || !ChatMessageIds.isServerId(raw.getLong(TAG_MESSAGE_ID))) {
            return EntryReadResult.failure("invalid_message_id");
        }
        long messageId = raw.getLong(TAG_MESSAGE_ID);
        String author = raw.getString(TAG_AUTHOR_NAME);
        if (author == null || author.trim().length() == 0) {
            return EntryReadResult.failure("missing_author");
        }
        String channelId = raw.getString(TAG_CHANNEL);
        if (channelId == null || channelId.length() == 0) {
            return EntryReadResult.failure("missing_channel");
        }
        if (!raw.hasKey(TAG_TIMESTAMP, Constants.NBT.TAG_LONG)
                || raw.getLong(TAG_TIMESTAMP) <= 0L) {
            return EntryReadResult.failure("invalid_timestamp");
        }
        if (!raw.hasKey(TAG_FOR_OTHERS, Constants.NBT.TAG_COMPOUND)) {
            return EntryReadResult.failure("missing_line");
        }
        LostTalesChatMessagePacket forOthers = ChatLineNbtCodec.read(
                raw.getCompoundTag(TAG_FOR_OTHERS));
        if (forOthers == null || forOthers.getChannel() == null
                || forOthers.getMessageId() != messageId
                || !channelId.equals(forOthers.getChannel().getId())) {
            return EntryReadResult.failure("invalid_line");
        }
        LostTalesChatMessagePacket forSender = forOthers;
        if (raw.hasKey(TAG_FOR_SENDER)) {
            forSender = raw.hasKey(TAG_FOR_SENDER, Constants.NBT.TAG_COMPOUND)
                    ? ChatLineNbtCodec.read(raw.getCompoundTag(TAG_FOR_SENDER)) : null;
            if (forSender == null || forSender.getChannel() == null
                    || forSender.getMessageId() != messageId
                    || !channelId.equals(forSender.getChannel().getId())) {
                return EntryReadResult.failure("invalid_sender_line");
            }
        }
        List<UUID> seenBy = readUuids(raw, TAG_SEEN_BY);
        if (seenBy == null) {
            return EntryReadResult.failure("invalid_recipients");
        }
        if (!raw.hasKey(TAG_AUDIENCE, Constants.NBT.TAG_COMPOUND)) {
            return EntryReadResult.failure("missing_audience");
        }
        NBTTagCompound audienceTag = raw.getCompoundTag(TAG_AUDIENCE);
        if (!audienceTag.hasKey(TAG_AUDIENCE_HAS_ACCOUNTS, Constants.NBT.TAG_BYTE)
                || !audienceTag.hasKey(TAG_AUDIENCE_GATED, Constants.NBT.TAG_BYTE)) {
            return EntryReadResult.failure("invalid_audience");
        }
        List<UUID> accounts = null;
        if (audienceTag.getBoolean(TAG_AUDIENCE_HAS_ACCOUNTS)) {
            accounts = readUuids(audienceTag, TAG_AUDIENCE_ACCOUNTS);
            if (accounts == null) {
                return EntryReadResult.failure("invalid_audience");
            }
        }
        UUID fellowshipId = null;
        if (audienceTag.hasKey(TAG_AUDIENCE_FELLOWSHIP + TAG_UUID_MOST)) {
            fellowshipId = NbtTags.readUuid(audienceTag, TAG_AUDIENCE_FELLOWSHIP);
            if (fellowshipId == null) {
                return EntryReadResult.failure("invalid_audience");
            }
        }
        ChatHistory.Audience audience = ChatHistory.Audience.restore(accounts,
                fellowshipId, audienceTag.getString(TAG_AUDIENCE_FACTION),
                audienceTag.getBoolean(TAG_AUDIENCE_GATED));
        UUID authorId = raw.hasKey(TAG_AUTHOR_UUID + TAG_UUID_MOST)
                ? NbtTags.readUuid(raw, TAG_AUTHOR_UUID) : null;
        ChatReactions reactions = readReactions(raw);
        if (reactions == null) {
            return EntryReadResult.failure("invalid_reactions");
        }
        Set<UUID> quoteReaders = null;
        if (raw.hasKey(TAG_QUOTE_READERS)) {
            List<UUID> readers = readUuids(raw, TAG_QUOTE_READERS);
            if (readers == null) {
                return EntryReadResult.failure("invalid_quote_readers");
            }
            quoteReaders = Collections.unmodifiableSet(new HashSet<UUID>(readers));
        }
        Set<UUID> nearReaders = null;
        Set<UUID> farReaders = null;
        if (raw.hasKey(TAG_NEAR_READERS) || raw.hasKey(TAG_FAR_READERS)) {
            List<UUID> near = raw.hasKey(TAG_NEAR_READERS)
                    ? readUuids(raw, TAG_NEAR_READERS) : Collections.<UUID>emptyList();
            List<UUID> far = raw.hasKey(TAG_FAR_READERS)
                    ? readUuids(raw, TAG_FAR_READERS) : Collections.<UUID>emptyList();
            if (near == null || far == null
                    || !ChatSpeechRange.appliesTo(forOthers.getChannel())) {
                return EntryReadResult.failure("invalid_distance_readers");
            }
            nearReaders = Collections.unmodifiableSet(new HashSet<UUID>(near));
            farReaders = Collections.unmodifiableSet(new HashSet<UUID>(far));
        }
        return EntryReadResult.success(new ChatHistory.Entry(authorId,
                author.trim(), raw.getString(TAG_EXCERPT), new HashSet<UUID>(seenBy),
                channelId, forSender, forOthers, audience,
                raw.getLong(TAG_TIMESTAMP), reactions, quoteReaders,
                nearReaders, farReaders),
                reactions.renamedOnRestore());
    }

    private static NBTTagList writeUuids(Collection<UUID> ids) {
        NBTTagList list = new NBTTagList();
        if (ids != null) {
            for (UUID id : ids) {
                if (id != null) {
                    NBTTagCompound tag = new NBTTagCompound();
                    tag.setLong(TAG_UUID_MOST, id.getMostSignificantBits());
                    tag.setLong(TAG_UUID_LEAST, id.getLeastSignificantBits());
                    list.appendTag(tag);
                }
            }
        }
        return list;
    }

    private static List<UUID> readUuids(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key)) {
            return Collections.emptyList();
        }
        if (!tag.hasKey(key, Constants.NBT.TAG_LIST)) {
            return null;
        }
        NBTTagList list = tag.getTagList(key, Constants.NBT.TAG_COMPOUND);
        if (list.tagCount() > MAX_ACCOUNTS_PER_ENTRY) {
            return null;
        }
        List<UUID> ids = new ArrayList<UUID>(list.tagCount());
        for (int index = 0; index < list.tagCount(); index++) {
            NBTTagCompound entry = list.getCompoundTagAt(index);
            if (!entry.hasKey(TAG_UUID_MOST, Constants.NBT.TAG_LONG)
                    || !entry.hasKey(TAG_UUID_LEAST, Constants.NBT.TAG_LONG)) {
                return null;
            }
            ids.add(new UUID(entry.getLong(TAG_UUID_MOST),
                    entry.getLong(TAG_UUID_LEAST)));
        }
        return ids;
    }

    private static final Comparator<ChatHistory.Entry> ENTRY_ORDER =
            new Comparator<ChatHistory.Entry>() {
                @Override
                public int compare(ChatHistory.Entry left, ChatHistory.Entry right) {
                    long a = left.forOthers.getMessageId();
                    long b = right.forOthers.getMessageId();
                    return a < b ? -1 : a == b ? 0 : 1;
                }
            };

    private static final Comparator<ChatConsoleEvent> EVENT_ORDER =
            new Comparator<ChatConsoleEvent>() {
                @Override
                public int compare(ChatConsoleEvent left, ChatConsoleEvent right) {
                    long a = left.getId();
                    long b = right.getId();
                    return a < b ? -1 : a == b ? 0 : 1;
                }
            };

    private static final class EntryReadResult {
        final ChatHistory.Entry entry;
        final String failureReason;
        final int unsupportedVersion;
        final boolean repaired;

        private EntryReadResult(ChatHistory.Entry entry, String failureReason,
                                int unsupportedVersion, boolean repaired) {
            this.entry = entry;
            this.failureReason = failureReason;
            this.unsupportedVersion = unsupportedVersion;
            this.repaired = repaired;
        }

        static EntryReadResult success(ChatHistory.Entry entry,
                                       boolean repaired) {
            return new EntryReadResult(entry, null, Integer.MIN_VALUE, repaired);
        }

        static EntryReadResult failure(String reason) {
            return new EntryReadResult(null, reason, Integer.MIN_VALUE, false);
        }

        static EntryReadResult unsupported(int version) {
            return new EntryReadResult(null, null, version, false);
        }
    }

    public static final class ReadResult {
        private final List<ChatHistory.Entry> entries;
        private final List<ChatConsoleEvent> consoleEvents;
        private final Map<Long, ChatReactions> consoleReactions;
        private final boolean repaired;
        private final List<NBTTagCompound> quarantineEntries;
        private final boolean readOnly;
        private final int unsupportedVersion;
        private final NBTTagCompound originalData;

        private ReadResult(List<ChatHistory.Entry> entries,
                           List<ChatConsoleEvent> consoleEvents,
                           Map<Long, ChatReactions> consoleReactions,
                           boolean repaired,
                           List<NBTTagCompound> quarantineEntries,
                           boolean readOnly, int unsupportedVersion,
                           NBTTagCompound originalData) {
            this.entries = Collections.unmodifiableList(
                    new ArrayList<ChatHistory.Entry>(entries));
            this.consoleEvents = Collections.unmodifiableList(
                    new ArrayList<ChatConsoleEvent>(consoleEvents));
            this.consoleReactions = Collections.unmodifiableMap(
                    new HashMap<Long, ChatReactions>(consoleReactions));
            this.repaired = repaired;
            this.quarantineEntries = Collections.unmodifiableList(
                    new ArrayList<NBTTagCompound>(quarantineEntries));
            this.readOnly = readOnly;
            this.unsupportedVersion = unsupportedVersion;
            this.originalData = originalData;
        }

        private static ReadResult success(List<ChatHistory.Entry> entries,
                                          List<ChatConsoleEvent> consoleEvents,
                                          Map<Long, ChatReactions> consoleReactions,
                                          boolean repaired,
                                          List<NBTTagCompound> quarantine) {
            return new ReadResult(entries, consoleEvents, consoleReactions,
                    repaired, quarantine, false, -1, null);
        }

        private static ReadResult unsupported(NBTTagCompound original, int version) {
            return new ReadResult(Collections.<ChatHistory.Entry>emptyList(),
                    Collections.<ChatConsoleEvent>emptyList(),
                    Collections.<Long, ChatReactions>emptyMap(), false,
                    Collections.<NBTTagCompound>emptyList(), true, version,
                    (NBTTagCompound)original.copy());
        }

        public List<ChatHistory.Entry> getEntries() {
            return this.entries;
        }

        public Map<Long, ChatReactions> getConsoleReactions() {
            return this.consoleReactions;
        }

        public List<ChatConsoleEvent> getConsoleEvents() {
            return this.consoleEvents;
        }

        public boolean wasRepaired() {
            return this.repaired;
        }

        public List<NBTTagCompound> getQuarantineEntriesCopy() {
            List<NBTTagCompound> copy = new ArrayList<NBTTagCompound>();
            for (NBTTagCompound entry : this.quarantineEntries) {
                copy.add((NBTTagCompound)entry.copy());
            }
            return copy;
        }

        public boolean isReadOnly() {
            return this.readOnly;
        }

        public int getUnsupportedVersion() {
            return this.unsupportedVersion;
        }

        public NBTTagCompound getOriginalDataCopy() {
            return this.originalData == null ? null
                    : (NBTTagCompound)this.originalData.copy();
        }
    }
}
