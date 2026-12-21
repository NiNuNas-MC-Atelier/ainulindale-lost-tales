package com.ninuna.losttales.quest;

import com.ninuna.losttales.compat.lotr.LotrNpcNames;
import com.ninuna.losttales.compat.lotr.LotrQuestReference;
import com.ninuna.losttales.compat.lotr.LotrQuestJournalAdapter;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerCatalog;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerHeightResolver;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerNamedAfter;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerNames;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerSource;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerRecord;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerStorage;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerSyncManager;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerVisibilityPolicy;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerWorldData;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerDefinition;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesMapMarkerDiscoveryPacket;
import com.ninuna.losttales.network.packet.LostTalesQuestSyncPacket;
import com.ninuna.losttales.quest.player.LostTalesQuestPlayerData;
import com.ninuna.losttales.quest.progress.LostTalesQuestHistoryEntry;
import com.ninuna.losttales.quest.progress.LostTalesQuestProgress;
import com.ninuna.losttales.world.map.waypoint.LostTalesMapMarkerWaypointUnlockHelper;
import com.ninuna.losttales.progression.ProgressionHooks;
import com.ninuna.losttales.progression.perk.Perks;
import com.ninuna.losttales.progression.skill.PerkEffect;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
public final class LostTalesQuestManager {

    private LostTalesQuestManager() {}

    static final String TAG_GAVE_QUEST = "LostTalesGaveQuest";

