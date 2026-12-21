package com.ninuna.losttales.client.gui.animation;

import com.ninuna.losttales.client.mapmarker.LostTalesLotrMapGui;
import com.ninuna.losttales.client.motion.Motions;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.opengl.GL11;

public final class LostTalesGuiAnimations {
    private static final String TRANSFORM_ACTIVE_PROPERTY =
            "losttales.guiAnimationTransformer.active";
    private static GuiScreen currentScreen;
    private static LostTalesGuiAnimationProfile currentProfile =
            LostTalesGuiAnimationProfile.NONE;
    private static final LostTalesGuiAnimationState STATE =
            new LostTalesGuiAnimationState();

    private LostTalesGuiAnimations() {}

    static void begin(GuiScreen screen,
                      LostTalesGuiAnimationProfile profile,
                      boolean preserveBackdrop) {
        currentScreen = screen;
        currentProfile = profile == null
                ? LostTalesGuiAnimationProfile.NONE : profile;
        STATE.restart(preserveBackdrop);
    }

    static void clear() {
        currentScreen = null;
        currentProfile = LostTalesGuiAnimationProfile.NONE;
    }

    public static LostTalesGuiAnimationSample sample(GuiScreen screen) {
        if (screen == null || screen != currentScreen
                || !currentProfile.isEnabled()) {
            return LostTalesGuiAnimationSample.SETTLED;
        }
        return STATE.sample(System.nanoTime());
    }

    static boolean isSpatialTransformAvailable() {
        return Boolean.getBoolean(TRANSFORM_ACTIVE_PROPERTY);
    }

    public static boolean isContentTransformActive(GuiScreen screen) {
        return isSpatialTransformAvailable() && isCurrent(screen);
    }

    public static boolean isManagingBackdrop() {
        return isManagingBackdrop(currentScreen);
    }

    public static boolean isManagingBackdrop(GuiScreen screen) {
        return isContentTransformActive(screen);
    }

    private static boolean isCurrent(GuiScreen screen) {
        net.minecraft.client.Minecraft minecraft =
                net.minecraft.client.Minecraft.getMinecraft();
        return Motions.enabled()
                && minecraft != null && minecraft.theWorld != null
                && screen != null && screen == currentScreen
                && currentProfile.isEnabled();
    }

    // Pair with #popContentTransform() and map mouse coordinates through the sample's inverse
    // before hit tests.
    public static LostTalesGuiAnimationSample pushContentTransform(
            GuiScreen screen, int width, int height) {
        GL11.glPushMatrix();
        return applyContentTransform(screen, width, height);
    }

    static LostTalesGuiAnimationSample applyContentTransform(
            GuiScreen screen, int width, int height) {
        LostTalesGuiAnimationSample sample = sample(screen);
        boolean projectiveMap = screen instanceof LostTalesLotrMapGui;
        float scaleX = projectiveMap ? 1.0F : sample.getScaleX();
        float scaleY = projectiveMap ? 1.0F : sample.getScaleY();
        GL11.glTranslatef(width * 0.5F + sample.getTranslationX(),
                height * 0.5F + sample.getTranslationY(), 0.0F);
        GL11.glScalef(scaleX, scaleY, 1.0F);
        GL11.glTranslatef(-width * 0.5F, -height * 0.5F, 0.0F);
        return sample;
    }

    public static void popContentTransform() {
        GL11.glPopMatrix();
    }

    public static int inverseMouseX(GuiScreen screen, int mouseX) {
        if (!isContentTransformActive(screen)) {
            return mouseX;
        }
        LostTalesGuiAnimationSample sample = sample(screen);
        if (screen instanceof LostTalesLotrMapGui) {
            return Math.round(mouseX - sample.getTranslationX());
        }
        return sample.inverseMouseX(mouseX, screen.width);
    }

    public static int inverseMouseY(GuiScreen screen, int mouseY) {
        if (!isContentTransformActive(screen)) {
            return mouseY;
        }
        LostTalesGuiAnimationSample sample = sample(screen);
        if (screen instanceof LostTalesLotrMapGui) {
            return Math.round(mouseY - sample.getTranslationY());
        }
        return sample.inverseMouseY(mouseY, screen.height);
    }

    public static int forwardMouseX(GuiScreen screen, int mouseX) {
        if (!isContentTransformActive(screen)) {
            return mouseX;
        }
        LostTalesGuiAnimationSample sample = sample(screen);
        float center = screen == null ? 0.0F : screen.width * 0.5F;
        float scale = screen instanceof LostTalesLotrMapGui
                ? 1.0F : sample.getScaleX();
        return Math.round(center + sample.getTranslationX()
                + (mouseX - center) * scale);
    }

    public static int forwardMouseY(GuiScreen screen, int mouseY) {
        if (!isContentTransformActive(screen)) {
            return mouseY;
        }
        LostTalesGuiAnimationSample sample = sample(screen);
        float center = screen == null ? 0.0F : screen.height * 0.5F;
        float scale = screen instanceof LostTalesLotrMapGui
                ? 1.0F : sample.getScaleY();
        return Math.round(center + sample.getTranslationY()
                + (mouseY - center) * scale);
    }

    public static boolean isContentAnimating(GuiScreen screen) {
        return isContentTransformActive(screen)
                && sample(screen).getProgress() < 0.999F;
    }
}
