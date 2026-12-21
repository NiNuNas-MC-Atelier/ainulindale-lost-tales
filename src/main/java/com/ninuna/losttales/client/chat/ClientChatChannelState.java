package com.ninuna.losttales.client.chat;

import com.ninuna.losttales.client.window.Window;
import com.ninuna.losttales.client.window.WindowLayout;
import com.ninuna.losttales.client.window.WindowPage;
import com.ninuna.losttales.gui.style.LostTalesUiInk;
import java.util.HashMap;
import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatFellowship;
import com.ninuna.losttales.chat.ChatChannelAccess;
import com.ninuna.losttales.chat.ChatCodeNames;
import com.ninuna.losttales.chat.ChatNames;
import com.ninuna.losttales.chat.ChatRoleConfig;
import com.ninuna.losttales.chat.ChatRoleCatalog;
import com.ninuna.losttales.chat.ChatChannelGates;
import com.ninuna.losttales.chat.ChatChannelIconSpec;
import com.ninuna.losttales.chat.ChatChannelScope;
import com.ninuna.losttales.chat.ChatRecipientRule;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.character.sync.CharacterAppearance;
import com.ninuna.losttales.client.character.ClientCharacterAppearanceCache;
import com.ninuna.losttales.client.character.ClientCharacterRosterCache;
import com.ninuna.losttales.character.sync.CharacterRosterSnapshot;
import com.ninuna.losttales.character.sync.CharacterSummary;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import com.ninuna.losttales.compat.lotr.LotrFactionColors;
import com.ninuna.losttales.faction.FactionDemonyms;
import com.ninuna.losttales.util.LostTalesWords;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

public final class ClientChatChannelState {
    private static final long FACTION_NAME_RETRY_NANOS = 5000L * 1000000L;

    private static ConversationPage selected = ConversationPage.of(ChatChannel.GLOBAL);
    private static ConversationPage lastUsed = selected;
    private static boolean lastUsedKnown;
    private static final int MAX_PARTNER_COLORS = 64;
    private static final LinkedHashMap<ConversationPage, Integer> PARTNER_COLORS =
            new LinkedHashMap<ConversationPage, Integer>();
    private static final LinkedHashMap<ConversationPage, String> PARTNER_NAMES =
            new LinkedHashMap<ConversationPage, String>();
    private static final LinkedHashMap<ConversationPage, UUID> PARTNER_CHARACTER_IDS =
            new LinkedHashMap<ConversationPage, UUID>();
    private static final HashMap<String, String> FACTION_NAMES =
            new HashMap<String, String>();
    private static final HashMap<String, Long> FACTION_NAMES_ASKED =
            new HashMap<String, Long>();
    private static java.util.Set<String> capabilities =
            java.util.Collections.emptySet();
    private static boolean canModerate;
    private static boolean canEditServerConfig;
    private static int roleMask;
    private static int accountRoleMask;
    private static final Map<UUID, Integer> CHARACTER_ROLES =
            new HashMap<UUID, Integer>();
    private static int proximityRadius;
    private static int whisperRange;
    private static int shoutRange;
    private static final java.util.Set<String> DEFAULT_READABLE =
            seededGates(true);
    private static final java.util.Set<String> DEFAULT_SENDABLE =
            seededGates(false);
    private static java.util.Set<String> readableChannels = DEFAULT_READABLE;
    private static java.util.Set<String> sendableChannels = DEFAULT_SENDABLE;
    private static final java.util.Set<String> PRIVATE_COMMANDS =
            new java.util.LinkedHashSet<String>();
    private static final java.util.Set<String> DISCORD_LINKS =
            new java.util.HashSet<String>();
    private static boolean whispersLogged;
    private static final java.util.Set<UUID> MUTED_SENDERS =
            new java.util.HashSet<UUID>();
    private static final LinkedHashMap<String, Integer> ROLE_HOLDERS =
            new LinkedHashMap<String, Integer>();
    private static final Map<String, Integer> ROLE_HOLDER_ACCOUNT_ROLES =
            new HashMap<String, Integer>();
    private static final Map<String, UUID> ROLE_HOLDER_CHARACTERS =
            new HashMap<String, UUID>();
    private static final ChatSentHistory SENT_HISTORY = new ChatSentHistory();

