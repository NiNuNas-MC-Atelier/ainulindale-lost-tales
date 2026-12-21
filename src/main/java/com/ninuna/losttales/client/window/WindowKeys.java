package com.ninuna.losttales.client.window;

import com.ninuna.losttales.client.input.LostTalesInputBinding;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;

public final class WindowKeys {
    private WindowKeys() {}

    public static int commandKey() {
        return Minecraft.isRunningOnMac ? Keyboard.KEY_LMETA
                : Keyboard.KEY_LCONTROL;
    }

    public static String commandName() {
        return StatCollector.translateToLocal(Minecraft.isRunningOnMac
                ? "gui.losttales.window.key.command_mac"
                : "gui.losttales.window.key.command");
    }

    public static String withShortcut(String words, boolean shift,
                                      int keyCode) {
        StringBuilder keys = new StringBuilder(commandName()).append('+');
        if (shift) {
            keys.append(LostTalesInputBinding.getFallbackLabel(
                    LostTalesInputBinding.Type.KEYBOARD, Keyboard.KEY_LSHIFT))
                    .append('+');
        }
        keys.append(LostTalesInputBinding.getFallbackLabel(
                LostTalesInputBinding.Type.KEYBOARD, keyCode));
        return words + " (" + keys + ")";
    }

    public static int[] withCommand(int... keys) {
        int[] held = new int[keys.length + 1];
        held[0] = commandKey();
        System.arraycopy(keys, 0, held, 1, keys.length);
        return held;
    }

    public static String keyName(int keyCode) {
        return LostTalesInputBinding.getFallbackLabel(
                LostTalesInputBinding.Type.KEYBOARD, keyCode)
                .toLowerCase(Locale.ROOT);
    }
}
