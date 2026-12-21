package com.ninuna.losttales.quest;

import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.LostTalesQuestOfferPacket;
import com.ninuna.losttales.quest.missive.LostTalesMissiveData;
import com.ninuna.losttales.quest.missive.LostTalesMissiveNbt;
import com.ninuna.losttales.quest.missive.LostTalesMissiveQuestFactory;
import com.ninuna.losttales.quest.missive.MissiveSeals;
import com.ninuna.losttales.quest.missive.MissivesTaken;
import com.ninuna.losttales.quest.player.LostTalesQuestPlayerData;
import com.ninuna.losttales.quest.progress.LostTalesQuestProgress;
import com.ninuna.losttales.util.LostTalesDimensionHelper;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import com.ninuna.losttales.progression.perk.Perks;
import com.ninuna.losttales.progression.skill.PerkEffect;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

public final class QuestStartGate {
    public static final String TAG_QUEST_ID = "LostTalesQuestId";

    static final double GIVER_REACH = 6.0D;
    private static final double BLOCK_REACH = 8.0D;

    private QuestStartGate() {}

    public enum StartResult {
        STARTED,
        OFFERED,
        UNKNOWN_QUEST,
        NO_PLAYER_DATA,
        ALREADY_ACTIVE,
        ALREADY_COMPLETED,
        RESTART_NOT_ALLOWED,
        TOO_SOON,
        START_NOT_ALLOWED,
        UNPROVEN,
        REQUIREMENTS_NOT_MET,
        NOT_RECORDED,
        STARTER_REFUSED
    }

