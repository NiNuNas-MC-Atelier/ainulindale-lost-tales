package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatCodeNames;
import com.ninuna.losttales.util.LostTalesLanguages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

// Each entry, as the link commands write it:
// ooc=BIDIRECTIONAL;channel=123456789012345678;webhook=https://discord.com/api/webhooks/...
// gondor=GAME_TO_DISCORD;channel=...;webhook=...;language=de_DE
// A Discord channel belongs to one game channel only. Private and nearby-only channels are refused.
public final class DiscordChannelLinks {
    public static final DiscordChannelLinks EMPTY =
            new DiscordChannelLinks(Collections.<DiscordChannelLink>emptyList());

    private static final char ENTRY_SEPARATOR = ';';
    private static final String CHANNEL_KEY = "channel";
    private static final String WEBHOOK_KEY = "webhook";
    private static final String LANGUAGE_KEY = "language";
    static final int MAX_SNOWFLAKE_DIGITS = 20;
    private static final Pattern DISCORD_WEBHOOK = Pattern.compile(
            "https://(?:(?:canary|ptb)\\.)?discord\\.com/api(?:/v\\d{1,2})?"
                    + "/webhooks/\\d{1," + MAX_SNOWFLAKE_DIGITS + "}/[A-Za-z0-9_-]{1,128}");

    public interface Warnings {
        void warn(String message);

        void refuse(String message);
    }

    private final List<DiscordChannelLink> channelLinks;
    private final Map<String, DiscordChannelLink> byId;
    private final Map<String, List<DiscordChannelLink>> byKey;
    private final List<DiscordChannelLink> reading;
    private final List<DiscordChannelLink> destinations;
    private final List<String> channels;

    private DiscordChannelLinks(List<DiscordChannelLink> parsed) {
        ArrayList<DiscordChannelLink> named =
                new ArrayList<DiscordChannelLink>(parsed.size());
        HashMap<String, Integer> ordinals = new HashMap<String, Integer>();
        for (DiscordChannelLink channelLink : parsed) {
            Integer seen = ordinals.get(channelLink.key());
            int ordinal = seen == null ? 1 : seen.intValue() + 1;
            ordinals.put(channelLink.key(), Integer.valueOf(ordinal));
            named.add(channelLink.withOrdinal(ordinal));
        }
        this.channelLinks = Collections.unmodifiableList(named);
        LinkedHashMap<String, DiscordChannelLink> ids =
                new LinkedHashMap<String, DiscordChannelLink>();
        LinkedHashMap<String, List<DiscordChannelLink>> keyed =
                new LinkedHashMap<String, List<DiscordChannelLink>>();
        ArrayList<DiscordChannelLink> reads = new ArrayList<DiscordChannelLink>();
        LinkedHashMap<String, DiscordChannelLink> posting =
                new LinkedHashMap<String, DiscordChannelLink>();
        LinkedHashSet<String> known = new LinkedHashSet<String>();
        for (DiscordChannelLink channelLink : this.channelLinks) {
            ids.put(channelLink.id(), channelLink);
            List<DiscordChannelLink> ofKey = keyed.get(channelLink.key());
            if (ofKey == null) {
                ofKey = new ArrayList<DiscordChannelLink>(2);
                keyed.put(channelLink.key(), ofKey);
            }
            ofKey.add(channelLink);
            if (channelLink.readsFromDiscord()) {
                reads.add(channelLink);
            }
            if (channelLink.sendsToDiscord()
                    && !posting.containsKey(channelLink.getWebhookUrl())) {
                posting.put(channelLink.getWebhookUrl(), channelLink);
            }
            if (channelLink.getDiscordChannelId().length() > 0
                    && (channelLink.readsFromDiscord() || channelLink.sendsToDiscord())) {
                known.add(channelLink.getDiscordChannelId());
            }
        }
        for (Map.Entry<String, List<DiscordChannelLink>> entry : keyed.entrySet()) {
            entry.setValue(Collections.unmodifiableList(entry.getValue()));
        }
        this.byId = Collections.unmodifiableMap(ids);
        this.byKey = Collections.unmodifiableMap(keyed);
        this.reading = Collections.unmodifiableList(reads);
        this.destinations = Collections.unmodifiableList(
                new ArrayList<DiscordChannelLink>(posting.values()));
        this.channels = Collections.unmodifiableList(new ArrayList<String>(known));
    }

    public static DiscordChannelLinks parse(String[] entries,
                                               boolean botTokenPresent,
                                               Warnings warnings) {
        ArrayList<DiscordChannelLink> parsed = new ArrayList<DiscordChannelLink>();
        if (entries == null) {
            return EMPTY;
        }
        for (int index = 0; index < entries.length; index++) {
            DiscordChannelLink channelLink = parseEntry(entries[index], index + 1,
                    warnings);
            if (channelLink != null) {
                parsed.add(channelLink);
            }
        }
        return validated(parsed, botTokenPresent, warnings);
    }

