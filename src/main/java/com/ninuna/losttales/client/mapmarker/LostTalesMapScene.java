package com.ninuna.losttales.client.mapmarker;

import com.ninuna.losttales.core.LostTalesClassTransformer;
import cpw.mods.fml.common.FMLLog;
import java.util.List;
import lotr.client.gui.LOTRGuiMainMenu;
import lotr.client.gui.LOTRGuiMap;
import lotr.client.gui.LOTRGuiRendererMap;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.Minecraft;

public final class LostTalesMapScene {
    private static final long ANIMATION_START = System.nanoTime();
    private static BackgroundView background;
    private static final LostTalesMapBackgroundStill MENU_STILL =
            new LostTalesMapBackgroundStill();
    private static boolean backgroundFailureLogged;

    private LostTalesMapScene() {}

    public static boolean renderMap(LOTRGuiMap gui, boolean sepia,
                                    float alpha, boolean overlay) {
        return LostTalesLotrSmoothMapRenderer.render(gui, sepia, alpha, overlay);
    }

    public static boolean renderBackground(LOTRGuiRendererMap renderer,
            GuiScreen screen, LOTRGuiMap gui, float partialTicks,
            int left, int top, int right, int bottom, boolean sepia) {
        if (renderer == null || gui == null || screen == null
                || right <= left || bottom <= top) {
            return false;
        }
        BackgroundView previous = background;
        int[] previousBounds = null;
        int[] previousImageBounds = null;
        boolean previousFading = gui.enableZoomOutWPFading;
        try {
            previousImageBounds = LostTalesLotrSmoothMapRenderer.captureImageBounds();
            float partial = Math.max(0.0F, Math.min(1.0F, partialTicks));
            double mapX = renderer.prevMapX + (renderer.mapX - renderer.prevMapX) * partial;
            double mapY = renderer.prevMapY + (renderer.mapY - renderer.prevMapY) * partial;
            float zoomExp = renderer.zoomExp;
            LostTalesMapPresentation presentation = presentationFor(screen);
            boolean still = LostTalesMapBackgroundStill.stills();
            if (presentation == LostTalesMapPresentation.MAIN_MENU) {
                double[] place = MENU_STILL.place(still, mapX, mapY);
                mapX = place[0];
                mapY = place[1];
                if (still) {
                    renderer.prevMapX = mapX;
                    renderer.mapX = mapX;
                    renderer.prevMapY = mapY;
                    renderer.mapY = mapY;
                    zoomExp = LostTalesMapBackgroundStill.RESTING_ZOOM_EXP;
                }
            }
            gui.setFakeMapProperties((float)mapX, (float)mapY,
                    (float)Math.pow(2.0D, zoomExp), zoomExp, renderer.zoomStable);
            previousBounds = LOTRGuiMap.setFakeStaticProperties(
                    right - left, bottom - top, left, right, top, bottom);
            background = new BackgroundView(gui, presentation, animationSeconds(), still);
            gui.enableZoomOutWPFading = false;
            if (!renderMap(gui, sepia, 1.0F, true)) {
                // LOTR's background path includes hidden waypoints, so we keep the markers.
                gui.renderMapAndOverlay(sepia, 1.0F, true);
            }
            renderRoadsBelowScenery(gui);
            LostTalesLotrMapMarkerIconOverlay.renderDecorativeBackgroundMarkers(gui, sepia);
            return true;
        } catch (Throwable failure) {
            if (!backgroundFailureLogged) {
                backgroundFailureLogged = true;
                FMLLog.warning("[losttales] Background map layer failed, skipping the remaining"
                        + " layers: %s", failure);
            }
            return true;
        } finally {
            background = previous;
            gui.enableZoomOutWPFading = previousFading;
            if (previousBounds != null) {
                LOTRGuiMap.setFakeStaticProperties(previousBounds[0], previousBounds[1],
                        previousBounds[2], previousBounds[3], previousBounds[4], previousBounds[5]);
            }
            if (previousImageBounds != null) {
                try {
                    LostTalesLotrSmoothMapRenderer.restoreImageBounds(previousImageBounds);
                } catch (IllegalAccessException failure) {
                    if (!backgroundFailureLogged) {
                        backgroundFailureLogged = true;
                        FMLLog.warning("[losttales] Could not restore shared map image bounds: %s", failure);
                    }
                }
            }
        }
    }

    static LostTalesMapPresentation presentationFor(GuiScreen screen) {
        return screen instanceof LOTRGuiMainMenu
                ? LostTalesMapPresentation.MAIN_MENU : LostTalesMapPresentation.LOADING;
    }

    static LostTalesMapPresentation presentationOf(LOTRGuiMap gui) {
        if (background != null && background.gui == gui) {
            return background.presentation;
        }
        return gui instanceof LostTalesLotrMapGui
                ? LostTalesMapPresentation.GAMEPLAY : LostTalesMapPresentation.INSET;
    }

    static List<LostTalesMapMarkerData> backgroundMarkers(LOTRGuiMap gui) {
        Minecraft minecraft = Minecraft.getMinecraft();
        return presentationOf(gui) == LostTalesMapPresentation.MAIN_MENU
                || minecraft == null || minecraft.theWorld == null
                ? LostTalesClientMapMarkerStore.getDecorativeMarkers()
                : LostTalesClientMapMarkerStore.getAllMarkers();
    }

    static boolean isBackground(LOTRGuiMap gui) {
        return background != null && background.gui == gui;
    }

    static float backgroundDegrees(LOTRGuiMap gui) {
        return isBackground(gui) && LostTalesLotrMapRotation.isSupported()
                && Boolean.getBoolean(LostTalesClassTransformer.LOTR_MAP_SCENE_ACTIVE_PROPERTY)
                ? LostTalesMapBackgroundStill.swayDegrees(background.seconds,
                        background.still) : 0.0F;
    }

    static float backgroundLean(LOTRGuiMap gui) {
        return isBackground(gui) && LostTalesLotrMapRotation.isSupported()
                && Boolean.getBoolean(LostTalesClassTransformer.LOTR_MAP_SCENE_ACTIVE_PROPERTY)
                ? background.presentation.lean : 0.0F;
    }

    static long animationTicks() {
        return (long)(animationSeconds() * 20.0D);
    }

    private static double animationSeconds() {
        return (System.nanoTime() - ANIMATION_START) / 1.0E9D;
    }

    static void renderRoadsBelowScenery(LOTRGuiMap gui) {
        if (isBackground(gui)) {
            if (!background.roadsRendered) {
                gui.renderRoads(false);
                background.roadsRendered = true;
            }
        } else if (gui instanceof LostTalesLotrMapGui) {
            ((LostTalesLotrMapGui)gui).renderRoadsBelowClouds();
        }
    }

    private static final class BackgroundView {
        final LOTRGuiMap gui;
        final LostTalesMapPresentation presentation;
        final double seconds;
        final boolean still;
        boolean roadsRendered;

        BackgroundView(LOTRGuiMap gui, LostTalesMapPresentation presentation,
                       double seconds, boolean still) {
            this.gui = gui;
            this.presentation = presentation;
            this.seconds = seconds;
            this.still = still;
        }
    }
}
