package com.ninuna.losttales.compat.lotr;

import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import lotr.common.entity.npc.LOTREntityNPC;
import lotr.common.fac.LOTRFaction;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

// An enemy is an NPC of a faction the character has negative alignment with. LOTR's NPCs decide
// whom to attack the same way.
public final class LotrNpcRelations {
    private LotrNpcRelations() {}

    public static boolean isNpc(Entity entity) {
        try {
            return entity instanceof LOTREntityNPC;
        } catch (LinkageError incompatible) {
            return false;
        }
    }

    public static boolean isEnemyOf(Entity entity, EntityPlayer player) {
        if (player == null || !isNpc(entity)) {
            return false;
        }
        try {
            LOTRFaction faction = ((LOTREntityNPC)entity).getFaction();
            LOTRPlayerData data = LOTRLevelData.getData(player);
            return faction != null && data != null
                    && data.getAlignment(faction) < 0.0F;
        } catch (RuntimeException unreadable) {
            return false;
        } catch (LinkageError incompatible) {
            return false;
        }
    }
}