    // A bad entry is named by its position only. A token or webhook pasted in the wrong place would
    // otherwise reach the log.
    private static DiscordChannelLink parseEntry(String entry, int position,
                                                    Warnings warnings) {
        String text = entry == null ? "" : entry;
        int equals = text.indexOf('=');
        String[] parts = equals <= 0 ? new String[0]
                : text.substring(equals + 1).split(String.valueOf(ENTRY_SEPARATOR), -1);
        if ((parts.length != 3 && parts.length != 4)
                || !parts[1].startsWith(CHANNEL_KEY + "=")
                || !parts[2].startsWith(WEBHOOK_KEY + "=")
                || (parts.length == 4 && !parts[3].startsWith(LANGUAGE_KEY + "="))) {
            warn(warnings, "Discord link entry " + position + " is not in the form"
                    + " <channel>=<direction>;channel=<id>;webhook=<address>[;language=<code>]"
                    + " that the link commands write, ignored");
            return null;
        }
        String target = text.substring(0, equals);
        ChatCodeNames.Named named = ChatCodeNames.parse(target);
        if (named == null || !target.equals(
                DiscordChannelLink.keyOf(named.channel, named.scope))) {
            warn(warnings, "Discord link entry " + position
                    + " names an unknown channel, ignored");
            return null;
        }
        ChatChannel channel = named.channel;
        String scope = named.scope;
        if (!channel.isBridgeable()) {
            warn(warnings, "Discord link for the " + channel.getDisplayName()
                    + " channel refused: that channel is private and stays in the game");
            return null;
        }
        if (DiscordBridgePolicy.isHeardNearby(channel)) {
            warn(warnings, "Discord link for the " + channel.getDisplayName()
                    + " channel refused: that channel is only heard nearby and stays in the game");
            return null;
        }
        if (!DiscordBridgePolicy.isOpenToTheBridge(channel)) {
            warn(warnings, "Discord link for the " + channel.getDisplayName()
                    + " channel refused: its gate in channels.cfg lets nobody read it, so"
                    + " nothing would go across");
            return null;
        }
        DiscordBridgeDirection direction = linkedDirection(parts[0]);
        if (direction == null) {
            warn(warnings, "Discord link '" + target + "' has no direction (GAME_TO_DISCORD,"
                    + " DISCORD_TO_GAME or BIDIRECTIONAL), ignored");
            return null;
        }
        String discordChannel = parts[1].substring(CHANNEL_KEY.length() + 1);
        if (!isSnowflake(discordChannel)) {
            warn(warnings, "Discord link '" + target
                    + "' has a channel id that is not a Discord id, ignored");
            return null;
        }
        String webhook = parts[2].substring(WEBHOOK_KEY.length() + 1);
        if (!isDiscordWebhook(webhook)) {
            warn(warnings, "Discord link '" + target + "' has a webhook that is not a Discord"
                    + " webhook address, ignored");
            return null;
        }
        String language = parts.length == 4
                ? parts[3].substring(LANGUAGE_KEY.length() + 1) : "";
        if (language.length() > 0) {
            String shipped = LostTalesLanguages.find(language);
            if (shipped.length() == 0) {
                warn(warnings, "Discord link '" + target + "' names a language the mod has no"
                        + " lang file for, so it uses the server's default");
            }
            language = shipped;
        }
        return new DiscordChannelLink(channel, scope, discordChannel, webhook,
                direction, language);
    }

    private static DiscordBridgeDirection linkedDirection(String name) {
        for (DiscordBridgeDirection direction : DiscordBridgeDirection.values()) {
            if (direction != DiscordBridgeDirection.DISABLED
                    && direction.name().equals(name)) {
                return direction;
            }
        }
        return null;
    }

