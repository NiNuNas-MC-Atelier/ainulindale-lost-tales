package com.ninuna.losttales.character.server;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.character.storage.CharacterWorldData;
import com.ninuna.losttales.character.switching.CharacterSwitchCoordinator;
import com.ninuna.losttales.character.switching.CharacterSwitchSourceRestore;
import com.ninuna.losttales.character.validation.CharacterErrorId;
import com.ninuna.losttales.compat.discord.DiscordGameEventRelay;
import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.event.entity.player.AchievementEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerPickupXpEvent;
import net.minecraftforge.event.world.BlockEvent;

public final class CharacterJoin {
    // Written on the server thread, read from any.
    private static final Map<UUID, Waiting> WAITING =
            new ConcurrentHashMap<UUID, Waiting>();
    private static final Map<String, UUID> NAMES =
            new ConcurrentHashMap<String, UUID>();
    private static final double HELD_SLACK_SQUARED = 0.01D;

    public static boolean isWaiting(Entity entity) {
        Waiting waiting = entity instanceof EntityPlayerMP
                ? WAITING.get(entity.getUniqueID()) : null;
        return waiting != null && waiting.firstVisit;
    }

    public static boolean isHeld(Entity entity) {
        return entity instanceof EntityPlayerMP
                && WAITING.containsKey(entity.getUniqueID());
    }

    public static boolean isHeldForJournal(Entity entity) {
        Waiting waiting = entity instanceof EntityPlayerMP
                ? WAITING.get(entity.getUniqueID()) : null;
        return waiting != null && waiting.journalHeld;
    }

    public static String inCharacterRefusal(Entity entity) {
        if (isWaiting(entity)) {
            return "chat.losttales.identity.first_character";
        }
        return isHeldForJournal(entity) ? "chat.losttales.identity.journal_held" : null;
    }

