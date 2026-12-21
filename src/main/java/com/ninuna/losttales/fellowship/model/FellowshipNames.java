package com.ninuna.losttales.fellowship.model;

import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

public final class FellowshipNames {
    public static final String UNKNOWN_KEY = "gui.losttales.fellowship.unknown";

    private FellowshipNames() {}

    public static String shown(String name) {
        return name == null || name.trim().length() == 0
                ? StatCollector.translateToLocal(UNKNOWN_KEY) : name;
    }

    public static IChatComponent component(String name) {
        return name == null || name.trim().length() == 0
                ? new ChatComponentTranslation(UNKNOWN_KEY)
                : new ChatComponentText(name);
    }
}
