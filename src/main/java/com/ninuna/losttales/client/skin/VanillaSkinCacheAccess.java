package com.ninuna.losttales.client.skin;

import net.minecraft.client.Minecraft;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

// The assets folder is a private field of Minecraft, found once by name and checked. An
// incompatible build just gets no cache.
final class VanillaSkinCacheAccess {

    private static final String CACHE_DIRECTORY = "skins";
    private static final Field ASSETS_DIRECTORY_FIELD = resolveAssetsDirectoryField();

    private VanillaSkinCacheAccess() {}

    static File cachedCopy(Minecraft minecraft, String hash) {
        File assets = assetsDirectory(minecraft);
        if (assets == null || hash == null || hash.length() < 2) {
            return null;
        }
        return new File(new File(new File(assets, CACHE_DIRECTORY),
                hash.substring(0, 2)), hash);
    }

    private static File assetsDirectory(Minecraft minecraft) {
        if (minecraft == null || ASSETS_DIRECTORY_FIELD == null) {
            return null;
        }
        try {
            Object value = ASSETS_DIRECTORY_FIELD.get(minecraft);
            return value instanceof File ? (File)value : null;
        } catch (IllegalAccessException failure) {
            return null;
        }
    }

    private static Field resolveAssetsDirectoryField() {
        Field field = findNamedField("fileAssets");
        if (field == null) {
            field = findNamedField("field_110446_Y");
        }
        return field;
    }

    private static Field findNamedField(String name) {
        try {
            Field field = Minecraft.class.getDeclaredField(name);
            if (Modifier.isStatic(field.getModifiers())
                    || field.getType() != File.class) {
                return null;
            }
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missing) {
            return null;
        } catch (SecurityException denied) {
            return null;
        }
    }
}