    private ClientChatChannelState() {}

    public static synchronized ConversationPage getSelected() {
        ensureAvailable();
        return selected;
    }

    public static synchronized void select(ConversationPage page) {
        ConversationPage held = heldCopyOf(page);
        choose(isSelectable(held) ? held : fallbackPage());
    }

    public static synchronized void lendInput(ConversationPage page) {
        ConversationPage held = heldCopyOf(page);
        if (isSelectable(held)) {
            selected = held;
        }
    }

    private static ConversationPage heldCopyOf(ConversationPage page) {
        ConversationPage row = ConversationPage.row(page);
        if (row == null || WindowLayout.holds(row)) {
            return page;
        }
        ConversationPage held = ConversationPage.from(WindowLayout.lastUsed(row));
        return held == null ? page : held;
    }

    public static synchronized void markUsed() {
        if (isSelectable(selected) && !selected.isConsole()) {
            lastUsed = selected;
            lastUsedKnown = true;
        }
    }

    public static synchronized ConversationPage lastUsed() {
        if (!lastUsedKnown) {
            List<Window> stacked = WindowLayout.stacked();
            for (int index = stacked.size() - 1; index >= 0; index--) {
                ConversationPage front = ConversationPage.from(stacked.get(index).getActiveTab());
                if (isSelectable(front) && !front.isConsole()) {
                    return front;
                }
            }
        }
        return isSelectable(lastUsed) ? lastUsed : null;
    }

    private static void choose(ConversationPage page) {
        selected = page;
        if (!page.isConsole()) {
            lastUsed = page;
            lastUsedKnown = true;
        }
    }

    public static synchronized List<ConversationPage> getOpenPages() {
        ArrayList<ConversationPage> result = new ArrayList<ConversationPage>();
        for (WindowPage each : WindowLayout.order()) {
            ConversationPage page = ConversationPage.from(each);
            if (page != null && isAvailable(page)) {
                result.add(page);
            }
        }
        return result;
    }

    public static synchronized void ensureAvailable() {
        if (!isSelectable(selected)) {
            selected = fallbackPage();
        }
    }

    public static synchronized boolean isSelectable(ConversationPage page) {
        return page != null && isAvailable(page)
                && WindowLayout.holds(ConversationPage.row(page));
    }

    public static synchronized boolean isClosable(ConversationPage page) {
        return WindowLayout.isClosable(page);
    }

    public static synchronized boolean close(ConversationPage page) {
        Window window = WindowLayout.windowOf(page);
        boolean wasSelected = page != null && page.equals(selected);
        if (!isClosable(page) || !ChatLayout.close(page)) {
            return false;
        }
        if (wasSelected) {
            ConversationPage neighbour = neighbourIn(window);
            choose(neighbour != null ? neighbour : fallbackPage());
        }
        ensureAvailable();
        return true;
    }

