package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.character.model.RoleplayCharacter;
import com.ninuna.losttales.character.server.CharacterActiveResolver;
import com.ninuna.losttales.mapmarker.LostTalesMapMarkerRecord;
import com.ninuna.losttales.permission.LostTalesCapability;
import com.ninuna.losttales.permission.LostTalesPermissions;
import cpw.mods.fml.common.FMLLog;
import java.util.UUID;
import lotr.common.LOTRBannerProtection;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

// A waystone belongs to the character that placed it. Only while a player plays that character can
// they edit or break it. The account's other characters count as anyone else. Managing every marker
// needs mapmarker.manage from LostTalesPermissions.
public final class LostTalesWaystonePermissionPolicy {
    private static boolean warnedIncompatibleBannerApi;

    private LostTalesWaystonePermissionPolicy() {}

    public static boolean managesMarkers(EntityPlayerMP player) {
        return LostTalesPermissions.has(player, LostTalesCapability.MAPMARKER_MANAGE);
    }

    public static boolean isOwnerOrManager(
            LostTalesMapMarkerRecord record,
            UUID characterId, boolean manages) {
        if (manages) {
            return true;
        }
        return record != null && characterId != null
                && characterId.equals(record.getOwnerCharacterId());
    }

    public static boolean canBreakOrEdit(
            EntityPlayerMP player, LostTalesMapMarkerRecord record,
            World world, int x, int y, int z, boolean warnPlayer) {
        boolean manages = managesMarkers(player);
        RoleplayCharacter played = manages || player == null ? null
                : CharacterActiveResolver.get(player);
        if (!isOwnerOrManager(record,
                played == null ? null : played.getCharacterId(), manages)) {
            return false;
        }
        if (manages) {
            return true;
        }
        if (world == null || world.isRemote) {
            return false;
        }
        try {
            return !LOTRBannerProtection.isProtected(
                    world, x, y, z,
                    LOTRBannerProtection.forPlayer(
                            player,
                            LOTRBannerProtection.Permission.FULL),
                    warnPlayer);
        } catch (LinkageError error) {
            warnBannerApi(error);
            return false;
        } catch (RuntimeException exception) {
            warnBannerApi(exception);
            return false;
        }
    }

    public static boolean canMakePublic(EntityPlayerMP player) {
        return managesMarkers(player);
    }

    // Whether a LOTR banner protects the place, so a generated waystone's house isn't built there.
    // True when LOTR can't be asked.
    public static boolean isProtectedFromWorldGeneration(
            World world, int x, int y, int z) {
        if (world == null || world.isRemote) {
            return true;
        }
        try {
            return LOTRBannerProtection.isProtected(
                    world, x, y, z,
                    LOTRBannerProtection.anyBanner(), false);
        } catch (LinkageError error) {
            warnBannerApi(error);
            return true;
        } catch (RuntimeException exception) {
            warnBannerApi(exception);
            return true;
        }
    }

    private static synchronized void warnBannerApi(Throwable throwable) {
        if (warnedIncompatibleBannerApi) {
            return;
        }
        warnedIncompatibleBannerApi = true;
        try {
            FMLLog.warning(
                    "[%s] LOTR banner protection is unavailable, so waystone changes by non-ops"
                            + " are refused: %s",
                    LostTalesMetaData.MOD_ID,
                    throwable == null
                            ? "unknown error"
                            : throwable.getClass().getSimpleName());
        } catch (RuntimeException ignored) {}
    }
}
