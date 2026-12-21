package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatCodeNames;

public final class DiscordChannelLink {
    static final char ORDINAL_SEPARATOR = '#';

    private final ChatChannel channel;
    private final String factionScope;
    private final String discordChannelId;
    private final String webhookUrl;
    private final DiscordBridgeDirection direction;
    private final String language;
    private final String id;

    DiscordChannelLink(ChatChannel channel, String factionScope,
                          String discordChannelId, String webhookUrl,
                          DiscordBridgeDirection direction, String language) {
        this(channel, factionScope, discordChannelId, webhookUrl, direction,
                language, null);
    }

    private DiscordChannelLink(ChatChannel channel, String factionScope,
                                  String discordChannelId, String webhookUrl,
                                  DiscordBridgeDirection direction, String language,
                                  String id) {
        if (channel == null || direction == null) {
            throw new IllegalArgumentException("channel and direction are required");
        }
        this.channel = channel;
        this.factionScope = factionScope == null ? "" : factionScope.trim();
        this.discordChannelId = discordChannelId == null ? "" : discordChannelId.trim();
        this.webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
        this.direction = direction;
        this.language = language == null ? "" : language;
        this.id = id == null || id.length() == 0 ? key() : id;
    }

    public String id() {
        return this.id;
    }

    public ChatChannel getChannel() {
        return this.channel;
    }

    public String getFactionScope() {
        return this.factionScope;
    }

    public String getDiscordChannelId() {
        return this.discordChannelId;
    }

    public String getWebhookUrl() {
        return this.webhookUrl;
    }

    public DiscordBridgeDirection getDirection() {
        return this.direction;
    }

    public String getLanguage() {
        return this.language;
    }

    public String languageOr(String serverDefault) {
        return this.language.length() > 0 ? this.language
                : serverDefault == null ? "" : serverDefault;
    }

    public String key() {
        return keyOf(this.channel, this.factionScope);
    }

    public boolean sendsToDiscord() {
        return this.direction.sendsToDiscord() && this.webhookUrl.length() > 0;
    }

    public boolean readsFromDiscord() {
        return this.direction.readsFromDiscord() && this.discordChannelId.length() > 0;
    }

    DiscordChannelLink withDirection(DiscordBridgeDirection replacement) {
        return replacement == this.direction ? this : new DiscordChannelLink(
                this.channel, this.factionScope, this.discordChannelId,
                this.webhookUrl, replacement, this.language, this.id);
    }

    DiscordChannelLink withOrdinal(int ordinal) {
        String named = ordinal <= 1 ? key()
                : key() + ORDINAL_SEPARATOR + ordinal;
        return named.equals(this.id) ? this : new DiscordChannelLink(
                this.channel, this.factionScope, this.discordChannelId,
                this.webhookUrl, this.direction, this.language, named);
    }

    static String keyOf(ChatChannel channel, String factionScope) {
        return ChatCodeNames.of(channel, factionScope);
    }

    @Override
    public String toString() {
        return this.id + "=" + this.direction.name();
    }
}
