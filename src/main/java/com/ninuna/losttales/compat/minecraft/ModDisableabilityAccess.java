package com.ninuna.losttales.compat.minecraft;

import com.ninuna.losttales.LostTalesMetaData;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.FMLModContainer;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

import java.lang.reflect.Field;

// Greys out this mod's Disable button in the Mods list, since a coremod can't be switched off
// without leaving its patches behind. FML keeps it in a private field with no setter, so it's set
// once here after a shape check.
public final class ModDisableabilityAccess {

    private ModDisableabilityAccess() {}

    public static void markNeverDisableable() {
        ModContainer container = Loader.instance().getIndexedModList().get(LostTalesMetaData.MOD_ID);
        if (!(container instanceof FMLModContainer)) {
            return;
        }
        try {
            Field field = FMLModContainer.class.getDeclaredField("disableability");
            if (field.getType() != ModContainer.Disableable.class) {
                throw new IllegalStateException("disableability has the type "
                        + field.getType().getName());
            }
            field.setAccessible(true);
            field.set(container, ModContainer.Disableable.NEVER);
        } catch (NoSuchFieldException exception) {
            note(exception);
        } catch (IllegalAccessException exception) {
            note(exception);
        } catch (RuntimeException exception) {
            note(exception);
        }
    }

    private static void note(Exception exception) {
        FMLLog.info("[%s] Could not grey out the Disable button in the Mods list: %s",
                LostTalesMetaData.MOD_ID, exception.toString());
    }
}
