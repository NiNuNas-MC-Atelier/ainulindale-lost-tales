package com.ninuna.losttales.progression.perk;

import com.ninuna.losttales.LostTalesMod;
import com.ninuna.losttales.armour.Armour;
import com.ninuna.losttales.compat.lotr.LotrWeaponKinds;
import com.ninuna.losttales.progression.ProgressionPlayerData;
import com.ninuna.losttales.progression.skill.WeaponKind;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

public final class Perks {
    private Perks() {}

    public static PerkIndex of(EntityPlayer player) {
        if (player == null || player.worldObj == null) {
            return PerkIndex.EMPTY;
        }
        PerkIndex taken;
        if (player.worldObj.isRemote) {
            taken = LostTalesMod.proxy == null ? PerkIndex.EMPTY
                    : LostTalesMod.proxy.clientPerkIndex(player);
        } else {
            ProgressionPlayerData data = ProgressionPlayerData.get(player);
            taken = data == null ? PerkIndex.EMPTY : data.perkIndex();
        }
        if (taken == null) {
            return PerkIndex.EMPTY;
        }
        return taken.hasArmourPerks() ? taken.armoured(Armour.worn(player)) : taken;
    }

    public static PerkIndex.WeaponMatch weapon(final ItemStack stack) {
        final WeaponKind kind = LotrWeaponKinds.kindOf(stack);
        return new PerkIndex.WeaponMatch() {
            @Override
            public boolean matches(List<String> names) {
                return LotrWeaponKinds.names(names, kind, stack);
            }
        };
    }

    public static PerkIndex.WeaponMatch kind(final WeaponKind kind, final ItemStack stack) {
        return new PerkIndex.WeaponMatch() {
            @Override
            public boolean matches(List<String> names) {
                return LotrWeaponKinds.names(names, kind, stack);
            }
        };
    }
}
