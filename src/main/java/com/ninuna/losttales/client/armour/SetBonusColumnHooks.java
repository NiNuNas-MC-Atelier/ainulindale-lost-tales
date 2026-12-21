package com.ninuna.losttales.client.armour;

import com.ninuna.losttales.armour.Armour;
import com.ninuna.losttales.armour.SetBonusesInForce;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

// Coremod hook: InventoryEffectRenderer.initGui asks #noEffects, so the inventory moves over for
// set bonuses like it does for potions.
public final class SetBonusColumnHooks {
    private SetBonusColumnHooks() {}

    public static boolean noEffects(Collection effects) {
        return effects.isEmpty() && !bonusInForce();
    }

    private static boolean bonusInForce() {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayer player = minecraft == null ? null : minecraft.thePlayer;
        return player != null
                && SetBonusesInForce.any(Armour.worn(player), Armour.settings(player));
    }
}
