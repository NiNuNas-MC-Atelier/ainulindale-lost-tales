package com.ninuna.losttales.client.input;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.Util;
import org.lwjgl.input.Keyboard;

@SideOnly(Side.CLIENT)
public final class LostTalesKeyPress {
    enum Platform {
        WINDOWS,
        MAC,
        OTHER
    }

    private static final Platform PLATFORM = platformOf(Util.getOSType());

    public final char character;
    public final int key;
    public final boolean types;
    public final boolean command;
    public final boolean alt;
    public final boolean shift;

    private LostTalesKeyPress(char character, int key, boolean types,
                              boolean command, boolean alt, boolean shift) {
        this.character = character;
        this.key = key;
        this.types = types;
        this.command = command;
        this.alt = alt;
        this.shift = shift;
    }

    public static LostTalesKeyPress read(char character, int key) {
        boolean keyboard = Keyboard.isCreated();
        return of(character, key, keyboard && GuiScreen.isCtrlKeyDown(),
                keyboard && Keyboard.isKeyDown(Keyboard.KEY_LMENU),
                keyboard && Keyboard.isKeyDown(Keyboard.KEY_RMENU),
                keyboard && GuiScreen.isShiftKeyDown(), PLATFORM);
    }

    static LostTalesKeyPress of(char character, int key, boolean ctrl,
                                boolean leftAlt, boolean rightAlt,
                                boolean shift, Platform platform) {
        boolean types = typesCharacter(character, ctrl, leftAlt, rightAlt,
                platform);
        return new LostTalesKeyPress(character, key, types, ctrl && !types,
                (leftAlt || rightAlt) && !ctrl && !types, shift);
    }

    public boolean is(int key) {
        return this.key == key;
    }

    public boolean isCommand(int key) {
        return this.command && this.key == key;
    }

    static boolean typesCharacter(char character, boolean ctrl,
                                  boolean leftAlt, boolean rightAlt,
                                  Platform platform) {
        if (Character.isISOControl(character)) {
            return false;
        }
        switch (platform) {
            case WINDOWS:
                return ctrl == (leftAlt || rightAlt);
            case MAC:
                return !ctrl;
            default:
                return !ctrl && !leftAlt;
        }
    }

    static Platform platformOf(Util.EnumOS system) {
        if (system == Util.EnumOS.WINDOWS) {
            return Platform.WINDOWS;
        }
        return system == Util.EnumOS.OSX ? Platform.MAC : Platform.OTHER;
    }
}
