package com.ninuna.losttales.character.server;

import com.mojang.authlib.GameProfile;
import com.ninuna.losttales.character.model.CharacterRoster;
import com.ninuna.losttales.character.storage.CharacterStorage;
import com.ninuna.losttales.util.LostTalesServerPlayers;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;

public final class KnownAccounts {

    private KnownAccounts() {}

    public static UUID find(World world, String name) {
        String wanted = name == null ? "" : name.trim();
        if (wanted.length() == 0) {
            return null;
        }
        EntityPlayerMP online = LostTalesServerPlayers.findOnline(wanted);
        return online != null ? online.getUniqueID() : ownerNamed(world, wanted);
    }

    public static UUID ownerNamed(World world, String name) {
        if (world == null || name == null) {
            return null;
        }
        try {
            for (CharacterRoster roster : CharacterStorage.get(world).getRosters()) {
                UUID owner = roster == null ? null : roster.getOwnerId();
                if (owner != null && name.equalsIgnoreCase(nameOf(owner))) {
                    return owner;
                }
            }
        } catch (RuntimeException unreadable) {
            return null;
        }
        return null;
    }

    public static String nameOf(UUID account) {
        MinecraftServer server = MinecraftServer.getServer();
        GameProfile profile = null;
        try {
            profile = server == null || server.func_152358_ax() == null ? null
                    : server.func_152358_ax().func_152652_a(account);
        } catch (RuntimeException unavailable) {
            profile = null;
        }
        return profile == null || profile.getName() == null ? ""
                : profile.getName().trim();
    }
}
