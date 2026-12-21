package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatRoleCatalog;
import java.util.LinkedHashMap;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.server.CharacterActiveResolver;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatChannelAccess;
import com.ninuna.losttales.chat.ChatChannelGates;
import com.ninuna.losttales.chat.ChatChannelScope;
import com.ninuna.losttales.chat.ChatRecipientRule;
import com.ninuna.losttales.chat.ChatRolePresentation;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.compat.lotr.LotrCharacterAdapter;
import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.fellowship.model.FellowshipMember;
import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

public final class ChatChannelPolicy {

    public static final class Routing {
        public final List<EntityPlayerMP> recipients;
        public final ChatHistory.Audience audience;

        Routing(List<EntityPlayerMP> recipients, ChatHistory.Audience audience) {
            this.recipients = Collections.unmodifiableList(recipients);
            this.audience = audience;
        }

        public List<UUID> recipientIds() {
            return idsOf(this.recipients);
        }
    }

    private static List<UUID> idsOf(List<EntityPlayerMP> players) {
        List<UUID> ids = new ArrayList<UUID>(players.size());
        for (EntityPlayerMP player : players) {
            ids.add(player.getUniqueID());
        }
        return ids;
    }

    public interface Reader {
        boolean isOperator();

        boolean readsConsole();

        int accountRoles();
    }

    private ChatChannelPolicy() {}

    public static String sendRefusal(ChatChannel channel, Fellowship fellowship, UUID playedId,
                                     int roles, boolean operator,
                                     boolean consoleReader) {
        if (channel == null) {
            return "chat.losttales.channel.role_unavailable";
        }
        if (channel.getAccess() == ChatChannelAccess.FELLOWSHIP_MEMBERSHIP
                && (fellowship == null || playedId == null || !fellowship.containsMember(playedId))) {
            return "chat.losttales.channel.fellowship_unavailable";
        }
        if (staffOnly(channel, ChatChannelGates.current())) {
            return operator ? null : "chat.losttales.channel.role_unavailable";
        }
        if (channel.getRecipientRule() == ChatRecipientRule.CONSOLE_READERS
                && !consoleReader) {
            return "chat.losttales.channel.role_unavailable";
        }
        if (!ChatChannelGates.current().canSend(roles, channel)) {
            return "chat.losttales.channel.role_unavailable";
        }
        return null;
    }

    // An operators channel with no config entry stays operators only. A missing line must not open
    // it.
    public static boolean staffOnly(ChatChannel channel, ChatChannelGates gates) {
        return channel != null
                && channel.getRecipientRule() == ChatRecipientRule.OPERATORS
                && !gates.hasEntry(channel);
    }

    public static boolean isServerLog(ChatChannel channel) {
        return channel != null
                && channel.getRecipientRule() == ChatRecipientRule.CONSOLE_READERS;
    }

    public static boolean canRead(final EntityPlayerMP player, ChatChannel channel,
                                  int roles) {
        return canRead(new Reader() {
            @Override
            public boolean isOperator() {
                return LostTalesPermissions.isOperator(player);
            }

            @Override
            public boolean readsConsole() {
                return ChatChannelPolicy.readsConsole(player);
            }

            @Override
            public int accountRoles() {
                return ChatAccountRoleResolver.resolve(player, null);
            }
        }, channel, roles, ChatChannelGates.current());
    }

    public static boolean canRead(Reader reader, ChatChannel channel,
                                  int identityRoles, ChatChannelGates gates) {
        if (staffOnly(channel, gates)) {
            return reader.isOperator();
        }
        if (isServerLog(channel) && !reader.readsConsole()) {
            return false;
        }
        return gates.canRead(ChatRolePresentation.isInCharacter(channel)
                ? identityRoles : reader.accountRoles(), channel);
    }

    public static boolean canSend(EntityPlayerMP player, ChatChannel channel,
                                  int roles) {
        ChatChannelGates gates = ChatChannelGates.current();
        if (staffOnly(channel, gates)) {
            return LostTalesPermissions.isOperator(player);
        }
        if (isServerLog(channel) && !readsConsole(player)) {
            return false;
        }
        return gates.canSend(ChatRolePresentation.isInCharacter(channel)
                ? roles : ChatAccountRoleResolver.resolve(player, null), channel);
    }

    public static boolean isGateRefusal(String refusal) {
        return "chat.losttales.channel.role_unavailable".equals(refusal);
    }

    public static Routing route(EntityPlayerMP sender, ChatChannel channel, Fellowship fellowship,
                                String factionId) {
        return route(sender, channel, fellowship, factionId, ChatSpeechRange.TALK);
    }

    public static Routing route(EntityPlayerMP sender, ChatChannel channel, Fellowship fellowship,
                                String factionId, ChatSpeechRange range) {
        List<EntityPlayerMP> recipients = new ArrayList<EntityPlayerMP>();
        List<EntityPlayerMP> online = onlinePlayers();
        ChatChannelGates gates = ChatChannelGates.current();
        boolean gated = gates.isGated(channel);
        boolean staffOnly = staffOnly(channel, gates);
        ChatRecipientRule rule = channel.getRecipientRule();
        double proximity = distanceSquared(range);
        for (EntityPlayerMP candidate : online) {
            if (candidate == null || candidate.getUniqueID() == null) {
                continue;
            }
            if (staffOnly) {
                if (!LostTalesPermissions.isOperator(candidate)) {
                    continue;
                }
            } else if (gated && !canRead(candidate, channel, ChatIdentitySelection.roles(candidate))) {
                continue;
            }
            boolean reached;
            switch (rule) {
                case EVERYONE:
                case OPERATORS:
                    reached = true;
                    break;
                case SELF:
                    reached = candidate == sender;
                    break;
                case CONSOLE_READERS:
                    reached = readsConsole(candidate);
                    break;
                case PROXIMITY:
                    reached = sender != null && candidate.dimension == sender.dimension
                            && candidate.getDistanceSqToEntity(sender) <= proximity;
                    break;
                case FELLOWSHIP:
                    reached = isCurrentOnlineFellowshipMember(candidate, fellowship);
                    break;
                case FACTION:
                    reached = ChatIdentitySelection.readsFaction(candidate, factionId);
                    break;
                default:
                    reached = false;
                    break;
            }
            if (reached) {
                recipients.add(candidate);
            }
        }
        return new Routing(recipients,
                audienceFor(channel, fellowship, factionId, idsOf(recipients)));
    }

