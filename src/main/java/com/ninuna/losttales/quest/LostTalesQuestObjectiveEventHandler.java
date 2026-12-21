package com.ninuna.losttales.quest;

import com.ninuna.losttales.quickloot.LostTalesQuickLootInventoryHelper;
import com.ninuna.losttales.fellowship.quest.FellowshipQuestProgressCoordinator;
import com.ninuna.losttales.quest.world.WorldQuests;
import com.ninuna.losttales.world.map.waypoint.LostTalesWaypointFastTravelPolicy;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import com.ninuna.losttales.compat.lotr.LotrNpcRelations;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
// Registered on both Forge's and FML's bus, since the events come from both.
public final class LostTalesQuestObjectiveEventHandler {

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event == null || event.entityLiving == null || event.entityLiving.worldObj == null || event.entityLiving.worldObj.isRemote) {
            return;
        }

        LostTalesQuestManager.handleDeath(event.entityLiving);
        EntityPlayerMP player = resolveQuestKillCredit(event.source);
        if (player != null) {
            FellowshipQuestProgressCoordinator.getInstance().handleAuthoritativeKill(player, event.entityLiving);
            WorldQuests.handleKill(player, event.entityLiving);
        }
    }

    // FML's event fires once the item is in the inventory. Forge's pickup fires on every touch
    // before that, so it isn't used.
    @SubscribeEvent
    public void onItemPickup(PlayerEvent.ItemPickupEvent event) {
        if (event == null || !(event.player instanceof EntityPlayerMP) || event.player.worldObj == null || event.player.worldObj.isRemote) {
            return;
        }

        EntityItem itemEntity = event.pickedUp;
        ItemStack stack = itemEntity == null ? null : itemEntity.getEntityItem();
        LostTalesQuestManager.handleItemReceived((EntityPlayerMP) event.player, stack);
    }

    @SubscribeEvent
    public void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event == null || !(event.player instanceof EntityPlayerMP) || event.player.worldObj == null || event.player.worldObj.isRemote) {
            return;
        }

        LostTalesQuestManager.handleItemCrafted((EntityPlayerMP) event.player, event.crafting);
        WorldQuests.handleCraft((EntityPlayerMP) event.player, event.crafting);
    }

    @SubscribeEvent
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event == null || !(event.entityPlayer instanceof EntityPlayerMP) || event.entityPlayer.worldObj == null || event.entityPlayer.worldObj.isRemote) {
            return;
        }
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_AIR && event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        // A missive board's request asks other mods like a right-click would. It isn't a touch and
        // starts nothing.
        if (LostTalesQuickLootInventoryHelper.isAskingQuietly()) {
            return;
        }

        EntityPlayerMP player = (EntityPlayerMP) event.entityPlayer;
        ItemStack held = player.inventory == null ? null : player.inventory.getCurrentItem();
        String startsQuest = QuestStarters.questIdOf(held);
        if (startsQuest.length() > 0) {
            QuestStartGate.start(player, startsQuest, QuestStartProof.item(held));
        }

        if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            QuestStartGate.touchedBlock(player, event.x, event.y, event.z);
        }
    }

    // Quests answer first. Where they did and it's a LOTR NPC, LOTR's talk, trade or hire waits.
    @SubscribeEvent
    public void onEntityInteract(EntityInteractEvent event) {
        if (event == null || !(event.entityPlayer instanceof EntityPlayerMP) || event.entityPlayer.worldObj == null || event.entityPlayer.worldObj.isRemote) {
            return;
        }
        if (QuestStartGate.touchedCreature((EntityPlayerMP) event.entityPlayer, event.target)
                && LotrNpcRelations.isNpc(event.target) && event.isCancelable()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event == null || !(event.player instanceof EntityPlayerMP)
                || event.player.worldObj == null
                || event.player.worldObj.isRemote) {
            return;
        }

        if (event.phase == TickEvent.Phase.START) {
            LostTalesWaypointFastTravelPolicy
                    .cancelUnauthorizedTarget(
                            (EntityPlayerMP)event.player);
            return;
        }
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        LostTalesQuestManager.settleHandOvers((EntityPlayerMP) event.player);
        if (event.player.ticksExisted % 20 != 0) {
            return;
        }

        FellowshipQuestProgressCoordinator.getInstance()
                .handleAuthoritativeTravel((EntityPlayerMP) event.player);
        LostTalesQuestManager.handlePlayerTick((EntityPlayerMP) event.player);
        WorldQuests.handlePlayerTick((EntityPlayerMP) event.player);
    }

    private EntityPlayerMP resolveQuestKillCredit(DamageSource source) {
        if (source == null) {
            return null;
        }

        Entity direct = source.getEntity();
        EntityPlayerMP player = playerFromEntity(direct);
        if (player != null) {
            return player;
        }

        Entity sourceEntity = source.getSourceOfDamage();
        player = playerFromEntity(sourceEntity);
        if (player != null) {
            return player;
        }

        if (sourceEntity instanceof EntityArrow) {
            player = playerFromEntity(((EntityArrow) sourceEntity).shootingEntity);
            if (player != null) {
                return player;
            }
        }

        if (sourceEntity instanceof EntityThrowable) {
            player = playerFromEntity(((EntityThrowable) sourceEntity).getThrower());
            if (player != null) {
                return player;
            }
        }

        return null;
    }

    private EntityPlayerMP playerFromEntity(Entity entity) {
        if (entity instanceof EntityPlayerMP) {
            return (EntityPlayerMP) entity;
        }
        if (entity instanceof EntityTameable) {
            Entity owner = ((EntityTameable) entity).getOwner();
            if (owner instanceof EntityPlayerMP) {
                return (EntityPlayerMP) owner;
            }
        }
        return null;
    }
}
