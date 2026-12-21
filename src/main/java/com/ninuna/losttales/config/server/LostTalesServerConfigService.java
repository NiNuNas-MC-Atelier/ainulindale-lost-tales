package com.ninuna.losttales.config.server;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.chat.server.LostTalesChatService;
import com.ninuna.losttales.compat.discord.LostTalesDiscordBridge;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissions;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Apply checks each change, writes the file once, reloads the values and restarts what the changed
// categories own, like the Discord bridge. Server thread only. The packet handler and the command
// each check server.config.
public final class LostTalesServerConfigService {

    private LostTalesServerConfigService() {}

    public static boolean canEditServerConfig(EntityPlayerMP player) {
        return LostTalesPermissions.has(player, LostTalesCapability.SERVER_CONFIG);
    }

    public static List<ServerConfigEntry> snapshot() {
        Configuration config = openFile();
        if (config == null) {
            return new ArrayList<ServerConfigEntry>();
        }
        return ServerConfigSnapshot.fromConfiguration(config,
                ServerConfigSnapshot.EXCLUDED_CATEGORIES,
                ServerConfigSnapshot.COMMAND_KEYS,
                ServerConfigSnapshot.SECRET_KEYS);
    }

    public static ServerConfigApplyResult.Refusal offTheSurface(String category, String key) {
        return offTheSurface(new ServerConfigChange(category, key, ""));
    }

    private static ServerConfigApplyResult.Refusal offTheSurface(ServerConfigChange change) {
        String name = ServerConfigSnapshot.rootCategory(change.getCategory());
        String reason = "no_such_key";
        if (ServerConfigSnapshot.CLIENT_CATEGORIES.contains(name)) {
            reason = "client_setting";
        } else if (ServerConfigSnapshot.AUTHORIZATION_CATEGORIES.contains(name)) {
            reason = "roles_command";
        } else if (ServerConfigSnapshot.COMMAND_KEYS.contains(
                change.qualifiedName().toLowerCase(Locale.ROOT))) {
            reason = "discord_command";
        }
        return ServerConfigChangeValidator.refused(change.qualifiedName(), reason);
    }

    public static ServerConfigApplyResult apply(List<ServerConfigChange> changes) {
        return applyOwned(changes, Collections.<String>emptySet(),
                Collections.<String>emptySet());
    }

    public static ServerConfigApplyResult applyFromPage(List<ServerConfigChange> changes) {
        return apply(changes, Collections.<String>emptySet(), Collections.<String>emptySet(),
                true);
    }

    public static ServerConfigApplyResult applyOwned(List<ServerConfigChange> changes,
                                                     Set<String> ownedCategories,
                                                     Set<String> ownedKeys) {
        return apply(changes, ownedCategories, ownedKeys, false);
    }

