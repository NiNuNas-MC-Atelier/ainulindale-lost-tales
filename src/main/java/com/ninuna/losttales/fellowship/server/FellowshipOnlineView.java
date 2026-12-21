package com.ninuna.losttales.fellowship.server;

import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.storage.CharacterWorldData;
import com.ninuna.losttales.fellowship.model.FellowshipMember;
import com.ninuna.losttales.fellowship.sync.FellowshipMemberPresence;
import com.ninuna.losttales.fellowship.sync.FellowshipSnapshot;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class FellowshipOnlineView implements FellowshipSnapshot.Presence {

    static final class Online {
        final EntityPlayerMP player;
        final UUID gameplayId;
        final String characterName;
        final boolean ghost;

        private Online(EntityPlayerMP player, UUID gameplayId, String characterName,
                       boolean ghost) {
            this.player = player;
            this.gameplayId = gameplayId;
            this.characterName = characterName;
            this.ghost = ghost;
        }
    }

    private final Map<UUID, Online> byOwner;

    private FellowshipOnlineView(Map<UUID, Online> byOwner) {
        this.byOwner = byOwner;
    }

    static FellowshipOnlineView collect(CharacterWorldData characterData) {
        Map<UUID, Online> byOwner = new HashMap<UUID, Online>();
        MinecraftServer server = MinecraftServer.getServer();
        List<?> players = server == null || server.getConfigurationManager() == null
                ? null : server.getConfigurationManager().playerEntityList;
        if (players != null && characterData != null) {
            for (Object value : players) {
                if (!(value instanceof EntityPlayerMP)
                        || !LostTalesServerPlayers.isServerPlayer((EntityPlayerMP) value)) {
                    continue;
                }
                EntityPlayerMP player = (EntityPlayerMP) value;
                UUID ownerId = player.getUniqueID();
                CharacterRoster roster = characterData.getRoster(ownerId);
                RoleplayCharacter active = roster == null ? null : roster.getActiveCharacter();
                byOwner.put(ownerId, active != null && ownerId.equals(active.getOwnerId())
                        ? new Online(player, active.getCharacterId(), active.getName(), false)
                        : new Online(player, ownerId, "", true));
            }
        }
        return new FellowshipOnlineView(byOwner);
    }

    static FellowshipOnlineView none() {
        return new FellowshipOnlineView(Collections.<UUID, Online>emptyMap());
    }

    Online get(UUID ownerId) {
        return ownerId == null ? null : this.byOwner.get(ownerId);
    }

    Collection<Online> all() {
        return this.byOwner.values();
    }

    @Override
    public FellowshipMemberPresence of(FellowshipMember member) {
        Online online = get(member.getOwnerId());
        return online == null ? FellowshipMemberPresence.AWAY
                : presenceOf(member.getIdentityId(), online.ghost ? null : online.gameplayId);
    }

    static FellowshipMemberPresence presenceOf(UUID memberId, UUID played) {
        if (played == null) {
            return FellowshipMemberPresence.GHOST;
        }
        return played.equals(memberId)
                ? FellowshipMemberPresence.HERE : FellowshipMemberPresence.ELSEWHERE;
    }

    @Override
    public String elsewhereName(FellowshipMember member) {
        Online online = get(member.getOwnerId());
        return online == null || online.ghost || member.getIdentityId().equals(online.gameplayId)
                ? "" : online.characterName;
    }
}
