package com.ninuna.losttales.accessory;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.AccessoryCatalogPacket;
import com.ninuna.losttales.progression.ProgressionFiles;
import com.ninuna.losttales.util.LostTalesLog;
import cpw.mods.fml.common.FMLLog;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.server.MinecraftServer;

public final class Accessories {
    public static final AccessoryFiles.Game GAME = new AccessoryFiles.Game() {
        @Override
        public boolean hasItem(String itemId) {
            return Item.itemRegistry.getObject(itemId) instanceof Item;
        }
    };

    private static AccessoryCatalogue bundled = AccessoryCatalogue.EMPTY;

    private Accessories() {}

    public static synchronized void loadBundled() {
        List<String> problems = new ArrayList<String>();
        DataFiles.Kind<AccessoryDefinition> kind = AccessoryFiles.kind(GAME);
        DataFiles.Result<AccessoryDefinition> read = DataFiles.readBundled(
                ProgressionFiles.CLASSPATH, AccessoryFiles.INDEX, AccessoryFiles.LIST_KEY, kind);
        note(problems, "Bundled accessory", read.problems);
        List<String> unfit = new ArrayList<String>();
        bundled = AccessoryCatalogue.of(read.values, unfit);
        note(problems, "Bundled accessory", unfit);
        AccessoryCompatibilityRegistry.server().set(bundled);
        AccessoryCompatibilityRegistry.client().set(bundled);
    }

    public static synchronized List<String> load() {
        return load(ProgressionFiles.folder(AccessoryFiles.FOLDER));
    }

    static synchronized List<String> load(File folder) {
        List<String> problems = new ArrayList<String>();
        AccessoryCompatibilityRegistry.server().set(read(ProgressionFiles.CLASSPATH, folder,
                GAME, problems));
        return problems;
    }

    public static AccessoryCatalogue read(DataFiles.Source bundledSource, File folder,
                                          AccessoryFiles.Game game, List<String> problems) {
        DataFiles.Kind<AccessoryDefinition> kind = AccessoryFiles.kind(game);
        DataFiles.Result<AccessoryDefinition> fromBundle = DataFiles.readBundled(bundledSource,
                AccessoryFiles.INDEX, AccessoryFiles.LIST_KEY, kind);
        DataFiles.Result<AccessoryDefinition> own = DataFiles.readFolder(folder, kind);
        note(problems, "Bundled accessory", fromBundle.problems);
        note(problems, "Server accessory", own.problems);
        List<String> unfit = new ArrayList<String>();
        AccessoryCatalogue catalogue = AccessoryCatalogue.of(
                DataFiles.merge(fromBundle.values, own.values, kind), unfit);
        note(problems, "Server accessory", unfit);
        return catalogue;
    }

    public static List<String> reload() {
        List<String> problems = load();
        MinecraftServer server = MinecraftServer.getServer();
        if (server != null && server.getConfigurationManager() != null) {
            for (Object player : server.getConfigurationManager().playerEntityList) {
                if (player instanceof EntityPlayerMP) {
                    sendTo((EntityPlayerMP) player);
                }
            }
        }
        return problems;
    }

    public static synchronized void clearServer() {
        AccessoryCompatibilityRegistry.server().set(bundled);
    }

    public static synchronized void resetClient() {
        AccessoryCompatibilityRegistry.client().set(bundled);
    }

    public static synchronized void useOnClient(List<AccessoryDefinition> definitions) {
        List<AccessoryDefinition> known = new ArrayList<AccessoryDefinition>();
        for (AccessoryDefinition definition : definitions) {
            if (GAME.hasItem(definition.getItemId())) {
                known.add(definition);
            } else {
                LostTalesLog.warning("The server's accessory %s is the item %s, which this game"
                        + " does not have. Its slot here will not take it",
                        definition.getId(), definition.getItemId());
            }
        }
        AccessoryCompatibilityRegistry.client().set(AccessoryCatalogue.of(known, null));
    }

    public static void sendTo(EntityPlayerMP player) {
        if (player == null || player.playerNetServerHandler == null) {
            return;
        }
        try {
            LostTalesNetworkHandler.CHANNEL.sendTo(new AccessoryCatalogPacket(
                    AccessoryCompatibilityRegistry.server().getCatalogue().getDefinitions()),
                    player);
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Could not send the accessories to %s: %s",
                    LostTalesMetaData.MOD_ID, player.getUniqueID(), exception.toString());
        }
    }

    private static void note(List<String> problems, String what, List<String> found) {
        for (String problem : found) {
            problems.add(problem);
            LostTalesLog.warning("%s skipped: %s", what, problem);
        }
    }
}
