package com.ninuna.losttales.chat.server;

import com.mojang.authlib.GameProfile;
import com.ninuna.losttales.character.identity.PlayableIdentity;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.server.CharacterJoin;
import com.ninuna.losttales.character.server.KnownAccounts;
import com.ninuna.losttales.character.state.CharacterLastSeen;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.chat.ChatAccountRole;
import com.ninuna.losttales.chat.ChatChannel;
import com.ninuna.losttales.chat.ChatFellowship;
import com.ninuna.losttales.chat.ChatPageIds;
import com.ninuna.losttales.chat.ChatChannelAccess;
import com.ninuna.losttales.chat.ChatChannelGates;
import com.ninuna.losttales.chat.ChatPresenceIdentity;
import com.ninuna.losttales.chat.ChatRecipientRule;
import com.ninuna.losttales.chat.ChatRolePresentation;
import com.ninuna.losttales.chat.ChatSpeechRange;
import com.ninuna.losttales.accessory.effect.AccessoryEffectService;
import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissions;
import com.ninuna.losttales.compat.discord.DiscordMemberDirectory;
import com.ninuna.losttales.compat.discord.LostTalesDiscordBridge;
import com.ninuna.losttales.compat.lotr.LotrFactionColors;
import com.ninuna.losttales.gui.style.LostTalesColors;
import com.ninuna.losttales.network.packet.LostTalesChatMembersPacket;
import com.ninuna.losttales.network.packet.LostTalesChatMembersRequestPacket;
import com.ninuna.losttales.network.packet.LostTalesChatMessagePacket;
import com.ninuna.losttales.fellowship.model.Fellowship;
import com.ninuna.losttales.fellowship.model.FellowshipMember;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.storage.IPlayerFileData;

public final class ChatMemberDirectory {
    public static final String ABSENT_GROUP = "";
    static final long ABSENT_REFRESH_MILLIS = 15000L;
    static final long OFFLINE_WINDOW_MILLIS = 30L * 24L * 3600000L;

    private static final Map<String, Absentees> ABSENT = new HashMap<String, Absentees>();
    private static final String DISCORD_NAME = "Discord";

    public static final class Answer {
        public static final Answer NONE = new Answer(
                Collections.<LostTalesChatMembersPacket.Member>emptyList(), 0);

        public final List<LostTalesChatMembersPacket.Member> members;
        public final int unlisted;

        Answer(List<LostTalesChatMembersPacket.Member> members, int unlisted) {
            this.members = Collections.unmodifiableList(members);
            this.unlisted = unlisted;
        }
    }

    static final class Absentee {
        final String key;
        final LostTalesChatMembersPacket.Member member;

        Absentee(String key, LostTalesChatMembersPacket.Member member) {
            this.key = key;
            this.member = member;
        }
    }

    private static final class Absentees {
        final long readAt;
        final List<Absentee> list;

        Absentees(long readAt, List<Absentee> list) {
            this.readAt = readAt;
            this.list = list;
        }
    }

    private ChatMemberDirectory() {}

    public static LostTalesChatMembersPacket listFor(EntityPlayerMP viewer,
            LostTalesChatMembersRequestPacket request) {
        ChatChannel channel = request.getChannel();
        Answer answer = channel == ChatChannel.WHISPER
                ? answerForWhisper(viewer, request.getPartnerAccount(),
                        request.getPartnerIdentity(),
                        request.getPartnerCharacterId(),
                        request.getHeldCharacterId())
                : answerFor(viewer, channel,
                        ChatPageIds.scopeOf(request.getConversationKey()),
                        request.getRange());
        return new LostTalesChatMembersPacket(channel,
                request.getConversationKey(), answer.members, answer.unlisted);
    }

    public static Answer answerFor(EntityPlayerMP viewer, ChatChannel channel,
                                   String scope) {
        return answerFor(viewer, channel, scope, ChatSpeechRange.TALK);
    }