    private static ServerConfigApplyResult apply(List<ServerConfigChange> changes,
                                                 Set<String> ownedCategories,
                                                 Set<String> ownedKeys, boolean fromPage) {
        Configuration config = openFile();
        if (config == null) {
            return ServerConfigApplyResult.refusedOutright(ServerConfigApplyResult.NO_FILE);
        }
        Set<String> excludedCategories = new HashSet<String>(
                ServerConfigSnapshot.EXCLUDED_CATEGORIES);
        for (String owned : ownedCategories) {
            String name = owned.toLowerCase(Locale.ROOT);
            if (ServerConfigSnapshot.AUTHORIZATION_CATEGORIES.contains(name)) {
                excludedCategories.remove(name);
            }
        }
        Set<String> excludedKeys = new HashSet<String>(ServerConfigSnapshot.COMMAND_KEYS);
        for (String owned : ownedKeys) {
            excludedKeys.remove(owned.toLowerCase(Locale.ROOT));
        }
        List<ServerConfigEntry> entries = ServerConfigSnapshot.fromConfiguration(config,
                excludedCategories, excludedKeys, ServerConfigSnapshot.SECRET_KEYS);
        List<String> applied = new ArrayList<String>();
        List<ServerConfigApplyResult.Refusal> refused =
                new ArrayList<ServerConfigApplyResult.Refusal>();
        Set<String> touchedCategories = new LinkedHashSet<String>();
        for (ServerConfigChange change : changes) {
            ServerConfigEntry entry = ServerConfigSnapshot.find(entries,
                    change.getCategory(), change.getKey());
            if (entry == null) {
                refused.add(offTheSurface(change));
                continue;
            }
            if (entry.isSecret() && !change.isList() && change.getValue().length() == 0) {
                continue;
            }
            if (fromPage && entry.isTooLong()) {
                refused.add(ServerConfigChangeValidator.refused(entry.qualifiedName(),
                        "too_long_for_page"));
                continue;
            }
            ServerConfigApplyResult.Refusal refusal =
                    ServerConfigChangeValidator.refusal(entry, change);
            if (refusal != null) {
                refused.add(refusal);
                continue;
            }
            ConfigCategory category = config.getCategory(entry.getCategory());
            Property property = category.get(entry.getKey());
            if (change.isList()) {
                property.set(change.getValues().toArray(new String[change.getValues().size()]));
            } else {
                property.set(change.getValue().trim());
            }
            applied.add(entry.qualifiedName());
            touchedCategories.add(ServerConfigSnapshot.rootCategory(entry.getCategory()));
        }
        List<String> restarted = new ArrayList<String>();
        if (!applied.isEmpty()) {
            if (config.hasChanged()) {
                config.save();
            }
            LostTalesConfig.reload();
            restarted.addAll(restartOwners(touchedCategories));
            FMLLog.info("[%s] Server config changed live: %s", LostTalesMetaData.MOD_ID,
                    applied);
        }
        return new ServerConfigApplyResult(applied, refused, restarted, "");
    }

    public static List<String> reloadAll() {
        LostTalesConfig.reload();
        Set<String> all = new LinkedHashSet<String>();
        all.add(LostTalesConfig.CATEGORY_DISCORD);
        all.add(LostTalesConfig.CATEGORY_CHAT);
        List<String> restarted = restartOwners(all);
        FMLLog.info("[%s] Server config reloaded from %s", LostTalesMetaData.MOD_ID,
                LostTalesConfig.getServerConfigFile());
        return restarted;
    }

    private static List<String> restartOwners(Set<String> categories) {
        List<String> restarted = new ArrayList<String>();
        if (categories.contains(LostTalesConfig.CATEGORY_DISCORD)) {
            LostTalesDiscordBridge.getInstance().start();
            restarted.add(ServerConfigApplyResult.RESTARTED_DISCORD);
        } else if ((categories.contains(LostTalesConfig.CATEGORY_ROLES)
                || categories.contains(LostTalesConfig.CATEGORY_CHANNELS))
                && LostTalesDiscordBridge.getInstance().restartIfGatesMoved()) {
            restarted.add(ServerConfigApplyResult.RESTARTED_DISCORD);
        }
        if (categories.contains(LostTalesConfig.CATEGORY_CHAT)
                || categories.contains(LostTalesConfig.CATEGORY_ROLES)
                || categories.contains(LostTalesConfig.CATEGORY_CHANNELS)
                || categories.contains(LostTalesConfig.CATEGORY_DISCORD)) {
            LostTalesChatService.sendAccessToAll(null);
            restarted.add(ServerConfigApplyResult.RESTARTED_CHAT_ACCESS);
        }
        return restarted;
    }

    private static Configuration openFile() {
        Configuration config = LostTalesConfig.openServerConfiguration();
        if (config == null) {
            return null;
        }
        config.load();
        LostTalesConfig.applyGuiMetadata(config);
        LostTalesConfig.applyShippedDefinitions(config);
        return config;
    }
}
