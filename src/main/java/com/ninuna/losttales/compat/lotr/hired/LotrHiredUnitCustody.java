package com.ninuna.losttales.compat.lotr.hired;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.deletion.CharacterDeletionStorage;
import com.ninuna.losttales.character.deletion.CharacterDeletionWorldData;
import com.ninuna.losttales.character.identity.PlayableIdentity;
import com.ninuna.losttales.character.identity.PlayableIdentityResolver;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipRecord;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipStorage;
import com.ninuna.losttales.character.lore.ownership.LoreCharacterOwnershipWorldData;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import cpw.mods.fml.common.FMLLog;
import lotr.common.entity.npc.LOTREntityNPC;
import lotr.common.entity.npc.LOTRHiredNPCInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.util.List;
import java.util.UUID;

// Keeps every hired unit with the identity that hired it. The unit is released to the owner while
// that identity is active and parked otherwise. A deleted character's units stay parked and come
// back if it's restored. Once it's purged, they leave the owner's service.
public final class LotrHiredUnitCustody {

    private static volatile boolean failureLogged;

    private LotrHiredUnitCustody() {}

    public static void park(EntityPlayerMP owner, PlayableIdentity outgoing,
                            CharacterRoster roster) {
        settleLoaded(owner, outgoing, null, roster);
    }

    public static void settle(EntityPlayerMP owner, PlayableIdentity active,
                              CharacterRoster roster) {
        settleLoaded(owner, active, active, roster);
    }

    public static void settleJoined(Entity entity) {
        try {
            LOTREntityNPC unit = activeHiredUnit(entity);
            if (unit == null || !LotrHiredUnitInfoAccess.isAvailable()) {
                return;
            }
            LotrHiredUnitTag tag = LotrHiredUnitTag.read(unit);
            UUID hiring = LotrHiredUnitInfoAccess.hiringUuid(unit.hiredNPCInfo);
            EntityPlayerMP owner = LostTalesServerPlayers.findOnline(tag == null ? hiring
                    : LotrHiredUnitCustodyRule.answersTo(tag.getOwnerId(),
                            figureHolder(unit.worldObj, tag.getCharacterId())));
            if (owner == null) {
                return;
            }
            if (tag != null && !owner.getUniqueID().equals(tag.getOwnerId())) {
                tag = new LotrHiredUnitTag(owner.getUniqueID(), tag.getCharacterId());
                tag.write(unit);
            }
            PlayableIdentityResolver.Resolution resolution =
                    PlayableIdentityResolver.resolve(owner);
            if (!resolution.isAvailable()) {
                return;
            }
            if (tag == null) {
                LotrHiredUnitTag.of(resolution.getIdentity()).write(unit);
                return;
            }
            settleUnit(unit, tag, owner.getUniqueID(),
                    LotrHiredUnitTag.identityKey(resolution.getIdentity()),
                    resolution.getRoster());
        } catch (Throwable throwable) {
            logFailure(throwable);
        }
    }

    private static void settleLoaded(EntityPlayerMP owner, PlayableIdentity claim,
                                     PlayableIdentity active, CharacterRoster roster) {
        try {
            if (owner == null || !LotrHiredUnitInfoAccess.isAvailable()) {
                return;
            }
            MinecraftServer server = MinecraftServer.getServer();
            if (server == null || server.worldServers == null) {
                return;
            }
            UUID ownerId = owner.getUniqueID();
            String activeKey = LotrHiredUnitTag.identityKey(active);
            for (WorldServer world : server.worldServers) {
                if (world == null) {
                    continue;
                }
                List<?> entities = world.loadedEntityList;
                for (int index = 0; index < entities.size(); index++) {
                    Object value = entities.get(index);
                    LOTREntityNPC unit = value instanceof Entity
                            ? activeHiredUnit((Entity)value) : null;
                    if (unit == null) {
                        continue;
                    }
                    LotrHiredUnitTag tag = LotrHiredUnitTag.read(unit);
                    if (tag == null) {
                        if (claim == null || !ownerId.equals(
                                LotrHiredUnitInfoAccess.hiringUuid(unit.hiredNPCInfo))) {
                            continue;
                        }
                        tag = LotrHiredUnitTag.of(claim);
                        tag.write(unit);
                    } else if (!ownerId.equals(tag.getOwnerId())) {
                        if (!ownerId.equals(figureHolder(world, tag.getCharacterId()))) {
                            continue;
                        }
                        tag = new LotrHiredUnitTag(ownerId, tag.getCharacterId());
                        tag.write(unit);
                    }
                    settleUnit(unit, tag, ownerId, activeKey, roster);
                }
            }
        } catch (Throwable throwable) {
            logFailure(throwable);
        }
    }

    private static void settleUnit(LOTREntityNPC unit, LotrHiredUnitTag tag, UUID ownerId,
                                   String activeKey, CharacterRoster roster) {
        LOTRHiredNPCInfo info = unit.hiredNPCInfo;
        if (tag.getCharacterId() != null && roster != null
                && roster.getCharacter(tag.getCharacterId()) == null
                && isGoneForGood(unit.worldObj, tag.getCharacterId())) {
            // The hiring character was purged, so the unit leaves its owner's service. LOTR tells
            // the owner, who is online while their units are settled.
            LotrHiredUnitInfoAccess.setHiringUuid(info, ownerId);
            info.dismissUnit(false);
            return;
        }
        UUID hiring = LotrHiredUnitInfoAccess.hiringUuid(info);
        LotrHiredUnitCustodyRule.Action action = LotrHiredUnitCustodyRule.decide(
                tag.identityKey(), activeKey, ownerId, hiring);
        if (action != LotrHiredUnitCustodyRule.Action.LEAVE) {
            LotrHiredUnitInfoAccess.setHiringUuid(info,
                    LotrHiredUnitCustodyRule.hiringUuidAfter(action, ownerId, hiring));
        }
    }

    private static boolean isGoneForGood(World world, UUID characterId) {
        try {
            CharacterDeletionWorldData deletions = CharacterDeletionStorage.get(world);
            LoreCharacterOwnershipWorldData figures = LoreCharacterOwnershipStorage.get(world);
            if (deletions.isReadOnlyForNewerVersion() || figures.isReadOnly()) {
                return false;
            }
            return deletions.getTombstone(characterId) == null
                    && figures.getRecordByCharacterId(characterId) == null;
        } catch (RuntimeException unreadable) {
            return false;
        }
    }

    private static UUID figureHolder(World world, UUID characterId) {
        if (world == null || characterId == null) {
            return null;
        }
        try {
            LoreCharacterOwnershipRecord record = LoreCharacterOwnershipStorage.get(world)
                    .getRecordByCharacterId(characterId);
            return record == null || !record.isClaimed() ? null : record.getOwnerId();
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    static LOTREntityNPC activeHiredUnit(Entity entity) {
        if (!(entity instanceof LOTREntityNPC) || entity.worldObj == null
                || entity.worldObj.isRemote) {
            return null;
        }
        LOTREntityNPC unit = (LOTREntityNPC)entity;
        return unit.hiredNPCInfo != null && unit.hiredNPCInfo.isActive ? unit : null;
    }

    private static void logFailure(Throwable throwable) {
        if (failureLogged) {
            return;
        }
        failureLogged = true;
        FMLLog.warning("[%s] Hired unit custody failed, later failures are not logged: %s",
                LostTalesMetaData.MOD_ID, throwable);
    }
}
