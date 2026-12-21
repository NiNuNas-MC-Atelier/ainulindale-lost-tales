package com.ninuna.losttales.client.gui;

import com.ninuna.losttales.config.LostTalesConfig;
import com.ninuna.losttales.client.motion.MotionIds;
import com.ninuna.losttales.client.motion.MotionTransition;
import com.ninuna.losttales.gui.style.LostTalesUiLayerFade;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiSleepMP;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType;

// The frame is copied before the first element draws and laid back over them, so they fade as one
// layer. The whole overlay is never cancelled, since Forge would then leave the projection unset.
public final class LostTalesHudFade {
    private static final Set<ElementType> FADED = EnumSet.of(
            ElementType.CROSSHAIRS, ElementType.BOSSHEALTH,
            ElementType.HEALTH, ElementType.ARMOR, ElementType.FOOD,
            ElementType.HEALTHMOUNT, ElementType.AIR, ElementType.HOTBAR,
            ElementType.EXPERIENCE, ElementType.JUMPBAR);
    private static final Set<ElementType> AFTER_FADED = EnumSet.of(
            ElementType.DEBUG, ElementType.TEXT, ElementType.CHAT,
            ElementType.PLAYER_LIST);

    private static final MotionTransition TRANSITION =
            new MotionTransition(MotionIds.HUD_CHAT_HIDE);
    private static float shown = 1.0F;
    private static final LostTalesUiLayerFade LAYER =
            new LostTalesUiLayerFade();
    private static boolean captured;
    private static boolean captureFailed;

    private LostTalesHudFade() {}

    public static boolean fades(ElementType type) {
        return type != null && FADED.contains(type);
    }

    public static boolean endsLayer(ElementType type) {
        return type != null && AFTER_FADED.contains(type);
    }

    static boolean windowsWantWorld(Minecraft minecraft) {
        return LostTalesConfig.hideHudWithWindows && minecraft != null
                && minecraft.currentScreen instanceof GuiChat
                && !(minecraft.currentScreen instanceof GuiSleepMP);
    }

    public static void onPre(RenderGameOverlayEvent.Pre event) {
        if (event == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (event.type == ElementType.ALL) {
            beginFrame(minecraft);
            return;
        }
        if (fades(event.type)) {
            if (isGone()) {
                event.setCanceled(true);
                return;
            }
            if (isFading() && !captured) {
                captured = capture(minecraft);
            }
            if (isFading() && !captured && shown < 0.5F) {
                event.setCanceled(true);
            }
        } else if (endsLayer(event.type)) {
            restore(minecraft);
        }
    }

    public static void onOverlayEnd() {
        restore(Minecraft.getMinecraft());
    }

    public static boolean beginPanels(Minecraft minecraft) {
        if (isGone()) {
            return false;
        }
        if (isFading()) {
            captured = capture(minecraft);
            if (!captured) {
                return shown >= 0.5F;
            }
        }
        return true;
    }

    public static void endPanels(Minecraft minecraft) {
        restore(minecraft);
    }

    public static void reset() {
        TRANSITION.settle(true);
        shown = 1.0F;
        captured = false;
        captureFailed = false;
        LAYER.release();
    }

    public static boolean isWhole() {
        return shown >= 1.0F;
    }

    private static boolean isGone() {
        return shown <= 0.0F;
    }

    private static boolean isFading() {
        return shown > 0.0F && shown < 1.0F;
    }

    private static void beginFrame(Minecraft minecraft) {
        captured = false;
        captureFailed = false;
        TRANSITION.advance(System.nanoTime(), !windowsWantWorld(minecraft));
        shown = TRANSITION.clamped();
    }

    private static boolean capture(Minecraft minecraft) {
        if (captureFailed) {
            return false;
        }
        if (!LAYER.beginDisplay(minecraft)) {
            captureFailed = true;
            return false;
        }
        return true;
    }

    private static void restore(Minecraft minecraft) {
        if (!captured) {
            return;
        }
        captured = false;
        LAYER.end(minecraft, shown);
    }
}
