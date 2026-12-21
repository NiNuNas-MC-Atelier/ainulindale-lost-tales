package com.ninuna.losttales.chat.server;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.ChatConsoleEvent;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.util.LostTalesDimensionHelper;
import cpw.mods.fml.common.FMLLog;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;

public final class ChatHistoryStorage {

    private ChatHistoryStorage() {}

    public static ChatHistoryWorldData get(World world) {
        if (world == null) {
            throw new IllegalArgumentException("world must not be null");
        }
        if (world.isRemote) {
            throw new IllegalArgumentException(
                    "Chat history storage is server-side only");
        }
        WorldServer overworld = LostTalesDimensionHelper.overworld(world);
        MapStorage storage = overworld.mapStorage;
        ChatHistoryWorldData data = (ChatHistoryWorldData) storage.loadData(
                ChatHistoryWorldData.class, ChatHistoryWorldData.DATA_NAME);
        if (data == null) {
            data = new ChatHistoryWorldData(ChatHistoryWorldData.DATA_NAME);
            storage.setData(ChatHistoryWorldData.DATA_NAME, data);
            data.markDirty();
        }
        return data;
    }

    // Runs after the channels and config are in place, since kept lines name their channel by id.
    public static void restore(MinecraftServer server) {
        if (server == null || server.worldServerForDimension(0) == null) {
            return;
        }
        if (!LostTalesConfig.chatHistoryPersisted) {
            ChatHistory.attach(null);
            return;
        }
        try {
            ChatHistoryWorldData data = get(server.worldServerForDimension(0));
            if (data.isReadOnlyForNewerVersion()) {
                FMLLog.severe("[%s] Chat history in this save uses unsupported version %d. The"
                        + " history is kept in memory only for this run",
                        LostTalesMetaData.MOD_ID,
                        Integer.valueOf(data.getUnsupportedDataVersion()));
                ChatHistory.attach(null);
                return;
            }
            List<ChatHistory.Entry> entries = data.takeRestored();
            int kept = ChatHistory.restore(entries);
            List<ChatConsoleEvent> events = data.takeRestoredEvents();
            int keptEvents = ChatConsoleStream.restore(events,
                    data.takeRestoredEventReactions());
            ChatHistory.attach(data);
            FMLLog.info("[%s] Restored %d of %d kept chat lines and %d of %d console events from the save (%d quarantined)",
                    LostTalesMetaData.MOD_ID, Integer.valueOf(kept),
                    Integer.valueOf(entries.size()),
                    Integer.valueOf(keptEvents), Integer.valueOf(events.size()),
                    Integer.valueOf(data.getQuarantinedEntryCount()));
        } catch (RuntimeException failure) {
            FMLLog.severe("[%s] Could not read the chat history from the save. It is kept in"
                    + " memory only for this run: %s",
                    LostTalesMetaData.MOD_ID, failure);
            ChatHistory.attach(null);
        }
    }

    public static void release() {
        ChatHistoryWorldData data = ChatHistory.attached();
        if (data != null) {
            data.hold(ChatHistory.snapshot(), ChatConsoleStream.snapshot(),
                    ChatConsoleStream.reactionsSnapshot());
        }
        ChatHistory.attach(null);
    }

    public static boolean isRestoredFromSave() {
        return ChatHistory.attached() != null;
    }
}
