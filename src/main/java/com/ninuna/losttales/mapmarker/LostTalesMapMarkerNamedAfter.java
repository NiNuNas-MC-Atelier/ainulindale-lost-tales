package com.ninuna.losttales.mapmarker;

import java.util.Locale;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

public final class LostTalesMapMarkerNamedAfter {
    public static final String CHARACTER = "character:";
    public static final String PLAYER = "player:";
    public static final String ENTITY = "entity:";
    public static final String BLOCK = "block:";
    public static final int MAX_SUBJECT_LENGTH = 128;
    public static final int MAX_LENGTH = MAX_SUBJECT_LENGTH + 8;
    public static final String WAYSTONE_NAME_KEY = "gui.losttales.waystone.default_name";
    public static final String UNKNOWN_PLACER_KEY =
            "gui.losttales.waystone.default_name.unknown";

    public interface Names {
        String nameOf(UUID characterId);
    }

    private LostTalesMapMarkerNamedAfter() {}

    public static String character(UUID characterId) {
        return characterId == null ? ""
                : CHARACTER + characterId.toString().toLowerCase(Locale.ROOT);
    }

    public static UUID characterId(String namedAfter) {
        if (namedAfter == null || !namedAfter.startsWith(CHARACTER)
                || !isValid(namedAfter)) {
            return null;
        }
        return UUID.fromString(namedAfter.substring(CHARACTER.length()));
    }

    public static boolean isKept(String namedAfter) {
        return namedAfter == null || namedAfter.length() == 0
                || characterId(namedAfter) != null;
    }

    public static String shown(String namedAfter, Names names) {
        String kept = namedAfter == null ? "" : namedAfter;
        UUID characterId = characterId(kept);
        if (characterId == null || names == null) {
            return kept;
        }
        String name;
        try {
            name = names.nameOf(characterId);
        } catch (RuntimeException unreadable) {
            name = null;
        }
        String called = player(name);
        return called.length() > 0 ? called : kept;
    }

    public static String player(String placerName) {
        return of(PLAYER, placerName);
    }

    public static String entity(String entityName) {
        return of(ENTITY, entityName);
    }

    public static String block(String registryName) {
        return of(BLOCK, registryName);
    }

    public static boolean isValid(String namedAfter) {
        if (namedAfter == null || namedAfter.length() == 0) {
            return true;
        }
        if (namedAfter.length() > MAX_LENGTH) {
            return false;
        }
        String subject = subject(namedAfter);
        if (subject.length() == 0 || subject.length() > MAX_SUBJECT_LENGTH
                || !subject.equals(subject.trim())) {
            return false;
        }
        if (namedAfter.startsWith(CHARACTER)) {
            return subject.matches(
                    "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
        }
        if (namedAfter.startsWith(PLAYER)) {
            for (int index = 0; index < subject.length(); index++) {
                char character = subject.charAt(index);
                if (character < ' ' || character == '\u007f'
                        || character == '\u00a7') {
                    return false;
                }
            }
            return true;
        }
        return subject.matches("[A-Za-z0-9_.:\\-]+");
    }

    public static String subject(String namedAfter) {
        String value = namedAfter == null ? "" : namedAfter;
        for (String prefix : new String[] {CHARACTER, PLAYER, ENTITY, BLOCK}) {
            if (value.startsWith(prefix)) {
                return value.substring(prefix.length());
            }
        }
        return "";
    }

    public static String shownName(String namedAfter) {
        if (!isValid(namedAfter)) {
            return "";
        }
        String subject = subject(namedAfter);
        if (subject.length() == 0) {
            return "";
        }
        if (namedAfter.startsWith(CHARACTER)) {
            return StatCollector.translateToLocal(UNKNOWN_PLACER_KEY);
        }
        if (namedAfter.startsWith(PLAYER)) {
            return StatCollector.translateToLocalFormatted(WAYSTONE_NAME_KEY, subject);
        }
        if (namedAfter.startsWith(ENTITY)) {
            String key = "entity." + subject + ".name";
            return StatCollector.canTranslate(key)
                    ? StatCollector.translateToLocal(key) : readable(subject);
        }
        String key = blockKey(subject);
        return key.length() > 0 && StatCollector.canTranslate(key)
                ? StatCollector.translateToLocal(key) : readable(subject);
    }

    public static IChatComponent component(String namedAfter) {
        if (!isValid(namedAfter) || subject(namedAfter).length() == 0) {
            return null;
        }
        String subject = subject(namedAfter);
        if (namedAfter.startsWith(CHARACTER)) {
            return new ChatComponentTranslation(UNKNOWN_PLACER_KEY);
        }
        if (namedAfter.startsWith(PLAYER)) {
            return new ChatComponentTranslation(WAYSTONE_NAME_KEY, subject);
        }
        String key = namedAfter.startsWith(ENTITY)
                ? "entity." + subject + ".name" : blockKey(subject);
        return key.length() > 0 && StatCollector.canTranslate(key)
                ? new ChatComponentTranslation(key)
                : new ChatComponentText(readable(subject));
    }

    private static String blockKey(String registryName) {
        Block block;
        try {
            block = Block.getBlockFromName(registryName);
        } catch (RuntimeException unknown) {
            return "";
        }
        if (block == null) {
            return "";
        }
        try {
            String unlocalized = block.getUnlocalizedName();
            return unlocalized == null ? "" : unlocalized + ".name";
        } catch (RuntimeException unnamed) {
            return "";
        }
    }

    private static String readable(String subject) {
        String text = subject;
        int cut = Math.max(text.lastIndexOf('.'), text.lastIndexOf(':'));
        if (cut >= 0 && cut + 1 < text.length()) {
            text = text.substring(cut + 1);
        }
        return text.replace('_', ' ').replace('-', ' ');
    }

    private static String of(String prefix, String subject) {
        String value = subject == null ? "" : subject.trim();
        String reference = prefix + value;
        return value.length() == 0 || !isValid(reference) ? "" : reference;
    }
}
