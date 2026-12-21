package com.ninuna.losttales.progression.deed;

import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.compat.lotr.LotrDeedAchievements;
import com.ninuna.losttales.compat.lotr.LotrDeedPlaces;
import com.ninuna.losttales.compat.lotr.LotrQuestRewards;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerRecord;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerStorage;
import com.ninuna.losttales.progression.FellowshipCompanions;
import com.ninuna.losttales.progression.ProgressionCatalog;
import com.ninuna.losttales.progression.ProgressionPlayerData;
import com.ninuna.losttales.progression.ProgressionService;
import com.ninuna.losttales.progression.ProgressionState;
import com.ninuna.losttales.progression.SkillStanding;
import com.ninuna.losttales.progression.count.CountEvents;
import com.ninuna.losttales.progression.count.Things;
import com.ninuna.losttales.quest.LostTalesQuestDefinition;
import com.ninuna.losttales.quest.LostTalesQuestRewards;
import com.ninuna.losttales.quest.player.LostTalesQuestPlayerData;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

// A kill only counts a creature that fights back. A deed done together counts for every fellowship
// companion who took part. A bundled deed's LOTR achievement is announced by LOTR, a server's own
// by the server.
public final class DeedService {
    public static final String ANY_CREATURE = "*";

    enum QuestStep {
        NONE,
        COUNT,
        LISTED
    }

    private DeedService() {}

    public static void creatureSlain(EntityPlayerMP killer, EntityLivingBase target,
                                     Collection<EntityPlayerMP> strikers) {
        if (killer == null || target == null || !CountEvents.isFoe(killer, target)) {
            return;
        }
        String name = Things.nameOf(target);
        boolean named = target instanceof EntityLiving && ((EntityLiving) target).hasCustomNameTag();
        for (DeedDefinition deed : ProgressionCatalog.deeds()) {
            if (!countsKill(deed, name, named, true)) {
                continue;
            }
            count(killer, deed, 1L);
            if (deed.isTogether() && strikers != null) {
                for (EntityPlayerMP striker : strikers) {
                    if (striker != killer && FellowshipCompanions.areCompanions(killer, striker)
                            && countsKill(deed, name, named, CountEvents.isFoe(striker, target))) {
                        count(striker, deed, 1L);
                    }
                }
            }
        }
    }

    static boolean countsKill(DeedDefinition deed, String creature, boolean named,
                              boolean foe) {
        return foe && deed.getKind() == DeedDefinition.Kind.KILL
                && (!deed.isNamed() || named)
                && (deed.getCreatures().isEmpty() || deed.getCreatures().contains(creature)
                        || deed.getCreatures().contains(ANY_CREATURE));
    }

    public static void questFinished(EntityPlayerMP player, LostTalesQuestDefinition quest) {
        for (DeedDefinition deed : ProgressionCatalog.deeds()) {
            switch (questStep(deed, quest.getId(), quest.isWorldQuest())) {
                case COUNT:
                    count(player, deed, 1L);
                    break;
                case LISTED:
                    evaluateQuests(player, deed);
                    break;
                default:
                    break;
            }
        }
    }

    static QuestStep questStep(DeedDefinition deed, String questId, boolean worldQuest) {
        if (deed.getKind() == DeedDefinition.Kind.QUESTS) {
            if (deed.getQuests().isEmpty()) {
                return QuestStep.COUNT;
            }
            return deed.getQuests().contains(questId) ? QuestStep.LISTED : QuestStep.NONE;
        }
        if (deed.getKind() == DeedDefinition.Kind.WORLD_QUEST && worldQuest
                && (deed.getQuests().isEmpty() || deed.getQuests().contains(questId))) {
            return QuestStep.COUNT;
        }
        return QuestStep.NONE;
    }

    public static void evaluate(EntityPlayerMP player) {
        ProgressionPlayerData data = ProgressionPlayerData.get(player);
        if (data == null || ProgressionService.playedCharacter(player) == null) {
            return;
        }
        for (DeedDefinition deed : ProgressionCatalog.deeds()) {
            ProgressionState state = data.state();
            if (state.hasDeed(deed.getId())) {
                continue;
            }
            switch (deed.getKind()) {
                case CHARACTER_LEVEL:
                    if (state.getCharacterLevel() >= deed.getLevel()) {
                        earn(player, deed);
                    }
                    break;
                case SKILL_LEVEL:
                    if (bestLevel(state, deed.getSkill()) >= deed.getLevel()) {
                        earn(player, deed);
                    }
                    break;
                case QUESTS:
                    if (!deed.getQuests().isEmpty()) {
                        evaluateQuests(player, deed);
                    }
                    break;
                default:
                    break;
            }
        }
    }

    private static int bestLevel(ProgressionState state, String skill) {
        if (!DeedDefinition.ANY_SKILL.equals(skill)) {
            return state.skill(skill).getLevel();
        }
        int best = 1;
        for (Map.Entry<String, SkillStanding> standing : state.skills().entrySet()) {
            best = Math.max(best, standing.getValue().getLevel());
        }
        return best;
    }

