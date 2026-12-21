package com.ninuna.losttales.compat.lotr;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lotr.common.LOTRMod;
import lotr.common.fac.LOTRFaction;
import lotr.common.item.LOTRItemBanner;
import net.minecraft.item.ItemStack;

// The first entry of a faction's factionBanners is its main banner. A faction with no banner shows
// the Stewards of Gondor. Cached per faction since rendering asks every frame, so the stacks are
// shared and must not be changed.
public final class LotrFactionBannerResolver {
    private static final Map<String, ItemStack> BANNERS =
            new HashMap<String, ItemStack>();
    private static ItemStack fallback;
    private static boolean fallbackResolved;
    private static boolean unavailableLogged;

    private LotrFactionBannerResolver() {}

    public static synchronized LOTRItemBanner.BannerType bannerTypeFor(
            String factionId) {
        try {
            LOTRFaction faction = LotrCharacterAdapter.getInstance()
                    .resolveFactionForState(factionId);
            return bannerTypeFor(faction);
        } catch (LinkageError error) {
            logUnavailable(error);
            return null;
        } catch (RuntimeException exception) {
            logUnavailable(exception);
            return null;
        }
    }

    public static synchronized LOTRItemBanner.BannerType bannerTypeFor(
            LOTRFaction faction) {
        LOTRItemBanner.BannerType stewards =
                LOTRItemBanner.BannerType.GONDOR_STEWARD;
        if (faction == null) {
            return stewards;
        }
        List<LOTRItemBanner.BannerType> banners = faction.factionBanners;
        if (banners == null || banners.isEmpty()) {
            return stewards;
        }
        LOTRItemBanner.BannerType first = banners.get(0);
        return first == null ? stewards : first;
    }

    // Render only, the stack is shared. Null when LOTR's banner item isn't registered yet.
    public static synchronized ItemStack bannerFor(String factionId) {
        String key = LotrCharacterAdapter.normalizeFactionId(factionId);
        ItemStack cached = BANNERS.get(key);
        if (cached != null) {
            return cached;
        }
        LOTRItemBanner.BannerType type = bannerTypeFor(key);
        ItemStack stack = type == null ? null : stackOf(type);
        if (stack == null) {
            return fallbackBanner();
        }
        BANNERS.put(key, stack);
        return stack;
    }

    public static synchronized ItemStack fallbackBanner() {
        if (!fallbackResolved) {
            fallbackResolved = true;
            try {
                fallback = stackOf(LOTRItemBanner.BannerType.GONDOR_STEWARD);
            } catch (LinkageError error) {
                logUnavailable(error);
                fallback = null;
            } catch (RuntimeException exception) {
                logUnavailable(exception);
                fallback = null;
            }
        }
        return fallback;
    }

    private static ItemStack stackOf(LOTRItemBanner.BannerType type) {
        if (LOTRMod.banner == null || type == null) {
            return null;
        }
        return new ItemStack(LOTRMod.banner, 1, type.bannerID);
    }

    private static void logUnavailable(Throwable cause) {
        if (unavailableLogged) {
            return;
        }
        unavailableLogged = true;
        FMLLog.warning("[%s] LOTR faction banners are unavailable, so faction chat shows no"
                + " banner icon: %s", LostTalesMetaData.MOD_ID,
                cause.toString());
    }
}
