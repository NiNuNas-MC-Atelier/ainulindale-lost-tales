package com.ninuna.losttales.compat.discord;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.server.ChatHistory;
import com.ninuna.losttales.chat.server.ChatHistoryStorage;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.util.LostTalesDimensionHelper;
import cpw.mods.fml.common.FMLLog;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;

final class DiscordMessageLinkStorage {

    private static DiscordMessageLinkWorldData attached;

    static final DiscordMessageLinks.MessageIndex HISTORY =
            new DiscordMessageLinks.MessageIndex() {
                @Override
                public boolean holds(long messageId) {
                    return ChatHistory.channelOf(messageId) != null;
                }
            };

    private DiscordMessageLinkStorage() {}

    static DiscordMessageLinkWorldData get(World world) {
        if (world == null) {
            throw new IllegalArgumentException("world must not be null");
        }
        if (world.isRemote) {
            throw new IllegalArgumentException(
                    "Discord message link storage is server-side only");
        }
        WorldServer overworld = LostTalesDimensionHelper.overworld(world);
        MapStorage storage = overworld.mapStorage;
        DiscordMessageLinkWorldData data = (DiscordMessageLinkWorldData) storage.loadData(
                DiscordMessageLinkWorldData.class, DiscordMessageLinkWorldData.DATA_NAME);
        if (data == null) {
            data = new DiscordMessageLinkWorldData(DiscordMessageLinkWorldData.DATA_NAME);
            storage.setData(DiscordMessageLinkWorldData.DATA_NAME, data);
        }
        return data;
    }

    static synchronized void restore(MinecraftServer server,
                                     DiscordMessageLinks live,
                                     DiscordTopicMemory topics) {
        attached = null;
        if (server == null || live == null || topics == null
                || server.worldServerForDimension(0) == null) {
            return;
        }
        try {
            DiscordMessageLinkWorldData data = get(server.worldServerForDimension(0));
            if (data.isReadOnlyForNewerVersion()) {
                FMLLog.severe("[%s] Discord message links in this save use unsupported version"
                        + " %d. They are left as they are, and the bridge keeps its links and"
                        + " topic updates in memory only for this run", LostTalesMetaData.MOD_ID,
                        Integer.valueOf(data.getUnsupportedDataVersion()));
                return;
            }
            topics.restore(data.restoredTopics(), System.currentTimeMillis());
            data.attachTopics(topics);
            attached = data;
            if (!ChatHistoryStorage.isRestoredFromSave()) {
                if (LostTalesConfig.discordEnabled) {
                    FMLLog.info("[%s] The chat history was not read from the save, so the"
                            + " Discord message links were not either. Replies, reactions and"
                            + " edits only cross for messages from this run",
                            LostTalesMetaData.MOD_ID);
                }
                return;
            }
            List<DiscordMessageLinks.SavedLink> saved = data.restoredLinks();
            int kept = live.restore(saved, HISTORY);
            data.attach(live, kept != saved.size());
            if (!saved.isEmpty() || data.getQuarantinedEntryCount() > 0) {
                FMLLog.info("[%s] Restored %d of %d Discord message links from the "
                        + "save (%d quarantined)", LostTalesMetaData.MOD_ID,
                        Integer.valueOf(kept), Integer.valueOf(saved.size()),
                        Integer.valueOf(data.getQuarantinedEntryCount()));
            }
        } catch (RuntimeException failure) {
            FMLLog.severe("[%s] Could not read the Discord message links from the save. The"
                    + " bridge keeps its links in memory only for this run: %s",
                    LostTalesMetaData.MOD_ID, DiscordHttp.describe(failure));
        }
    }

    static synchronized void release() {
        DiscordMessageLinkWorldData data = attached;
        attached = null;
        if (data != null) {
            data.detach();
        }
    }
}