    public static Answer answerFor(EntityPlayerMP viewer, ChatChannel channel,
                                   String scope, ChatSpeechRange range) {
        if (viewer == null || channel == null || channel == ChatChannel.WHISPER
                || !ChatChannelPolicy.canRead(viewer, channel,
                        ChatIdentitySelection.roles(viewer))) {
            return Answer.NONE;
        }
        boolean inCharacter = ChatRolePresentation.isInCharacter(channel);
        if (channel.getRecipientRule() == ChatRecipientRule.SELF) {
            RoleplayCharacter speaking = inCharacter
                    ? ChatIdentitySelection.played(viewer) : null;
            List<LostTalesChatMembersPacket.Member> alone =
                    new ArrayList<LostTalesChatMembersPacket.Member>(2);
            alone.add(isShown(viewer, speaking)
                    ? present(viewer, speaking, channel, inCharacter)
                    : absentAs(viewer, speaking, channel).member);
            alone.add(serverMember());
            Collections.sort(alone, LostTalesChatMembersPacket.ORDER);
            return new Answer(alone, 0);
        }
        Fellowship fellowship = channel.getAccess() == ChatChannelAccess.FELLOWSHIP_MEMBERSHIP
                ? ChatIdentitySelection.fellowship(viewer, ChatFellowship.idOf(scope)) : null;
        if (channel.getAccess() == ChatChannelAccess.FELLOWSHIP_MEMBERSHIP
                && fellowship == null) {
            return Answer.NONE;
        }
        String factionId = ChatChannelPolicy.factionOf(
                ChatIdentitySelection.played(viewer));
        if (channel.getRecipientRule() == ChatRecipientRule.FACTION
                && scope != null && scope.length() > 0) {
            if (!ChatIdentitySelection.readsFaction(viewer, scope)) {
                return Answer.NONE;
            }
            factionId = scope;
        }
        List<LostTalesChatMembersPacket.Member> present =
                new ArrayList<LostTalesChatMembersPacket.Member>();
        Set<String> presentKeys = new HashSet<String>();
        List<EntityPlayerMP> reached = new ArrayList<EntityPlayerMP>(
                ChatChannelPolicy.route(viewer, channel, fellowship, factionId,
                        ChatSpeechRange.forChannel(channel, range)).recipients);
        if (!reached.contains(viewer)) {
            reached.add(viewer);
        }
        boolean nearby = ChatSpeechRange.appliesTo(channel);
        boolean staff = nearby && LostTalesPermissions.has(viewer,
                LostTalesCapability.CHAT_MODERATE);
        for (EntityPlayerMP member : reached) {
            if (member == null || member.getUniqueID() == null) {
                continue;
            }
            if (nearby && hidesUnseen(member == viewer, staff,
                    AccessoryEffectService.isConcealed(member))) {
                continue;
            }
            for (RoleplayCharacter character : identitiesIn(member, channel,
                    factionId, inCharacter)) {
                if (isShown(member, character)) {
                    present.add(present(member, character, channel, inCharacter));
                    presentKeys.add(keyOf(member, character));
                }
            }
        }
        present.add(serverMember());
        List<Absentee> absent = absenteesOf(viewer, channel, fellowship, factionId,
                inCharacter);
        for (RoleplayCharacter viewerAs : identitiesIn(viewer, channel,
                factionId, inCharacter)) {
            if (!presentKeys.contains(keyOf(viewer, viewerAs))) {
                absent = with(absent, absentAs(viewer, viewerAs, channel));
            }
        }
        List<Absentee> discordAbsent = new ArrayList<Absentee>();
        for (DiscordMemberDirectory.Seen seen : LostTalesDiscordBridge.getInstance()
                .membersSeeing(channel, factionId)) {
            UUID senderId = LostTalesChatMessagePacket.discordSenderId(seen.userId);
            if (LostTalesChatMessagePacket.DISCORD_SENDER_ID.equals(senderId)) {
                continue;
            }
            LostTalesChatMembersPacket.Member member = discordMember(senderId, seen);
            if (member.isOnline()) {
                present.add(member);
                presentKeys.add(accountKey(senderId));
            } else {
                discordAbsent.add(new Absentee(accountKey(senderId), member));
            }
        }
        if (!discordAbsent.isEmpty()) {
            discordAbsent.addAll(absent);
            Collections.sort(discordAbsent, BY_NAME);
            absent = discordAbsent;
        }
        return assemble(present, absent, presentKeys,
                LostTalesChatMembersPacket.MAX_MEMBERS);
    }

