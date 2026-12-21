package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.permission.LostTalesPermissions;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;

// /op and /deop fire no event, so the roster is checked once a minute and after each command.
public final class LostTalesChatRoleRosterWatcher {
    private static final int CHECK_INTERVAL_TICKS = 20 * 60;

    private static int ticksUntilCheck = CHECK_INTERVAL_TICKS;
    private static String lastSignature;
    private static final Set<UUID> SEEN = new HashSet<UUID>();
    private static final Set<UUID> OPERATORS = new HashSet<UUID>();
    private static final Set<UUID> CONSOLE_READERS = new HashSet<UUID>();

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event == null || event.phase != TickEvent.Phase.END
                || MinecraftServer.getServer() == null) {
            return;
        }
        if (--ticksUntilCheck > 0) {
            return;
        }
        ticksUntilCheck = CHECK_INTERVAL_TICKS;
        String signature = LostTalesChatService.roleRosterSignature();
        if (lastSignature == null) {
            lastSignature = signature;
        } else if (!signature.equals(lastSignature)) {
            lastSignature = signature;
            LostTalesChatService.sendAccessToAll(null);
        }
        tellWhoseStandingChanged();
    }

    static void checkSoon() {
        ticksUntilCheck = 1;
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event != null && event.player instanceof EntityPlayerMP
                && event.player.getUniqueID() != null) {
            EntityPlayerMP player = (EntityPlayerMP)event.player;
            UUID id = player.getUniqueID();
            SEEN.add(id);
            if (LostTalesPermissions.isOperator(player)) {
                OPERATORS.add(id);
            }
            if (ChatChannelPolicy.readsConsole(player)) {
                CONSOLE_READERS.add(id);
            }
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event != null && event.player != null) {
            UUID id = event.player.getUniqueID();
            SEEN.remove(id);
            OPERATORS.remove(id);
            CONSOLE_READERS.remove(id);
        }
    }

    private static void tellWhoseStandingChanged() {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        @SuppressWarnings("unchecked")
        List<EntityPlayerMP> online =
                server.getConfigurationManager().playerEntityList;
        Set<UUID> seen = new HashSet<UUID>();
        Set<UUID> operators = new HashSet<UUID>();
        Set<UUID> readers = new HashSet<UUID>();
        for (EntityPlayerMP player : online) {
            UUID id = player == null ? null : player.getUniqueID();
            if (id == null) {
                continue;
            }
            seen.add(id);
            boolean operator = LostTalesPermissions.isOperator(player);
            boolean reads = ChatChannelPolicy.readsConsole(player);
            if (operator) {
                operators.add(id);
            }
            if (reads) {
                readers.add(id);
            }
            if (!SEEN.contains(id)) {
                continue;
            }
            if (operator != OPERATORS.contains(id)) {
                ChatComponentTranslation note = new ChatComponentTranslation(
                        operator ? "chat.losttales.operator.granted"
                                : "chat.losttales.operator.revoked");
                note.getChatStyle().setColor(EnumChatFormatting.YELLOW);
                player.addChatMessage(note);
            }
            if (reads && !CONSOLE_READERS.contains(id)) {
                LostTalesChatService.sendConsoleHistory(player);
            }
        }
        SEEN.clear();
        SEEN.addAll(seen);
        OPERATORS.clear();
        OPERATORS.addAll(operators);
        CONSOLE_READERS.clear();
        CONSOLE_READERS.addAll(readers);
    }

    static void noteBroadcast(String signature) {
        lastSignature = signature;
    }

    public static void clear() {
        ticksUntilCheck = CHECK_INTERVAL_TICKS;
        lastSignature = null;
        SEEN.clear();
        OPERATORS.clear();
        CONSOLE_READERS.clear();
    }
}
