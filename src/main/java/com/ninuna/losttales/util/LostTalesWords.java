package com.ninuna.losttales.util;

import net.minecraft.util.StatCollector;

public interface LostTalesWords {
    LostTalesWords LANG = new LostTalesWords() {
        @Override
        public String format(String key, Object... arguments) {
            return StatCollector.translateToLocalFormatted(key, arguments);
        }
    };

    String format(String key, Object... arguments);
}
