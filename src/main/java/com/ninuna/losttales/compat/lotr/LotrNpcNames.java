package com.ninuna.losttales.compat.lotr;

import lotr.common.entity.npc.LOTREntityNPC;
import net.minecraft.entity.Entity;

// LOTR names an NPC like Hamfast the Hobbit, with the kind in the server's language. The name alone
// reads the same in every language.
public final class LotrNpcNames {
    private LotrNpcNames() {}

    public static String personalName(Entity entity) {
        if (!(entity instanceof LOTREntityNPC)) {
            return "";
        }
        LOTREntityNPC npc = (LOTREntityNPC)entity;
        try {
            String name = npc.getNPCName();
            String kind = npc.getEntityClassName();
            if (name == null || name.trim().length() == 0
                    || name.equals(kind)) {
                return "";
            }
            return name.trim();
        } catch (RuntimeException unnamed) {
            return "";
        }
    }
}
