package com.ninuna.losttales.compat.lotr.structure;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.storage.CharacterStorage;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import lotr.common.LOTRLevelData;
import lotr.common.item.LOTRItemStructureSpawner;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.UUID;

// LOTR's per-player flag is never written, so lifting a ban on an account can't leave one of its
// characters banned.
public final class LotrStructureBans {
    private static final String BANNED_LINE = "chat.lotr.spawnStructure.banned";

    private static volatile boolean failureLogged;

    public static boolean bannedForEveryone() {
        return LOTRLevelData.structuresBanned();
    }

    public static void setBannedForEveryone(boolean banned) {
        LOTRLevelData.setStructuresBanned(banned);
    }

    static boolean isBanned(EntityPlayer player) {
        UUID account = player.getUniqueID();
        UUID character = null;
        CharacterRoster roster = CharacterStorage.get(player.worldObj).getRoster(account);
        if (roster != null) {
            character = roster.getActiveCharacterId();
        }
        return LotrStructureBanStorage.get(player.worldObj).isBanned(account, character);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
                || event.entityPlayer == null || event.entityPlayer.worldObj == null
                || event.entityPlayer.worldObj.isRemote) {
            return;
        }
        ItemStack held = event.entityPlayer.getCurrentEquippedItem();
        if (held == null) {
            return;
        }
        try {
            // LOTR's own switch shows its own message when it's on.
            if (!(held.getItem() instanceof LOTRItemStructureSpawner)
                    || bannedForEveryone() || !isBanned(event.entityPlayer)) {
                return;
            }
            event.setCanceled(true);
            event.entityPlayer.addChatMessage(new ChatComponentTranslation(BANNED_LINE));
        } catch (LinkageError incompatible) {
            logOnce(incompatible);
        } catch (RuntimeException unreadable) {
            logOnce(unreadable);
        }
    }

    private static void logOnce(Throwable failure) {
        if (failureLogged) {
            return;
        }
        failureLogged = true;
        FMLLog.warning("[%s] Could not check structure bans, so they do not apply: %s",
                LostTalesMetaData.MOD_ID, failure.toString());
    }
}
