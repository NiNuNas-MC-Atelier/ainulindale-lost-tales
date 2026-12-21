package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.chat.ChatFormattingCodes;
import com.ninuna.losttales.chat.ChatMessageValidator;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.ForgeHooks;

public final class ChatWelcome {
    public static final String KEY = "chat.losttales.welcome";
    public static final int MAX_LINES = 8;
    static final String WELCOMED_TAG = "LostTalesWelcomed";
    static final int DELAY_TICKS = 40;
    private static final int MAX_WAITING = 256;

    private static final Map<UUID, Integer> WAITING = new LinkedHashMap<UUID, Integer>();

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP)
                || lines(LostTalesConfig.chatWelcomeLines).isEmpty()
                || LostTalesServerPlayers.persistedData(event.player)
                        .getBoolean(WELCOMED_TAG)) {
            return;
        }
        noteArrival(event.player.getUniqueID());
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        for (UUID due : due()) {
            EntityPlayerMP player = LostTalesServerPlayers.findOnline(due);
            if (player != null) {
                welcome(player);
            }
        }
    }

    private static void welcome(EntityPlayerMP player) {
        NBTTagCompound saved = LostTalesServerPlayers.persistedData(player);
        if (saved.getBoolean(WELCOMED_TAG)) {
            return;
        }
        List<String> lines = lines(LostTalesConfig.chatWelcomeLines);
        if (lines.isEmpty()) {
            return;
        }
        saved.setBoolean(WELCOMED_TAG, true);
        for (String line : lines) {
            player.addChatMessage(new ChatComponentTranslation(KEY,
                    ForgeHooks.newChatWithLinks(line)));
        }
    }

    static List<String> lines(String[] configured) {
        return lines(configured, null);
    }

    public static List<String> lines(String[] configured, List<String> warnings) {
        List<String> lines = new ArrayList<String>();
        if (configured == null) {
            return lines;
        }
        int skipped = 0;
        for (String entry : configured) {
            String line = ChatFormattingCodes.stripSectionCodes(entry == null ? "" : entry)
                    .replaceAll("\\p{Cntrl}", " ").trim();
            if (line.length() > ChatMessageValidator.MAX_CHARACTERS) {
                line = line.substring(0, ChatMessageValidator.MAX_CHARACTERS).trim();
            }
            if (line.length() == 0) {
                continue;
            }
            if (lines.size() >= MAX_LINES) {
                skipped++;
            } else {
                lines.add(line);
            }
        }
        if (skipped > 0 && warnings != null) {
            warnings.add("chat.welcomeLines has " + (MAX_LINES + skipped)
                    + " lines, but only the first " + MAX_LINES
                    + " are sent, skipping the other " + skipped);
        }
        return lines;
    }

    static synchronized void noteArrival(UUID player) {
        WAITING.remove(player);
        WAITING.put(player, Integer.valueOf(DELAY_TICKS));
        Iterator<UUID> oldest = WAITING.keySet().iterator();
        while (WAITING.size() > MAX_WAITING && oldest.hasNext()) {
            oldest.next();
            oldest.remove();
        }
    }

    static synchronized List<UUID> due() {
        List<UUID> due = new ArrayList<UUID>();
        Iterator<Map.Entry<UUID, Integer>> each = WAITING.entrySet().iterator();
        while (each.hasNext()) {
            Map.Entry<UUID, Integer> waiting = each.next();
            int left = waiting.getValue().intValue() - 1;
            if (left <= 0) {
                due.add(waiting.getKey());
                each.remove();
            } else {
                waiting.setValue(Integer.valueOf(left));
            }
        }
        return due;
    }

    public static synchronized void clear() {
        WAITING.clear();
    }
}