    static boolean hidesUnseen(boolean self, boolean staff, boolean concealed) {
        return concealed && !self && !staff;
    }

    public static Answer answerForWhisper(EntityPlayerMP viewer,
                                          String partnerAccount,
                                          String partnerIdentity,
                                          UUID partnerCharacterId,
                                          UUID heldCharacterId) {
        MinecraftServer server = MinecraftServer.getServer();
        if (viewer == null || server == null
                || server.getConfigurationManager() == null) {
            return Answer.NONE;
        }
        ChatChannel channel = ChatChannel.WHISPER;
        List<LostTalesChatMembersPacket.Member> present =
                new ArrayList<LostTalesChatMembersPacket.Member>();
        List<Absentee> absent = new ArrayList<Absentee>();
        Set<String> presentKeys = new HashSet<String>();
        CharacterRoster ownRoster = rosterOf(viewer, viewer.getUniqueID());
        RoleplayCharacter held = ownRoster == null || heldCharacterId == null
                ? null : ownRoster.getCharacter(heldCharacterId);
        if (isHere(viewer, held)) {
            present.add(present(viewer, held, channel, true));
            presentKeys.add(keyOf(viewer, held));
        } else {
            absent.add(absentAs(viewer, held, channel));
        }
        present.add(serverMember());
        String named = partnerAccount == null ? "" : partnerAccount.trim();
        if (named.length() > 0) {
            EntityPlayerMP online = server.getConfigurationManager().func_152612_a(named);
            UUID owner = online != null ? online.getUniqueID()
                    : KnownAccounts.ownerNamed(viewer.worldObj, named);
            CharacterRoster roster = owner == null ? null : rosterOf(viewer, owner);
            RoleplayCharacter character = identityIn(roster, partnerCharacterId,
                    partnerIdentity, named);
            if (online != null && online != viewer && isHere(online, character)) {
                present.add(present(online, character, channel, true));
                presentKeys.add(keyOf(online, character));
            } else if (owner != null && !owner.equals(viewer.getUniqueID())) {
                String account = online != null ? accountOf(online)
                        : KnownAccounts.nameOf(owner);
                Absentee partner = whisperPartner(channel, owner,
                        account.length() > 0 ? account : named, character,
                        character == null || CharacterLastSeen.seenWithin(
                                viewer.worldObj, character.getCharacterId(),
                                OFFLINE_WINDOW_MILLIS));
                if (partner != null) {
                    absent.add(partner);
                }
            }
        }
        Collections.sort(absent, BY_NAME);
        return assemble(present, absent, presentKeys,
                LostTalesChatMembersPacket.MAX_MEMBERS);
    }

    static Absentee whisperPartner(ChatChannel channel, UUID owner,
                                   String account, RoleplayCharacter character,
                                   boolean seenLately) {
        if (character != null && seenLately) {
            return new Absentee(characterKey(character.getCharacterId()),
                    characterMember(owner, account, character));
        }
        return new Absentee(accountKey(owner), accountMember(channel, owner,
                account, 0));
    }

