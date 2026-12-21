package com.ninuna.losttales.mapmarker;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.util.LostTalesLangFile;
import java.util.Locale;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

// A LOTR waypoint (lotr:waypoint:bree) uses LOTR's lotr.waypoint.BREE, a Lost Tales marker
// (losttales:mossy_cave) uses lotr.waypoint.LOSTTALES_MOSSY_CAVE.
// Order: an operator's own words for a bundled marker, then the lang line, then the file's or
// server's words, then the id.
// A server's own marker words show as written in every language.
public final class LostTalesMapMarkerNames {
    private static final String LOST_TALES_PREFIX = LostTalesMetaData.MOD_ID + ":";
    private static final String WAYPOINT_KEY_PREFIX = "lotr.waypoint.";
    private static final String WAYPOINT_CODE_PREFIX = "LOSTTALES_";
    private static final String DESCRIPTION_SUFFIX = ".info";
    private static final String CATEGORY_KEY_PREFIX = "gui.losttales.map_marker.category.";
    public static final String WAYSTONE_DESCRIPTION_KEY = "gui.losttales.waystone.default_description";

    private LostTalesMapMarkerNames() {}

    // losttales:mossy_cave gives LOSTTALES_MOSSY_CAVE. Anything but a letter or digit becomes an
    // underscore.
    public static String waypointCode(String markerId) {
        String normalized = markerId == null ? "" : markerId.trim().toUpperCase(Locale.ROOT);
        int namespaceIndex = normalized.indexOf(':');
        if (namespaceIndex >= 0 && namespaceIndex < normalized.length() - 1) {
            normalized = normalized.substring(namespaceIndex + 1);
        }
        StringBuilder builder = new StringBuilder(WAYPOINT_CODE_PREFIX);
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            if (c >= 'A' && c <= 'Z' || c >= '0' && c <= '9') {
                builder.append(c);
            } else {
                builder.append('_');
            }
        }
        while (builder.indexOf("__") >= 0) {
            int index = builder.indexOf("__");
            builder.deleteCharAt(index);
        }
        if (builder.length() <= WAYPOINT_CODE_PREFIX.length()) {
            builder.append("MARKER");
        }
        return builder.toString();
    }

    public static String nameKey(String markerId) {
        String lotrCode = LostTalesMapMarkerIdResolver.resolveLotrWaypointId(markerId);
        if (lotrCode.length() > 0) {
            return WAYPOINT_KEY_PREFIX + lotrCode;
        }
        return isLostTalesPath(markerId)
                ? WAYPOINT_KEY_PREFIX + waypointCode(markerId) : "";
    }

    public static String descriptionKey(String markerId) {
        return isLostTalesPath(markerId)
                ? WAYPOINT_KEY_PREFIX + waypointCode(markerId) + DESCRIPTION_SUFFIX
                : "";
    }

    public static boolean isBundledName(String markerId, String name) {
        String given = trim(name);
        if (given.length() == 0) {
            return true;
        }
        LostTalesMapMarkerDefinition bundled = LostTalesMapMarkerCatalog.getBundledMarker(markerId);
        return bundled != null && given.equals(trim(bundled.getName()));
    }

    public static boolean isBundledDescription(String markerId, String description) {
        String given = trim(description);
        if (given.length() == 0) {
            return true;
        }
        LostTalesMapMarkerDefinition bundled = LostTalesMapMarkerCatalog.getBundledMarker(markerId);
        return bundled != null && given.equals(trim(bundled.getDescription()));
    }

    public static boolean isNamedByLang(String markerId, String name) {
        return nameKey(markerId).length() > 0 && isBundledName(markerId, name);
    }

    public static String translated(String key, String given) {
        return key != null && key.length() > 0 && StatCollector.canTranslate(key)
                ? StatCollector.translateToLocal(key) : given;
    }

    public static String shownName(String markerId, String givenName) {
        String given = trim(givenName);
        return translated(isBundledName(markerId, given) ? nameKey(markerId) : "", given);
    }

    public static IChatComponent component(String markerId, String givenName) {
        return component(markerId, givenName, "");
    }

    public static IChatComponent component(String markerId, String givenName,
                                           String namedAfter) {
        String given = trim(givenName);
        if (given.length() == 0) {
            IChatComponent called = LostTalesMapMarkerNamedAfter.component(namedAfter);
            if (called != null) {
                return called;
            }
        }
        if (isNamedByLang(markerId, given)) {
            return new ChatComponentTranslation(nameKey(markerId));
        }
        return new ChatComponentText(given.length() > 0 ? given : trim(markerId));
    }

    public static String defaultCategoryKey(LostTalesMapMarkerSource source,
                                            boolean fastTravel) {
        if (source == LostTalesMapMarkerSource.PLAYER_CREATED) {
            return CATEGORY_KEY_PREFIX + "waystone";
        }
        return CATEGORY_KEY_PREFIX + (fastTravel ? "point_of_interest" : "map_marker");
    }

    public static String shownCategory(String category,
                                       LostTalesMapMarkerSource source,
                                       boolean fastTravel) {
        String given = trim(category);
        return given.length() > 0 ? given : StatCollector.translateToLocal(
                defaultCategoryKey(source, fastTravel));
    }

    public static String defaultDescription(LostTalesMapMarkerSource source) {
        return source == LostTalesMapMarkerSource.PLAYER_CREATED
                ? StatCollector.translateToLocal(WAYSTONE_DESCRIPTION_KEY) : "";
    }

    public static String englishName(String markerId) {
        return english(isLostTalesPath(markerId) ? nameKey(markerId) : "");
    }

    public static String englishDescription(String markerId) {
        return english(descriptionKey(markerId));
    }

    private static String english(String key) {
        if (key.length() == 0) {
            return "";
        }
        String line = LostTalesLangFile.english().get(key);
        return line == null ? "" : line;
    }

    private static boolean isLostTalesPath(String markerId) {
        String id = trim(markerId);
        return id.startsWith(LOST_TALES_PREFIX)
                && id.length() > LOST_TALES_PREFIX.length()
                && id.substring(LOST_TALES_PREFIX.length()).matches("[a-z0-9_]+");
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
