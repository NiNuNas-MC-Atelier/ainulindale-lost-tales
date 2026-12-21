package com.ninuna.losttales.gui.hud.layout;

import com.ninuna.losttales.LostTalesMetaData;
import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.config.LostTalesConfigFiles;
import com.ninuna.losttales.data.DataFiles;
import com.ninuna.losttales.util.LostTalesLog;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;

@SideOnly(Side.CLIENT)
public final class HudLayouts {
    private static volatile List<HudLayout> layouts = Collections.<HudLayout>emptyList();
    private static volatile boolean loaded;
    private static File folder;

    public static final IResourceManagerReloadListener RELOADER =
            new IResourceManagerReloadListener() {
                @Override
                public void onResourceManagerReload(IResourceManager manager) {
                    reload(manager);
                }
            };

    private HudLayouts() {}

    public static synchronized void initialize(File clientFolder) {
        folder = clientFolder == null ? null
                : new File(clientFolder, LostTalesConfigFiles.HUD_LAYOUTS);
    }

    public static synchronized void reload(IResourceManager manager) {
        DataFiles.Result<HudLayout> read = HudLayoutFiles.read(source(manager), folder);
        for (String problem : read.problems) {
            LostTalesLog.warning("HUD layout skipped: %s", problem);
        }
        layouts = Collections.unmodifiableList(new ArrayList<HudLayout>(read.values));
        loaded = true;
        LostTalesConfig.useHudLayouts(HudLayoutFiles.placesById(read.values));
    }

    public static List<HudLayout> all() {
        ensureLoaded();
        return layouts;
    }

    public static HudLayout get(String id) {
        for (HudLayout layout : all()) {
            if (layout.getId().equals(id)) {
                return layout;
            }
        }
        return null;
    }

    public static String name(String id) {
        HudLayout layout = get(id);
        return layout != null && layout.getName().length() > 0 ? layout.getName()
                : StatCollector.translateToLocal(HudLayoutFiles.NAME_KEY_PREFIX + id);
    }

    public static String description(String id) {
        HudLayout layout = get(id);
        if (layout != null && layout.getDescription().length() > 0) {
            return layout.getDescription();
        }
        String key = HudLayoutFiles.DESCRIPTION_KEY_PREFIX + id;
        return StatCollector.canTranslate(key) ? StatCollector.translateToLocal(key) : "";
    }

    private static void ensureLoaded() {
        if (!loaded) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft != null && minecraft.getResourceManager() != null) {
                reload(minecraft.getResourceManager());
            }
        }
    }

    private static DataFiles.Source source(final IResourceManager manager) {
        return new DataFiles.Source() {
            @Override
            public Reader open(String path) throws IOException {
                if (manager == null) {
                    return null;
                }
                try {
                    IResource resource = manager.getResource(
                            new ResourceLocation(LostTalesMetaData.MOD_ID, path));
                    return new InputStreamReader(resource.getInputStream(),
                            StandardCharsets.UTF_8);
                } catch (FileNotFoundException missing) {
                    return null;
                }
            }
        };
    }
}