    static RoleplayCharacter identityIn(CharacterRoster roster, UUID characterId,
                                        String identityName, String accountName) {
        if (roster == null) {
            return null;
        }
        RoleplayCharacter byId = characterId == null ? null
                : roster.getCharacter(characterId);
        if (byId != null) {
            return byId;
        }
        String wanted = identityName == null ? "" : identityName.trim();
        if (wanted.length() == 0 || wanted.equalsIgnoreCase(accountName)) {
            return null;
        }
        for (RoleplayCharacter character : roster.getCharacters()) {
            if (character != null && character.getName() != null
                    && character.getName().trim().equalsIgnoreCase(wanted)) {
                return character;
            }
        }
        return null;
    }

    static Answer assemble(List<LostTalesChatMembersPacket.Member> present,
                           List<Absentee> absent, Set<String> presentKeys,
                           int most) {
        List<LostTalesChatMembersPacket.Member> listed =
                new ArrayList<LostTalesChatMembersPacket.Member>(present);
        Collections.sort(listed, LostTalesChatMembersPacket.ORDER);
        if (listed.size() > most) {
            listed = new ArrayList<LostTalesChatMembersPacket.Member>(
                    listed.subList(0, most));
        }
        int unlisted = 0;
        for (Absentee absentee : absent) {
            if (presentKeys.contains(absentee.key)) {
                continue;
            }
            if (listed.size() < most) {
                listed.add(absentee.member);
            } else {
                unlisted++;
            }
        }
        return new Answer(listed, unlisted);
    }

    static List<Absentee> with(List<Absentee> absent, Absentee one) {
        for (Absentee absentee : absent) {
            if (absentee.key.equals(one.key)) {
                return absent;
            }
        }
        List<Absentee> joined = new ArrayList<Absentee>(absent.size() + 1);
        joined.addAll(absent);
        joined.add(one);
        Collections.sort(joined, BY_NAME);
        return joined;
    }

    public static void clear() {
        ABSENT.clear();
    }

