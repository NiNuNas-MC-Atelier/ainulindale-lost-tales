package com.ninuna.losttales.util;

import org.lwjgl.input.Keyboard;

// Either Shift shows the lore, either Ctrl the details. The caller says which keys are held, so
// nothing reads the keyboard.
public final class LostTalesTooltipKeys {

    public interface Held {
        boolean isDown(int keyCode);
    }

    private LostTalesTooltipKeys() {}

    public static boolean showsLore(Held keys) {
        return keys != null && (keys.isDown(Keyboard.KEY_LSHIFT)
                || keys.isDown(Keyboard.KEY_RSHIFT));
    }

    public static boolean showsDetails(Held keys) {
        return keys != null && (keys.isDown(Keyboard.KEY_LCONTROL)
                || keys.isDown(Keyboard.KEY_RCONTROL));
    }
}
