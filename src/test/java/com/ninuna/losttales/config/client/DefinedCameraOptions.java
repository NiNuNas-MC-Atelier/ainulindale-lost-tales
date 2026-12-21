package com.ninuna.losttales.config.client;

import java.util.Set;
import java.util.TreeSet;
import net.minecraftforge.common.config.Configuration;

public final class DefinedCameraOptions {
    private DefinedCameraOptions() {}

    public static Set<String> keys() {
        return new TreeSet<String>(definitions().getCategory(
                LostTalesThirdPersonConfig.CATEGORY_CAMERA).keySet());
    }

    public static Configuration definitions() {
        Configuration definitions = new Configuration();
        LostTalesThirdPersonConfig.defineOptions(definitions);
        return definitions;
    }
}
