package com.ninuna.losttales.compat.lotr;

import lotr.common.LOTRLevelData;
import lotr.common.LOTRPlayerData;
import lotr.common.entity.npc.LOTREntityNPCRideable;
import lotr.common.entity.projectile.LOTREntityProjectileBase;
import lotr.common.inventory.LOTRContainerBarrel;
import lotr.common.tileentity.LOTRTileEntityBarrel;
import lotr.common.world.map.LOTRWaypoint;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;

// What the progression reads from LOTR: projectile items, taming, kegs and opened travel regions.
public final class LotrCountHooks {
    public static final int KEG_EMPTY = LOTRTileEntityBarrel.EMPTY;
    public static final int KEG_BREWING = LOTRTileEntityBarrel.BREWING;

    private LotrCountHooks() {}

    public static ItemStack projectileItem(Entity projectile) {
        return projectile instanceof LOTREntityProjectileBase
                ? ((LOTREntityProjectileBase) projectile).getProjectileItem() : null;
    }

    public static boolean isMount(Entity entity) {
        return entity instanceof EntityHorse || entity instanceof LOTREntityNPCRideable;
    }

    public static boolean isTamed(Entity mount) {
        if (mount instanceof EntityHorse) {
            return ((EntityHorse) mount).isTame();
        }
        return mount instanceof LOTREntityNPCRideable
                && ((LOTREntityNPCRideable) mount).isNPCTamed();
    }

    public static int kegMode(Container container) {
        LOTRTileEntityBarrel keg = openKeg(container);
        return keg == null ? -1 : keg.barrelMode;
    }

    public static ItemStack kegDrink(Container container) {
        LOTRTileEntityBarrel keg = openKeg(container);
        return keg == null ? null : keg.getStackInSlot(LOTRTileEntityBarrel.BARREL_SLOT);
    }

    private static LOTRTileEntityBarrel openKeg(Container container) {
        return container instanceof LOTRContainerBarrel
                ? ((LOTRContainerBarrel) container).theBarrel : null;
    }

    public static Set<String> openedRegions(EntityPlayer player) {
        Set<String> opened = new HashSet<String>();
        LOTRPlayerData data = LOTRLevelData.getData(player);
        if (data == null) {
            return opened;
        }
        for (LOTRWaypoint.Region region : LOTRWaypoint.Region.values()) {
            if (data.isFTRegionUnlocked(region)) {
                opened.add(region.name());
            }
        }
        return opened;
    }
}
