package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelSuggester;
import com.ninuna.losttales.chat.ChatMessageIds;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Links are matched by game and Discord channel, never by id. An id moves when the config is
// reordered.
final class DiscordCopyLiveness {
    static final String CHANNEL_PREFIX = DiscordMessageLinkNbtCodec.CHANNEL_PREFIX;

    enum Crossing { TO_DISCORD, FROM_DISCORD }

    interface Webhooks {
        String channelOf(String webhookUrl);

        boolean refused(String webhookUrl);
    }

    interface Places {
        ChatChannel channelOf(long messageId);

        String factionScopeOf(long messageId);
    }

    static final Webhooks NO_WEBHOOKS = new Webhooks() {
        @Override
        public String channelOf(String webhookUrl) {
            return "";
        }

        @Override
        public boolean refused(String webhookUrl) {
            return false;
        }
    };

    private DiscordCopyLiveness() {}

    static boolean isLive(DiscordChannelLinks channelLinks, ChatChannel channel,
                          String factionScope, String discordChannelId,
                          String webhookUrl, Crossing crossing,
                          Webhooks webhooks) {
        if (channelLinks == null || channel == null || crossing == null
                || !DiscordBridgePolicy.isOpenToTheBridge(channel)) {
            return false;
        }
        String copyChannel = discordChannelId == null ? "" : discordChannelId;
        String copyWebhook = webhookUrl == null ? "" : webhookUrl;
        Webhooks known = webhooks == null ? NO_WEBHOOKS : webhooks;
        for (DiscordChannelLink channelLink : channelLinks.forGame(channel,
                factionScope)) {
            if (crossing == Crossing.FROM_DISCORD) {
                if (channelLink.readsFromDiscord() && copyChannel.length() > 0
                        && copyChannel.equals(channelLink.getDiscordChannelId())) {
                    return true;
                }
            } else if (postsInto(channelLink, copyChannel, copyWebhook, known)) {
                return true;
            }
        }
        return false;
    }

    static boolean isLive(DiscordChannelLinks channelLinks, ChatChannel channel,
                          String factionScope, DiscordMessageLinks.Copy copy,
                          Crossing crossing, Webhooks webhooks) {
        return copy != null && isLive(channelLinks, channel, factionScope,
                channelIdOf(copy.destination), copy.webhookUrl, crossing,
                webhooks);
    }

    static List<DiscordMessageLinks.Copy> liveCopies(DiscordMessageLinks links,
                                                     DiscordChannelLinks channelLinks,
                                                     long messageId,
                                                     ChatChannel channel,
                                                     String factionScope,
                                                     Crossing crossing,
                                                     Webhooks webhooks) {
        if (links == null || channel == null) {
            return Collections.emptyList();
        }
        List<DiscordMessageLinks.Copy> live = new ArrayList<DiscordMessageLinks.Copy>(2);
        for (DiscordMessageLinks.Copy copy : links.copiesOf(messageId)) {
            if (isLive(channelLinks, channel, factionScope, copy, crossing,
                    webhooks)) {
                live.add(copy);
            }
        }
        return live;
    }

    static long inboundTarget(DiscordMessageLinks links,
                              DiscordChannelLinks channelLinks, Places places,
                              String discordId, String discordChannelId) {
        if (links == null || places == null) {
            return ChatMessageIds.NONE;
        }
        long target = links.messageIdOf(discordId);
        if (target == ChatMessageIds.NONE) {
            return ChatMessageIds.NONE;
        }
        return isLive(channelLinks, places.channelOf(target),
                places.factionScopeOf(target), discordChannelId, "",
                Crossing.FROM_DISCORD, NO_WEBHOOKS)
                ? target : ChatMessageIds.NONE;
    }

    static long quotedBy(DiscordMessageLinks links, DiscordChannelLinks channelLinks,
                         Places places, String referencedDiscordId,
                         String discordChannelId) {
        long target = inboundTarget(links, channelLinks, places, referencedDiscordId,
                discordChannelId);
        return target != ChatMessageIds.NONE
                && links.hasCopyIn(target, CHANNEL_PREFIX + discordChannelId)
                ? target : ChatMessageIds.NONE;
    }

    static String gameLink(DiscordMessageLinks links, DiscordChannelLinks channelLinks,
                           Places places, String discordChannelId,
                           String discordMessageId) {
        long target = inboundTarget(links, channelLinks, places, discordMessageId,
                discordChannelId);
        if (!ChatMessageIds.isServerId(target) || !discordMessageId.equals(
                links.discordIdOf(target, CHANNEL_PREFIX + discordChannelId))) {
            return "";
        }
        String link = ChatChannelSuggester.messageLink(places.channelOf(target),
                places.factionScopeOf(target), target);
        return link == null ? "" : link;
    }

    static DiscordMessageLinks.Copy jumpTarget(DiscordMessageLinks links,
                                               DiscordChannelLinks channelLinks,
                                               Places places, long messageId,
                                               String ownDestination,
                                               Webhooks webhooks) {
        if (places == null) {
            return null;
        }
        List<DiscordMessageLinks.Copy> live = liveCopies(links, channelLinks, messageId,
                places.channelOf(messageId), places.factionScopeOf(messageId),
                Crossing.TO_DISCORD, webhooks);
        if (live.isEmpty()) {
            return null;
        }
        for (DiscordMessageLinks.Copy copy : live) {
            if (copy.destination.equals(ownDestination)) {
                return copy;
            }
        }
        return live.get(0);
    }

    static String correctionWebhook(DiscordChannelLinks channelLinks,
                                    ChatChannel channel, String factionScope,
                                    DiscordMessageLinks.Copy copy,
                                    Webhooks webhooks) {
        if (channelLinks == null || channel == null || copy == null
                || (copy.channelLinkId.length() == 0 && copy.webhookUrl.length() == 0)
                || !DiscordBridgePolicy.isOpenToTheBridge(channel)) {
            return "";
        }
        String copyChannel = channelIdOf(copy.destination);
        Webhooks known = webhooks == null ? NO_WEBHOOKS : webhooks;
        for (DiscordChannelLink channelLink : channelLinks.forGame(channel,
                factionScope)) {
            if (!postsInto(channelLink, copyChannel, copy.webhookUrl, known)) {
                continue;
            }
            String webhook = channelLink.getWebhookUrl();
            boolean made = copy.webhookUrl.length() > 0
                    ? copy.webhookUrl.equals(webhook)
                    : copyChannel.length() > 0
                            && copyChannel.equals(known.channelOf(webhook));
            if (made) {
                return webhook;
            }
        }
        return "";
    }

    private static boolean postsInto(DiscordChannelLink channelLink,
                                     String copyChannel, String copyWebhook,
                                     Webhooks webhooks) {
        if (!channelLink.sendsToDiscord() || webhooks.refused(channelLink.getWebhookUrl())) {
            return false;
        }
        if (copyChannel.length() > 0) {
            if (copyChannel.equals(channelLink.getDiscordChannelId())) {
                return true;
            }
            String posts = webhooks.channelOf(channelLink.getWebhookUrl());
            if (posts != null && posts.length() > 0) {
                return copyChannel.equals(posts);
            }
        }
        return copyWebhook.length() > 0
                && copyWebhook.equals(channelLink.getWebhookUrl());
    }

    static String channelIdOf(String destination) {
        return destination != null && destination.startsWith(CHANNEL_PREFIX)
                ? destination.substring(CHANNEL_PREFIX.length()) : "";
    }
}