    public static void forgetUnheldMissives(EntityPlayer leaving) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        Set<String> held = new HashSet<String>();
        for (Object each
                : server.getConfigurationManager().playerEntityList) {
            if (each == leaving || !(each instanceof EntityPlayer)) {
                continue;
            }
            LostTalesQuestPlayerData data =
                    LostTalesQuestPlayerData.get((EntityPlayer)each);
            if (data == null) {
                continue;
            }
            for (LostTalesQuestDefinition quest
                    : data.getMissiveDefinitions()) {
                held.add(quest.getId());
            }
        }
        LostTalesQuestRegistry.retainMissives(held);
    }

    static void begin(EntityPlayerMP player, LostTalesQuestDefinition quest,
                      long timeLimitTicks, Entity giver) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || quest == null) {
            return;
        }
        String questId = quest.getId();
        LostTalesQuestStageDefinition firstStage = quest.getFirstStage();
        long acceptedWorldTime = player.worldObj.getTotalWorldTime();
        long limit = Math.max(timeLimitTicks,
                LostTalesQuestRules.timeLimitTicks(quest.getRules()));
        long deadlineWorldTime = limit > 0L ? acceptedWorldTime + limit : 0L;
        data.startQuest(questId, firstStage == null ? "" : firstStage.getId(),
                acceptedWorldTime, deadlineWorldTime);
        startStageClock(player, data, questId, firstStage);
        if (giver != null) {
            data.setQuestGiver(questId, giver.getUniqueID().toString(),
                    getEntityMarkerName(giver), entityKind(giver));
            giver.getEntityData().setBoolean(TAG_GAVE_QUEST, true);
        }
        if (LostTalesConfig.autoTrackQuestOnStart && !data.isQuestTracked(questId)) {
            data.trackQuestId(questId);
        }
        if (LostTalesConfig.autoRevealQuestMarkersOnStart) {
            revealQuestMarkers(player, quest, false);
        }
        if (scanProgressibleGatherObjectives(player, quest)
                || firstStage == null || firstStage.getObjectives().isEmpty()) {
            evaluateStageProgress(player, questId);
        }
        syncToClient(player);
    }

    public static boolean completeQuest(EntityPlayer player, String questId) {
        LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(questId);
        if (quest == null) {
            return false;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        LostTalesQuestProgress progress = data == null ? null
                : data.getActiveQuest(questId);
        long worldTime = player == null || player.worldObj == null ? 0L
                : player.worldObj.getTotalWorldTime();
        boolean changed = data != null && data.completeQuest(questId,
                worldTime, getCompletedOptionalObjectiveIds(quest, progress));
        if (changed) {
            revealQuestMarkers(player, quest, false);
            grantQuestRewards(player, quest, progress, -1);
            ProgressionHooks.questCompleted(player, quest);
            syncToClient(player);
        }
        return changed;
    }

    public static boolean resetQuest(EntityPlayer player, String questId) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        boolean changed = data != null && data.resetQuest(questId);
        if (changed) {
            sendQuestChat(player, "chat.losttales.quest.note.reset", questTitle(questId));
            syncToClient(player);
        }
        return changed;
    }

    public static boolean abandonQuest(EntityPlayer player, String questId) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        long worldTime = player == null || player.worldObj == null ? 0L
                : player.worldObj.getTotalWorldTime();
        boolean changed = data != null && data.abandonQuest(questId,
                "gui.losttales.quest.reason.abandoned", worldTime);
        if (changed) {
            syncToClient(player);
        }
        return changed;
    }


    // The id from the wire names nothing on its own. The quest has to be one this player is on now.
    public static boolean abandonOwnQuest(EntityPlayerMP player,
                                          String questId) {
        if (player == null || questId == null || questId.length() == 0
                || player.worldObj == null || player.worldObj.isRemote) {
            return false;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }
        if (LotrQuestReference.isLotrQuest(questId)) {
            boolean abandoned = LotrQuestJournalAdapter.abandon(player,
                    questId, data);
            if (abandoned) {
                syncToClient(player);
            }
            return abandoned;
        }
        return data.isQuestActive(questId) && abandonQuest(player, questId);
    }

    // A Lost Tales quest's History stays, since it decides whether the quest can be taken again.
    public static boolean clearFinishedQuest(EntityPlayerMP player,
                                             String questId) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote
                || !LotrQuestReference.isLotrQuest(questId)) {
            return false;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        boolean cleared = data != null
                && LotrQuestJournalAdapter.clear(player, questId, data);
        if (cleared) {
            syncToClient(player);
        }
        return cleared;
    }

    // A quest waiting for its giver is handed in to the one who gave it, beside the player and in
    // sight. Items are counted before any are taken, as on a normal hand-in.
    public static boolean handInFromConversation(EntityPlayerMP player,
                                                 String questId, int picked) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        LostTalesQuestProgress waiting = data == null || questId == null
                ? null : data.getActiveQuest(questId);
        if (waiting != null && waiting.isReturning()) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(questId);
            if (quest == null || !LostTalesQuestRules.returnsToGiver(quest)
                    || returnGiverInSight(player, quest, waiting) == null) {
                return false;
            }
            boolean completed = complete(player, quest, waiting, picked);
            if (completed) {
                syncToClient(player);
            }
            return completed;
        }
        LostTalesQuestDefinition quest = conversationQuest(player, questId);
        LostTalesQuestProgress progress = quest == null || data == null
                ? null : data.getActiveQuest(quest.getId());
        if (progress == null) {
            return false;
        }
        for (LostTalesQuestObjectiveDefinition objective
                : LostTalesQuestObjectiveSelection
                .getProgressibleObjectives(quest, progress)) {
            if (!LostTalesQuestObjectiveType.of(objective).isNpcVisit()
                    || LostTalesQuestObjectiveSelection.isComplete(
                            progress, objective)) {
                continue;
            }
            Entity recipient = nearbyNamed(player, objective.getParams());
            if (recipient != null
                    && handleTalkedTo(player, recipient, quest.getId())) {
                return true;
            }
        }
        return false;
    }

    private static LostTalesQuestDefinition conversationQuest(
            EntityPlayerMP player, String questId) {
        if (player == null || questId == null || questId.length() == 0
                || player.worldObj == null || player.worldObj.isRemote
                || LotrQuestReference.isLotrQuest(questId)) {
            return null;
        }
        LostTalesQuestDefinition quest =
                LostTalesQuestRegistry.getQuest(questId);
        return quest != null && nearbyQuestGiver(player, quest) != null
                ? quest : null;
    }

    public static boolean choose(EntityPlayerMP player, String questId, int choice) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        LostTalesQuestProgress progress = data == null || questId == null
                ? null : data.getActiveQuest(questId);
        LostTalesQuestDefinition quest = progress == null ? null
                : LostTalesQuestRegistry.getQuest(questId);
        if (quest == null || !progress.isChoosing()
                || returnGiverInSight(player, quest, progress) == null) {
            return false;
        }
        List<LostTalesQuestRules.Choice> choices = LostTalesQuestRules.choices(
                LostTalesQuestObjectiveSelection.getCurrentStage(quest, progress));
        if (choice < 0 || choice >= choices.size()) {
            return false;
        }
        String next = choices.get(choice).getNext();
        boolean changed = moveOn(player, quest, progress.copy(),
                LostTalesQuestRules.END.equals(next) ? quest.getStages().size()
                        : LostTalesQuestRules.stageIndexOf(quest, next));
        if (changed) {
            syncToClient(player);
        }
        return changed;
    }

    public static int handInAtBoard(EntityPlayerMP player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return 0;
        }
        int handedIn = 0;
        for (LostTalesQuestProgress progress : data.getActiveQuests()) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(progress.getQuestId());
            if (progress.isReturning() && LostTalesQuestRules.returnsToBoard(quest)
                    && complete(player, quest, progress, -1)) {
                handedIn++;
            }
        }
        if (handedIn > 0) {
            syncToClient(player);
        }
        return handedIn;
    }

    public static Entity returnGiverInSight(EntityPlayerMP player,
            LostTalesQuestDefinition quest, LostTalesQuestProgress progress) {
        if (player == null || quest == null || progress == null
                || player.worldObj == null) {
            return null;
        }
        @SuppressWarnings("unchecked")
        List<Entity> near = player.worldObj.getEntitiesWithinAABBExcludingEntity(
                player, player.boundingBox.expand(QuestStartGate.GIVER_REACH,
                        QuestStartGate.GIVER_REACH, QuestStartGate.GIVER_REACH));
        for (Entity candidate : near) {
            if (isReturnGiver(quest, progress, candidate, player)
                    && player.getDistanceSqToEntity(candidate)
                    <= QuestStartGate.GIVER_REACH * QuestStartGate.GIVER_REACH
                    && player.canEntityBeSeen(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public static boolean isReturnGiver(LostTalesQuestDefinition quest,
            LostTalesQuestProgress progress, Entity entity,
            EntityPlayerMP player) {
        if (entity == null || entity.isDead || progress == null) {
            return false;
        }
        String giverId = progress.getGiverId();
        return giverId.length() > 0
                ? giverId.equals(entity.getUniqueID().toString())
                : QuestStartGate.isGiver(quest, entity, player);
    }

    private static Entity nearbyQuestGiver(EntityPlayerMP player,
                                           LostTalesQuestDefinition quest) {
        Entity giver = nearbyNamed(player, quest.getInteraction());
        if (giver != null) {
            return giver;
        }
        for (LostTalesQuestStageDefinition stage : quest.getStages()) {
            for (LostTalesQuestObjectiveDefinition objective
                    : stage.getObjectives()) {
                if (!LostTalesQuestObjectiveType.of(objective).isNpcVisit()) {
                    continue;
                }
                Entity named = nearbyNamed(player, objective.getParams());
                if (named != null) {
                    return named;
                }
            }
        }
        return null;
    }

    private static Entity nearbyNamed(EntityPlayerMP player,
                                      Map<String, String> params) {
        if (!LostTalesQuestObjectiveMatcher.namesWhom(params)) {
            return null;
        }
        @SuppressWarnings("unchecked")
        List<Entity> near = player.worldObj.getEntitiesWithinAABBExcludingEntity(
                player, player.boundingBox.expand(QuestStartGate.GIVER_REACH,
                        QuestStartGate.GIVER_REACH, QuestStartGate.GIVER_REACH));
        for (Entity candidate : near) {
            if (LostTalesQuestObjectiveMatcher.matchesEntity(candidate, params)
                    && player.canEntityBeSeen(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public static boolean trackQuest(EntityPlayer player, String questId) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }
        boolean changed = LotrQuestReference.isLotrQuest(questId)
                ? LotrQuestJournalAdapter.track(player, questId, data)
                : data.trackQuestId(questId);
        if (changed) {
            sendQuestChat(player, "chat.losttales.quest.note.tracking", questTitle(questId));
            syncToClient(player);
        }
        return changed;
    }

    public static boolean untrackQuest(EntityPlayer player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }
        boolean changed = data.clearTrackedQuestId();
        if (changed) {
            LotrQuestJournalAdapter.clearNativeTracking(player);
            sendQuestChat(player, "chat.losttales.quest.note.untracked_all");
            syncToClient(player);
        }
        return changed;
    }

    public static boolean untrackQuest(EntityPlayer player, String questId) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || questId == null || questId.length() == 0) {
            return false;
        }
        boolean changed = LotrQuestReference.isLotrQuest(questId)
                ? LotrQuestJournalAdapter.untrack(player, questId, data)
                : data.untrackQuestId(questId);
        if (changed) {
            sendQuestChat(player, "chat.losttales.quest.note.untracked", questTitle(questId));
            syncToClient(player);
        }
        return changed;
    }

    public static Set<String> getTrackedQuestIds(EntityPlayer player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        return data == null ? Collections.<String>emptySet() : data.getTrackedQuestIds();
    }

    public static Set<String> getDiscoveredMarkerIds(EntityPlayer player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        return data == null ? Collections.<String>emptySet() : data.getDiscoveredMarkerIds();
    }

    public static String getTrackedMapMarkerId(EntityPlayer player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        return data == null ? "" : data.getTrackedMapMarkerId();
    }

    public static Collection<LostTalesMapMarkerDefinition> getGiverMarkers(EntityPlayer player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        return data == null ? Collections.<LostTalesMapMarkerDefinition>emptyList() : data.getGiverMarkers();
    }

    public static boolean revealQuestMarkers(EntityPlayer player, String questId) {
        LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(questId);
        if (quest == null) {
            sendQuestChat(player, "chat.losttales.quest.unknown", questId);
            return false;
        }
        boolean changed = revealQuestMarkers(player, quest, true);
        if (changed) {
            syncToClient(player);
        }
        return changed;
    }

    public static boolean revealMapMarker(EntityPlayer player, String markerId) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || markerId == null || markerId.trim().length() == 0) {
            return false;
        }
        markerId = LostTalesQuestMarkerHelper.normalizeMarkerId(markerId);
        boolean changed = data.discoverMarker(markerId);
        if (changed) {
            addLotrWaypointForDiscoveredMarker(player, markerId);
            LostTalesMapMarkerSyncManager.discoveryChanged(player, markerId);
            syncToClient(player);
        }
        return changed;
    }


    public static boolean revealQuestGiverMarker(EntityPlayer player, LostTalesQuestDefinition quest, Entity target, boolean sync) {
        if (player == null || quest == null || target == null || player.worldObj == null) {
            return false;
        }
        List<String> markerIds = LostTalesQuestMarkerHelper.collectQuestGiverMarkerIds(quest);
        if (markerIds.isEmpty()) {
            return false;
        }

        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }

        String name = getEntityMarkerName(target);
        String namedAfter = name.length() > 0 ? ""
                : LostTalesMapMarkerNamedAfter.entity(EntityList.getEntityString(target));
        if (name.length() == 0 && namedAfter.length() == 0) {
            name = LostTalesQuestWords.title(quest);
        }
        boolean changed = false;
        for (String markerId : markerIds) {
            LostTalesMapMarkerDefinition marker = giverMarker(markerId, name,
                    namedAfter, "blue",
                    target.worldObj == null ? player.worldObj.provider.dimensionId : target.worldObj.provider.dimensionId,
                    target.posX, target.posY, target.posZ);
            changed |= data.discoverGiverMarker(marker);
        }
        if (changed) {
            sendQuestChat(player, "chat.losttales.quest.note.marked",
                    LostTalesMapMarkerNames.component(markerIds.get(0), name,
                            namedAfter));
            if (sync) {
                syncToClient(player);
            }
        }
        return changed;
    }

    public static boolean revealQuestGiverMarker(EntityPlayer player, LostTalesQuestDefinition quest, Block block, int x, int y, int z, boolean sync) {
        if (player == null || quest == null || block == null || player.worldObj == null) {
            return false;
        }
        List<String> markerIds = LostTalesQuestMarkerHelper.collectQuestGiverMarkerIds(quest);
        if (markerIds.isEmpty()) {
            return false;
        }

        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }

        Object registeredName = Block.blockRegistry.getNameForObject(block);
        String namedAfter = registeredName == null ? ""
                : LostTalesMapMarkerNamedAfter.block(registeredName.toString());
        String name = namedAfter.length() > 0 ? "" : LostTalesQuestWords.title(quest);
        boolean changed = false;
        for (String markerId : markerIds) {
            LostTalesMapMarkerDefinition marker = giverMarker(markerId, name,
                    namedAfter, "yellow", player.worldObj.provider.dimensionId,
                    x + 0.5D, y + 0.5D, z + 0.5D);
            changed |= data.discoverGiverMarker(marker);
        }
        if (changed) {
            sendQuestChat(player, "chat.losttales.quest.note.marked",
                    LostTalesMapMarkerNames.component(markerIds.get(0), name,
                            namedAfter));
            if (sync) {
                syncToClient(player);
            }
        }
        return changed;
    }

    public static boolean forgetMapMarker(EntityPlayer player, String markerId) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || markerId == null || markerId.trim().length() == 0) {
            return false;
        }
        markerId = LostTalesQuestMarkerHelper.normalizeMarkerId(markerId);
        boolean changed = data.forgetMarker(markerId);
        if (changed) {
            LostTalesMapMarkerSyncManager.discoveryChanged(player, markerId);
            if (player instanceof EntityPlayerMP) {
                ensureLotrWaypointsForDiscoveredMapMarkers((EntityPlayerMP) player);
            }
            sendQuestChat(player, "chat.losttales.quest.note.unmarked", markerId);
            syncToClient(player);
        }
        return changed;
    }

    public static boolean trackMapMarker(EntityPlayer player, String markerId) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || markerId == null || markerId.trim().length() == 0) {
            return false;
        }
        markerId = LostTalesQuestMarkerHelper.normalizeMarkerId(markerId);
        LostTalesMapMarkerDefinition bundledMarker = LostTalesMapMarkerCatalog.getMarker(markerId);
        boolean knownGiverMarker = data.getGiverMarker(markerId) != null;
        if (!data.isMarkerDiscovered(markerId)) {
            if (bundledMarker != null && LostTalesMapMarkerCatalog.isVisibleByDefault(markerId)) {
                if (bundledMarker.isDiscoverable() && data.discoverMarker(markerId)) {
                    addLotrWaypointForDiscoveredMarker(player, bundledMarker);
                }
            } else {
                sendQuestChat(player, "chat.losttales.quest.marker_unknown", markerId);
                return false;
            }
        }
        if (bundledMarker == null && !knownGiverMarker) {
            sendQuestChat(player, "chat.losttales.quest.note.tracking_marker_id", markerId);
        }
        boolean changed = data.setTrackedMapMarkerId(markerId);
        if (changed) {
            sendQuestChat(player, "chat.losttales.quest.note.tracking_marker", markerId);
            syncToClient(player);
        }
        return changed;
    }

    public static boolean untrackMapMarker(EntityPlayer player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }
        boolean changed = data.clearTrackedMapMarkerId();
        if (changed) {
            sendQuestChat(player, "chat.losttales.quest.note.untracked_marker");
            syncToClient(player);
        }
        return changed;
    }

    public static boolean refreshGatherProgressFromInventory(EntityPlayerMP player) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote) {
            return false;
        }

        boolean changed = false;
        for (LostTalesQuestProgress progress : getActiveQuests(player)) {
            LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(progress.getQuestId());
            if (quest != null) {
                boolean questChanged = scanProgressibleGatherObjectives(player, quest);
                if (questChanged) {
                    evaluateStageProgress(player, quest.getId());
                    changed = true;
                }
            }
        }

        if (changed) {
            syncToClient(player);
        }
        return changed;
    }

    public static Collection<LostTalesQuestProgress> getActiveQuests(EntityPlayer player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        return data == null ? Collections.<LostTalesQuestProgress>emptyList() : data.getActiveQuests();
    }

    public static Set<String> getCompletedQuestIds(EntityPlayer player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        return data == null ? Collections.<String>emptySet() : data.getCompletedQuestIds();
    }

    public static void handleEntityKilled(EntityPlayerMP player, Entity victim,
            boolean shared) {
        if (player == null || victim == null || player.worldObj == null || player.worldObj.isRemote) {
            return;
        }

        boolean changed = false;
        for (LostTalesQuestProgress progress : getActiveQuests(player)) {
            LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(progress.getQuestId());
            if (quest == null) {
                continue;
            }

            for (LostTalesQuestObjectiveDefinition objective
                    : LostTalesQuestObjectiveSelection
                    .getProgressibleObjectives(quest, progress)) {
                if (!LostTalesQuestObjectiveType.KILL.is(objective)) {
                    continue;
                }
                if (shared && !allowsFellowshipSharing(quest, objective)) {
                    continue;
                }
                if (!LostTalesQuestObjectiveMatcher.matchesEntity(victim,
                        objective, player)) {
                    continue;
                }
                if (!isWithinKillPlace(player, victim, objective)) {
                    continue;
                }
                changed |= addObjectiveProgressAndEvaluate(player, quest, objective, 1);
            }
        }
        if (changed) {
            syncToClient(player);
        }
    }

    public static void handleItemReceived(EntityPlayerMP player, ItemStack received) {
        if (player == null || received == null || received.getItem() == null || player.worldObj == null || player.worldObj.isRemote) {
            return;
        }
        if (countGathered(player, received)) {
            syncToClient(player);
        }
    }

    private static boolean countGathered(EntityPlayerMP player, ItemStack received) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }
        boolean changed = false;
        for (LostTalesQuestProgress progress : getActiveQuests(player)) {
            LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(progress.getQuestId());
            if (quest == null) {
                continue;
            }

            for (LostTalesQuestObjectiveDefinition objective
                    : LostTalesQuestObjectiveSelection
                    .getProgressibleObjectives(quest, progress)) {
                if (!isGatherObjective(objective)
                        || !LostTalesQuestObjectiveMatcher.matchesItem(received, objective)) {
                    continue;
                }
                int target = LostTalesQuestObjectiveTextHelper.getObjectiveTargetCount(objective);
                int before = data.getObjectiveProgress(quest.getId(), objective.getId());
                changed |= setObjectiveProgressAndEvaluate(player, quest, objective,
                        GatherCount.counted(GatherCount.takes(objective), before,
                                countHeld(player, objective), target));
            }
        }
        return changed;
    }

    public static boolean handleTalkedTo(EntityPlayerMP player, Entity target) {
        return handleTalkedTo(player, target, null);
    }

    public static boolean handleTalkedTo(EntityPlayerMP player, Entity target,
                                         String onlyQuestId) {
        if (player == null || target == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return false;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }
        boolean changed = false;
        boolean answered = false;
        for (LostTalesQuestProgress progress : getActiveQuests(player)) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(progress.getQuestId());
            if (quest == null || (onlyQuestId != null
                    && !onlyQuestId.equals(quest.getId()))) {
                continue;
            }
            if (onlyQuestId == null
                    && LostTalesQuestConversation.of(quest).isHandedIn()) {
                continue;
            }
            for (LostTalesQuestObjectiveDefinition objective
                    : LostTalesQuestObjectiveSelection
                    .getProgressibleObjectives(quest, progress)) {
                LostTalesQuestObjectiveType type =
                        LostTalesQuestObjectiveType.of(objective);
                if (!type.isNpcVisit()
                        || LostTalesQuestObjectiveSelection.isComplete(
                                progress, objective)
                        || !LostTalesQuestObjectiveMatcher.matchesEntity(target,
                                objective, player)
                        || !isWithinObjectiveRadius(player, target, objective)) {
                    continue;
                }
                answered = true;
                if (type == LostTalesQuestObjectiveType.TALK) {
                    changed |= addObjectiveProgressAndEvaluate(player, quest,
                            objective, 1);
                    continue;
                }
                if (!handOver(player, Collections.singletonList(objective)).whole) {
                    sendQuestChat(player, "chat.losttales.quest.missing_items",
                            LostTalesQuestWords.titleComponent(quest));
                    continue;
                }
                setObjectiveProgressAndEvaluate(player, quest, objective,
                        LostTalesQuestObjectiveTextHelper.getObjectiveTargetCount(objective));
                changed = true;
            }
        }
        if (changed) {
            syncToClient(player);
        }
        return answered;
    }

    private static GatherCount.Taking handOver(EntityPlayerMP player,
            List<LostTalesQuestObjectiveDefinition> objectives) {
        GatherCount.Check[] checks = new GatherCount.Check[objectives.size()];
        int[] amounts = new int[objectives.size()];
        for (int index = 0; index < checks.length; index++) {
            final LostTalesQuestObjectiveDefinition objective = objectives.get(index);
            checks[index] = new GatherCount.Check() {
                @Override
                public boolean matches(ItemStack stack) {
                    return LostTalesQuestObjectiveMatcher.matchesItem(stack, objective);
                }
            };
            amounts[index] = LostTalesQuestObjectiveTextHelper
                    .getObjectiveTargetCount(objective);
        }
        GatherCount.Taking taking = GatherCount.take(
                player.inventory.mainInventory, player.inventory.getItemStack(),
                checks, amounts);
        if (!taking.whole) {
            return taking;
        }
        ItemStack[] inventory = player.inventory.mainInventory;
        for (int slot = 0; slot < inventory.length; slot++) {
            if (!ItemStack.areItemStacksEqual(inventory[slot],
                    taking.inventory[slot])) {
                inventory[slot] = taking.inventory[slot];
            }
        }
        if (!ItemStack.areItemStacksEqual(player.inventory.getItemStack(),
                taking.cursor)) {
            player.inventory.setItemStack(taking.cursor);
            player.updateHeldItem();
        }
        player.inventory.markDirty();
        player.inventoryContainer.detectAndSendChanges();
        if (player.openContainer != null
                && player.openContainer != player.inventoryContainer) {
            player.openContainer.detectAndSendChanges();
        }
        return taking;
    }

    public static void handleItemCrafted(EntityPlayerMP player, ItemStack crafted) {
        if (player == null || crafted == null || crafted.getItem() == null || player.worldObj == null || player.worldObj.isRemote) {
            return;
        }
        boolean changed = countGathered(player, crafted);
        int amount = Math.max(1, crafted.stackSize);
        for (LostTalesQuestProgress progress : getActiveQuests(player)) {
            LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(progress.getQuestId());
            if (quest == null) {
                continue;
            }

            for (LostTalesQuestObjectiveDefinition objective
                    : LostTalesQuestObjectiveSelection
                    .getProgressibleObjectives(quest, progress)) {
                if (!LostTalesQuestObjectiveType.CRAFT.is(objective)) {
                    continue;
                }
                if (!LostTalesQuestObjectiveMatcher.matchesItem(crafted, objective)) {
                    continue;
                }
                changed |= addObjectiveProgressAndEvaluate(player, quest, objective, amount);
            }
        }
        if (changed) {
            syncToClient(player);
        }
    }

    public static void handlePlayerTick(EntityPlayerMP player) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote) {
            return;
        }

        giveStartersToNewCharacter(player);
        boolean changed = failExpiredQuests(player);
        if (shouldScanMarkerDiscovery(player)) {
            changed |= discoverNearbyMapMarkers(player, false);
        }
        changed |= keepLotrWaypoints(player);
        if (changed) {
            syncToClient(player);
        }
    }

    // Only walks the markers when the discovered markers or LOTR's unlocked regions changed.
    private static boolean keepLotrWaypoints(EntityPlayerMP player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }
        if (waypointState(player, data).equals(data.getWaypointCheckSeen())) {
            return false;
        }
        boolean changed = ensureLotrWaypointsForDiscoveredMapMarkers(player);
        data.setWaypointCheckSeen(waypointState(player, data));
        return changed;
    }

    private static List<Object> waypointState(EntityPlayerMP player,
                                              LostTalesQuestPlayerData data) {
        return java.util.Arrays.<Object>asList(Integer.valueOf(data.getMarkerChanges()),
                LostTalesMapMarkerWaypointUnlockHelper.unlockedRegions(player));
    }

    public static boolean handleTravelProgress(EntityPlayerMP player,
            Entity source, boolean shared) {
        if (player == null || source == null || player.worldObj == null
                || player.worldObj.isRemote || source.worldObj == null
                || source.worldObj.provider.dimensionId
                != player.worldObj.provider.dimensionId) {
            return false;
        }
        boolean changed = false;
        for (LostTalesQuestProgress progress : getActiveQuests(player)) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(progress.getQuestId());
            if (quest == null) {
                continue;
            }
            for (LostTalesQuestObjectiveDefinition objective
                    : LostTalesQuestObjectiveSelection
                    .getProgressibleObjectives(quest, progress)) {
                if (!isGotoObjective(objective)
                        || shared && !allowsFellowshipSharing(quest, objective)) {
                    continue;
                }
                if (isAtObjectiveLocation(player, source, objective)) {
                    changed |= setObjectiveProgressAndEvaluate(
                            player, quest, objective, 1);
                }
            }
        }
        if (changed) {
            syncToClient(player);
        }
        return changed;
    }

    static void giveStartersToNewCharacter(EntityPlayerMP player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || data.wereStartersGiven()
                || data.isReadOnlyForNewerVersion()
                || player.getUniqueID().equals(com.ninuna.losttales.character
                        .identity.RoleplayCharacterIdentityHook.resolveGameplayId(player))
                || !data.markStartersGiven()) {
            return;
        }
        for (String part : LostTalesConfig.newCharacterStarterQuests.split(",")) {
            LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(part.trim());
            ItemStack starter = quest == null ? null
                    : QuestStarters.create(player.worldObj, quest);
            if (starter == null) {
                continue;
            }
            if (!player.inventory.addItemStackToInventory(starter)) {
                player.dropPlayerItemWithRandomChoice(starter, false);
            }
        }
        player.inventory.markDirty();
    }

    public static void handleDeath(Entity dead) {
        if (dead == null || dead.worldObj == null || dead.worldObj.isRemote) {
            return;
        }
        if (dead instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) dead;
            if (failQuestsOn(player, LostTalesQuestRules.FAIL_DEATH, null,
                    "gui.losttales.quest.reason.died")) {
                syncToClient(player);
            }
            return;
        }
        if (!dead.getEntityData().getBoolean(TAG_GAVE_QUEST)) {
            return;
        }
        String giverId = dead.getUniqueID().toString();
        FallenGiversWorldData fallen = FallenGiversWorldData.of(dead.worldObj);
        if (fallen != null) {
            fallen.record(giverId);
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        for (Object each : server.getConfigurationManager().playerEntityList) {
            if (each instanceof EntityPlayerMP && failQuestsOn((EntityPlayerMP) each,
                    LostTalesQuestRules.FAIL_GIVER_KILLED, giverId,
                    "gui.losttales.quest.reason.giver_killed")) {
                syncToClient((EntityPlayerMP) each);
            }
        }
    }

    private static boolean failQuestsOn(EntityPlayerMP player, String event,
                                        String giverId, String reason) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }
        FallenGiversWorldData fallen = giverId == null
                && LostTalesQuestRules.FAIL_GIVER_KILLED.equals(event)
                ? FallenGiversWorldData.of(player.worldObj) : null;
        long worldTime = player.worldObj.getTotalWorldTime();
        boolean changed = false;
        for (LostTalesQuestProgress progress : data.getActiveQuests()) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(progress.getQuestId());
            if (!LostTalesQuestRules.failsOn(quest, event)) {
                continue;
            }
            if (LostTalesQuestRules.FAIL_GIVER_KILLED.equals(event)
                    && !(giverId != null ? giverId.equals(progress.getGiverId())
                            : fallen != null && fallen.hasFallen(progress.getGiverId()))) {
                continue;
            }
            changed |= data.failQuest(progress.getQuestId(), reason, worldTime);
        }
        return changed;
    }

    public static boolean failExpiredQuests(EntityPlayerMP player) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote) {
            return false;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }

        long worldTime = player.worldObj.getTotalWorldTime();
        boolean changed = false;
        for (LostTalesQuestProgress progress : getActiveQuests(player)) {
            if (progress == null || !progress.isExpired(worldTime)) {
                continue;
            }
            String questId = progress.getQuestId();
            if (data.failQuest(questId, "gui.losttales.quest.reason.expired", worldTime)) {
                changed = true;
            }
        }
        return changed;
    }

    public static void refreshPlayerState(EntityPlayerMP player) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote) {
            return;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        boolean changed = data != null && data.pruneInvalidReferences();
        changed |= data != null && data.forgetEndedMissives();
        changed |= failExpiredQuests(player);
        changed |= failQuestsOn(player, LostTalesQuestRules.FAIL_GIVER_KILLED,
                null, "gui.losttales.quest.reason.giver_killed");
        for (LostTalesQuestProgress progress : getActiveQuests(player)) {
            LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(progress.getQuestId());
            if (quest != null) {
                changed |= scanProgressibleGatherObjectives(player, quest);
            }
        }
        changed |= discoverNearbyMapMarkers(player, false);
        changed |= ensureLotrWaypointsForDiscoveredMapMarkers(player);
        if (changed) {
            for (LostTalesQuestProgress progress : getActiveQuests(player)) {
                evaluateStageProgress(player, progress.getQuestId());
            }
        }
        syncToClient(player);
    }

    public static boolean ensureLotrWaypointsForDiscoveredMapMarkers(EntityPlayerMP player) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote) {
            return false;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }

        boolean changed =
                LostTalesMapMarkerWaypointUnlockHelper.reconcileBundledWaypointRegions(
                        player, data.getDiscoveredMarkerIds());
        for (String markerId : data.getDiscoveredMarkerIds()) {
            LostTalesMapMarkerDefinition marker =
                    data.getGiverMarker(markerId);
            if (marker == null) {
                LostTalesMapMarkerRecord record =
                        LostTalesMapMarkerStorage.get(player.worldObj)
                                .getRecord(markerId);
                marker = record != null
                        ? record.toDefinition()
                        : LostTalesMapMarkerCatalog.getMarker(markerId);
            }
            changed |= LostTalesMapMarkerWaypointUnlockHelper
                    .unlockWaypointForDiscoveredMarker(player, marker);
        }
        return changed;
    }

    public static boolean discoverNearbyMapMarkers(EntityPlayerMP player, boolean notifyVisibleMarkers) {
        if (!LostTalesConfig.autoDiscoverNearbyMapMarkers || player == null || player.worldObj == null || player.worldObj.isRemote) {
            return false;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }
        boolean changed = false;
        int playerDimension = player.worldObj.provider.dimensionId;
        LostTalesMapMarkerWorldData markerData =
                LostTalesMapMarkerStorage.get(player.worldObj);
        double reachScale = 1.0D + Perks.of(player).total(PerkEffect.DISCOVERY_RANGE);
        for (LostTalesMapMarkerRecord record
                : markerData.getDiscoveryCandidates(
                        playerDimension, player.posX, player.posZ, reachScale)) {
            if (record == null
                    || !LostTalesMapMarkerVisibilityPolicy.canView(
                            record, player)
                    || !record.isDiscoverable()
                    || data.isMarkerDiscovered(record.getId())) {
                continue;
            }
            double radius = Math.max(
                    1.0D, record.getDiscoveryRadius()) * reachScale;
            double dx = player.posX - record.getX();
            double markerY = record.getEffectiveY(
                    player.worldObj, player.posY);
            double dy = player.posY - markerY;
            double dz = player.posZ - record.getZ();
            if (dx * dx + dy * dy + dz * dz <= radius * radius) {
                if (data.discoverMarker(record.getId())) {
                    changed = true;
                    ProgressionHooks.markerDiscovered(player, record.getId(),
                            record.hasWaystone());
                    LostTalesMapMarkerSyncManager.discoveryChanged(
                            player, record.getId());
                    LostTalesMapMarkerDefinition marker =
                            record.toDefinition();
                    addLotrWaypointForDiscoveredMarker(player, marker);
                    sendMapMarkerDiscoveryNotification(player, marker);
                }
            }
        }
        return changed;
    }

    private static void sendMapMarkerDiscoveryNotification(EntityPlayerMP player, LostTalesMapMarkerDefinition marker) {
        if (player == null || marker == null || !marker.isDiscoverable()) {
            return;
        }
        LostTalesNetworkHandler.CHANNEL.sendTo(new LostTalesMapMarkerDiscoveryPacket(marker.getId(), marker.getName()), player);
    }

    private static boolean shouldScanMarkerDiscovery(EntityPlayerMP player) {
        if (!LostTalesConfig.autoDiscoverNearbyMapMarkers || player == null) {
            return false;
        }
        int interval = Math.max(20, LostTalesConfig.mapMarkerDiscoveryScanIntervalTicks);
        return player.ticksExisted % interval == 0;
    }

    private static boolean addObjectiveProgressAndEvaluate(EntityPlayerMP player, LostTalesQuestDefinition quest, LostTalesQuestObjectiveDefinition objective, int amount) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || quest == null || objective == null) {
            return false;
        }

        int target = LostTalesQuestObjectiveTextHelper.getObjectiveTargetCount(objective);
        int before = data.getObjectiveProgress(quest.getId(), objective.getId());
        if (before >= target) {
            return false;
        }

        int now = data.addObjectiveProgress(quest.getId(), objective.getId(), Math.max(1, amount), target);
        boolean changed = now != before;
        if (changed) {
            evaluateStageProgress(player, quest.getId());
        }
        return changed;
    }

    private static boolean setObjectiveProgressAndEvaluate(EntityPlayerMP player, LostTalesQuestDefinition quest, LostTalesQuestObjectiveDefinition objective, int value) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || quest == null || objective == null) {
            return false;
        }

        int before = data.getObjectiveProgress(quest.getId(), objective.getId());
        int target = LostTalesQuestObjectiveTextHelper.getObjectiveTargetCount(objective);
        int clamped = Math.min(value, target);
        if (before == clamped) {
            return false;
        }

        data.setObjectiveProgress(quest.getId(), objective.getId(), clamped);
        evaluateStageProgress(player, quest.getId());
        return true;
    }

    public static void settleHandOvers(EntityPlayerMP player) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || !data.hasHandOversDue()) {
            return;
        }
        boolean changed = false;
        for (String questId : data.takeHandOversDue()) {
            changed |= advance(player, questId, true);
        }
        if (changed) {
            syncToClient(player);
        }
    }

    public static boolean evaluateStageProgress(EntityPlayerMP player, String questId) {
        return advance(player, questId, false);
    }

    private static boolean advance(EntityPlayerMP player, String questId,
                                   boolean mayTake) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(questId);
        LostTalesQuestProgress progress = data == null ? null : data.getActiveQuest(questId);
        LostTalesQuestStageDefinition stage = LostTalesQuestObjectiveSelection
                .getCurrentStage(quest, progress);
        if (data == null || quest == null || progress == null || stage == null) {
            return false;
        }

        for (LostTalesQuestObjectiveDefinition objective : stage.getObjectives()) {
            if (objective.isOptional()) {
                continue;
            }
            int target = LostTalesQuestObjectiveTextHelper.getObjectiveTargetCount(objective);
            int current = progress.getObjectiveProgress(objective.getId());
            if (current < target) {
                return false;
            }
        }

        List<LostTalesQuestObjectiveDefinition> taking =
                new ArrayList<LostTalesQuestObjectiveDefinition>();
        for (LostTalesQuestObjectiveDefinition objective : stage.getObjectives()) {
            if (GatherCount.takes(objective)) {
                taking.add(objective);
            }
        }
        if (!taking.isEmpty()) {
            if (!mayTake) {
                data.markHandOverDue(questId);
                return false;
            }
            GatherCount.Taking taken = handOver(player, taking);
            if (!taken.whole) {
                for (int index = 0; index < taking.size(); index++) {
                    data.setObjectiveProgress(questId, taking.get(index).getId(),
                            taken.got[index]);
                }
                sendQuestChat(player, "chat.losttales.quest.missing_items",
                        LostTalesQuestWords.titleComponent(quest));
                return true;
            }
        }

        int stageIndex = LostTalesQuestObjectiveSelection
                .getCurrentStageIndex(quest, progress);
        if (!LostTalesQuestRules.choices(stage).isEmpty()) {
            return data.setChoosing(questId, true);
        }
        return moveOn(player, quest, progress,
                LostTalesQuestRules.nextStageIndex(quest, stageIndex));
    }

    private static boolean moveOn(EntityPlayerMP player,
            LostTalesQuestDefinition quest, LostTalesQuestProgress progress,
            int nextStageIndex) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        String questId = quest.getId();
        List<LostTalesQuestStageDefinition> stages = quest.getStages();
        if (nextStageIndex >= 0 && nextStageIndex < stages.size()) {
            LostTalesQuestStageDefinition nextStage = stages.get(nextStageIndex);
            data.setChoosing(questId, false);
            boolean changed = data.setQuestStage(questId, nextStageIndex, nextStage.getId());
            if (changed) {
                startStageClock(player, data, questId, nextStage);
                if (scanProgressibleGatherObjectives(player, quest)
                        || nextStage.getObjectives().isEmpty()) {
                    evaluateStageProgress(player, questId);
                }
            }
            return changed;
        }
        data.setChoosing(questId, false);

        if (LostTalesQuestRules.waitsForHandIn(quest)) {
            boolean waits = data.markReturning(questId);
            if (waits) {
                data.setStageDeadline(questId, 0L);
            }
            return waits;
        }
        return complete(player, quest, progress, -1);
    }

    private static boolean complete(EntityPlayerMP player,
            LostTalesQuestDefinition quest, LostTalesQuestProgress progress,
            int picked) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || quest == null || progress == null) {
            return false;
        }
        LostTalesQuestProgress completedProgress = progress.copy();
        long worldTime = player.worldObj == null ? 0L
                : player.worldObj.getTotalWorldTime();
        boolean completed = data.completeQuest(quest.getId(), worldTime,
                getCompletedOptionalObjectiveIds(quest, completedProgress));
        if (completed) {
            revealQuestMarkers(player, quest, false);
            grantQuestRewards(player, quest, completedProgress, picked);
            ProgressionHooks.questCompleted(player, quest);
        }
        return completed;
    }

    private static void startStageClock(EntityPlayerMP player,
            LostTalesQuestPlayerData data, String questId,
            LostTalesQuestStageDefinition stage) {
        long limit = stage == null ? 0L
                : LostTalesQuestRules.timeLimitTicks(stage.getRules());
        data.setStageDeadline(questId, limit > 0L
                ? player.worldObj.getTotalWorldTime() + limit : 0L);
    }

    private static String entityKind(Entity entity) {
        String kind = EntityList.getEntityString(entity);
        return kind == null ? "" : kind;
    }

    private static boolean revealQuestMarkers(EntityPlayer player, LostTalesQuestDefinition quest, boolean notify) {
        if (player == null || quest == null || quest.getMarkers().isEmpty()) {
            return false;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }

        boolean changed = false;
        IChatComponent revealed = new ChatComponentText("");
        for (String markerId : LostTalesQuestMarkerHelper.collectStaticQuestMarkerIds(quest)) {
            if (data.discoverMarker(markerId)) {
                addLotrWaypointForDiscoveredMarker(player, markerId);
                LostTalesMapMarkerSyncManager.discoveryChanged(player, markerId);
                appendMarkerDisplay(revealed, markerId);
                changed = true;
            }
        }
        for (String markerId : LostTalesQuestMarkerHelper.collectQuestGiverMarkerIds(quest)) {
            LostTalesMapMarkerDefinition giverMarker = data.getGiverMarker(markerId);
            if (giverMarker != null && data.discoverMarker(markerId)) {
                addLotrWaypointForDiscoveredMarker(player, giverMarker);
                appendMarkerDisplay(revealed, markerId);
                changed = true;
            }
        }

        if (changed && notify) {
            sendQuestChat(player, "chat.losttales.quest.note.hints", revealed);
        }
        return changed;
    }


    private static void appendMarkerDisplay(IChatComponent revealed, String markerId) {
        if (revealed == null) {
            return;
        }
        if (!revealed.getSiblings().isEmpty()) {
            revealed.appendSibling(new ChatComponentText(", "));
        }
        revealed.appendSibling(LostTalesMapMarkerCatalog.getDisplayName(markerId));
    }

    // A name tag, otherwise LOTR's personal name. Empty for a giver known only by kind, so each
    // game names it.
    private static String getEntityMarkerName(Entity entity) {
        if (entity instanceof EntityLiving) {
            try {
                EntityLiving living = (EntityLiving)entity;
                if (living.hasCustomNameTag()) {
                    return living.getCustomNameTag().trim();
                }
            } catch (RuntimeException otherModsName) {
                // Another mod's creature may fail to give its name tag.
            }
        }
        return LotrNpcNames.personalName(entity);
    }

    private static LostTalesMapMarkerDefinition giverMarker(String markerId,
            String name, String namedAfter, String color, int dimensionId,
            double x, double y, double z) {
        return new LostTalesMapMarkerDefinition(markerId, name, "quest", color,
                "", "", false, dimensionId, x, y, z, 128.0D, 8.0D, true, true,
                false, LostTalesMapMarkerSource.QUEST_GIVER, false, "", 0,
                namedAfter);
    }

    private static void grantQuestRewards(EntityPlayer player,
            LostTalesQuestDefinition quest,
            LostTalesQuestProgress progress, int picked) {
        if (!LostTalesConfig.enableQuestRewards
                || !(player instanceof EntityPlayerMP) || quest == null) {
            return;
        }
        LostTalesQuestRewardHelper.grantRewards(
                (EntityPlayerMP) player, quest, progress, picked);
    }

    private static Set<String> getCompletedOptionalObjectiveIds(
            LostTalesQuestDefinition quest,
            LostTalesQuestProgress progress) {
        LinkedHashSet<String> completed = new LinkedHashSet<String>();
        if (quest == null || progress == null) {
            return completed;
        }
        for (LostTalesQuestStageDefinition stage : quest.getStages()) {
            for (LostTalesQuestObjectiveDefinition objective
                    : stage.getObjectives()) {
                if (objective.isOptional()
                        && progress.getObjectiveProgress(objective.getId())
                        >= LostTalesQuestObjectiveTextHelper.getObjectiveTargetCount(objective)) {
                    completed.add(objective.getId());
                }
            }
        }
        return completed;
    }

    public static void syncToClient(EntityPlayer player) {
        if (player instanceof EntityPlayerMP) {
            syncToClient((EntityPlayerMP) player);
        }
    }

    public static void syncToClient(EntityPlayerMP player) {
        if (player == null) {
            return;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        LotrQuestJournalAdapter.prune(player, data);
        ServerQuestSync.revealLog(player, data);
        QuestLogSync.send(player, LostTalesQuestSyncPacket.fromPlayerData(data)
                        .withRumourPlaces(QuestRumourPlaces.of(player, data)),
                data != null && data.takeReplaced());
        QuestFellows.refreshAround(player);
    }

    private static boolean scanProgressibleGatherObjectives(EntityPlayerMP player, LostTalesQuestDefinition quest) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        LostTalesQuestProgress progress = data == null || quest == null ? null : data.getActiveQuest(quest.getId());
        if (data == null || progress == null) {
            return false;
        }

        boolean changed = false;
        for (LostTalesQuestObjectiveDefinition objective
                : LostTalesQuestObjectiveSelection
                .getProgressibleObjectives(quest, progress)) {
            if (!isGatherObjective(objective)) {
                continue;
            }

            int target = LostTalesQuestObjectiveTextHelper.getObjectiveTargetCount(objective);
            int before = data.getObjectiveProgress(quest.getId(), objective.getId());
            int counted = GatherCount.counted(GatherCount.takes(objective), before,
                    countHeld(player, objective), target);
            if (counted != before) {
                data.setObjectiveProgress(quest.getId(), objective.getId(), counted);
                changed = true;
            }
        }
        return changed;
    }

    private static int countHeld(EntityPlayerMP player,
                                 final LostTalesQuestObjectiveDefinition objective) {
        if (player == null || player.inventory == null || objective == null) {
            return 0;
        }
        return GatherCount.held(player.inventory.mainInventory,
                player.inventory.getItemStack(), new GatherCount.Check() {
                    @Override
                    public boolean matches(ItemStack stack) {
                        return LostTalesQuestObjectiveMatcher.matchesItem(stack, objective);
                    }
                });
    }

    private static boolean isGatherObjective(LostTalesQuestObjectiveDefinition objective) {
        return LostTalesQuestObjectiveType.GATHER.is(objective);
    }

    private static boolean isGotoObjective(LostTalesQuestObjectiveDefinition objective) {
        return LostTalesQuestObjectiveType.GOTO.is(objective);
    }

    private static boolean isAtObjectiveLocation(EntityPlayerMP player,
            Entity source, LostTalesQuestObjectiveDefinition objective) {
        if (player == null || source == null || source.worldObj == null) {
            return false;
        }
        int here = source.worldObj.provider.dimensionId;
        double radius = Math.max(0.5D, LostTalesQuestParams.parseDouble(
                objective.getParams().get("radius"), 3.0D));
        return LostTalesQuestParams.isWithin(objectivePlace(player, objective, source),
                here, source.posX, source.posY, source.posZ, radius);
    }

    private static LostTalesQuestParams.Location objectivePlace(EntityPlayerMP player,
            LostTalesQuestObjectiveDefinition objective, Entity measured) {
        int here = measured.worldObj.provider.dimensionId;
        LostTalesMapMarkerDefinition marker = getObjectiveLocationMarker(player, objective);
        if (marker == null) {
            return LostTalesQuestParams.location(objective.getParams(), here);
        }
        double markerY = LostTalesMapMarkerHeightResolver.resolveOr(
                measured.worldObj, marker.getDimensionId(), marker.getX(),
                marker.getY(), marker.getZ(), measured.posY);
        return new LostTalesQuestParams.Location(marker.getDimensionId(),
                marker.getX(), markerY, marker.getZ());
    }

    private static boolean isWithinKillPlace(EntityPlayerMP player, Entity victim,
            LostTalesQuestObjectiveDefinition objective) {
        if (!LostTalesQuestParams.namesPlace(objective.getParams())) {
            return isWithinObjectiveRadius(player, victim, objective);
        }
        if (player == null || victim == null || victim.worldObj == null) {
            return false;
        }
        int here = victim.worldObj.provider.dimensionId;
        return LostTalesQuestParams.isWithin(objectivePlace(player, objective, victim), here,
                victim.posX, victim.posY, victim.posZ,
                LostTalesQuestParams.parseDouble(objective.getParam("radius", "0"), 0.0D));
    }

    private static boolean allowsFellowshipSharing(LostTalesQuestDefinition quest,
            LostTalesQuestObjectiveDefinition objective) {
        return LostTalesQuestRules.sharesWithFellowship(quest, objective);
    }

    private static LostTalesMapMarkerDefinition getObjectiveLocationMarker(EntityPlayerMP player, LostTalesQuestObjectiveDefinition objective) {
        if (player == null || objective == null) {
            return null;
        }
        String markerId = LostTalesQuestMarkerHelper.normalizeMarkerId(
                objective.getParam("marker", ""));
        if (markerId.length() == 0) {
            return null;
        }

        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        LostTalesMapMarkerDefinition giver = data == null ? null : data.getGiverMarker(markerId);
        if (giver != null) {
            return giver;
        }
        return LostTalesMapMarkerCatalog.getMarker(markerId);
    }

    private static boolean isWithinObjectiveRadius(EntityPlayerMP player, Entity victim, LostTalesQuestObjectiveDefinition objective) {
        double radius = LostTalesQuestParams.parseDouble(objective.getParam("radius", "0"), 0.0D);
        if (radius <= 0.0D || player == null || victim == null) {
            return true;
        }
        if (player.worldObj == null || victim.worldObj == null) {
            return false;
        }
        return LostTalesQuestParams.isWithin(new LostTalesQuestParams.Location(
                        player.worldObj.provider.dimensionId,
                        player.posX, player.posY, player.posZ),
                victim.worldObj.provider.dimensionId,
                victim.posX, victim.posY, victim.posZ, radius);
    }

    // LOTR quests show as "a Middle-earth quest".
    private static Object questTitle(String questId) {
        if (LotrQuestReference.isLotrQuest(questId)) {
            return new ChatComponentTranslation(
                    "chat.losttales.quest.middle_earth_quest");
        }
        LostTalesQuestDefinition quest = LostTalesQuestRegistry.getQuest(questId);
        return quest == null ? questId : LostTalesQuestWords.titleComponent(quest);
    }

    private static void addLotrWaypointForDiscoveredMarker(EntityPlayer player, String markerId) {
        addLotrWaypointForDiscoveredMarker(player, LostTalesMapMarkerCatalog.getMarker(markerId));
    }

    private static void addLotrWaypointForDiscoveredMarker(EntityPlayer player, LostTalesMapMarkerDefinition marker) {
        if (player instanceof EntityPlayerMP) {
            LostTalesMapMarkerWaypointUnlockHelper.unlockWaypointForDiscoveredMarker((EntityPlayerMP) player, marker);
        }
    }

    private static void sendQuestChat(EntityPlayer player, String key,
                                      Object... args) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return;
        }
        player.addChatMessage(new ChatComponentTranslation(key, args));
    }

}
