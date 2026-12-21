package com.ninuna.losttales.accessory.effect;

import com.ninuna.losttales.LostTalesMod;
import com.ninuna.losttales.util.LostTalesLog;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

// Called by the coremod from Entity.isInvisible, sight checks and AI targeting. Errors are logged
// once and count as not concealed.
public final class AccessoryConcealmentHooks {
    private static volatile boolean failureLogged;

    private AccessoryConcealmentHooks() {}

    public static boolean isConcealed(Entity entity) {
        try {
            return concealed(entity);
        } catch (RuntimeException failure) {
            logOnce(failure);
        } catch (LinkageError incompatible) {
            logOnce(incompatible);
        }
        return false;
    }

    private static boolean concealed(Entity entity) {
        if (!(entity instanceof EntityPlayer) || entity.worldObj == null) {
            return false;
        }
        EntityPlayer player = (EntityPlayer)entity;
        if (!entity.worldObj.isRemote) {
            return AccessoryEffectService.isConcealed(player);
        }
        return LostTalesMod.proxy != null
                && LostTalesMod.proxy.isAccessoryConcealed(player);
    }

    private static void logOnce(Throwable failure) {
        if (failureLogged) {
            return;
        }
        failureLogged = true;
        LostTalesLog.warning("Could not read concealment, players stay visible: %s",
                failure.toString());
    }
}
