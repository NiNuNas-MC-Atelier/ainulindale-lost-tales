package com.ninuna.losttales.progression;

import com.ninuna.losttales.mapmarker.LostTalesMapMarkerIdResolver;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerRecord;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerStorage;
import com.ninuna.losttales.progression.count.CountEvents;
import com.ninuna.losttales.progression.count.SkillCounter;
import com.ninuna.losttales.progression.count.Thing;
import com.ninuna.losttales.progression.skill.SkillAct;
import com.ninuna.losttales.quest.LostTalesQuestDefinition;
import com.ninuna.losttales.quest.LostTalesQuestStageDefinition;
import com.ninuna.losttales.progression.deed.DeedService;
import com.ninuna.losttales.world.map.waypoint.LostTalesMapMarkerWaypointRegistry;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

public final class ProgressionHooks {
    private ProgressionHooks() {}

    public static void questCompleted(EntityPlayer player, LostTalesQuestDefinition quest) {
        if (!(player instanceof EntityPlayerMP) || quest == null) {
            return;
        }
        int objectives = 0;
        for (LostTalesQuestStageDefinition stage : quest.getStages()) {
            objectives += stage.getObjectives().size();
        }
        EntityPlayerMP finisher = (EntityPlayerMP) player;
        SkillCounter.act(finisher, SkillAct.QUEST, Thing.named(quest.getId()),
                Math.max(1, objectives) * ProgressionService.storyteller(finisher),
                SkillCounter.key(SkillAct.QUEST, quest.getId()), true);
        DeedService.questFinished(finisher, quest);
    }

    // A marker for a LOTR waypoint counts nothing itself. Lore counts the waypoint once the
    // character stands near it.
    public static void markerDiscovered(EntityPlayerMP player, String markerId, boolean waystone) {
        if (player == null || standsForLotrWaypoint(player, markerId)) {
            return;
        }
        CountEvents.discovered(player, waystone ? "waystone" : "marker", markerId);
    }

    private static boolean standsForLotrWaypoint(EntityPlayerMP player, String markerId) {
        if (LostTalesMapMarkerIdResolver.resolveLotrWaypointId(markerId).length() > 0) {
            return true;
        }
        LostTalesMapMarkerRecord record = player.worldObj == null ? null
                : LostTalesMapMarkerStorage.get(player.worldObj).getRecord(markerId);
        return record != null && LostTalesMapMarkerWaypointRegistry
                .isExistingLotrWaypointMarker(record.toDefinition());
    }
}
