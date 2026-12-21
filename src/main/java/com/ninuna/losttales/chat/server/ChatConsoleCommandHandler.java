package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatCommandText;
import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.util.LostTalesLog;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.rcon.RConConsoleSource;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.CommandEvent;

// Command blocks are left out because they would flood the log. RCON commands wait for the server
// thread.
public final class ChatConsoleCommandHandler {
    private static final long NOTICE_MILLIS = 1000L;
    static final int MAX_RCON_WAITING = 64;
    private static String lastActor = "";
    private static long lastRecordedMillis;
    private static final Queue<String> RCON_WAITING = new ConcurrentLinkedQueue<String>();
    private static final AtomicInteger RCON_COUNT = new AtomicInteger();

    @SubscribeEvent
    public void onCommand(CommandEvent event) {
        if (event == null || event.isCanceled() || event.command == null
                || event.sender == null) {
            return;
        }
        ICommandSender sender = event.sender;
        if (sender instanceof RConConsoleSource) {
            waitForServerThread(ChatCommandText.describe(event.command.getCommandName(),
                    aliasesOf(event), event.parameters, ChatCommandText.serverNames()));
            return;
        }
        String actor;
        String context = "";
        if (sender instanceof EntityPlayerMP) {
            actor = sender.getCommandSenderName();
            context = ChatCommandContexts.beginCommand(
                    ((EntityPlayerMP)sender).getUniqueID(),
                    System.currentTimeMillis());
        } else if (sender instanceof MinecraftServer) {
            actor = LostTalesServerBroadcastHook.SERVER_NAME;
        } else {
            return;
        }
        LostTalesChatService.console(ChatConsoleEvent.Kind.COMMAND,
                ChatConsoleEvent.Severity.INFO, actor,
                ChatCommandText.describe(event.command.getCommandName(),
                        aliasesOf(event), event.parameters,
                        ChatCommandText.serverNames()), context);
        noteRecorded(actor, System.currentTimeMillis());
        LostTalesChatRoleRosterWatcher.checkSoon();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event == null || event.phase != TickEvent.Phase.START
                || RCON_COUNT.get() == 0) {
            return;
        }
        List<String> commands = takeRconWaiting();
        for (String command : commands) {
            LostTalesChatService.console(ChatConsoleEvent.Kind.COMMAND,
                    ChatConsoleEvent.Severity.INFO, RConConsoleSource.instance
                            .getCommandSenderName(), command);
        }
        if (!commands.isEmpty()) {
            LostTalesChatRoleRosterWatcher.checkSoon();
        }
    }

    static boolean waitForServerThread(String described) {
        if (described == null || described.trim().length() == 0) {
            return false;
        }
        if (RCON_COUNT.incrementAndGet() > MAX_RCON_WAITING) {
            RCON_COUNT.decrementAndGet();
            LostTalesLog.warning("An RCON command was left out of the Server Log because %s"
                    + " others are already waiting for the server thread (%s)",
                    Integer.valueOf(MAX_RCON_WAITING), described);
            return false;
        }
        RCON_WAITING.add(described);
        return true;
    }

    static List<String> takeRconWaiting() {
        List<String> taken = new ArrayList<String>();
        String described;
        while ((described = RCON_WAITING.poll()) != null) {
            RCON_COUNT.decrementAndGet();
            taken.add(described);
        }
        return taken;
    }

    private static List<String> aliasesOf(CommandEvent event) {
        List<String> names = new ArrayList<String>();
        try {
            List<?> aliases = event.command.getCommandAliases();
            if (aliases != null) {
                for (Object alias : aliases) {
                    if (alias instanceof String) {
                        names.add((String)alias);
                    }
                }
            }
        } catch (RuntimeException brokenCommand) {
            return Collections.emptyList();
        }
        return names;
    }

    static synchronized void noteRecorded(String actor, long now) {
        lastActor = actor;
        lastRecordedMillis = now;
    }

    static synchronized boolean recordedJustNow(String actor, long now) {
        return actor != null && actor.length() > 0
                && actor.equalsIgnoreCase(lastActor)
                && now - lastRecordedMillis <= NOTICE_MILLIS;
    }

    public static synchronized void clear() {
        lastActor = "";
        lastRecordedMillis = 0L;
        takeRconWaiting();
    }
}