    private static ConversationPage neighbourIn(Window window) {
        if (window == null) {
            return null;
        }
        ConversationPage front = ConversationPage.from(window.getActiveTab());
        if (isSelectable(front)) {
            return front;
        }
        for (WindowPage each : window.getTabs()) {
            ConversationPage candidate = ConversationPage.from(each);
            if (isSelectable(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public static synchronized boolean isAvailable(ConversationPage page) {
        if (page == null || !isAvailable(page.getChannel())) {
            return false;
        }
        if (page.getChannel() == ChatChannel.FELLOWSHIP) {
            return ClientChatIdentitySelection.fellowship(page.getOwnerKey()) != null;
        }
        if (page.isNpc() || page.getOwnerKey().length() == 0) {
            return true;
        }
        return page.isWhisper()
                ? ClientChatIdentities.isRead(page.getOwnerKey())
                : readsScope(page.getChannel(), page.getOwnerKey());
    }

    private static boolean readsScope(ChatChannel channel, String scope) {
        for (ClientChatIdentities.Identity identity : ClientChatIdentities.inUse()) {
            if (scope.equals(scopeOfIdentity(channel,
                    ConversationPage.ownerKeyOf(identity.characterId)))) {
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean isAvailable(ChatChannel channel) {
        if (channel == null || !isGateOpen(readableChannels, channel)) {
            return false;
        }
        return channel.getAccess() != ChatChannelAccess.FELLOWSHIP_MEMBERSHIP
                || !ClientChatIdentitySelection.fellowships().isEmpty();
    }

    private static boolean isGateOpen(java.util.Set<String> gates,
                                      ChatChannel channel) {
        return gates.contains(channel.getId());
    }

    private static java.util.Set<String> seededGates(boolean read) {
        ChatChannelGates seeded = ChatRoleConfig.parseGates(
                new String[] {ChatRoleConfig.DEFAULT_OPERATOR_GATE},
                ChatRoleCatalog.builtIn(), ChatRoleConfig.SILENT);
        java.util.Set<String> open = new java.util.HashSet<String>();
        for (ChatChannel channel : ChatChannel.values()) {
            boolean allowed = (read ? seeded.canRead(0, channel)
                    : seeded.canSend(0, channel))
                    && channel.getRecipientRule()
                            != ChatRecipientRule.CONSOLE_READERS;
            if (allowed) {
                open.add(channel.getId());
            }
        }
        return java.util.Collections.unmodifiableSet(open);
    }

    public static synchronized void setChannelGates(
            java.util.Collection<String> readable,
            java.util.Collection<String> sendable) {
        readableChannels = idSet(readable);
        sendableChannels = idSet(sendable);
        ensureAvailable();
    }

    private static java.util.Set<String> idSet(
            java.util.Collection<String> ids) {
        java.util.Set<String> copy = new java.util.HashSet<String>();
        if (ids != null) {
            for (String id : ids) {
                if (id != null && id.length() > 0) {
                    copy.add(id.trim().toLowerCase(java.util.Locale.ROOT));
                }
            }
        }
        return java.util.Collections.unmodifiableSet(copy);
    }

    public static synchronized boolean canSend(ConversationPage page) {
        return isAvailable(page) && canSend(page.getChannel());
    }

    public static synchronized boolean canSend(ChatChannel channel) {
        return channel != null && isGateOpen(sendableChannels, channel)
                && isAvailable(channel);
    }

    public static synchronized int displayColor(ConversationPage page) {
        if (page == null) {
            return LostTalesUiInk.IVORY;
        }
        Integer partner = PARTNER_COLORS.get(partnerKey(page));
        if (partner != null) {
            return partner.intValue();
        }
        if (page.isWhisper() && !page.isNpc()) {
            return partnerNameColor(page);
        }
        return displayColor(page.getChannel(), page.getOwnerKey());
    }

    public static synchronized int displayColor(ChatChannel channel,
                                                String scope) {
        if (isFaction(channel, scope)) {
            return LotrFactionColors.forFactionId(scope,
                    channel.getDisplayColor());
        }
        ChatFellowship fellowship = fellowshipOf(channel, scope);
        return fellowship != null ? fellowship.getColor() : displayColor(channel);
    }

    private static ChatFellowship fellowshipOf(ChatChannel channel, String scope) {
        return channel == ChatChannel.FELLOWSHIP
                ? ClientChatIdentitySelection.fellowship(scope) : null;
    }

    private static boolean isFaction(ChatChannel channel, String scope) {
        return channel == ChatChannel.FACTION && scope != null
                && scope.length() > 0;
    }

    private static int partnerNameColor(ConversationPage page) {
        int plain = com.ninuna.losttales.chat.ChatRolePresentation
                .unassignedColor();
        UUID characterId = PARTNER_CHARACTER_IDS.get(partnerKey(page));
        String identity = page.getPartnerIdentity();
        for (CharacterAppearance appearance
                : ClientCharacterAppearanceCache.snapshot().values()) {
            if (appearance == null || !appearance.hasCharacter()) {
                continue;
            }
            boolean same = characterId != null
                    ? characterId.equals(appearance.getCharacterId())
                    : page.getPartner().equalsIgnoreCase(
                            appearance.getAccountName())
                            && identity != null
                            && identity.equalsIgnoreCase(
                                    appearance.getCharacterName());
            if (same) {
                return LotrFactionColors.forFactionId(
                        appearance.getFactionId(), plain);
            }
        }
        return plain;
    }

    public static synchronized void rememberPartnerColor(ConversationPage page,
                                                         int color) {
        if (page == null || (!page.isWhisper() && !page.isNpc())) {
            return;
        }
        PARTNER_COLORS.put(partnerKey(page), Integer.valueOf(color & 0xFFFFFF));
        while (PARTNER_COLORS.size() > MAX_PARTNER_COLORS) {
            Iterator<ConversationPage> oldest = PARTNER_COLORS.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    public static synchronized void rememberPartnerName(ConversationPage page,
                                                        String identityName) {
        if (page == null || !page.isWhisper() || identityName == null
                || identityName.length() == 0) {
            return;
        }
        PARTNER_NAMES.put(partnerKey(page), identityName);
        while (PARTNER_NAMES.size() > MAX_PARTNER_COLORS) {
            Iterator<ConversationPage> oldest = PARTNER_NAMES.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    public static synchronized void rememberPartnerCharacterId(ConversationPage page,
                                                               UUID characterId) {
        if (page == null || !page.isWhisper() || page.isNpc()) {
            return;
        }
        if (characterId == null) {
            PARTNER_CHARACTER_IDS.remove(partnerKey(page));
            return;
        }
        PARTNER_CHARACTER_IDS.put(partnerKey(page), characterId);
        while (PARTNER_CHARACTER_IDS.size() > MAX_PARTNER_COLORS) {
            Iterator<ConversationPage> oldest = PARTNER_CHARACTER_IDS.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    public static synchronized UUID partnerCharacterIdOf(ConversationPage page) {
        return page == null ? null : PARTNER_CHARACTER_IDS.get(partnerKey(page));
    }

    public static synchronized int displayColor(ChatChannel channel) {
        if (channel == null) {
            return LostTalesUiInk.IVORY;
        }
        if (channel == ChatChannel.FACTION) {
            String factionId = playedFactionId();
            return factionId.length() == 0 ? channel.getDisplayColor()
                    : LotrFactionColors.forFactionId(factionId,
                            channel.getDisplayColor());
        }
        return channel.getDisplayColor();
    }

    public static synchronized String displayName(ConversationPage page) {
        if (page == null) {
            return "";
        }
        if (page.isWhisper()) {
            String remembered = PARTNER_NAMES.get(partnerKey(page));
            return remembered != null ? remembered
                    : page.getPartnerIdentity();
        }
        return displayName(page.getChannel(), page.getOwnerKey());
    }

    public static synchronized String displayName(ChatChannel channel,
                                                  String scope) {
        if (isFaction(channel, scope)) {
            return factionChatName(scope, channel);
        }
        ChatFellowship fellowship = fellowshipOf(channel, scope);
        return fellowship != null ? StatCollector.translateToLocalFormatted(
                "gui.losttales.chat.fellowship.titled", fellowship.getName())
                : displayName(channel);
    }

    public static synchronized String displayName(ChatChannel channel) {
        if (channel == null) {
            return "";
        }
        if (channel != ChatChannel.FACTION) {
            return ChatNames.channel(LostTalesWords.LANG, channel);
        }
        return factionChatName(playedFactionId(), channel);
    }

    private static String factionChatName(String factionId, ChatChannel channel) {
        String faction = factionName(factionId, "");
        return faction.length() == 0 ? ChatNames.channel(LostTalesWords.LANG, channel)
                : ChatNames.factionChat(LostTalesWords.LANG, faction);
    }

    // LOTR ships no name for Unaligned, so it's in our lang file.
    public static synchronized String factionName(String factionId,
                                                  String fallback) {
        if (factionId == null || factionId.length() == 0) {
            return fallback;
        }
        if (LotrCharacterAdapter.UNALIGNED_FACTION_ID.equals(factionId)) {
            return StatCollector.translateToLocal("lotr.faction.UNALIGNED.name");
        }
        long now = System.nanoTime();
        String key = FACTION_NAMES.get(factionId);
        Long asked = FACTION_NAMES_ASKED.get(factionId);
        if (key == null || (key.length() == 0 && asked != null
                && now - asked.longValue() > FACTION_NAME_RETRY_NANOS)) {
            String named = LotrCharacterAdapter.getInstance()
                    .getFactionNameKey(factionId);
            key = named == null ? "" : named.trim();
            FACTION_NAMES.put(factionId, key);
            FACTION_NAMES_ASKED.put(factionId, Long.valueOf(now));
        }
        if (key.length() == 0) {
            return fallback;
        }
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(
                StatCollector.translateToLocal(key));
        return plain == null || plain.trim().length() == 0 ? fallback
                : plain.trim();
    }

    public static String factionPeople(String factionId) {
        String normalized = LotrCharacterAdapter.normalizeFactionId(factionId);
        if (normalized.length() == 0) {
            return "";
        }
        return FactionDemonyms.of(normalized, factionName(normalized, ""));
    }

    public static synchronized void setRoleMask(int mask) {
        roleMask = ChatAccountRole.isValidMask(mask) ? mask : 0;
    }

    public static synchronized void setRoleSplit(int accountMask,
            Map<UUID, Integer> characterRoles) {
        accountRoleMask = ChatAccountRole.isValidMask(accountMask)
                ? accountMask : 0;
        CHARACTER_ROLES.clear();
        if (characterRoles != null) {
            for (Map.Entry<UUID, Integer> entry : characterRoles.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null
                        && ChatAccountRole.isValidMask(
                                entry.getValue().intValue())) {
                    CHARACTER_ROLES.put(entry.getKey(), entry.getValue());
                }
            }
        }
    }

    public static synchronized int getAccountRoleMask() {
        return accountRoleMask;
    }

    public static synchronized int ownCharacterRoles(UUID characterId) {
        Integer own = characterId == null ? null
                : CHARACTER_ROLES.get(characterId);
        return accountRoleMask | (own == null ? 0 : own.intValue());
    }

    public static synchronized void setProximityRadius(int radius) {
        setSpeechRanges(radius, radius, radius);
    }

    public static synchronized void setSpeechRanges(int whisper, int talk,
                                                    int shout) {
        whisperRange = Math.max(0, whisper);
        proximityRadius = Math.max(0, talk);
        shoutRange = Math.max(0, shout);
    }

    public static synchronized int rangeBlocks(ChatSpeechRange range) {
        return range == ChatSpeechRange.WHISPER ? whisperRange
                : range == ChatSpeechRange.SHOUT ? shoutRange : proximityRadius;
    }

    public static void setChannelIcons(Map<String, ChatChannelIconSpec> icons) {
        ChatChannelIcons.install(icons);
    }

    public static synchronized void setPrivateCommands(java.util.Collection<String> names) {
        PRIVATE_COMMANDS.clear();
        if (names != null) {
            PRIVATE_COMMANDS.addAll(names);
        }
    }

    public static synchronized java.util.List<String> getPrivateCommands() {
        return new java.util.ArrayList<String>(PRIVATE_COMMANDS);
    }

    public static synchronized void setWhispersLogged(boolean logged) {
        whispersLogged = logged;
    }

    public static synchronized boolean whispersLogged() {
        return whispersLogged;
    }

    public static synchronized void setDiscordLinks(java.util.Collection<String> keys) {
        DISCORD_LINKS.clear();
        if (keys != null) {
            DISCORD_LINKS.addAll(keys);
        }
    }

    public static synchronized List<String> discordLinkedNames() {
        List<String> names = new ArrayList<String>();
        for (String key : DISCORD_LINKS) {
            ChatCodeNames.Named named = ChatCodeNames.parse(key);
            if (named != null) {
                names.add(displayName(named.channel, named.scope));
            }
        }
        return names;
    }

    public static synchronized boolean isLinkedToDiscord(ConversationPage page) {
        if (page == null || page.getChannel() == null || DISCORD_LINKS.isEmpty()) {
            return false;
        }
        ChatChannel channel = page.getChannel();
        String name = ChatCodeNames.of(channel,
                channel != ChatChannel.FACTION ? ""
                        : page.getOwnerKey().length() > 0 ? page.getOwnerKey()
                        : scopeKeyRead(page));
        return name != null && DISCORD_LINKS.contains(name);
    }

    public static synchronized int getProximityRadius() {
        return proximityRadius;
    }

    public static synchronized List<ChatAccountRole> localRoles() {
        return ChatAccountRole.fromMask(roleMask);
    }

    public static synchronized void setMutedSenders(
            java.util.Collection<UUID> senders) {
        MUTED_SENDERS.clear();
        if (senders != null) {
            for (UUID sender : senders) {
                if (sender != null) {
                    MUTED_SENDERS.add(sender);
                }
            }
        }
    }

    public static synchronized boolean isMutedSender(UUID sender) {
        return sender != null && MUTED_SENDERS.contains(sender);
    }

    public static synchronized void setRoleHolders(
            Map<String, Integer> holders, Map<String, Integer> accountRoles,
            Map<String, UUID> characters) {
        ROLE_HOLDER_ACCOUNT_ROLES.clear();
        ROLE_HOLDER_CHARACTERS.clear();
        if (accountRoles != null) {
            for (Map.Entry<String, Integer> entry : accountRoles.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    ROLE_HOLDER_ACCOUNT_ROLES.put(rosterKey(entry.getKey()),
                            entry.getValue());
                }
            }
        }
        if (characters != null) {
            for (Map.Entry<String, UUID> entry : characters.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    ROLE_HOLDER_CHARACTERS.put(rosterKey(entry.getKey()),
                            entry.getValue());
                }
            }
        }
        ROLE_HOLDERS.clear();
        if (holders != null) {
            for (Map.Entry<String, Integer> entry : holders.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null
                        && entry.getKey().trim().length() > 0
                        && ChatAccountRole.isValidMask(
                                entry.getValue().intValue())
                        && entry.getValue().intValue() != 0) {
                    ROLE_HOLDERS.put(entry.getKey().trim(),
                            entry.getValue());
                }
            }
        }
    }

    public static synchronized List<String> roleHolders(
            ChatAccountRole role) {
        if (role == null || role.isNone()) {
            return Collections.emptyList();
        }
        List<String> names = new ArrayList<String>();
        for (Map.Entry<String, Integer> entry : ROLE_HOLDERS.entrySet()) {
            if ((entry.getValue().intValue() & role.bit()) == 0) {
                continue;
            }
            String key = rosterKey(entry.getKey());
            Integer account = ROLE_HOLDER_ACCOUNT_ROLES.get(key);
            String character = account == null
                    || (account.intValue() & role.bit()) != 0 ? null
                    : ChatMentionColors.characterNameOf(
                            ROLE_HOLDER_CHARACTERS.get(key));
            names.add(character != null ? character : entry.getKey());
        }
        return names;
    }

    public static synchronized int rosterRolesOf(String account) {
        if (account == null || account.trim().length() == 0) {
            return 0;
        }
        for (Map.Entry<String, Integer> entry : ROLE_HOLDERS.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(account.trim())) {
                return entry.getValue().intValue();
            }
        }
        return 0;
    }

    public static synchronized int rosterAccountRolesOf(String account) {
        int worn = rosterRolesOf(account);
        if (worn == 0) {
            return 0;
        }
        Integer own = ROLE_HOLDER_ACCOUNT_ROLES.get(rosterKey(account));
        return own == null ? worn : own.intValue() & worn;
    }

    public static synchronized int rosterRolesOf(String account,
                                                 UUID characterId) {
        if (characterId == null) {
            return rosterAccountRolesOf(account);
        }
        UUID played = account == null ? null
                : ROLE_HOLDER_CHARACTERS.get(rosterKey(account));
        return characterId.equals(played) ? rosterRolesOf(account)
                : rosterAccountRolesOf(account);
    }

    private static String rosterKey(String account) {
        return account.trim().toLowerCase(java.util.Locale.ROOT);
    }

    public static synchronized void setCanModerate(boolean allowed) {
        canModerate = allowed;
    }

    public static synchronized boolean canModerate() {
        return canModerate;
    }

    public static synchronized void setCapabilities(
            java.util.Collection<String> held) {
        java.util.Set<String> ids = new java.util.HashSet<String>();
        for (String id : held) {
            if (id != null && id.trim().length() > 0) {
                ids.add(id.trim().toLowerCase(java.util.Locale.ROOT));
            }
        }
        capabilities = java.util.Collections.unmodifiableSet(ids);
    }

    public static synchronized boolean holds(
            com.ninuna.losttales.permission.LostTalesCapability capability) {
        return capability != null && capabilities.contains(capability.getId());
    }

    public static synchronized void setCanEditServerConfig(boolean allowed) {
        canEditServerConfig = allowed;
    }

    public static synchronized boolean canEditServerConfig() {
        return canEditServerConfig;
    }

    public static synchronized void setDraft(String text) {
        setDraft(selected, text);
    }

    public static synchronized void setDraft(ConversationPage page, String text) {
        ClientChatDrafts.set(ClientChatSession.currentKey(), page, text);
    }

    public static synchronized String getDraft() {
        return getDraft(selected);
    }

    private static ConversationPage partnerKey(ConversationPage page) {
        ConversationPage row = ConversationPage.row(page);
        return row == null ? null : row.conversation();
    }

    public static synchronized void recordSent(ConversationPage page, String text) {
        SENT_HISTORY.record(ConversationPage.row(page), text);
    }

    static synchronized void forgetCopy(ConversationPage copy) {
        setDraft(copy, "");
        SENT_HISTORY.forget(ConversationPage.row(copy));
    }

    public static synchronized String recallSent(ConversationPage page, int direction,
                                                 String fieldText) {
        return SENT_HISTORY.step(ConversationPage.row(page), direction,
                fieldText);
    }

    public static synchronized void endSentBrowse() {
        SENT_HISTORY.endBrowse();
    }

    public static synchronized void forgetConversationHistory() {
        SENT_HISTORY.forgetConversations();
    }

    public static synchronized String getDraft(ConversationPage page) {
        return ClientChatDrafts.get(ClientChatSession.currentKey(), page);
    }

    public static synchronized void clear() {
        choose(ConversationPage.of(ChatChannel.GLOBAL));
        lastUsedKnown = false;
        PARTNER_COLORS.clear();
        PARTNER_NAMES.clear();
        PARTNER_CHARACTER_IDS.clear();
        FACTION_NAMES.clear();
        FACTION_NAMES_ASKED.clear();
        canModerate = false;
        canEditServerConfig = false;
        capabilities = java.util.Collections.emptySet();
        roleMask = 0;
        accountRoleMask = 0;
        CHARACTER_ROLES.clear();
        proximityRadius = 0;
        whisperRange = 0;
        shoutRange = 0;
        readableChannels = DEFAULT_READABLE;
        sendableChannels = DEFAULT_SENDABLE;
        ROLE_HOLDERS.clear();
        ROLE_HOLDER_ACCOUNT_ROLES.clear();
        ROLE_HOLDER_CHARACTERS.clear();
        MUTED_SENDERS.clear();
        ClientChatDrafts.endSession();
        SENT_HISTORY.clear();
        DISCORD_LINKS.clear();
        PRIVATE_COMMANDS.clear();
        whispersLogged = false;
    }

    public static synchronized String scopeKeyRead(ConversationPage page) {
        return page == null ? "" : scopeKeyRead(page.getChannel(), page);
    }

    public static synchronized String scopeKeyRead(ChatChannel channel,
                                                   ConversationPage copy) {
        if (channel == null || !channel.isScoped()) {
            return "";
        }
        if (channel.getScope() == ChatChannelScope.FELLOWSHIP) {
            return ClientChatIdentitySelection.travellingKey();
        }
        return scopeOfIdentity(channel, ClientChatIdentities.viewIdentityKey(copy));
    }

    public static synchronized String playedScopeKey(ChatChannel channel) {
        if (channel == null || !channel.isScoped()) {
            return "";
        }
        if (channel.getScope() == ChatChannelScope.FELLOWSHIP) {
            return ClientChatIdentitySelection.travellingKey();
        }
        return scopeOfIdentity(channel, ClientChatIdentities.activeIdentityKey());
    }

    public static synchronized String[] playedBy(String characterName) {
        String named = characterName == null ? "" : characterName.trim();
        if (named.length() == 0) {
            return null;
        }
        for (CharacterAppearance appearance
                : ClientCharacterAppearanceCache.snapshot().values()) {
            if (appearance != null
                    && named.equalsIgnoreCase(appearance.getCharacterName())
                    && appearance.getAccountName().length() > 0) {
                return new String[] {appearance.getAccountName(),
                        appearance.getCharacterName()};
            }
        }
        return null;
    }

    public static synchronized String scopeOfIdentity(ChatChannel channel,
                                                      String ownerKey) {
        if (channel == null || !channel.isScoped()
                || ownerKey == null) {
            return "";
        }
        if (channel.getScope() == ChatChannelScope.FELLOWSHIP) {
            return ownerKey.equals(ClientChatIdentities.activeIdentityKey())
                    ? ClientChatIdentitySelection.travellingKey() : "";
        }
        if (ownerKey.length() == 0) {
            return LotrCharacterAdapter.UNALIGNED_FACTION_ID;
        }
        CharacterRosterSnapshot roster = ClientCharacterRosterCache.getSnapshot();
        if (roster == null) {
            return "";
        }
        for (CharacterSummary character : roster.getCharacters()) {
            if (character != null && ownerKey.equals(
                    ConversationPage.ownerKeyOf(character.getCharacterId()))) {
                return LotrCharacterAdapter.factionIdOrUnaligned(
                        character.getFactionId());
            }
        }
        return "";
    }

    public static synchronized String playedFactionId() {
        return factionOf(ClientChatIdentities.played());
    }

    private static String factionOf(ClientChatIdentities.Identity worn) {
        if (worn == null || worn.account || worn.characterId == null) {
            return LotrCharacterAdapter.UNALIGNED_FACTION_ID;
        }
        CharacterRosterSnapshot roster = ClientCharacterRosterCache.getSnapshot();
        CharacterSummary character = roster == null ? null
                : roster.getCharacter(worn.characterId);
        return character == null ? ""
                : LotrCharacterAdapter.factionIdOrUnaligned(
                        character.getFactionId());
    }

    private static ConversationPage fallbackPage() {
        ConversationPage global = ConversationPage.of(ChatChannel.GLOBAL);
        if (isSelectable(global) && canSend(global)) {
            return global;
        }
        ConversationPage ooc = ConversationPage.of(ChatChannel.OOC);
        if (isSelectable(ooc)) {
            return ooc;
        }
        List<ConversationPage> open = getOpenPages();
        for (ConversationPage page : open) {
            if (canSend(page)) {
                return page;
            }
        }
        if (!open.isEmpty()) {
            return open.get(0);
        }
        return canSend(ChatChannel.GLOBAL) ? global : ooc;
    }
}