    public static boolean settleJournalHold(EntityPlayerMP player) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote
                || player.getUniqueID() == null) {
            return false;
        }
        boolean held = CharacterSwitchSourceRestore.characterRemovalRefusal(
                player.worldObj, player.getUniqueID()) == CharacterErrorId.SWITCH_JOURNAL_HELD;
        Waiting waiting = WAITING.get(player.getUniqueID());
        boolean wasHeld = waiting != null && waiting.journalHeld;
        if (held) {
            if (waiting == null) {
                waiting = new Waiting();
                waiting.firstVisit = false;
                WAITING.put(player.getUniqueID(), waiting);
            }
            waiting.journalHeld = true;
            waiting.hold(player.posX, player.posY, player.posZ);
            player.capabilities.disableDamage = true;
            player.sendPlayerAbilities();
        } else if (wasHeld) {
            waiting.journalHeld = false;
            if (!waiting.firstVisit) {
                WAITING.remove(player.getUniqueID());
                player.theItemInWorldManager.getGameType()
                        .configurePlayerCapabilities(player.capabilities);
                player.sendPlayerAbilities();
            }
        }
        if (held != wasHeld) {
            sendRoster(player);
        }
        return held;
    }

    private static void sendRoster(EntityPlayerMP player) {
        try {
            CharacterRoster roster = CharacterStorage.get(player.worldObj)
                    .getRoster(player.getUniqueID());
            if (roster != null) {
                CharacterSyncManager.sendRoster(player,
                        CharacterSyncManager.UNSOLICITED_REQUEST_ID, roster);
            }
        } catch (RuntimeException unreadable) {
            // It arrives with the roster request the page sends.
        }
    }

    public static boolean isWaitingAccount(String account) {
        return account != null
                && NAMES.containsKey(account.trim().toLowerCase(Locale.ROOT));
    }

    public static void holdJoinLine(String account, IChatComponent line) {
        UUID id = account == null ? null
                : NAMES.get(account.trim().toLowerCase(Locale.ROOT));
        Waiting waiting = id == null ? null : WAITING.get(id);
        if (waiting != null) {
            waiting.joinLine = line;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLoadFromFile(PlayerEvent.LoadFromFile event) {
        if (event == null || !(event.entityPlayer instanceof EntityPlayerMP)
                || event.entityPlayer.worldObj == null
                || event.entityPlayer.worldObj.isRemote) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP)event.entityPlayer;
        Boolean noCharacter = playsNoCharacter(player);
        if (Boolean.FALSE.equals(noCharacter)) {
            return;
        }
        Waiting waiting = new Waiting();
        waiting.storeUnreadable = noCharacter == null;
        WAITING.put(player.getUniqueID(), waiting);
        if (player.getGameProfile() != null
                && player.getGameProfile().getName() != null) {
            NAMES.put(player.getGameProfile().getName().trim()
                    .toLowerCase(Locale.ROOT), player.getUniqueID());
        }
    }

    static void arrive(EntityPlayerMP player, CharacterRoster roster) {
        Waiting waiting = player == null ? null : WAITING.get(player.getUniqueID());
        if (waiting == null || !waiting.firstVisit) {
            return;
        }
        waiting.storeUnreadable = false;
        if (roster != null && roster.getActiveCharacterId() != null) {
            endFirstVisit(player);
            return;
        }
        if (roster != null && !roster.getCharacters().isEmpty()
                && join(player, roster.getCharacters().get(0).getCharacterId())
                        .isSuccessful()) {
            return;
        }
        waiting.hold(player.posX, player.posY, player.posZ);
        player.capabilities.disableDamage = true;
        player.sendPlayerAbilities();
    }

    static CharacterOperationResult join(EntityPlayerMP player, UUID characterId) {
        CharacterOperationResult result = CharacterSwitchCoordinator
                .getInstance().joinAs(player, characterId);
        if (!result.isSuccessful()) {
            FMLLog.warning("[%s] Could not set up the first character of %s: %s",
                    LostTalesMetaData.MOD_ID, player.getUniqueID(),
                    result.getErrorId().getId());
            return result;
        }
        Waiting waiting = endFirstVisit(player);
        player.theItemInWorldManager.getGameType()
                .configurePlayerCapabilities(player.capabilities);
        player.sendPlayerAbilities();
        MinecraftServer server = MinecraftServer.getServer();
        if (waiting != null && waiting.joinLine != null && server != null
                && server.getConfigurationManager() != null) {
            server.getConfigurationManager().sendChatMsg(waiting.joinLine);
        }
        DiscordGameEventRelay.announceJoin(player);
        LostTalesChatService.sendAccessToAll(null);
        return result;
    }

    static Boolean playsNoCharacter(EntityPlayerMP player) {
        try {
            CharacterWorldData data = CharacterStorage.get(player.worldObj);
            if (data.isReadOnlyForNewerVersion()) {
                return null;
            }
            CharacterRoster roster = data.getRoster(player.getUniqueID());
            return Boolean.valueOf(roster == null || roster.getActiveCharacterId() == null);
        } catch (RuntimeException unreadable) {
            FMLLog.warning("[%s] Could not read the roster of %s on arrival: %s",
                    LostTalesMetaData.MOD_ID, player.getUniqueID(),
                    unreadable.toString());
            return null;
        }
    }

    public static boolean waitsOnUnreadableStore(EntityPlayerMP player) {
        Waiting waiting = player == null ? null : WAITING.get(player.getUniqueID());
        return waiting != null && waiting.storeUnreadable;
    }

    static void arriveUnreadable(EntityPlayerMP player) {
        Waiting waiting = player == null ? null : WAITING.get(player.getUniqueID());
        if (waiting == null) {
            return;
        }
        waiting.storeUnreadable = true;
        waiting.hold(player.posX, player.posY, player.posZ);
        player.capabilities.disableDamage = true;
        player.sendPlayerAbilities();
        String account = player.getGameProfile() == null
                ? player.getCommandSenderName() : player.getGameProfile().getName();
        LostTalesChatService.console(ChatConsoleEvent.Kind.WARNING,
                ChatConsoleEvent.Severity.WARNING, "",
                account + " joined while the server cannot read characters, so they wait as a"
                        + " ghost until the character data can be read again");
    }

    static void readsAgain(EntityPlayerMP player) {
        Waiting waiting = player == null ? null : WAITING.get(player.getUniqueID());
        if (waiting != null) {
            waiting.storeUnreadable = false;
        }
    }

    private static Waiting forget(EntityPlayerMP player) {
        Waiting waiting = WAITING.remove(player.getUniqueID());
        NAMES.values().remove(player.getUniqueID());
        return waiting;
    }

    private static Waiting endFirstVisit(EntityPlayerMP player) {
        NAMES.values().remove(player.getUniqueID());
        Waiting waiting = WAITING.get(player.getUniqueID());
        if (waiting == null) {
            return null;
        }
        if (waiting.journalHeld) {
            waiting.firstVisit = false;
            return waiting;
        }
        return WAITING.remove(player.getUniqueID());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLogout(PlayerLoggedOutEvent event) {
        if (event != null && event.player instanceof EntityPlayerMP) {
            forget((EntityPlayerMP)event.player);
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !isHeld(event.player)) {
            return;
        }
        Waiting waiting = WAITING.get(event.player.getUniqueID());
        if (waiting == null || !waiting.held) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP)event.player;
        player.fallDistance = 0.0F;
        if (player.getDistanceSq(waiting.x, waiting.y, waiting.z)
                > HELD_SLACK_SQUARED) {
            player.playerNetServerHandler.setPlayerLocation(waiting.x,
                    waiting.y, waiting.z, player.rotationYaw,
                    player.rotationPitch);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttacked(LivingAttackEvent event) {
        if (isHeld(event.entityLiving)
                || event.source != null && isHeld(event.source.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onTargeted(LivingSetAttackTargetEvent event) {
        if (isHeld(event.target) && event.entityLiving instanceof EntityLiving) {
            ((EntityLiving)event.entityLiving).setAttackTarget(null);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttack(AttackEntityEvent event) {
        refuse(event.entityPlayer, event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        refuse(event.entityPlayer, event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onInteractWith(EntityInteractEvent event) {
        refuse(event.entityPlayer, event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        refuse(event.getPlayer(), event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPlace(BlockEvent.PlaceEvent event) {
        refuse(event.player, event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPickup(EntityItemPickupEvent event) {
        refuse(event.entityPlayer, event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPickupXp(PlayerPickupXpEvent event) {
        refuse(event.entityPlayer, event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAchievement(AchievementEvent event) {
        refuse(event.entityPlayer, event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onToss(ItemTossEvent event) {
        if (!isHeld(event.player) || event.entityItem == null) {
            return;
        }
        ItemStack stack = event.entityItem.getEntityItem();
        if (stack != null && event.player.inventory.addItemStackToInventory(stack)
                && stack.stackSize <= 0) {
            event.setCanceled(true);
        }
    }

    private static void refuse(Entity player,
                               cpw.mods.fml.common.eventhandler.Event event) {
        if (isHeld(player) && event.isCancelable()) {
            event.setCanceled(true);
        }
    }

    public static void clear() {
        WAITING.clear();
        NAMES.clear();
    }

    private static final class Waiting {
        volatile boolean firstVisit = true;
        volatile boolean journalHeld;
        volatile boolean held;
        volatile double x;
        volatile double y;
        volatile double z;
        volatile IChatComponent joinLine;
        volatile boolean storeUnreadable;

        void hold(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.held = true;
        }
    }
}
