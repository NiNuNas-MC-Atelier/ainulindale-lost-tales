package com.ninuna.losttales.client.camera;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraftforge.client.event.RenderPlayerEvent;

public final class StageLight {

    private static final float FULL_BRIGHT = 240.0F;

    private static Object owner;
    private static boolean lit;
    private static boolean applied;

    private StageLight() {}

    public static synchronized void bind(Object screen) {
        if (owner != screen) {
            owner = screen;
            lit = false;
        }
    }

    public static synchronized void unbind(Object screen) {
        if (owner == screen) {
            owner = null;
            lit = false;
        }
    }

    public static synchronized boolean isLit() {
        return owner != null && lit;
    }

    public static synchronized void toggle(Object screen) {
        if (owner == screen) {
            lit = !lit;
        }
    }

    public static synchronized void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        applied = false;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!isLit() || event == null || event.isCanceled()
                || minecraft == null || minecraft.currentScreen != owner
                || event.entityPlayer == null
                || event.entityPlayer != minecraft.thePlayer) {
            return;
        }
        OpenGlHelper.setLightmapTextureCoords(
                OpenGlHelper.lightmapTexUnit, FULL_BRIGHT, FULL_BRIGHT);
        applied = true;
    }

    public static synchronized void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (!applied || event == null || event.entityPlayer == null) {
            applied = false;
            return;
        }
        applied = false;
        int packed = event.entityPlayer.getBrightnessForRender(
                event.partialRenderTick);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
                (float)(packed % 65536), (float)(packed / 65536));
    }
}
