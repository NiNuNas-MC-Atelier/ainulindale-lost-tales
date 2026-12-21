package com.ninuna.losttales.armour;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.network.LostTalesNetworkHandler;
import com.ninuna.losttales.network.packet.ArmourCatalogPacket;
import com.ninuna.losttales.progression.ProgressionFiles;
import com.ninuna.losttales.util.LostTalesLog;
import cpw.mods.fml.common.FMLLog;
import java.io.File;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.ISpecialArmor;

public final class Armour {
    private static final String SERVER_THREAD = "Server thread";
    private static ArmourCatalogue bundled = ArmourCatalogue.EMPTY;
    private static volatile ArmourCatalogue server = ArmourCatalogue.EMPTY;
    private static volatile ArmourCatalogue client = ArmourCatalogue.EMPTY;
    private static volatile ArmourSettings clientSettings = ArmourSettings.SHIPPED;

    private Armour() {}

    public static synchronized void loadBundled() {
        bundled = read(ProgressionFiles.CLASSPATH, null, null, new ArrayList<String>());
        server = bundled;
        client = bundled;
    }

    public static synchronized List<String> load() {
        List<String> problems = new ArrayList<String>();
        server = read(ProgressionFiles.CLASSPATH,
                ProgressionFiles.folder(ArmourFiles.WEIGHTS_FOLDER),
                ProgressionFiles.folder(ArmourFiles.SETS_FOLDER), problems);
        return problems;
    }

    public static ArmourCatalogue read(DataFiles.Source bundledSource, File weightsFolder,
                                       File setsFolder, List<String> problems) {
        DataFiles.Result<WeightFile> bundledWeights = DataFiles.readBundled(bundledSource,
                ArmourFiles.INDEX, ArmourFiles.WEIGHTS_KEY, ArmourFiles.WEIGHTS);
        DataFiles.Result<NamedSet> bundledSets = DataFiles.readBundled(bundledSource,
                ArmourFiles.INDEX, ArmourFiles.SETS_KEY, ArmourFiles.SETS);
        note(problems, "Bundled armour weight", bundledWeights.problems);
        note(problems, "Bundled armour set", bundledSets.problems);
        List<WeightFile> weights = bundledWeights.values;
        List<NamedSet> sets = bundledSets.values;
        if (weightsFolder != null) {
            DataFiles.Result<WeightFile> own = DataFiles.readFolder(weightsFolder,
                    ArmourFiles.WEIGHTS);
            note(problems, "Server armour weight", own.problems);
            weights = DataFiles.merge(weights, own.values, ArmourFiles.WEIGHTS);
        }
        if (setsFolder != null) {
            DataFiles.Result<NamedSet> own = DataFiles.readFolder(setsFolder, ArmourFiles.SETS);
            note(problems, "Server armour set", own.problems);
            sets = DataFiles.merge(sets, own.values, ArmourFiles.SETS);
        }
        return ArmourCatalogue.of(weights, sets);
    }

    public static synchronized void clearServer() {
        server = bundled;
    }

    public static synchronized void resetClient() {
        client = bundled;
        clientSettings = ArmourSettings.SHIPPED;
    }

    public static synchronized void useOnClient(ArmourCatalogue catalogue,
                                                ArmourSettings settings) {
        client = catalogue == null ? bundled : catalogue;
        clientSettings = settings == null ? ArmourSettings.SHIPPED : settings;
    }

    public static ArmourCatalogue catalogue(EntityPlayer player) {
        return player != null && player.worldObj != null && player.worldObj.isRemote
                ? client : server;
    }

    // FML tells the sides apart by the thread name.
    public static ArmourCatalogue sideCatalogue() {
        return SERVER_THREAD.equals(Thread.currentThread().getName()) ? server : client;
    }

    public static ArmourCatalogue serverCatalogue() {
        return server;
    }

    public static ArmourCatalogue clientCatalogue() {
        return client;
    }

    public static ArmourSettings settings(EntityPlayer player) {
        return player != null && player.worldObj != null && player.worldObj.isRemote
                ? clientSettings : serverSettings();
    }

    public static ArmourSettings serverSettings() {
        return ArmourSettings.ofPercent(LostTalesConfig.lightSetSpeedPercent,
                LostTalesConfig.heavySetKnockbackPercent,
                LostTalesConfig.heavyHelmetBootsSlowPercent,
                LostTalesConfig.heavyChestLegsSlowPercent);
    }

    public static WornArmour worn(EntityPlayer player) {
        if (player == null || player.inventory == null) {
            return WornArmour.NONE;
        }
        Map<ArmourSlot, WornArmour.Piece> pieces =
                new EnumMap<ArmourSlot, WornArmour.Piece>(ArmourSlot.class);
        for (ArmourSlot slot : ArmourSlot.values()) {
            ItemStack stack = player.inventory.armorInventory[slot.getInventoryIndex()];
            WornArmour.Piece piece = piece(player, stack, slot.getInventoryIndex());
            if (piece != null) {
                pieces.put(slot, piece);
            }
        }
        return WornArmour.of(pieces, catalogue(player));
    }

    static WornArmour.Piece piece(EntityPlayer player, ItemStack stack, int inventoryIndex) {
        if (stack == null || stack.getItem() == null) {
            return null;
        }
        Item item = stack.getItem();
        return new WornArmour.Piece(itemId(item), material(item),
                Relics.relicOf(stack), points(player, stack, inventoryIndex));
    }

    public static String material(Item item) {
        if (!(item instanceof ItemArmor)) {
            return "";
        }
        try {
            ItemArmor.ArmorMaterial material = ((ItemArmor) item).getArmorMaterial();
            return material == null ? "" : material.name();
        } catch (RuntimeException unreadable) {
            return "";
        }
    }

    private static int points(EntityPlayer player, ItemStack stack, int inventoryIndex) {
        try {
            if (stack.getItem() instanceof ISpecialArmor) {
                return ((ISpecialArmor) stack.getItem()).getArmorDisplay(player, stack,
                        inventoryIndex);
            }
            return stack.getItem() instanceof ItemArmor
                    ? ((ItemArmor) stack.getItem()).damageReduceAmount : 0;
        } catch (RuntimeException unreadable) {
            return 0;
        }
    }

    public static String itemId(Item item) {
        Object name = item == null ? null : Item.itemRegistry.getNameForObject(item);
        return name == null ? "" : name.toString();
    }

    public static void sendTo(EntityPlayerMP player) {
        if (player == null || player.playerNetServerHandler == null) {
            return;
        }
        try {
            LostTalesNetworkHandler.CHANNEL.sendTo(new ArmourCatalogPacket(server,
                    serverSettings()), player);
        } catch (RuntimeException exception) {
            FMLLog.warning("[%s] Could not send the armour files to %s: %s",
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