    private static void evaluateQuests(EntityPlayerMP player, DeedDefinition deed) {
        LostTalesQuestPlayerData quests = LostTalesQuestPlayerData.get(player);
        if (quests == null) {
            return;
        }
        long finished = 0L;
        for (String questId : deed.getQuests()) {
            if (quests.isQuestCompleted(questId)) {
                finished++;
            }
        }
        setCounter(player, deed, finished);
    }

    public static void lookAround(EntityPlayerMP player) {
        ProgressionPlayerData data = ProgressionPlayerData.get(player);
        if (data == null || player.worldObj == null
                || ProgressionService.playedCharacter(player) == null) {
            return;
        }
        for (DeedDefinition deed : ProgressionCatalog.deeds()) {
            if (deed.getKind() != DeedDefinition.Kind.PLACES || data.state().hasDeed(deed.getId())) {
                continue;
            }
            long reached = data.state().deedCounter(deed.getId());
            long before = reached;
            for (int index = 0; index < deed.getPlaces().size() && index < 63; index++) {
                if ((reached & (1L << index)) != 0L) {
                    continue;
                }
                double[] place = positionOf(player, deed.getPlaces().get(index));
                if (place != null && (int) place[0] == player.dimension) {
                    double dx = player.posX - place[1];
                    double dz = player.posZ - place[2];
                    if (dx * dx + dz * dz <= deed.getRadius() * deed.getRadius()) {
                        reached |= 1L << index;
                    }
                }
            }
            if (reached != before) {
                if (Long.bitCount(reached) >= deed.getPlaces().size()) {
                    earn(player, deed);
                } else {
                    setCounter(player, deed, reached);
                    player.addChatMessage(new ChatComponentTranslation(
                            "chat.losttales.deed.note.place", words(deed),
                            Integer.valueOf(Long.bitCount(reached)),
                            Integer.valueOf(deed.getPlaces().size())));
                }
            }
        }
    }

    private static double[] positionOf(EntityPlayerMP player, String place) {
        if (LotrDeedPlaces.isWaypoint(place)) {
            return LotrDeedPlaces.position(place);
        }
        LostTalesMapMarkerRecord marker =
                LostTalesMapMarkerStorage.get(player.worldObj).getRecord(place);
        return marker == null ? null
                : new double[] { marker.getDimensionId(), marker.getX(), marker.getZ() };
    }

    private static void count(EntityPlayerMP player, DeedDefinition deed, long amount) {
        ProgressionPlayerData data = ProgressionPlayerData.get(player);
        if (data == null || data.isReadOnly()
                || ProgressionService.playedCharacter(player) == null
                || data.state().hasDeed(deed.getId())) {
            return;
        }
        long counted = data.state().deedCounter(deed.getId()) + amount;
        if (counted >= deed.target()) {
            earn(player, deed);
        } else {
            setCounter(player, deed, counted);
        }
    }

    private static void setCounter(EntityPlayerMP player, DeedDefinition deed, long count) {
        ProgressionPlayerData data = ProgressionPlayerData.get(player);
        if (data == null || data.isReadOnly() || data.state().hasDeed(deed.getId())) {
            return;
        }
        if (count >= deed.target() && deed.getKind() != DeedDefinition.Kind.PLACES) {
            earn(player, deed);
            return;
        }
        ProgressionState state = data.state();
        if (state.deedCounter(deed.getId()) == count) {
            return;
        }
        try {
            state.setDeedCounter(deed.getId(), count);
        } catch (IllegalStateException full) {
            return;
        }
        data.replace(state);
    }

    static void earn(EntityPlayerMP player, DeedDefinition deed) {
        ProgressionPlayerData data = ProgressionPlayerData.get(player);
        RoleplayCharacter character = ProgressionService.playedCharacter(player);
        if (data == null || data.isReadOnly() || character == null) {
            return;
        }
        ProgressionState state = data.state();
        try {
            if (!state.addDeed(deed.getId())) {
                return;
            }
        } catch (IllegalStateException full) {
            return;
        }
        data.replace(state);
        if (deed.getAlignment().length() > 0) {
            for (LostTalesQuestRewards.Alignment alignment : LostTalesQuestRewards.alignments(
                    Collections.singletonMap(LostTalesQuestRewards.ALIGNMENT, deed.getAlignment()))) {
                LotrQuestRewards.addAlignment(player, alignment.getFactionId(),
                        alignment.getAmount());
            }
        }
        if (LotrDeedAchievements.isAchievement(deed.getId())) {
            LotrDeedAchievements.award(player, deed.getId());
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server != null && server.getConfigurationManager() != null) {
            server.getConfigurationManager().sendChatMsg(new ChatComponentTranslation(
                    "chat.losttales.deed.done", character.getName(), words(deed)));
        }
    }

    static IChatComponent words(DeedDefinition deed) {
        if (deed.getName().length() > 0) {
            return new ChatComponentText(deed.getName());
        }
        return new ChatComponentTranslation(DeedWords.nameKey(deed.getId()));
    }
}
