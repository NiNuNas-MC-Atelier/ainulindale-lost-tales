package com.ninuna.losttales.progression.perk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

public final class PerkRuntime {
    private static final Map<UUID, Moments> SERVER = new HashMap<UUID, Moments>();
    private static final Map<UUID, Moments> CLIENT = new HashMap<UUID, Moments>();
    private static boolean cleaving;

    private PerkRuntime() {}

    public static synchronized Moments of(EntityPlayer player) {
        Map<UUID, Moments> side = player.worldObj != null && player.worldObj.isRemote
                ? CLIENT : SERVER;
        Moments moments = side.get(player.getUniqueID());
        if (moments == null) {
            moments = new Moments();
            side.put(player.getUniqueID(), moments);
        }
        return moments;
    }

    public static synchronized void forget(UUID playerId) {
        SERVER.remove(playerId);
    }

    public static synchronized void clearServer() {
        SERVER.clear();
        cleaving = false;
    }

    public static synchronized void clearClient() {
        CLIENT.clear();
    }

    static boolean isCleaving() {
        return cleaving;
    }

    static void setCleaving(boolean now) {
        cleaving = now;
    }

    public static final class Moments {
        public int drawnTicks;
        public int drawAdded;
        public long lastShot = Long.MIN_VALUE;
        public long lastBlock = Long.MIN_VALUE;
        public boolean blocking;
        public boolean chargeSpent;
        public long lastStandUntil = Long.MIN_VALUE;
        public long lastStandReady = Long.MIN_VALUE;
        public double travelCarry;
        public final List<Wear> wear = new ArrayList<Wear>();
        public boolean spearsMarked;
        public int raisedMount = -1;
    }

    public static final class Wear {
        public final ItemStack stack;
        public final int damageBefore;
        public final double chance;

        public Wear(ItemStack stack, double chance) {
            this.stack = stack;
            this.damageBefore = stack.getItemDamage();
            this.chance = chance;
        }
    }
}