    public static StartResult start(EntityPlayerMP player, String questId,
                                    QuestStartProof proof) {
        if (player == null || proof == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return StartResult.START_NOT_ALLOWED;
        }
        String id = questId == null ? "" : questId.trim();
        if (!LostTalesQuestIds.fits(id)) {
            return StartResult.UNKNOWN_QUEST;
        }
        QuestStartProof.Way way = proof.getWay();
        LostTalesMissiveData missive = way == QuestStartProof.Way.LETTER
                ? missiveOn(proof.getStack(), id) : null;
        LostTalesQuestDefinition quest;
        if (way == QuestStartProof.Way.LETTER) {
            quest = missive == null ? null
                    : LostTalesMissiveQuestFactory.createQuestDefinition(missive);
        } else {
            quest = LostTalesQuestRegistry.getQuest(id);
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        Entity giver = quest == null ? null : giverFor(player, quest, proof);
        boolean proven = quest != null && proves(player, quest, proof, giver);
        if (proven && way == QuestStartProof.Way.ITEM) {
            StartersUsed.Standing standing = StartersUsed.standing(player.worldObj,
                    proof.getStack());
            if (standing != StartersUsed.Standing.UNUSED) {
                say(player, standing == StartersUsed.Standing.USED
                        ? "chat.losttales.quest.starter.used"
                        : "chat.losttales.quest.starter.not_now");
                return StartResult.STARTER_REFUSED;
            }
        }
        QuestStartRules.Verdict verdict = QuestStartRules.judge(quest, data,
                way, proven, LostTalesConfig.allowQuestItemStarts,
                LostTalesConfig.allowQuestInteractionStarts,
                player.worldObj.getTotalWorldTime());
        switch (verdict) {
            case UNKNOWN_QUEST:
                say(player, "chat.losttales.quest.unknown", id);
                return StartResult.UNKNOWN_QUEST;
            case WORLD_QUEST:
                say(player, "chat.losttales.quest.world.not_personal",
                        LostTalesQuestWords.titleComponent(quest));
                return StartResult.START_NOT_ALLOWED;
            case NO_PLAYER_DATA:
                say(player, "chat.losttales.quest.no_data");
                return StartResult.NO_PLAYER_DATA;
            case UNPROVEN:
                if (way == QuestStartProof.Way.CARD) {
                    say(player, "chat.losttales.quest.join_unavailable");
                }
                return StartResult.UNPROVEN;
            case WRONG_START:
                say(player, "chat.losttales.quest.wrong_start");
                return StartResult.START_NOT_ALLOWED;
            case OFFER:
                return offer(player, quest, giver)
                        ? StartResult.OFFERED : StartResult.START_NOT_ALLOWED;
            default:
                break;
        }
        boolean marked = markGiver(player, quest, proof, giver);
        StartResult result = verdict == QuestStartRules.Verdict.ADMIT
                ? admit(player, quest, data, proof, missive)
                : refuse(player, quest, verdict);
        if (marked && result != StartResult.STARTED) {
            LostTalesQuestManager.syncToClient(player);
        }
        return result;
    }

    public static boolean touchedCreature(EntityPlayerMP player, Entity target) {
        if (player == null || target == null || player.worldObj == null
                || player.worldObj.isRemote) {
            return false;
        }
        boolean answered = LostTalesQuestManager.handleTalkedTo(player, target);
        answered |= com.ninuna.losttales.quest.world.WorldQuests.handleDelivery(
                player, target);
        boolean awaitsHandIn = awaitsHandIn(player, target);
        answered |= awaitsHandIn;
        long now = player.worldObj.getTotalWorldTime();
        if (!LostTalesConfig.allowQuestInteractionStarts
                || QuestOfferPause.isPaused(player.getUniqueID(),
                        target.getEntityId(), now)) {
            return answered;
        }
        for (LostTalesQuestDefinition quest : questsOf(target)) {
            if (!quest.canStartFromInteraction() || quest.isWorldQuest()
                    || !isGiver(quest, target, player)
                    || awaitsHandIn
                            && LostTalesQuestConversation.of(quest).isOffered()) {
                continue;
            }
            StartResult result = start(player, quest.getId(),
                    QuestStartProof.touch(target));
            if (result == StartResult.OFFERED) {
                QuestOfferPause.offered(player.getUniqueID(),
                        target.getEntityId(), now);
                return true;
            }
            if (ends(result)) {
                return true;
            }
        }
        if (!answered && tellRumour(player, target)) {
            QuestOfferPause.offered(player.getUniqueID(), target.getEntityId(), now);
            return true;
        }
        return answered;
    }

    // Nothing of the place is discovered until the player goes there.
    static boolean tellRumour(EntityPlayerMP player, Entity teller) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null || data.isReadOnlyForNewerVersion()) {
            return false;
        }
        int most = Math.max(1, (int) Math.round(Perks.of(player).total(PerkEffect.RUMOURS)));
        int told = 0;
        for (LostTalesQuestDefinition quest : LostTalesQuestRegistry.getRumouredQuests()) {
            Map<String, String> rumour = LostTalesQuestRules.rumour(quest);
            String id = quest.getId();
            if (rumour.isEmpty() || quest.isWorldQuest()
                    || !LostTalesQuestObjectiveMatcher.matchesEntity(teller, rumour, player)
                    || data.getHeardRumours().contains(id) || data.isQuestActive(id)
                    || !quest.mayTakeAgain(data.getQuestHistoryEntry(id),
                            player.worldObj.getTotalWorldTime())
                    || LostTalesConfig.enableQuestPrerequisites
                    && LostTalesQuestPrerequisiteHelper.refusalOf(quest, player, data) != null
                    || !data.hearRumour(id,
                            LostTalesQuestParams.value(rumour, "marker"))) {
                continue;
            }
            ServerQuestSync.reveal(player, Collections.singleton(id));
            LostTalesNetworkHandler.CHANNEL.sendTo(new LostTalesQuestOfferPacket(
                    teller.getEntityId(), id, true), player);
            told++;
            if (told >= most) {
                break;
            }
        }
        if (told > 0) {
            LostTalesQuestManager.syncToClient(player);
        }
        return told > 0;
    }

    public static boolean touchedBlock(EntityPlayerMP player, int x, int y,
                                       int z) {
        if (player == null || player.worldObj == null
                || player.worldObj.isRemote
                || !LostTalesConfig.allowQuestInteractionStarts) {
            return false;
        }
        for (LostTalesQuestDefinition quest : LostTalesQuestRegistry.getBlockGivenQuests()) {
            if (!quest.canStartFromInteraction() || quest.isWorldQuest()
                    || LostTalesQuestParams.value(quest.getInteraction(),
                            "block").length() == 0
                    || LostTalesQuestConversation.of(quest).isOffered()
                    || !isBlockGiver(quest, player, x, y, z)) {
                continue;
            }
            if (ends(start(player, quest.getId(),
                    QuestStartProof.touch(x, y, z)))) {
                return true;
            }
        }
        return false;
    }

    public static boolean mayOffer(EntityPlayerMP player,
                                   LostTalesQuestDefinition quest) {
        if (player == null || quest == null
                || !LostTalesQuestConversation.of(quest).isOffered()) {
            return false;
        }
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        return QuestStartRules.judge(quest, data,
                QuestStartProof.Way.CONVERSATION, true,
                LostTalesConfig.allowQuestItemStarts,
                LostTalesConfig.allowQuestInteractionStarts,
                player.worldObj == null ? 0L : player.worldObj.getTotalWorldTime())
                == QuestStartRules.Verdict.ADMIT
                && (!LostTalesConfig.enableQuestPrerequisites
                        || LostTalesQuestPrerequisiteHelper.refusalOf(
                                quest, player, data) == null);
    }

    public static boolean isGiver(LostTalesQuestDefinition quest, Entity entity,
                                  EntityPlayerMP player) {
        if (quest == null || entity == null || player == null) {
            return false;
        }
        if (quest.getId().equals(questIdOf(entity))) {
            return true;
        }
        Map<String, String> interaction = quest.getInteraction();
        return LostTalesQuestParams.value(interaction, "entity").length() > 0
                && inDimension(player, interaction)
                && LostTalesQuestObjectiveMatcher.matchesEntity(entity,
                        interaction);
    }

    public static Entity giverInSight(EntityPlayerMP player,
                                      LostTalesQuestDefinition quest) {
        if (player == null || quest == null || player.worldObj == null) {
            return null;
        }
        @SuppressWarnings("unchecked")
        List<Entity> near = player.worldObj.getEntitiesWithinAABBExcludingEntity(
                player, player.boundingBox.expand(GIVER_REACH, GIVER_REACH,
                        GIVER_REACH));
        for (Entity candidate : near) {
            if (isGiver(quest, candidate, player)
                    && withinReach(player, candidate)
                    && player.canEntityBeSeen(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean offer(EntityPlayerMP player,
                                 LostTalesQuestDefinition quest, Entity giver) {
        if (giver == null || !mayOffer(player, quest)) {
            return false;
        }
        ServerQuestSync.reveal(player, Collections.singleton(quest.getId()));
        LostTalesNetworkHandler.CHANNEL.sendTo(new LostTalesQuestOfferPacket(
                giver.getEntityId(), quest.getId()), player);
        return true;
    }

    static boolean awaitsHandIn(EntityPlayerMP player, Entity target) {
        LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
        if (data == null) {
            return false;
        }
        for (LostTalesQuestProgress progress : data.getActiveQuests()) {
            LostTalesQuestDefinition quest =
                    LostTalesQuestRegistry.getQuest(progress.getQuestId());
            if (quest == null || !progress.isChoosing()
                    && !LostTalesQuestConversation.of(quest).isHandedIn()) {
                continue;
            }
            if (progress.isReturning() || progress.isChoosing()) {
                if ((progress.isChoosing() || LostTalesQuestRules.returnsToGiver(quest))
                        && LostTalesQuestManager.isReturnGiver(quest, progress,
                                target, player)) {
                    return true;
                }
                continue;
            }
            for (LostTalesQuestObjectiveDefinition objective
                    : LostTalesQuestObjectiveSelection.getProgressibleObjectives(
                            quest, progress)) {
                if (LostTalesQuestObjectiveType.of(objective).isNpcVisit()
                        && !LostTalesQuestObjectiveSelection.isComplete(
                                progress, objective)
                        && LostTalesQuestObjectiveMatcher.matchesEntity(target,
                                objective)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean ends(StartResult result) {
        return result == StartResult.STARTED
                || result == StartResult.ALREADY_ACTIVE
                || result == StartResult.ALREADY_COMPLETED
                || result == StartResult.TOO_SOON;
    }

    private static List<LostTalesQuestDefinition> questsOf(Entity target) {
        List<LostTalesQuestDefinition> quests =
                new ArrayList<LostTalesQuestDefinition>();
        String named = questIdOf(target);
        LostTalesQuestDefinition own = named.length() == 0 ? null
                : LostTalesQuestRegistry.getQuest(named);
        if (own != null) {
            quests.add(own);
        }
        for (LostTalesQuestDefinition quest : LostTalesQuestRegistry.getCreatureGivenQuests()) {
            if (quest != own) {
                quests.add(quest);
            }
        }
        return quests;
    }

    private static Entity giverFor(EntityPlayerMP player,
                                   LostTalesQuestDefinition quest,
                                   QuestStartProof proof) {
        if (proof.getWay() == QuestStartProof.Way.CONVERSATION) {
            return giverInSight(player, quest);
        }
        Entity touched = proof.getWay() == QuestStartProof.Way.TOUCH
                ? proof.getCreature() : null;
        return touched != null && touched.worldObj == player.worldObj
                && !touched.isDead && withinReach(player, touched)
                && player.canEntityBeSeen(touched)
                && isGiver(quest, touched, player) ? touched : null;
    }

    private static boolean proves(EntityPlayerMP player,
                                  LostTalesQuestDefinition quest,
                                  QuestStartProof proof, Entity giver) {
        switch (proof.getWay()) {
            case COMMAND:
                return true;
            case ITEM:
                ItemStack held = player.inventory == null ? null
                        : player.inventory.getCurrentItem();
                return held != null && held == proof.getStack()
                        && quest.getId().equals(QuestStarters.questIdOf(held))
                        && QuestStarters.isGenuine(player.worldObj, held);
            case TOUCH:
                return proof.isBlock()
                        ? player.getDistanceSq(proof.getX() + 0.5D,
                                proof.getY() + 0.5D, proof.getZ() + 0.5D)
                                <= BLOCK_REACH * BLOCK_REACH
                                && isBlockGiver(quest, player, proof.getX(),
                                        proof.getY(), proof.getZ())
                        : giver != null;
            case CONVERSATION:
                return giver != null;
            case CARD:
                EntityPlayerMP author =
                        LostTalesServerPlayers.findOnline(proof.getAuthor());
                LostTalesQuestPlayerData authorData = author == null ? null
                        : LostTalesQuestPlayerData.get(author);
                return QuestStartRules.cardHolds(player.getUniqueID(),
                        proof.getAuthor(), authorData != null
                                && authorData.isQuestActive(quest.getId()));
            case LETTER:
                return MissiveSeals.isGenuine(player.worldObj, proof.getStack())
                        && MissivesTaken.refusal(player.worldObj,
                                missiveOn(proof.getStack(), quest.getId())) == null;
            default:
                return false;
        }
    }

    private static StartResult admit(EntityPlayerMP player,
                                     LostTalesQuestDefinition quest,
                                     LostTalesQuestPlayerData data,
                                     QuestStartProof proof,
                                     LostTalesMissiveData missive) {
        if (LostTalesConfig.enableQuestPrerequisites) {
            IChatComponent refusal = LostTalesQuestPrerequisiteHelper.refusalOf(
                    quest, player, data);
            if (refusal != null) {
                player.addChatMessage(refusal);
                return StartResult.REQUIREMENTS_NOT_MET;
            }
        }
        if (missive != null) {
            return beginMissive(player, quest, data, missive);
        }
        boolean starter = proof.getWay() == QuestStartProof.Way.ITEM;
        if (starter && !StartersUsed.record(player.worldObj, proof.getStack())) {
            say(player, "chat.losttales.quest.starter.not_now");
            return StartResult.STARTER_REFUSED;
        }
        LostTalesQuestManager.begin(player, quest, 0L, giverFor(player, quest, proof));
        if (starter) {
            useUp(player, proof.getStack());
        }
        return StartResult.STARTED;
    }

    private static StartResult beginMissive(EntityPlayerMP player,
                                            LostTalesQuestDefinition quest,
                                            LostTalesQuestPlayerData data,
                                            LostTalesMissiveData missive) {
        StartResult result;
        if (!LostTalesQuestRegistry.registerMissive(quest)) {
            say(player, "chat.losttales.quest.unknown", quest.getId());
            result = StartResult.UNKNOWN_QUEST;
        } else if (!data.rememberMissiveDefinition(quest)) {
            say(player, "chat.losttales.quest.missives_full");
            result = StartResult.START_NOT_ALLOWED;
        } else if (!MissivesTaken.record(player.worldObj, missive)) {
            result = StartResult.NOT_RECORDED;
        } else {
            LostTalesQuestManager.begin(player, quest,
                    Math.max(0L, missive.getTimeLimitTicks()), null);
            result = StartResult.STARTED;
        }
        LostTalesQuestManager.forgetUnheldMissives(null);
        return result;
    }

    private static StartResult refuse(EntityPlayerMP player,
                                      LostTalesQuestDefinition quest,
                                      QuestStartRules.Verdict verdict) {
        if (verdict == QuestStartRules.Verdict.ALREADY_ACTIVE) {
            say(player, "chat.losttales.quest.already_active",
                    LostTalesQuestWords.titleComponent(quest));
            return StartResult.ALREADY_ACTIVE;
        }
        if (verdict == QuestStartRules.Verdict.ALREADY_COMPLETED) {
            say(player, "chat.losttales.quest.already_completed",
                    LostTalesQuestWords.titleComponent(quest));
            return StartResult.ALREADY_COMPLETED;
        }
        if (verdict == QuestStartRules.Verdict.TOO_SOON) {
            LostTalesQuestPlayerData data = LostTalesQuestPlayerData.get(player);
            long left = quest.takenAgainAt(data == null ? null
                    : data.getQuestHistoryEntry(quest.getId()))
                    - player.worldObj.getTotalWorldTime();
            say(player, "chat.losttales.quest.repeat_wait",
                    LostTalesQuestWords.titleComponent(quest),
                    LostTalesQuestTimeText.duration(left).component());
            return StartResult.TOO_SOON;
        }
        say(player, "chat.losttales.quest.not_restartable",
                LostTalesQuestWords.titleComponent(quest));
        return StartResult.RESTART_NOT_ALLOWED;
    }

    private static boolean markGiver(EntityPlayerMP player,
                                     LostTalesQuestDefinition quest,
                                     QuestStartProof proof, Entity giver) {
        if (giver != null) {
            return LostTalesQuestManager.revealQuestGiverMarker(player, quest,
                    giver, false);
        }
        if (proof.getWay() == QuestStartProof.Way.TOUCH && proof.isBlock()) {
            return LostTalesQuestManager.revealQuestGiverMarker(player, quest,
                    player.worldObj.getBlock(proof.getX(), proof.getY(),
                            proof.getZ()),
                    proof.getX(), proof.getY(), proof.getZ(), false);
        }
        return false;
    }

    private static void useUp(EntityPlayerMP player, ItemStack held) {
        if (held == null) {
            return;
        }
        held.stackSize--;
        if (held.stackSize <= 0) {
            player.inventory.setInventorySlotContents(
                    player.inventory.currentItem, null);
        }
        player.inventory.markDirty();
    }

    private static LostTalesMissiveData missiveOn(ItemStack letter,
                                                  String questId) {
        LostTalesMissiveData missive = letter == null ? null
                : LostTalesMissiveNbt.readFromItemStack(letter);
        return missive != null && missive.isValid()
                && questId.equals(missive.getQuestId()) ? missive : null;
    }

    private static String questIdOf(Entity entity) {
        return named(entity == null ? null : entity.getEntityData());
    }

    private static String named(NBTTagCompound tag) {
        String questId = tag == null ? "" : tag.getString(TAG_QUEST_ID).trim();
        return LostTalesQuestIds.fits(questId) ? questId : "";
    }

    private static boolean withinReach(EntityPlayerMP player, Entity entity) {
        return player.getDistanceSqToEntity(entity) <= GIVER_REACH * GIVER_REACH;
    }

    private static boolean isBlockGiver(LostTalesQuestDefinition quest,
                                        EntityPlayerMP player, int x, int y,
                                        int z) {
        Map<String, String> interaction = quest.getInteraction();
        String blockSpec = LostTalesQuestParams.value(interaction, "block");
        if (blockSpec.length() == 0 || !inDimension(player, interaction)) {
            return false;
        }
        Block block = player.worldObj.getBlock(x, y, z);
        return block != null && matchesBlock(block, blockSpec)
                && matchesMetadata(player.worldObj.getBlockMetadata(x, y, z),
                        interaction)
                && matchesLocation(player, x, y, z, interaction);
    }

    private static boolean inDimension(EntityPlayerMP player,
                                       Map<String, String> interaction) {
        String dimension = LostTalesQuestParams.value(interaction, "dimension");
        if (dimension.length() == 0) {
            return true;
        }
        int here = player.worldObj.provider.dimensionId;
        return LostTalesDimensionHelper.parseDimensionId(dimension, here) == here;
    }

    private static boolean matchesBlock(Block block, String blockSpec) {
        Object blockNameObject = Block.blockRegistry.getNameForObject(block);
        String blockName = blockNameObject == null ? ""
                : LostTalesQuestObjectiveMatcher.normalizeResourceId(
                        blockNameObject.toString());
        for (String entry : blockSpec.split(",")) {
            String normalized = LostTalesQuestObjectiveMatcher.normalizeResourceId(entry);
            if (normalized.length() == 0) {
                continue;
            }
            Object registered = Block.blockRegistry.getObject(normalized);
            if (registered == block || normalized.equals(blockName)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesMetadata(int metadata,
                                           Map<String, String> interaction) {
        String metaText = LostTalesQuestParams.value(interaction, "meta");
        if (metaText.length() == 0) {
            return true;
        }
        for (String entry : metaText.split(",")) {
            if (metadata == LostTalesQuestParams.parseInt(entry, -1)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesLocation(EntityPlayerMP player, int blockX,
                                           int blockY, int blockZ,
                                           Map<String, String> interaction) {
        String xText = LostTalesQuestParams.value(interaction, "x");
        String yText = LostTalesQuestParams.value(interaction, "y");
        String zText = LostTalesQuestParams.value(interaction, "z");
        if (xText.length() == 0 && yText.length() == 0 && zText.length() == 0) {
            return true;
        }
        int here = player.worldObj.provider.dimensionId;
        LostTalesQuestParams.Location place = new LostTalesQuestParams.Location(here,
                LostTalesQuestParams.parseDouble(xText, blockX) + 0.5D,
                LostTalesQuestParams.parseDouble(yText, blockY) + 0.5D,
                LostTalesQuestParams.parseDouble(zText, blockZ) + 0.5D);
        double radius = Math.max(0.5D, LostTalesQuestParams.parseDouble(
                LostTalesQuestParams.value(interaction, "radius"), 1.5D));
        return LostTalesQuestParams.isWithin(place, here, player.posX,
                player.posY, player.posZ, radius);
    }

    private static void say(EntityPlayerMP player, String key, Object... args) {
        player.addChatMessage(new ChatComponentTranslation(key, args));
    }
}