    private static List<Absentee> absenteesOf(EntityPlayerMP viewer,
                                              ChatChannel channel, Fellowship fellowship,
                                              String factionId,
                                              boolean inCharacter) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || viewer.worldObj == null) {
            return Collections.emptyList();
        }
        if (channel.getAccess() == ChatChannelAccess.FELLOWSHIP_MEMBERSHIP) {
            return fellowshipAbsentees(server, viewer, fellowship);
        }
        if (channel.getRecipientRule() == ChatRecipientRule.PROXIMITY) {
            return Collections.emptyList();
        }
        boolean byFaction = channel.getRecipientRule() == ChatRecipientRule.FACTION;
        String key = channel.getId() + '|' + (byFaction ? factionId : "");
        long now = System.currentTimeMillis();
        Absentees kept = ABSENT.get(key);
        if (kept == null || now < kept.readAt
                || now - kept.readAt >= ABSENT_REFRESH_MILLIS) {
            kept = new Absentees(now, readAbsentees(server, viewer, channel,
                    byFaction ? factionId : null, inCharacter));
            ABSENT.put(key, kept);
        }
        return kept.list;
    }

    private static List<Absentee> readAbsentees(MinecraftServer server,
                                                EntityPlayerMP viewer,
                                                ChatChannel channel,
                                                String factionId,
                                                boolean inCharacter) {
        Collection<CharacterRoster> rosters;
        try {
            rosters = CharacterStorage.get(viewer.worldObj).getRosters();
        } catch (RuntimeException unreadable) {
            return Collections.emptyList();
        }
        Map<UUID, CharacterRoster> known =
                new LinkedHashMap<UUID, CharacterRoster>();
        for (CharacterRoster roster : rosters) {
            if (roster != null && roster.getOwnerId() != null) {
                known.put(roster.getOwnerId(), roster);
            }
        }
        for (UUID account : playerFileIds(viewer.worldObj)) {
            if (!known.containsKey(account)) {
                known.put(account, null);
            }
        }
        ChatChannelGates gates = ChatChannelGates.current();
        Set<UUID> operatorVoices = ChatHistory.authorsIn(ChatChannel.OPERATOR);
        List<Absentee> absent = new ArrayList<Absentee>();
        for (Map.Entry<UUID, CharacterRoster> entry : known.entrySet()) {
            UUID owner = entry.getKey();
            CharacterRoster roster = entry.getValue();
            String account = KnownAccounts.nameOf(owner);
            if (account.length() == 0) {
                continue;
            }
            ChatAbsentReader reader = new ChatAbsentReader(server,
                    new GameProfile(owner, account),
                    operatorVoices.contains(owner));
            if (!reader.mayJoin()) {
                continue;
            }
            if (!inCharacter) {
                if (seenLately(viewer.worldObj, owner, roster)
                        && ChatChannelPolicy.canRead(reader, channel,
                        reader.accountRoles(), gates)) {
                    absent.add(new Absentee(accountKey(owner),
                            accountMember(channel, owner, account,
                                    reader.accountRoles())));
                }
                continue;
            }
            if (roster == null) {
                continue;
            }
            for (RoleplayCharacter character : roster.getCharacters()) {
                UUID characterId = character == null ? null
                        : character.getCharacterId();
                if (characterId == null || (factionId != null
                        && !factionId.equals(ChatChannelPolicy.factionOf(character)))
                        || !CharacterLastSeen.seenWithin(viewer.worldObj, characterId,
                                OFFLINE_WINDOW_MILLIS)
                        || !ChatChannelPolicy.canRead(reader, channel,
                                reader.rolesAs(characterId), gates)) {
                    continue;
                }
                absent.add(new Absentee(characterKey(characterId),
                        characterMember(owner, account, character)));
            }
        }
        Collections.sort(absent, BY_NAME);
        return absent;
    }

    private static boolean seenLately(World world, UUID owner,
                                      CharacterRoster roster) {
        if (CharacterLastSeen.seenWithin(world, owner, OFFLINE_WINDOW_MILLIS)) {
            return true;
        }
        if (roster == null) {
            return false;
        }
        for (RoleplayCharacter character : roster.getCharacters()) {
            if (character != null && character.getCharacterId() != null
                    && CharacterLastSeen.seenWithin(world,
                            character.getCharacterId(), OFFLINE_WINDOW_MILLIS)) {
                return true;
            }
        }
        return false;
    }

    private static List<UUID> playerFileIds(World world) {
        List<UUID> ids = new ArrayList<UUID>();
        try {
            IPlayerFileData files = world == null ? null
                    : world.getSaveHandler().getSaveHandler();
            String[] names = files == null ? null : files.getAvailablePlayerDat();
            if (names == null) {
                return ids;
            }
            for (String name : names) {
                try {
                    ids.add(UUID.fromString(name));
                } catch (IllegalArgumentException notAPlayerFile) {
                    // A temp file or something a tool left there. It belongs to nobody.
                }
            }
        } catch (RuntimeException unreadable) {
            ids.clear();
        }
        return ids;
    }

    private static List<Absentee> fellowshipAbsentees(MinecraftServer server,
                                                 EntityPlayerMP viewer,
                                                 Fellowship fellowship) {
        List<Absentee> absent = new ArrayList<Absentee>();
        if (fellowship == null) {
            return absent;
        }
        for (FellowshipMember member : fellowship.getMembers()) {
            UUID owner = member == null ? null : member.getOwnerId();
            UUID characterId = member == null ? null : member.getIdentityId();
            if (owner == null || characterId == null) {
                continue;
            }
            CharacterRoster roster = rosterOf(viewer, owner);
            String account = KnownAccounts.nameOf(owner);
            if (account.length() == 0 || !new ChatAbsentReader(server,
                    new GameProfile(owner, account), false).mayJoin()) {
                continue;
            }
            RoleplayCharacter character = roster == null ? null
                    : roster.getCharacter(characterId);
            if (character != null) {
                absent.add(new Absentee(characterKey(characterId),
                        characterMember(owner, account, character)));
            } else if (member.getCharacterName() != null
                    && member.getCharacterName().trim().length() > 0) {
                int color = ChatRolePresentation.unassignedColor();
                absent.add(new Absentee(characterKey(characterId),
                        new LostTalesChatMembersPacket.Member(owner, account,
                                characterId, member.getCharacterName().trim(),
                                color, "", "", color, ABSENT_GROUP, "", 0,
                                false)));
            }
        }
        Collections.sort(absent, BY_NAME);
        return absent;
    }

    private static List<RoleplayCharacter> identitiesIn(EntityPlayerMP player,
                                                       ChatChannel channel,
                                                       String factionId,
                                                       boolean inCharacter) {
        List<RoleplayCharacter> identities = new ArrayList<RoleplayCharacter>(2);
        RoleplayCharacter played = ChatIdentitySelection.played(player);
        if (!inCharacter) {
            identities.add(null);
            return identities;
        }
        boolean byFaction = channel.getRecipientRule() == ChatRecipientRule.FACTION;
        if (played != null && (!byFaction
                || ChatChannelPolicy.factionOf(played).equals(factionId))) {
            identities.add(played);
        }
        if (ChatRolePresentation.speaksAsPlayedCharacter(channel)) {
            return identities;
        }
        for (RoleplayCharacter character : ChatIdentitySelection.alsoRead(player)) {
            if (!byFaction || ChatChannelPolicy.factionOf(character).equals(factionId)) {
                identities.add(character);
            }
        }
        return identities;
    }

    private static boolean isHere(EntityPlayerMP player,
                                  RoleplayCharacter character) {
        if (character == null) {
            return isShown(player, null);
        }
        return ChatIdentitySelection.reads(player, character.getCharacterId())
                && isShown(player, character);
    }

    private static boolean isShown(EntityPlayerMP player,
                                   RoleplayCharacter character) {
        return ChatPresenceService.isShown(player.getUniqueID(),
                character == null ? ChatPresenceIdentity.ACCOUNT
                        : ChatPresenceIdentity.character(character.getCharacterId()));
    }

    private static Absentee absentAs(EntityPlayerMP player,
                                     RoleplayCharacter character,
                                     ChatChannel channel) {
        String account = accountOf(player);
        if (character != null) {
            return new Absentee(characterKey(character.getCharacterId()),
                    characterMember(player.getUniqueID(), account, character));
        }
        return new Absentee(accountKey(player.getUniqueID()),
                accountMember(channel, player.getUniqueID(), account,
                        ChatAccountRoleResolver.resolve(player)));
    }

    private static LostTalesChatMembersPacket.Member present(
            EntityPlayerMP member, RoleplayCharacter character,
            ChatChannel channel, boolean inCharacter) {
        String account = accountOf(member);
        int roles = ChatAccountRoleResolver.resolve(member,
                character == null ? null : character.getCharacterId());
        LostTalesChatPresentationResolver.Presentation presentation =
                LostTalesChatPresentationResolver.resolve(member, character);
        int nameColor = ChatRolePresentation.nameColor(channel,
                ChatRolePresentation.rolesShown(channel, roles),
                character == null, presentation.nameColor);
        String name = character == null ? account
                : PlayableIdentity.displayName(character, account);
        if (inCharacter) {
            String factionId = ChatChannelPolicy.factionOf(character);
            RoleplayCharacter played = ChatIdentitySelection.played(member);
            return new LostTalesChatMembersPacket.Member(member.getUniqueID(),
                    account, character == null ? null : character.getCharacterId(),
                    name, nameColor, character == null ? ""
                            : character.getSkinId(),
                    presentation.title, presentation.titleColor, factionId,
                    "", 0, true).withNotInWorld(character != null
                            && (played == null || !character.getCharacterId()
                                    .equals(played.getCharacterId())));
        }
        if (CharacterJoin.isWaiting(member)) {
            return new LostTalesChatMembersPacket.Member(member.getUniqueID(),
                    account, null, name, nameColor, "", "", nameColor,
                    LostTalesChatMembersPacket.GHOST_GROUP, "", 0, true);
        }
        ChatAccountRole role = ChatAccountRole.primary(
                ChatRolePresentation.rolesShown(channel, roles));
        return new LostTalesChatMembersPacket.Member(member.getUniqueID(),
                account, null, name, nameColor, "", "", nameColor,
                role.isNone() ? "" : role.getId(), "",
                role.isNone() ? 0 : rolePlace(role), true);
    }

    private static LostTalesChatMembersPacket.Member serverMember() {
        int color = LostTalesColors.rgb(LostTalesColors.ROSE_GRAY);
        return new LostTalesChatMembersPacket.Member(
                LostTalesChatMessagePacket.SERVER_SENDER_ID,
                LostTalesServerBroadcastHook.SERVER_NAME, null,
                LostTalesServerBroadcastHook.SERVER_NAME, color, "", "", color,
                LostTalesChatMembersPacket.SERVER_GROUP, "", 0, true);
    }

    private static LostTalesChatMembersPacket.Member discordMember(UUID senderId,
            DiscordMemberDirectory.Seen seen) {
        int color = LostTalesColors.rgb(LostTalesColors.ROSE_GRAY);
        boolean online = seen.status != null;
        String server = seen.guildName.length() > 0 ? seen.guildName : DISCORD_NAME;
        return new LostTalesChatMembersPacket.Member(senderId, seen.name, null,
                seen.name, color, "", "", color,
                online ? LostTalesChatMembersPacket.DISCORD_GROUP_PREFIX + seen.guildId
                        : ABSENT_GROUP,
                online ? server : "", 0, online);
    }

    private static LostTalesChatMembersPacket.Member characterMember(
            UUID owner, String account, RoleplayCharacter character) {
        int color = LotrFactionColors.forFactionId(character.getFactionId(),
                ChatRolePresentation.unassignedColor());
        return new LostTalesChatMembersPacket.Member(owner, account,
                character.getCharacterId(),
                PlayableIdentity.displayName(character, account), color,
                character.getSkinId(), character.getLotrTitle(), color,
                ABSENT_GROUP, "", 0, false);
    }

    private static LostTalesChatMembersPacket.Member accountMember(
            ChatChannel channel, UUID owner, String account, int roles) {
        int color = ChatRolePresentation.nameColor(channel,
                ChatRolePresentation.rolesShown(channel, roles), true, 0);
        return new LostTalesChatMembersPacket.Member(owner, account, null,
                account, color, "", "", color, ABSENT_GROUP, "", 0, false);
    }

    private static int rolePlace(ChatAccountRole role) {
        List<ChatAccountRole> all = ChatAccountRole.all();
        int place = all.indexOf(role);
        return place < 0 ? all.size() : place + 1;
    }

    private static String accountOf(EntityPlayerMP player) {
        return player.getGameProfile() == null
                ? player.getCommandSenderName()
                : player.getGameProfile().getName();
    }

    private static CharacterRoster rosterOf(EntityPlayerMP viewer, UUID owner) {
        if (viewer.worldObj == null || owner == null) {
            return null;
        }
        try {
            return CharacterStorage.get(viewer.worldObj).getRoster(owner);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    private static String keyOf(EntityPlayerMP player, RoleplayCharacter character) {
        return character == null ? accountKey(player.getUniqueID())
                : characterKey(character.getCharacterId());
    }

    private static String accountKey(UUID account) {
        return "a:" + account;
    }

    private static String characterKey(UUID characterId) {
        return "c:" + characterId;
    }

    private static final Comparator<Absentee> BY_NAME = new Comparator<Absentee>() {
        @Override
        public int compare(Absentee one, Absentee other) {
            int byName = one.member.getName().toLowerCase(Locale.ROOT).compareTo(
                    other.member.getName().toLowerCase(Locale.ROOT));
            return byName != 0 ? byName : one.key.compareTo(other.key);
        }
    };
}
