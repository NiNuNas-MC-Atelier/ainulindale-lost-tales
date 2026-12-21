package com.ninuna.losttales.chat;

import com.ninuna.losttales.gui.style.LostTalesColors;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ChatChannel {

    private static final String NAME_KEY_PREFIX = "chat.losttales.channel.";

    private static final Map<String, ChatChannel> BY_ID =
            new LinkedHashMap<String, ChatChannel>();

    public static final ChatChannel GLOBAL = register("global", "Global Chat", ChatPresentationMode.IN_CHARACTER,
            ChatRecipientRule.EVERYONE, ChatChannelAccess.NONE,
            LostTalesColors.rgb(LostTalesColors.FERN_GREEN), true);
    public static final ChatChannel PROXIMITY = register("proximity", "Proximity Chat", ChatPresentationMode.IN_CHARACTER,
            ChatRecipientRule.PROXIMITY, ChatChannelAccess.NONE,
            LostTalesColors.rgb(LostTalesColors.ORCHID), true);
    public static final ChatChannel FELLOWSHIP = register("fellowship", "Fellowship Chat", ChatPresentationMode.IN_CHARACTER,
            ChatRecipientRule.FELLOWSHIP, ChatChannelAccess.FELLOWSHIP_MEMBERSHIP,
            LostTalesColors.rgb(LostTalesColors.SEAFOAM), false,
            ChatChannelScope.FELLOWSHIP);
    public static final ChatChannel FACTION = register("faction", "Faction Chat", ChatPresentationMode.IN_CHARACTER,
            ChatRecipientRule.FACTION, ChatChannelAccess.CHARACTER_FACTION,
            LostTalesColors.rgb(LostTalesColors.HONEY), true,
            ChatChannelScope.FACTION);
    public static final ChatChannel OOC = register("ooc", "OOC Chat", ChatPresentationMode.OUT_OF_CHARACTER,
            ChatRecipientRule.EVERYONE, ChatChannelAccess.NONE,
            LostTalesColors.rgb(LostTalesColors.STEEL_BLUE), true);
    public static final ChatChannel OPERATOR = register("operator", "Operator Chat", ChatPresentationMode.OUT_OF_CHARACTER,
            ChatRecipientRule.OPERATORS, ChatChannelAccess.NONE,
            LostTalesColors.rgb(LostTalesColors.CRIMSON), true);
    public static final ChatChannel CONSOLE = register("console", "Console", ChatPresentationMode.OUT_OF_CHARACTER,
            ChatRecipientRule.SELF, ChatChannelAccess.NONE,
            LostTalesColors.rgb(LostTalesColors.CONSOLE_TONE), false);
    public static final ChatChannel SERVER_LOG = register("server_log", "Server Log", ChatPresentationMode.OUT_OF_CHARACTER,
            ChatRecipientRule.CONSOLE_READERS, ChatChannelAccess.NONE,
            LostTalesColors.rgb(LostTalesColors.CONSOLE_TONE), false);
    public static final ChatChannel WHISPER = register("whisper", "Whisper", ChatPresentationMode.IN_CHARACTER,
            ChatRecipientRule.WHISPER, ChatChannelAccess.NONE,
            LostTalesColors.rgb(LostTalesColors.HUD_LABEL), false);

    private static final List<ChatChannel> BUILT_IN_ORDER =
            Collections.unmodifiableList(Arrays.asList(
                    GLOBAL, PROXIMITY, FACTION, OOC, FELLOWSHIP, OPERATOR, CONSOLE,
                    SERVER_LOG));

    private static final java.util.Set<String> BUILT_IN_IDS =
            Collections.unmodifiableSet(
                    new java.util.LinkedHashSet<String>(BY_ID.keySet()));

    private final ChatChannelDescriptor descriptor;

    private ChatChannel(ChatChannelDescriptor descriptor) {
        this.descriptor = descriptor;
    }

    private static ChatChannel register(String id, String displayName,
                                        ChatPresentationMode presentation,
                                        ChatRecipientRule recipientRule,
                                        ChatChannelAccess access,
                                        int displayColor, boolean bridgeable) {
        return register(id, displayName, presentation, recipientRule, access,
                displayColor, bridgeable, ChatChannelScope.NONE);
    }

    private static ChatChannel register(String id, String displayName,
                                        ChatPresentationMode presentation,
                                        ChatRecipientRule recipientRule,
                                        ChatChannelAccess access,
                                        int displayColor, boolean bridgeable,
                                        ChatChannelScope scope) {
        return register(new ChatChannelDescriptor(id, NAME_KEY_PREFIX + id,
                displayName, presentation, recipientRule, access, displayColor,
                bridgeable, scope));
    }

    public static synchronized ChatChannel register(
            ChatChannelDescriptor descriptor) {
        if (descriptor == null) {
            throw new IllegalArgumentException("descriptor must not be null");
        }
        String key = descriptor.getId().toLowerCase(Locale.ROOT);
        if (BY_ID.containsKey(key)) {
            throw new IllegalStateException(
                    "chat channel " + key + " is already registered");
        }
        ChatChannel channel = new ChatChannel(descriptor);
        BY_ID.put(key, channel);
        return channel;
    }

    public static synchronized void resetToBuiltIn() {
        BY_ID.keySet().retainAll(BUILT_IN_IDS);
    }

    // Swaps the whole set under the lock. Resetting first would leave an integrated server without
    // channels for a moment.
    public static synchronized void installDefined(
            Iterable<ChatChannelDescriptor> descriptors, Warnings out) {
        Map<String, ChatChannel> replacement =
                new LinkedHashMap<String, ChatChannel>();
        for (Map.Entry<String, ChatChannel> entry : BY_ID.entrySet()) {
            if (BUILT_IN_IDS.contains(entry.getKey())) {
                replacement.put(entry.getKey(), entry.getValue());
            }
        }
        if (descriptors != null) {
            for (ChatChannelDescriptor descriptor : descriptors) {
                if (descriptor == null) {
                    continue;
                }
                String key = descriptor.getId().toLowerCase(Locale.ROOT);
                if (replacement.containsKey(key)) {
                    if (out != null) {
                        out.warn("Channel '" + key + "' is listed twice, the second one was"
                                + " skipped");
                    }
                    continue;
                }
                replacement.put(key, new ChatChannel(descriptor));
            }
        }
        BY_ID.clear();
        BY_ID.putAll(replacement);
    }

    public interface Warnings {
        void warn(String message);
    }

    public static final int MAX_DEFINED_CHANNELS = 48;

    public static synchronized boolean isBuiltIn(ChatChannel channel) {
        return channel != null && BUILT_IN_IDS.contains(
                channel.getId().toLowerCase(Locale.ROOT));
    }

    public static synchronized ChatChannel[] values() {
        return BY_ID.values().toArray(new ChatChannel[BY_ID.size()]);
    }

    public String getId() { return this.descriptor.getId(); }
    public String getNameKey() { return this.descriptor.getNameKey(); }
    public String getDisplayName() { return this.descriptor.getDisplayName(); }

    public ChatPresentationMode getPresentation() {
        return this.descriptor.getPresentation();
    }
    public ChatRecipientRule getRecipientRule() {
        return this.descriptor.getRecipientRule();
    }
    public ChatChannelAccess getAccess() {
        return this.descriptor.getAccess();
    }
    public int getDisplayColor() { return this.descriptor.getDisplayColor(); }
    public boolean isBridgeable() { return this.descriptor.isBridgeable(); }
    public ChatChannelScope getScope() { return this.descriptor.getScope(); }
    public boolean isScoped() { return this.descriptor.getScope().isScoped(); }
    public ChatChannelDescriptor getDescriptor() { return this.descriptor; }

    public static synchronized List<ChatChannel> presentationOrder() {
        List<ChatChannel> order = new ArrayList<ChatChannel>(BUILT_IN_ORDER);
        for (ChatChannel channel : BY_ID.values()) {
            if (channel != WHISPER && !order.contains(channel)) {
                order.add(channel);
            }
        }
        return Collections.unmodifiableList(order);
    }

    public static boolean targetFits(ChatChannel channel, String target) {
        String named = target == null ? "" : target;
        if (channel == WHISPER) {
            return named.length() > 0;
        }
        if (channel == FELLOWSHIP) {
            return ChatFellowship.idOf(named) != null;
        }
        return named.length() == 0;
    }

    public static ChatChannel fromId(String id) {
        String normalized = id == null ? ""
                : id.trim().toLowerCase(Locale.ROOT);
        for (ChatChannel channel : values()) {
            if (channel.getId().equals(normalized)) {
                return channel;
            }
        }
        return null;
    }
}