    private static DiscordChannelLinks validated(List<DiscordChannelLink> parsed,
                                                    boolean botTokenPresent,
                                                    Warnings warnings) {
        ArrayList<DiscordChannelLink> kept = new ArrayList<DiscordChannelLink>();
        Set<String> seen = new HashSet<String>();
        Map<String, String> owners = new HashMap<String, String>();
        Map<String, String> posters = new HashMap<String, String>();
        Map<String, Integer> ordinals = new HashMap<String, Integer>();
        for (int index = 0; index < parsed.size(); index++) {
            DiscordChannelLink channelLink = parsed.get(index);
            String key = channelLink.key();
            boolean webhookSeen = !seen.add(key + "\nwebhook\n" + channelLink.getWebhookUrl());
            boolean channelSeen = !seen.add(key + "\nchannel\n"
                    + channelLink.getDiscordChannelId());
            if (webhookSeen || channelSeen) {
                warn(warnings, "Discord link '" + key + "' lists a "
                        + (webhookSeen ? "webhook" : "Discord channel")
                        + " twice, the first one is kept");
                continue;
            }
            Integer count = ordinals.get(key);
            int ordinal = count == null ? 1 : count.intValue() + 1;
            ordinals.put(key, Integer.valueOf(ordinal));
            String id = channelLink.withOrdinal(ordinal).id();
            DiscordBridgeDirection direction = channelLink.getDirection();
            String poster = posters.get(channelLink.getWebhookUrl());
            if (poster != null && !poster.equals(key)) {
                refuse(warnings, "Discord link '" + id + "' uses the same webhook as '"
                        + posters.get(
                                channelLink.getWebhookUrl() + "\nid")
                        + "'. A Discord channel can only belong to one game channel, so posting"
                        + " is off for '" + id + "'");
                direction = direction.withoutSends();
            } else if (poster == null && direction.sendsToDiscord()) {
                posters.put(channelLink.getWebhookUrl(), key);
                posters.put(channelLink.getWebhookUrl() + "\nid", id);
            }
            if (direction.readsFromDiscord() && !botTokenPresent) {
                warn(warnings, "Discord link '" + id + "' needs the bot token to read, so"
                        + " reading is off");
                direction = direction.withoutReads();
            }
            String discordChannel = channelLink.getDiscordChannelId();
            if (direction.readsFromDiscord() || direction.sendsToDiscord()) {
                String owner = owners.get(discordChannel);
                if (owner != null && !owner.equals(key)) {
                    refuse(warnings, "Discord link '" + id + "' names Discord"
                            + " channel " + discordChannel + ", which '" + owner
                            + "' already uses. A Discord channel can only belong to one game"
                            + " channel, so '" + id + "' is off");
                    direction = DiscordBridgeDirection.DISABLED;
                } else {
                    owners.put(discordChannel, key);
                }
            }
            kept.add(channelLink.withDirection(direction));
        }
        return new DiscordChannelLinks(kept);
    }

    public String ownerOfChannel(String discordChannelId) {
        if (discordChannelId == null || discordChannelId.length() == 0) {
            return "";
        }
        for (DiscordChannelLink channelLink : this.channelLinks) {
            if ((channelLink.readsFromDiscord() || channelLink.sendsToDiscord())
                    && channelLink.getDiscordChannelId().equals(discordChannelId)) {
                return channelLink.key();
            }
        }
        return "";
    }

    public DiscordChannelLink linkOfChannel(String discordChannelId) {
        if (discordChannelId == null || discordChannelId.length() == 0) {
            return null;
        }
        for (DiscordChannelLink channelLink : this.channelLinks) {
            if ((channelLink.readsFromDiscord() || channelLink.sendsToDiscord())
                    && channelLink.getDiscordChannelId().equals(discordChannelId)) {
                return channelLink;
            }
        }
        return null;
    }

    public DiscordChannelLink posterOf(String webhookUrl) {
        if (webhookUrl == null || webhookUrl.length() == 0) {
            return null;
        }
        for (DiscordChannelLink channelLink : this.destinations) {
            if (channelLink.getWebhookUrl().equals(webhookUrl)) {
                return channelLink;
            }
        }
        return null;
    }

    static boolean isDiscordWebhook(String url) {
        return url != null && url.length() <= 256
                && DISCORD_WEBHOOK.matcher(url).matches();
    }

    static boolean isSnowflake(String value) {
        if (value == null || value.length() == 0
                || value.length() > MAX_SNOWFLAKE_DIGITS) {
            return false;
        }
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character < '0' || character > '9') {
                return false;
            }
        }
        return true;
    }

    private static void warn(Warnings warnings, String message) {
        if (warnings != null) {
            warnings.warn(message);
        }
    }

    private static void refuse(Warnings warnings, String message) {
        if (warnings != null) {
            warnings.refuse(message);
        }
    }

    public List<DiscordChannelLink> forGame(ChatChannel channel, String factionId) {
        String key = DiscordChannelLink.keyOf(channel, factionId);
        List<DiscordChannelLink> own = key == null ? null : this.byKey.get(key);
        return own == null ? Collections.<DiscordChannelLink>emptyList() : own;
    }

    public DiscordChannelLink byId(String id) {
        return id == null ? null : this.byId.get(id);
    }

    // Matched by Discord channel, since a link's id isn't stable across a reorder.
    public DiscordChannelLink readerOf(String discordChannelId) {
        if (discordChannelId == null || discordChannelId.length() == 0) {
            return null;
        }
        for (DiscordChannelLink channelLink : this.reading) {
            if (discordChannelId.equals(channelLink.getDiscordChannelId())) {
                return channelLink;
            }
        }
        return null;
    }

    public List<DiscordChannelLink> all() {
        return this.channelLinks;
    }

    public List<DiscordChannelLink> reading() {
        return this.reading;
    }

    public List<DiscordChannelLink> destinations() {
        return this.destinations;
    }

    public List<String> channels() {
        return this.channels;
    }

    public boolean readsAnything() {
        return !this.reading.isEmpty();
    }

    public boolean sendsAnything() {
        return !this.destinations.isEmpty();
    }

    public String describeForLog() {
        StringBuilder text = new StringBuilder();
        for (DiscordChannelLink channelLink : this.channelLinks) {
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append(channelLink.toString());
        }
        return text.length() == 0 ? "none" : text.toString();
    }
}