    public static ChatHistory.Audience audienceFor(ChatChannel channel, Fellowship fellowship,
                                                   String factionId,
                                                   List<UUID> recipientIds) {
        ChatChannelGates.Gate gate = ChatChannelGates.current().gateOf(channel);
        boolean readGated = gate.isReadClosed() || !gate.getReadRoles().isEmpty();
        switch (channel.getRecipientRule()) {
            case EVERYONE:
                return readGated
                        ? ChatHistory.Audience.readers()
                        : ChatHistory.Audience.everyone();
            case OPERATORS:
            case CONSOLE_READERS:
                return ChatHistory.Audience.readers();
            case FELLOWSHIP:
                List<UUID> owners = new ArrayList<UUID>();
                if (fellowship != null) {
                    for (FellowshipMember member : fellowship.getMembers()) {
                        if (member != null && member.getOwnerId() != null) {
                            owners.add(member.getOwnerId());
                        }
                    }
                }
                return ChatHistory.Audience.fellowship(
                        fellowship == null ? null : fellowship.getFellowshipId(), owners);
            case FACTION:
                return ChatHistory.Audience.faction(factionId, readGated);
            case SELF:
            default:
                return ChatHistory.Audience.accounts(recipientIds, false);
        }
    }

    public static int playedRoles(EntityPlayerMP player) {
        RoleplayCharacter active = CharacterActiveResolver.get(player);
        return ChatAccountRoleResolver.resolve(player,
                active == null ? null : active.getCharacterId());
    }

    public static boolean readsConsole(EntityPlayerMP player) {
        return LostTalesPermissions.has(player, LostTalesCapability.CHAT_SERVER_LOG_READ);
    }

    public static String scopeValueOf(ChatChannel channel, Fellowship fellowship,
                                      String factionId) {
        if (channel == null) {
            return "";
        }
        if (channel.getScope() == ChatChannelScope.FACTION) {
            return factionId == null ? "" : factionId;
        }
        if (channel.getScope() == ChatChannelScope.FELLOWSHIP) {
            return fellowship == null || fellowship.getFellowshipId() == null
                    ? "" : fellowship.getFellowshipId().toString();
        }
        return "";
    }

    public static String factionOf(RoleplayCharacter character) {
        return LotrCharacterAdapter.factionIdOrUnaligned(
                character == null ? "" : character.getFactionId());
    }

    private static boolean isCurrentOnlineFellowshipMember(EntityPlayerMP player, Fellowship fellowship) {
        if (fellowship == null || player == null) {
            return false;
        }
        FellowshipMember member = fellowship.getMember(
                ChatIdentitySelection.playedId(player));
        return member != null && player.getUniqueID().equals(member.getOwnerId());
    }

    public static Map<String, Long> selectedFactions(EntityPlayerMP player) {
        Map<String, Long> owned = new HashMap<String, Long>();
        RoleplayCharacter played = ChatIdentitySelection.played(player);
        if (played != null) {
            owned.put(factionOf(played), Long.valueOf(played.getFactionSince()));
        }
        for (RoleplayCharacter character : ChatIdentitySelection.alsoRead(player)) {
            String factionId = factionOf(character);
            Long since = owned.get(factionId);
            if (since == null || character.getFactionSince() < since.longValue()) {
                owned.put(factionId, Long.valueOf(character.getFactionSince()));
            }
        }
        return owned;
    }

    private static List<RoleplayCharacter> charactersOf(EntityPlayerMP player) {
        if (player == null || player.worldObj == null) {
            return Collections.emptyList();
        }
        try {
            CharacterRoster roster = CharacterStorage.get(player.worldObj)
                    .getRoster(player.getUniqueID());
            return roster == null ? Collections.<RoleplayCharacter>emptyList()
                    : roster.getCharacters();
        } catch (RuntimeException unreadable) {
            return Collections.emptyList();
        }
    }

    public static Map<UUID, Integer> ownCharacterRoles(EntityPlayerMP player) {
        Map<UUID, Integer> roles = new LinkedHashMap<UUID, Integer>();
        ChatRoleCatalog catalog = ChatRoleCatalog.server();
        for (RoleplayCharacter character : charactersOf(player)) {
            UUID id = character == null ? null : character.getCharacterId();
            int mask = id == null ? 0
                    : ChatAccountRoleResolver.assignedMask(catalog, null, id);
            if (mask != 0) {
                roles.put(id, Integer.valueOf(mask));
            }
        }
        return roles;
    }

    private static double distanceSquared(ChatSpeechRange range) {
        double radius = (range == null ? ChatSpeechRange.TALK : range).blocks();
        return radius * radius;
    }

    @SuppressWarnings("unchecked")
    private static List<EntityPlayerMP> onlinePlayers() {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null
                || server.getConfigurationManager().playerEntityList == null) {
            return Collections.emptyList();
        }
        return server.getConfigurationManager().playerEntityList;
    }
}
